package com.mersel.mannequin

import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.SurfaceView
import com.google.android.filament.*
import com.google.android.filament.android.UiHelper
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.gltfio.*
import java.nio.ByteBuffer
import kotlin.math.*

class StudioRenderer(private val surface:SurfaceView, buffer:ByteBuffer, private val selected:(Int)->Unit, private val selectedPanel:(Int)->Unit) {
    private val engine=Engine.create()
    private val scene=engine.createScene()
    private val view=engine.createView()
    private val renderer=engine.createRenderer()
    private val em=EntityManager.get()
    private val cameraEntity=em.create()
    private val camera=engine.createCamera(cameraEntity)
    private val provider=UbershaderProvider(engine)
    private val loader=AssetLoader(engine,provider,em)
    private val resources=ResourceLoader(engine)
    private val asset=requireNotNull(loader.createAsset(buffer)){"Unable to load generated mannequin"}
    private val rm=engine.renderableManager
    private val tm=engine.transformManager
    private val entities=mutableMapOf<String,Int>()
    private val visibilityCache=mutableMapOf<String,Boolean>()
    private val paperBuffers=mutableMapOf<String,DynamicBand>()
    private val paperProgress=mutableMapOf<String,Float>()
    private val paperFrames=mutableMapOf<String,Array<Mesh?>>()
    private val frameCount=4
    private val bandBuffers=mutableMapOf<String,DynamicBand>()
    private val pinStates=mutableMapOf<Int,BandState>()
    private var highlightedMark:String?=null
    private var originalMarkMaterial:MaterialInstance?=null
    private val panelEntityIndices=mutableMapOf<String,Int>()
    private val lights=mutableListOf<Int>()
    private val ambient=IndirectLight.Builder().irradiance(1,floatArrayOf(1f,1f,1f)).intensity(26000f).build(engine)
    private val ui=UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private val displayHelper=DisplayHelper(surface.context)
    private val readyRenderables=IntArray(128)
    private var resourcesReady=false
    private var startupUntil=Long.MAX_VALUE
    private var warmupFrames=24
    private var submittedFrames=0
    private var swap:SwapChain?=null
    private var width=1
    private var height=1
    private var closed=false
    private var dirtyFrames=12
    private var firstFrame=true
    fun requestFrame(count:Int=4){dirtyFrames=max(dirtyFrames,count)}
    private var current=StudioState()
    var az=0.0;private set
    var elevation=.035;private set
    var zoom=1.0;private set
    private var aimY=-.12
    private var aimX=0.0
    private var aimZ=0.0
    init {
        // Follow Filament's Android ModelViewer: only publish GPU-ready renderables.
        check(resources.asyncBeginLoad(asset)){"Unable to begin glTF resource loading"}
        val renderables=asset.renderableEntities
        asset.entities.forEach { e -> asset.getName(e)?.let{entities[it]=e} }
        require(renderables.isNotEmpty() && entities.containsKey("a-body")){"Generated scene has no named mannequin renderable"}
        // Names/components exist at asset creation; scene membership waits for popRenderables().
        val body=rm.getInstance(entities.getValue("a-body"))
        require(body!=0){"Mannequin body has no renderable component"}
        val bounds=asset.boundingBox
        android.util.Log.i("MerselStudio","Scene nodes="+asset.entities.size+" expected renderables="+renderables.size+
            " center="+bounds.center.contentToString()+" halfExtent="+bounds.halfExtent.contentToString())
        entities.keys.filter{it.startsWith("a-panel-")}.forEach{name->
            panelEntityIndices[name]=panels.indexOfFirst{name=="a-panel-"+it.id || name.startsWith("a-panel-"+it.id+"-")}
        }
        view.scene=scene
        view.camera=camera
        view.setVisibleLayers(255,1)
        camera.setExposure(16f,1f/125f,100f)
        scene.indirectLight=ambient
        view.antiAliasing=View.AntiAliasing.FXAA
        renderer.clearOptions=Renderer.ClearOptions().apply { clear=true;clearColor=floatArrayOf(.82f,.85f,.86f,1f) }
        // One directional key plus omnidirectional SH fill, rather than competing suns.
        light(-.55f,-.8f,-.7f,65000f)
        ui.renderCallback=object:UiHelper.RendererCallback {
            override fun onNativeWindowChanged(s:Surface) {
                swap?.let{engine.destroySwapChain(it)}
                swap=engine.createSwapChain(s)
                displayHelper.attach(renderer,surface.display)
                firstFrame=true
                warmupFrames=24
                startupUntil=android.os.SystemClock.uptimeMillis()+5000L
                requestFrame(24)
            }
            override fun onDetachedFromSurface() {
                displayHelper.detach()
                swap?.let{engine.destroySwapChain(it);engine.flushAndWait()};swap=null
            }
            override fun onResized(w:Int,h:Int) {
                width=w.coerceAtLeast(1);height=h.coerceAtLeast(1)
                view.viewport=Viewport(0,0,width,height)
                updateCamera()
                // Match Filament ModelViewer: old-size GPU work must finish before resize returns.
                val fence=engine.createFence()
                try { fence.wait(Fence.Mode.FLUSH,Fence.WAIT_FOR_EVER) }
                finally { engine.destroyFence(fence) }
            }
        }
        width=surface.width.coerceAtLeast(1);height=surface.height.coerceAtLeast(1)
        view.viewport=Viewport(0,0,width,height)
        ui.attachTo(surface)
        apply(current)
        updateCamera()
    }
    private fun light(x:Float,y:Float,z:Float,intensity:Float) {
        val e=em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL).color(1f,.96f,.91f).intensity(intensity).direction(x,y,z).castShadows(false).build(engine,e)
        scene.addEntity(e);lights+=e
    }
    private fun visibility(name:String,show:Boolean) {
        if(visibilityCache[name]==show)return
        val e=entities[name]?:return
        val i=rm.getInstance(e)
        if(i!=0){rm.setLayerMask(i,255,if(show) 1 else 0);visibilityCache[name]=show}
    }
    private fun updatePaper(name:String,panelIndex:Int,progress:Float) {
        if(paperProgress[name]==progress)return
        if(progress==0f && name !in paperBuffers)return // Asset already contains the wrapped mesh.
        val entity=entities[name]?:return
        val instance=rm.getInstance(entity)
        if(instance==0)return
        val panel=panels[panelIndex]
        val suffix=name.removePrefix("a-panel-"+panel.id).removePrefix("-")
        val cache=paperFrames.getOrPut(name){arrayOfNulls<Mesh>(frameCount+1)}
        fun at(i:Int):Mesh=cache[i]?:SceneModel.panelMesh(panel,suffix,i.toDouble()/frameCount).also{cache[i]=it}
        val frame=progress.toDouble().coerceIn(0.0,1.0)*frameCount
        val lo=frame.toInt().coerceAtMost(frameCount);val hi=min(frameCount,lo+1)
        val a=at(lo);val b=at(hi)
        val dynamic=paperBuffers[name]?:DynamicBand(engine,rm,instance,a).also{paperBuffers[name]=it}
        dynamic.uploadInterpolated(a,b,frame-lo)
        paperProgress[name]=progress
    }
    private fun translate(name:String,x:Double,z:Double) {
        val e=entities[name]?:return
        val i=tm.getInstance(e)
        if(i!=0)tm.setTransform(i,floatArrayOf(1f,0f,0f,0f,0f,1f,0f,0f,0f,0f,1f,0f,x.toFloat(),0f,z.toFloat(),1f))
    }
    fun apply(s:StudioState) {
        if(closed)return
        val previous=current
        current=s
        requestFrame()
        val side=s.lesson==Lesson.SIDE
        val back=s.lesson==Lesson.BACK
        val front=s.lesson==Lesson.FRONT
        val pattern=s.lesson==Lesson.PATTERN
        val pieces=if(pattern)s.visiblePieces().toSet() else emptySet()
        for(name in entities.keys) {
            if(!name.startsWith("a-")&&!name.startsWith("b-"))continue
            val second=name.startsWith("b-")
            val part=name.substring(2)
            val panelIndex=panelEntityIndices[name]?:-1
            val show=when {
                second&&!s.compare->false
                part.startsWith("garment-")->s.lesson==Lesson.GARMENT && !second
                pattern&&s.boardOnly&&!part.startsWith("panel-")->false
                part.startsWith("panel-")->pattern&&panelIndex in pieces && (!part.contains("-selection-") || panelIndex==s.panel)
                part=="neck"->front||back
                part=="front-center"->front
                part=="back-center"||part=="princess"->back
                part.startsWith("pin-")-> {
                    val pin=part.split("-")[1].toInt()
                    val band=when(pin){2->1;3->3;else->null}
                    val enabled=side&&s.reference&&!second&&(band==null||s.bands[band].visible)
                    if(enabled&&band!=null)updatePin(pin,band,s.bands[band])
                    enabled
                }
                part=="side-center"||part=="side-shoulder"||part.startsWith("corner-")->side&&s.reference&&!second
                part.startsWith("badge-")||part.startsWith("equal-")->back&&s.reference&&!second
                part.startsWith("band-")||part.startsWith("selected-")-> {
                    val tokens=part.split("-")
                    val index=tokens[1].toInt()
                    val b=if(second) BandState() else s.bands[index]
                    val highlighted=!second&&!s.compare&&s.selected==index
                    val enabled=(side||back||(front&&s.reference&&index in listOf(1,3)))&&b.visible
                    val showBand=enabled && (part.startsWith("selected-")==highlighted)
                    if(showBand&&!second)updateBand(name,index,tokens[2].toInt(),highlighted,b)
                    showBand
                }
                else->true
            }
            visibility(name,show)
            if(pattern&&show&&part.startsWith("panel-")) {
                updatePaper(name,panelIndex,s.pieceProgress[panelIndex]?:0f)
            }
        }
        updateMarkHighlight(s)
        if(previous.lesson!=s.lesson || previous.compare!=s.compare || previous.boardOnly!=s.boardOnly ||
            (s.boardOnly && previous.visiblePieces()!=s.visiblePieces()))updateCamera()
    }
    private fun updateMarkHighlight(s:StudioState) {
        val id=s.selectedMark
        val next=if(s.lesson==Lesson.PATTERN&&id!=null)
            "a-panel-"+panels[s.panel].id+"-"+(if(id.startsWith("edge-"))"selection-" else "")+id
            else null
        if(next==highlightedMark)return
        val old=highlightedMark?.let{entities[it]}
        val original=originalMarkMaterial
        if(old!=null&&original!=null)rm.setMaterialInstanceAt(rm.getInstance(old),0,original)
        highlightedMark=null;originalMarkMaterial=null
        val entity=next?.let{entities[it]}?:return
        val amber=entities["a-selected-0-0"]?:return
        val instance=rm.getInstance(entity)
        originalMarkMaterial=rm.getMaterialInstanceAt(instance,0)
        rm.setMaterialInstanceAt(instance,0,rm.getMaterialInstanceAt(rm.getInstance(amber),0))
        highlightedMark=next
    }
    private fun updateBand(name:String,level:Int,half:Int,highlighted:Boolean,state:BandState) {
        val previous=bandBuffers[name]
        if(previous==null&&state==BandState())return
        if(previous?.state==state)return
        val entity=entities[name]?:return
        val instance=rm.getInstance(entity)
        if(instance==0)return
        val mesh=state.mesh(level,half,highlighted)
        val buffer=previous?:DynamicBand(engine,rm,instance,mesh).also{bandBuffers[name]=it}
        buffer.upload(mesh,state)
    }
    private fun updatePin(pin:Int,level:Int,state:BandState) {
        if(pinStates[pin]==state)return
        val (y,t)=state.sideAnchor(level)
        val pose=PinPose.between(Form.levels[level],-PI/2,y,t)
        for(suffix in listOf("shaft","head")) {
            val entity=entities["a-pin-"+pin+"-"+suffix]?:continue
            val instance=tm.getInstance(entity)
            if(instance!=0)tm.setTransform(instance,pose.matrix())
        }
        pinStates[pin]=state
    }
    fun orbit(dx:Double,dy:Double) {if(current.boardOnly)return;az+=dx;elevation=(elevation+dy).coerceIn(-.65,.65);updateCamera()}
    fun scale(f:Double){zoom=(zoom*f).coerceIn(.7,3.5);updateCamera()}
    fun pan(dx:Double,dy:Double){aimX+=cos(az)*dx;aimZ-=sin(az)*dx;aimY+=dy;updateCamera()}
    fun reset(azimuth:Double) {
        az=if(current.boardOnly)panels[current.panel].boardAngle else azimuth
        elevation=if(current.boardOnly)0.0 else .035
        zoom=1.0;aimY=if(current.boardOnly)(panels[current.panel].bottom+panels[current.panel].top)/2
            else if(current.lesson==Lesson.GARMENT) .34 else -.12
        aimX=0.0;aimZ=0.0
        if(current.boardOnly) {
            val pieces=current.visiblePieces().map{panels[it]}
            val left=pieces.minOf{it.flatOffset-it.layout.width/2};val right=pieces.maxOf{it.flatOffset+it.layout.width/2}
            val center=panels[current.panel].across*((left+right)/2)
            aimX=center.x;aimZ=center.z;aimY=(pieces.maxOf{it.top}+pieces.minOf{it.bottom})/2
        }
        updateCamera()
    }
    fun cameraSnapshot()=doubleArrayOf(az,elevation,zoom,aimX,aimY,aimZ)
    fun restoreCamera(values:DoubleArray){
        require(values.size==6&&values.all{it.isFinite()})
        az=values[0];elevation=values[1];zoom=values[2].coerceIn(.7,3.5)
        aimX=values[3];aimY=values[4];aimZ=values[5];updateCamera()
    }
    fun focusBand(index:Int){aimY=current.bands[index].sideAnchor(index).first;zoom=2.0;updateCamera()}
    fun focusPanel(index:Int){
        val p=panels[index];val progress=(current.pieceProgress[index]?:0f).toDouble()
        val center=p.stage(.5,.5,progress)
        az=p.boardAngle;elevation=0.0;aimX=center.x;aimY=center.y;aimZ=center.z
        zoom=if(current.boardOnly)1.0 else 1.5;updateCamera()
    }
    private fun updateCamera() {
        requestFrame()
        val aspect=width.toDouble()/height
        val comparison=current.compare
        val shift=if(comparison) .59 else 0.0
        translate("primary",-cos(az)*shift,sin(az)*shift)
        translate("comparison",cos(az)*shift,-sin(az)*shift)
        val span=if(comparison) 2.2 else if(current.lesson==Lesson.PATTERN) 2.55 else 1.2
        val half=if(current.lesson==Lesson.PATTERN && current.boardOnly) {
            val pieces=current.visiblePieces().map{panels[it]}
            val left=pieces.minOf{it.flatOffset-it.layout.width/2}
            val right=pieces.maxOf{it.flatOffset+it.layout.width/2}
            val h=pieces.maxOf{it.top}-pieces.minOf{it.bottom}
            maxOf(.35,(right-left+.18)/2/aspect,h/2+.14)/zoom
        } else if(current.lesson==Lesson.GARMENT) max(1.06,1.65/2/aspect)/zoom
        else max(1.51,span/2/aspect)/zoom
        camera.setProjection(Camera.Projection.ORTHO,-half*aspect,half*aspect,-half,half,.1,30.0)
        val distance=6.0
        camera.lookAt(aimX+sin(az)*cos(elevation)*distance,aimY+sin(elevation)*distance,aimZ+cos(az)*cos(elevation)*distance,
            aimX,aimY,aimZ,0.0,1.0,0.0)
    }
    fun pick(x:Float,y:Float) {
        if(closed)return
        requestFrame(6)
        val requestedLesson=current.lesson
        val requestedPieces=current.visiblePieces()
        val requestedBoard=current.boardOnly
        view.pick(x.toInt().coerceIn(0,width-1),(height-1-y.toInt()).coerceIn(0,height-1),Handler(Looper.getMainLooper())) { hit ->
            if(!closed && current.lesson==requestedLesson && current.boardOnly==requestedBoard && current.visiblePieces()==requestedPieces) {
                val name=asset.getName(hit.renderable).orEmpty()
                val match=Regex("a-(?:band|selected)-(\\d)-[01]").matchEntire(name)
                match?.groupValues?.get(1)?.toIntOrNull()?.let(selected)
                if(current.lesson==Lesson.PATTERN && name.startsWith("a-panel-")) {
                    val i=panels.indexOfFirst{name=="a-panel-"+it.id || name.startsWith("a-panel-"+it.id+"-")}
                    if(i in requestedPieces && visibilityCache[name]==true)selectedPanel(i)
                }
            }
        }
    }
    var compatibilityMode=false
        private set

    /** Recreate the swap chain without touching geometry, lesson state or camera.
     * Last-resort compatibility mode bypasses intermediate post-processing targets;
     * it retains the real lit/unlit geometry and is never the normal rendering path.
     */
    fun recoverSurface(compatibility:Boolean=compatibilityMode) {
        if(closed)return
        compatibilityMode=compatibility
        view.setPostProcessingEnabled(!compatibilityMode)
        ui.detach()
        ui.attachTo(surface)
        requestFrame(24)
        android.util.Log.i("MerselStudio","Recovered swap chain; compatibilityMode="+compatibilityMode)
    }
    fun hasSubmittedReadyFrame():Boolean = !closed && resourcesReady && !firstFrame && ui.isReadyToRender

    private fun populateReadyScene() {
        if(resourcesReady)return
        resources.asyncUpdateLoad()
        while(true) {
            val count=asset.popRenderables(readyRenderables)
            if(count==0)break
            scene.addEntities(readyRenderables.copyOf(count))
        }
        if(resources.asyncGetLoadProgress()>=1f && scene.renderableCount==asset.renderableEntities.size) {
            resourcesReady=true
            asset.releaseSourceData()
            warmupFrames=24
            startupUntil=android.os.SystemClock.uptimeMillis()+5000L
            requestFrame(24)
            android.util.Log.i("MerselStudio","GPU-ready renderables="+scene.renderableCount)
        }
    }
    fun frame(time:Long) {
        if(closed||!ui.isReadyToRender)return
        val s=swap?:return
        populateReadyScene()
        val warming=!resourcesReady || warmupFrames>0 ||
            android.os.SystemClock.uptimeMillis()<startupUntil
        if(!warming && dirtyFrames<=0)return
        if(renderer.beginFrame(s,time)){
            renderer.render(view);renderer.endFrame()
            if(dirtyFrames>0)dirtyFrames--
            if(resourcesReady && warmupFrames>0)warmupFrames--
            submittedFrames++
            if(firstFrame || submittedFrames%24==0 && warming){
                firstFrame=false
                android.util.Log.i("MerselStudio","Submitted frame="+submittedFrames+
                    " viewport="+width+"x"+height+" ready="+scene.renderableCount+
                    " visible="+visibilityCache.count{it.value}+" camera="+cameraSnapshot().contentToString())
            }
        }
    }
    fun close() {
        if(closed)return
        closed=true
        ui.detach()
        if(!resourcesReady)resources.asyncCancelLoad()
        scene.removeEntities(asset.renderableEntities)
        loader.destroyAsset(asset)
        bandBuffers.values.forEach{it.close()};bandBuffers.clear()
        paperBuffers.values.forEach{it.close()};paperBuffers.clear()
        paperFrames.clear();paperProgress.clear()
        scene.indirectLight=null
        engine.destroyIndirectLight(ambient)
        resources.destroy()
        loader.destroy()
        provider.destroyMaterials()
        provider.destroy()
        lights.forEach{scene.removeEntity(it);engine.destroyEntity(it);em.destroy(it)}
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        em.destroy(cameraEntity)
        engine.destroy()
    }
}
