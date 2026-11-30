package com.mersel.mannequin

import android.animation.ValueAnimator
import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.Configuration
import android.app.Dialog
import android.view.WindowManager
import android.view.*
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*
import com.google.android.filament.Filament
import com.google.android.filament.gltfio.Gltfio
import kotlin.concurrent.thread
import kotlin.math.*

class MainActivity:Activity() {
    private var renderer:StudioRenderer?=null
    private var state=StudioState()
    private var running=false
    private var viewportCheckEpoch=0
    private var viewportVerified=false
    private var viewportUnavailable=false
    private var closed=false
    private var syncing=false
    private var animator:ValueAnimator?=null
    private var lifecyclePaused:ValueAnimator?=null
    private var restoredCamera:DoubleArray?=null
    private lateinit var surface:SurfaceView
    private lateinit var status:TextView
    private lateinit var lessonPicker:Spinner
    private lateinit var bandPicker:Spinner
    private lateinit var panelPicker:Spinner
    private lateinit var showSet:Switch
    private lateinit var patternMetrics:TextView
    private lateinit var preview:PatternPreview
    private lateinit var advancedPaper:LinearLayout
    private lateinit var advancedLines:LinearLayout
    private lateinit var toolButton:Button
    private lateinit var dock:ScrollView
    private lateinit var workspace:LinearLayout
    private var toolsExpanded=false
    private var landscape=false
    private var inspector:Dialog?=null
    private lateinit var presentationButton:Button
    private lateinit var pauseButton:Button
    private lateinit var undoButton:Button
    private lateinit var redoButton:Button
    private var metricsPanel=-1
    private var presentation=false
    private val ink=Color.rgb(28,43,40)
    private val accent=Color.rgb(22,102,88)
    private val muted=Color.rgb(92,109,105)
    private val workspaceBg=Color.rgb(244,246,245)
    private val border=Color.rgb(216,225,221)
    private lateinit var reference:Switch
    private lateinit var compare:Switch
    private lateinit var visible:Switch
    private lateinit var tilt:SeekBar
    private lateinit var gap:SeekBar
    private lateinit var raise:SeekBar
    private lateinit var unfold:SeekBar
    private lateinit var info:TextView
    private lateinit var editGroup:LinearLayout
    private lateinit var paperGroup:LinearLayout
    private val undo=ArrayDeque<StudioState>()
    private val redo=ArrayDeque<StudioState>()
    private val callback=object:Choreographer.FrameCallback {
        override fun doFrame(t:Long) {
            if(!running)return
            renderer?.frame(t)
            Choreographer.getInstance().postFrameCallback(this)
        }
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val restored=readStudioSession(savedInstanceState)
        restored?.let {
            state=it.state;undo.addAll(it.undo);redo.addAll(it.redo)
            toolsExpanded=it.toolsExpanded;presentation=it.presentation;restoredCamera=it.camera
        }
        window.statusBarColor=workspaceBg
        window.navigationBarColor=workspaceBg
        window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;setBackgroundColor(workspaceBg);setPadding(dp(12),dp(8),dp(12),dp(8))}
        setContentView(root)
        // Respect status/navigation bar insets on Android 15's edge-to-edge layout.
        root.setOnApplyWindowInsetsListener { v,insets->
            @Suppress("DEPRECATION")
            v.setPadding(dp(14),dp(10)+insets.systemWindowInsetTop,dp(14),dp(8)+insets.systemWindowInsetBottom)
            insets
        }
        val header=row().apply{gravity=Gravity.CENTER_VERTICAL}
        header.addView(text("Mersel Studio",20,true),LinearLayout.LayoutParams(0,-2,1f))
        presentationButton=button(header,"Present"){presentation=!presentation;syncPresentation()}
        presentationButton.layoutParams=LinearLayout.LayoutParams(dp(96),dp(48))
        root.addView(header)
        status=text("Preparing 3D workspace…",11,false).apply{setTextColor(muted)}
        root.addView(status)
        status.setOnClickListener {
            val active=renderer
            if(viewportUnavailable && active!=null && running) {
                active.recoverSurface(compatibility=false)
                startViewportCheck()
            }
        }
        lessonPicker=spinner(Lesson.entries.map{it.label})
        lessonPicker.contentDescription="Choose lesson"
        root.addView(lessonPicker,LinearLayout.LayoutParams(-1,dp(46)).apply{bottomMargin=dp(8)})
        landscape=resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
        workspace=LinearLayout(this).apply{orientation=if(landscape)LinearLayout.HORIZONTAL else LinearLayout.VERTICAL}
        root.addView(workspace,LinearLayout.LayoutParams(-1,0,1f))
        val stage=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        workspace.addView(stage,if(landscape)LinearLayout.LayoutParams(0,-1,1.65f).apply{marginEnd=dp(10)} else LinearLayout.LayoutParams(-1,0,1f))
        surface=SurfaceView(this)
        surface.contentDescription="Interactive 3D mannequin. Drag to rotate, pinch to zoom, tap to select."
        stage.addView(surface,LinearLayout.LayoutParams(-1,0,1f))
        val cameraBar=row().apply{setPadding(0,dp(4),0,dp(4))}
        listOf("Front" to 0.0,"Side" to -PI/2,"Back" to PI).forEach{(s,a)->button(cameraBar,s){renderer?.reset(a)}}
        button(cameraBar,"Reset"){renderer?.reset(if(state.lesson==Lesson.PATTERN)panels[state.panel].middle else state.lesson.az)}
        stage.addView(cameraBar)
        dock=ScrollView(this).apply{isFillViewport=false;isVerticalScrollBarEnabled=false;background=rounded(Color.WHITE,20,border);clipToPadding=false}
        val controls=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(8),dp(12),dp(12))}
        dock.addView(controls)
        workspace.addView(dock,if(landscape)LinearLayout.LayoutParams(0,-1,1f) else LinearLayout.LayoutParams(-1,dp(190)).apply{topMargin=dp(4)})
        val dockHeader=row()
        info=text("",12,true).apply{setTextColor(muted)}
        dockHeader.addView(info,LinearLayout.LayoutParams(0,-2,1f))
        toolButton=button(dockHeader,"Tools"){toolsExpanded=!toolsExpanded;syncDock()}
        controls.addView(dockHeader)
        editGroup=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};controls.addView(editGroup)
        bandPicker=spinner(Form.names);editGroup.addView(bandPicker)
        val presets=row()
        button(presets,"Correct"){commit(state.correct())}
        button(presets,"Incorrect"){commit(state.incorrect())}
        button(presets,"Focus line"){renderer?.focusBand(state.selected)}
        editGroup.addView(presets)
        advancedLines=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        editGroup.addView(advancedLines)
        val switches=row()
        reference=studioSwitch("Reference")
        compare=studioSwitch("Compare")
        switches.addView(reference,LinearLayout.LayoutParams(0,-2,1f))
        switches.addView(compare,LinearLayout.LayoutParams(0,-2,1f))
        advancedLines.addView(switches)
        visible=studioSwitch("Show selected line");advancedLines.addView(visible)
        tilt=slider(advancedLines,"Tilt",200){p->edit{it.copy(tilt=(p-100)/100f)}}
        gap=slider(advancedLines,"Center separation",100){p->edit{it.copy(gap=p/100f)}}
        raise=slider(advancedLines,"Height / displacement",200){p->edit{it.copy(raise=(p-100)/100f)}}
        paperGroup=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};controls.addView(paperGroup)
        // One picker is the title; no duplicate heading.
        panelPicker=spinner(panels.map{it.title});panelPicker.contentDescription="Choose pattern piece";paperGroup.addView(panelPicker)
        val paperButtons=row()
        button(paperButtons,"Inspect pattern"){openPatternInspector()}
        button(paperButtons,"Unfold"){animatePaper(1f)}
        button(paperButtons,"Drape"){animatePaper(0f)}
        paperGroup.addView(paperButtons)
        unfold=slider(paperGroup,"Wrapped ↔ flat paper",100){p->apply(state.withUnfold(p/100f))}
        advancedPaper=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        paperGroup.addView(advancedPaper)
        val inspectRow=row()
        button(inspectRow,"Focus piece"){renderer?.focusPanel(state.panel)}
        advancedPaper.addView(inspectRow)
        preview=PatternPreview(this).apply {
            contentDescription="Selected flat pattern preview. Tap to open drafting inspector."
            isClickable=true;isFocusable=true
            setOnClickListener{openPatternInspector()}
        }
        advancedPaper.addView(preview,LinearLayout.LayoutParams(-1,dp(128)).apply{topMargin=dp(8);bottomMargin=dp(4)})
        showSet=studioSwitch("Show matching pieces")
        advancedPaper.addView(showSet)
        val groupButtons=row()
        button(groupButtons,"Flatten set"){animateSet(1f)}
        button(groupButtons,"Wrap set"){animateSet(0f)}
        pauseButton=button(groupButtons,"Pause"){
            val active=animator
            if(active?.isPaused==true)active.resume() else active?.pause()
            syncPlayback()
        }
        advancedPaper.addView(groupButtons)
        val inspectButtons=row()
        button(inspectButtons,"2D board"){animator?.cancel();commit(state.unfoldSet(1f).copy(boardOnly=true));renderer?.reset(panels[state.panel].boardAngle)}
        button(inspectButtons,"3D form"){animator?.cancel();commit(state.copy(boardOnly=false));renderer?.reset(panels[state.panel].boardAngle)}
        advancedPaper.addView(inspectButtons)
        patternMetrics=text("",12,false).apply{setTextColor(muted)};advancedPaper.addView(patternMetrics)
        showSet.setOnCheckedChangeListener{_,v->if(!syncing){
            val next=state.copy(showSet=v)
            commit(if(next.boardOnly)next.unfoldSet(1f) else next)
            if(next.boardOnly)renderer?.reset(panels[next.panel].boardAngle)
        }}
        val history=row();undoButton=button(history,"Undo"){if(undo.isNotEmpty()){animator?.cancel();redo.addLast(state);apply(undo.removeLast())}}
        redoButton=button(history,"Redo"){if(redo.isNotEmpty()){animator?.cancel();undo.addLast(state);apply(redo.removeLast())}}
        // History remains available in the contextual expanded tool area.
        controls.addView(history)
        history.tag="advanced-history"
        listen(lessonPicker){i->val l=Lesson.entries[i];if(l!=state.lesson){animator?.cancel();restoredCamera=null;commit(state.copy(lesson=l,reference=false,compare=false,boardOnly=false));renderer?.reset(if(l==Lesson.PATTERN)panels[state.panel].middle else l.az)}}
        listen(bandPicker){i->apply(state.copy(selected=i))}
        listen(panelPicker){i->if(i!=state.panel){animator?.cancel();val next=state.copy(panel=i);commit(if(next.boardOnly)next.unfoldSet(1f) else next);renderer?.reset(panels[i].boardAngle)}}
        reference.setOnCheckedChangeListener{_,v->if(!syncing)commit(state.copy(reference=v))}
        compare.setOnCheckedChangeListener{_,v->if(!syncing)commit(state.copy(compare=v))}
        visible.setOnCheckedChangeListener{_,v->if(!syncing)commit(state.edit{it.copy(visible=v)})}
        installGestures()
        sync()
        syncPresentation()
        workspace.addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->syncDock()}
        Filament.init();Gltfio.init()
        // Instrumentation-only probe, never available in a non-debuggable APK.
        val probe=(applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE)!=0 &&
            intent.getBooleanExtra("com.mersel.mannequin.RENDER_PROBE",false)
        thread(name="geometry-builder") {
            try {
                val buffer=if(probe) Glb.diagnosticProbe() else StudioAsset.buffer()
                runOnUiThread {
                    if(!closed)try{
                        renderer=StudioRenderer(surface,buffer,{i->apply(state.copy(selected=i))},{i->
                            apply(state.copy(panel=i))
                            openPatternInspector()
                        })
                        renderer?.apply(state)
                        sync()
                        val savedCamera=restoredCamera
                        if(savedCamera!=null)renderer?.restoreCamera(savedCamera)
                        else renderer?.reset(if(state.lesson==Lesson.PATTERN)panels[state.panel].middle else state.lesson.az)
                        restoredCamera=null
                        startViewportCheck()
                    }catch(e:Exception){status.text="3D initialization failed: "+(e.message?:e.javaClass.simpleName)}
                }
            }catch(e:Exception){runOnUiThread{if(!closed)status.text="Geometry failed: "+e.message}}
        }
    }
    // A successful engine constructor or frame submission does not guarantee visible pixels.
    // Verify real surface content; retry a stale swap chain once without losing the user's work.
    private fun startViewportCheck() {
        viewportVerified=false;viewportUnavailable=false
        status.text="Checking 3D viewport…"
        val active=renderer?:return
        val epoch=++viewportCheckEpoch
        fun valid()= !closed && running && renderer===active && epoch==viewportCheckEpoch
        fun check(attempt:Int,recoveryStage:Int) {
            if(!valid())return
            fun retry() {
                if(!valid())return
                if(attempt<15) {
                    active.requestFrame(4)
                    surface.postDelayed({check(attempt+1,recoveryStage)},800L)
                } else if(recoveryStage<2) {
                    val compatibility=recoveryStage==1
                    status.text=if(compatibility)"Checking GPU compatibility mode…" else "Recovering 3D viewport…"
                    active.recoverSurface(compatibility)
                    surface.postDelayed({check(0,recoveryStage+1)},1200L)
                } else {
                    viewportUnavailable=true
                    status.text="3D viewport unavailable · tap here to retry"
                    android.util.Log.e("MerselStudio","Surface content remained blank after recovery")
                }
            }
            if(!active.hasSubmittedReadyFrame() || !surface.holder.surface.isValid || surface.width<=0 || surface.height<=0) {
                retry();return
            }
            val bitmap=android.graphics.Bitmap.createBitmap(64,64,android.graphics.Bitmap.Config.ARGB_8888)
            try {
                PixelCopy.request(surface,bitmap,{result->
                    try {
                        if(valid()) {
                            val colors=mutableSetOf<Int>()
                            var low=255;var high=0
                            if(result==PixelCopy.SUCCESS)for(y in 0 until 64)for(x in 0 until 64) {
                                val pixel=bitmap.getPixel(x,y)
                                val r=Color.red(pixel);val g=Color.green(pixel);val b=Color.blue(pixel)
                                val l=(r+g+b)/3
                                low=min(low,l);high=max(high,l)
                                colors+=((r/16)*256+(g/16)*16+b/16)
                            }
                            if(result==PixelCopy.SUCCESS && high-low>=15 && colors.size>=4) {
                                viewportVerified=true;viewportUnavailable=false
                                status.text=if(active.compatibilityMode)"Interactive 3D · compatibility mode" else "Interactive 3D · drag, pinch or tap a piece"
                            } else retry()
                        }
                    } finally { bitmap.recycle() }
                },android.os.Handler(android.os.Looper.getMainLooper()))
            } catch(e:IllegalArgumentException) {
                bitmap.recycle();retry()
            }
        }
        if(running)surface.postDelayed({check(0,if(active.compatibilityMode)2 else 0)},1200L)
    }

    private fun dp(n:Int)=(n*resources.displayMetrics.density).roundToInt()
    private fun rounded(fill:Int,radius:Int,stroke:Int=Color.TRANSPARENT)=GradientDrawable().apply{
        setColor(fill);cornerRadius=dp(radius).toFloat()
        if(stroke!=Color.TRANSPARENT)setStroke(dp(1),stroke)
    }
    private fun text(s:String,size:Int,bold:Boolean)=TextView(this).apply{
        text=s;textSize=size.toFloat();setTextColor(ink)
        typeface=android.graphics.Typeface.create(if(bold)"sans-serif-medium" else "sans-serif",android.graphics.Typeface.NORMAL)
        setPadding(0,dp(3),0,dp(3))
    }
    private fun row()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun button(row:LinearLayout,label:String,action:()->Unit):Button{
        val primary=label in setOf("Inspect pattern","Correct")
        val camera=label in setOf("Front","Side","Back","Reset","Tools","Done")
        val fill=if(primary)accent else if(camera)Color.TRANSPARENT else Color.rgb(237,243,240)
        val control=Button(this).apply{
            text=label;isAllCaps=false;textSize=12f;setTextColor(if(primary)Color.WHITE else ink)
            typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)
            stateListAnimator=null;elevation=0f;minWidth=0;minimumWidth=0;minHeight=0
            setPadding(dp(4),0,dp(4),0)
            background=RippleDrawable(ColorStateList.valueOf(0x22666666),rounded(fill,12),null)
            setOnClickListener{action()}
        }
        row.addView(control,if(label=="Tools") LinearLayout.LayoutParams(dp(76),dp(48)) else LinearLayout.LayoutParams(0,dp(48),1f).apply{setMargins(dp(2),0,dp(2),0)})
        return control
    }
    private fun studioSwitch(label:String)=Switch(this).apply{
        text=label;textSize=13f;setTextColor(ink);minHeight=dp(44)
        val states=arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf())
        thumbTintList=ColorStateList(states,intArrayOf(accent,Color.WHITE))
        trackTintList=ColorStateList(states,intArrayOf(Color.rgb(155,202,190),border))
    }
    private fun spinner(items:List<String>)=Spinner(this).apply{
        adapter=object:ArrayAdapter<String>(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,items){
            override fun getView(position:Int,convertView:View?,parent:ViewGroup):View =
                (super.getView(position,convertView,parent) as TextView).apply{
                    textSize=14f;setTextColor(ink);setPadding(dp(10),dp(6),dp(8),dp(6))
                }
        }
        minimumHeight=dp(44);backgroundTintList=ColorStateList.valueOf(accent)
    }
    private fun syncPresentation(){
        dock.visibility=if(presentation)View.GONE else View.VISIBLE
        lessonPicker.visibility=if(presentation)View.GONE else View.VISIBLE
        status.visibility=if(presentation)View.GONE else View.VISIBLE
        presentationButton.text=if(presentation)"Exit" else "Present"
    }
    private fun syncDock(){
        advancedLines.visibility=if(toolsExpanded)View.VISIBLE else View.GONE
        advancedPaper.visibility=if(toolsExpanded)View.VISIBLE else View.GONE
        dock.findViewWithTag<View>("advanced-history")?.visibility=if(toolsExpanded)View.VISIBLE else View.GONE
        toolButton.text=if(toolsExpanded)"Done" else "Tools"
        toolButton.contentDescription=if(toolsExpanded)"Close additional tools" else "Open additional tools"
        if(!landscape){
            val compact=when(state.lesson){Lesson.PATTERN->220;Lesson.GARMENT->88;else->160}
            val available=workspace.height.takeIf{it>0}?:resources.displayMetrics.heightPixels
            val requested=if(toolsExpanded) min(dp(420),(available*.58).roundToInt()) else min(dp(compact),(available*.43).roundToInt())
            if(dock.layoutParams.height!=requested){dock.layoutParams=dock.layoutParams.apply{height=requested}}
        }
        if(!toolsExpanded)dock.scrollTo(0,0)
    }
    private fun openPatternInspector(){
        if(renderer==null || inspector?.isShowing==true)return
        val resumeOnDismiss=animator?.takeIf{it.isRunning&&!it.isPaused}
        resumeOnDismiss?.pause()
        val panel=panels[state.panel]
        val dialog=Dialog(this,android.R.style.Theme_Material_Light_NoActionBar)
        inspector=dialog
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(12),dp(16),dp(12));setBackgroundColor(workspaceBg)}
        val header=row()
        val labels=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        labels.addView(text("PATTERN INSPECTOR",10,true).apply{setTextColor(accent);letterSpacing=.14f})
        labels.addView(text(panel.title,22,true))
        header.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        val close=Button(this).apply{text="Close";isAllCaps=false;setTextColor(accent);background=RippleDrawable(ColorStateList.valueOf(0x22666666),rounded(Color.WHITE,12),null);stateListAnimator=null;setOnClickListener{dialog.dismiss()}}
        header.addView(close,LinearLayout.LayoutParams(dp(80),dp(48)))
        content.addView(header)
        content.addView(text("Pinch to zoom · drag to pan · tap a marking",12,false).apply{setTextColor(muted)})
        val detail=text("Select a construction line, dart, notch or grainline to inspect it.",13,false)
        val drawing=PatternPreview(this,true).apply{
            showPanel(panel)
            contentDescription="Interactive flat drafting pattern"
            onMarkSelected={id,name,length->
                apply(state.withMark(id))
                detail.text=if(name==null)"Select a construction line, dart, notch or grainline to inspect it."
                else String.format(java.util.Locale.ROOT,"%s  ·  %.3f model units",name,length)
            }
        }
        val draftTools=row()
        button(draftTools,"Fit"){drawing.fit()}
        button(draftTools,"Layers"){
            android.app.AlertDialog.Builder(this).setTitle("Pattern annotations")
                .setMultiChoiceItems(arrayOf("Grainline","Darts","Notches","Balance lines"),drawing.layerVisibility()){_,i,checked->drawing.setLayer(i,checked)}
                .setPositiveButton("Done",null).show()
        }
        content.addView(draftTools)
        drawing.selectById(state.selectedMark)
        content.addView(drawing,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=dp(10);bottomMargin=dp(10)})
        content.addView(detail)
        content.addView(text("Educational pattern · dimensions in model units, not a cutting template.",11,false).apply{setTextColor(muted)})
        val actions=row()
        button(actions,"2D board"){dialog.dismiss();animator?.cancel();commit(state.unfoldSet(1f).copy(boardOnly=true));renderer?.reset(panel.boardAngle)}
        button(actions,"Back to 3D"){dialog.dismiss()}
        content.addView(actions)
        dialog.setContentView(content)
        dialog.setOnDismissListener{
            inspector=null
            if(!closed&&animator===resumeOnDismiss&&resumeOnDismiss?.isPaused==true){
                if(running)resumeOnDismiss.resume() else lifecyclePaused=resumeOnDismiss
            }
        }
        dialog.show()
        dialog.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT)
        dialog.window?.statusBarColor=workspaceBg
        dialog.window?.navigationBarColor=workspaceBg
        dialog.window?.decorView?.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }
    private fun listen(s:Spinner,change:(Int)->Unit){s.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{
        override fun onNothingSelected(p:android.widget.AdapterView<*>?){}
        override fun onItemSelected(p:android.widget.AdapterView<*>?,v:View?,pos:Int,id:Long){if(!syncing)change(pos)}
    }}
    private fun slider(parent:LinearLayout,title:String,max:Int,change:(Int)->Unit):SeekBar {
        parent.addView(text(title,13,true))
        val bar=SeekBar(this).apply{this.max=max;contentDescription=title;progressTintList=ColorStateList.valueOf(accent);thumbTintList=ColorStateList.valueOf(accent);progressBackgroundTintList=ColorStateList.valueOf(border);minimumHeight=dp(36)}
        bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(s:SeekBar?,p:Int,fromUser:Boolean){if(fromUser&&!syncing)change(p)}
            override fun onStartTrackingTouch(s:SeekBar?){remember();animator?.cancel()}
            override fun onStopTrackingTouch(s:SeekBar?){}
        })
        parent.addView(bar);return bar
    }
    private fun remember(){if(undo.size>=50)undo.removeFirst();undo.addLast(state);redo.clear()}
    private fun commit(s:StudioState){if(s!=state){remember();apply(s)}}
    private fun edit(f:(BandState)->BandState)=apply(state.edit(f))
    private fun apply(s:StudioState){
        if(s==state)return
        val boardChanged=state.boardOnly!=s.boardOnly
        state=s;renderer?.apply(s)
        if(boardChanged)renderer?.reset(panels[s.panel].boardAngle)
        sync()
    }
    private fun sync(){
        syncing=true
        if(lessonPicker.selectedItemPosition!=state.lesson.ordinal)lessonPicker.setSelection(state.lesson.ordinal)
        if(bandPicker.selectedItemPosition!=state.selected)bandPicker.setSelection(state.selected)
        if(panelPicker.selectedItemPosition!=state.panel)panelPicker.setSelection(state.panel)
        val b=state.bands[state.selected]
        reference.isChecked=state.reference;compare.isChecked=state.compare;visible.isChecked=b.visible
        tilt.progress=(100+100*b.tilt).roundToInt();gap.progress=(100*b.gap).roundToInt();raise.progress=(100+100*b.raise).roundToInt()
        unfold.progress=(state.unfold*100).roundToInt()
        showSet.isChecked=state.showSet
        if(state.lesson==Lesson.PATTERN && renderer!=null) {
            val p=panels[state.panel];val l=p.layout
            preview.showPanel(p)
            preview.selectById(state.selectedMark,notify=false)
            if(metricsPanel!=state.panel){
                metricsPanel=state.panel
                patternMetrics.text=String.format(java.util.Locale.ROOT,"%s • %d pieces\nEdge distortion: RMS %.1f%% · max %.1f%%\nArea change: %+.1f%% · worst seam: %.1f%%\nFlat bounds: %.3f × %.3f model units",p.set,state.visiblePieces().size,100*l.rms,100*l.maximum,100*(l.flatArea/l.wrappedArea-1),100*l.seamErrors.maxOf{kotlin.math.abs(it)},l.width,l.height)
            }
        }
        val p=state.lesson==Lesson.PATTERN
        editGroup.visibility=if(p||state.lesson==Lesson.GARMENT)View.GONE else View.VISIBLE
        paperGroup.visibility=if(p)View.VISIBLE else View.GONE
        compare.isEnabled=state.lesson!=Lesson.FRONT
        info.text=when(state.lesson){
            Lesson.FRONT->"Front construction"
            Lesson.SIDE->"Balance lines"
            Lesson.BACK->"Back construction"
            Lesson.PATTERN->"Pattern · "+(state.unfold*100).roundToInt()+"% flat"
            Lesson.GARMENT->"Karakou · illustrative velvet jacket"
        }
        syncDock()
        undoButton.isEnabled=undo.isNotEmpty();redoButton.isEnabled=redo.isNotEmpty()
        syncPlayback()
        syncing=false
    }
    private fun syncPlayback(){
        val active=animator
        pauseButton.text=if(active?.isPaused==true)"Resume" else "Pause"
        pauseButton.isEnabled=active?.isRunning==true||active?.isPaused==true
    }
    private fun trackPlayback(a:ValueAnimator){
        a.addListener(object:android.animation.AnimatorListenerAdapter(){
            override fun onAnimationEnd(animation:android.animation.Animator){syncPlayback()}
            override fun onAnimationCancel(animation:android.animation.Animator){syncPlayback()}
        })
    }
    private fun animatePaper(target:Float){
        animator?.cancel();remember()
        if(target<1f&&state.boardOnly){apply(state.copy(boardOnly=false));renderer?.reset(panels[state.panel].boardAngle)}
        val animatedPanel=state.panel
        animator=ValueAnimator.ofFloat(state.unfold,target).apply{
            duration=2400;interpolator=AccelerateDecelerateInterpolator()
            addUpdateListener{
                val value=it.animatedValue as Float
                apply(state.copy(pieceProgress=state.pieceProgress+(animatedPanel to value),boardOnly=state.boardOnly&&value==1f))
            }
            trackPlayback(this)
        }
        animator?.start();syncPlayback()
    }
    private fun animateSet(target:Float){
        animator?.cancel();remember()
        val original=state;val group=original.visiblePieces()
        if(target<1f&&state.boardOnly)apply(state.copy(boardOnly=false))
        animator=ValueAnimator.ofFloat(0f,1f).apply{
            duration=2800;interpolator=AccelerateDecelerateInterpolator()
            addUpdateListener{
                val t=it.animatedValue as Float
                val values=group.associateWith{i->val start=original.pieceProgress[i]?:0f;start+(target-start)*t}
                apply(state.copy(pieceProgress=state.pieceProgress+values))
            }
            trackPlayback(this)
        }
        animator?.start();syncPlayback()
    }
    private fun installGestures(){
        val scale=ScaleGestureDetector(this,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
            override fun onScale(d:ScaleGestureDetector):Boolean{renderer?.scale(d.scaleFactor.toDouble());return true}
        })
        val gesture=GestureDetector(this,object:GestureDetector.SimpleOnGestureListener(){
            override fun onDown(e:MotionEvent)=true
            override fun onSingleTapConfirmed(e:MotionEvent):Boolean{renderer?.pick(e.x,e.y);return true}
            override fun onDoubleTap(e:MotionEvent):Boolean{if(state.lesson==Lesson.PATTERN)renderer?.focusPanel(state.panel) else if(state.lesson==Lesson.GARMENT)renderer?.reset(0.0) else renderer?.focusBand(state.selected);return true}
            override fun onScroll(e1:MotionEvent?,e2:MotionEvent,dx:Float,dy:Float):Boolean{
                if(!scale.isInProgress&&e2.pointerCount==1)renderer?.orbit(-dx*.008,dy*.006)
                return true
            }
        })
        var fx=0f;var fy=0f;var two=false;var multiTouch=false
        surface.setOnTouchListener{_,e->
            scale.onTouchEvent(e)
            if(e.actionMasked==MotionEvent.ACTION_DOWN)multiTouch=false
            if(e.actionMasked==MotionEvent.ACTION_POINTER_DOWN){
                val cancel=MotionEvent.obtain(e);cancel.action=MotionEvent.ACTION_CANCEL
                gesture.onTouchEvent(cancel);cancel.recycle();multiTouch=true
            }
            if(!multiTouch)gesture.onTouchEvent(e)
            if(e.pointerCount==2&&e.actionMasked==MotionEvent.ACTION_MOVE){
                val x=(e.getX(0)+e.getX(1))/2;val y=(e.getY(0)+e.getY(1))/2
                if(two)renderer?.pan((fx-x)*.002,(y-fy)*.002)
                fx=x;fy=y;two=true
            }else if(e.actionMasked!=MotionEvent.ACTION_POINTER_DOWN)two=false
            true
        }
    }
    override fun onSaveInstanceState(outState:Bundle){
        super.onSaveInstanceState(outState)
        outState.putSerializable("studio-session",StudioSession(state,ArrayList(undo),ArrayList(redo),
            toolsExpanded,presentation,renderer?.cameraSnapshot()?:restoredCamera))
    }
    override fun onResume(){
        super.onResume();running=true
        val resume=lifecyclePaused;lifecyclePaused=null
        if(resume===animator&&resume?.isPaused==true&&inspector?.isShowing!=true)resume.resume()
        renderer?.requestFrame(12)
        if(renderer!=null && !viewportVerified)startViewportCheck()
        Choreographer.getInstance().postFrameCallback(callback)
    }
    override fun onPause(){
        running=false;viewportCheckEpoch++;Choreographer.getInstance().removeFrameCallback(callback)
        lifecyclePaused=animator?.takeIf{it.isRunning&&!it.isPaused}
        lifecyclePaused?.pause();super.onPause()
    }
    override fun onDestroy(){closed=true;animator?.cancel();inspector?.dismiss();renderer?.close();renderer=null;super.onDestroy()}
}
