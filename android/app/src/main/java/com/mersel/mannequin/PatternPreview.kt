package com.mersel.mannequin

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.min

/** Drafting view uses exactly the same flattened mesh and mark coordinates as the 3D scene. */
class PatternPreview(context:Context, private val interactive:Boolean=false):View(context) {
    private var panel:Panel?=null
    var onMarkSelected:((String?,String?,Double)->Unit)?=null
    private val layers=booleanArrayOf(true,true,true,true)
    fun layerVisibility()=layers.copyOf()
    fun setLayer(index:Int,show:Boolean){
        layers[index]=show
        if(selectedMark?.let{!markVisible(it)}==true)selectById(null)
        invalidate()
    }
    private fun markVisible(id:String)=when {
        id.startsWith("grain")->layers[0]
        id.startsWith("dart")->layers[1]
        id.startsWith("notch")->layers[2]
        id.startsWith("level")->layers[3]
        else->true
    }
    fun fit(){zoom=1f;dx=0f;dy=0f;invalidate()}
    private var selectedMark:String?=null
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var zoom=1f
    private var dx=0f
    private var dy=0f
    private var multiTouch=false
    private val scale=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(d:ScaleGestureDetector):Boolean{
            val old=zoom
            zoom=(zoom*d.scaleFactor).coerceIn(1f,6f)
            dx=(dx-(d.focusX-width/2f))*zoom/old+(d.focusX-width/2f)
            dy=(dy-(d.focusY-height/2f))*zoom/old+(d.focusY-height/2f)
            invalidate();return true
        }
    })
    private val gestures=GestureDetector(context,object:GestureDetector.SimpleOnGestureListener(){
        override fun onDown(e:MotionEvent)=true
        override fun onScroll(e1:MotionEvent?,e2:MotionEvent,x:Float,y:Float):Boolean{
            if(!scale.isInProgress){dx-=x;dy-=y;invalidate()};return true
        }
        override fun onSingleTapConfirmed(e:MotionEvent):Boolean{selectMark(e.x,e.y);performClick();return true}
        override fun onDoubleTap(e:MotionEvent):Boolean{fit();return true}
    })
    fun showPanel(value:Panel){
        if(panel===value)return
        panel=value;zoom=1f;dx=0f;dy=0f;selectedMark=null
        invalidate()
    }
    override fun performClick():Boolean{super.performClick();return true}
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(!interactive)return super.onTouchEvent(e)
        parent?.requestDisallowInterceptTouchEvent(e.actionMasked!=MotionEvent.ACTION_UP && e.actionMasked!=MotionEvent.ACTION_CANCEL)
        scale.onTouchEvent(e)
        if(e.actionMasked==MotionEvent.ACTION_POINTER_DOWN){
            val cancel=MotionEvent.obtain(e);cancel.action=MotionEvent.ACTION_CANCEL
            gestures.onTouchEvent(cancel);cancel.recycle();multiTouch=true
        }
        if(e.actionMasked==MotionEvent.ACTION_DOWN)multiTouch=false
        if(!multiTouch)gestures.onTouchEvent(e)
        return true
    }
    private fun factor(p:Panel):Double {
        val margin=16*resources.displayMetrics.density
        return min((width-2*margin)/p.layout.width,(height-2*margin)/p.layout.height).coerceAtLeast(.01)*zoom
    }
    private fun selectMark(x:Float,y:Float){
        val p=panel?:return
        val k=factor(p)
        val center=(p.bottom+p.top)/2
        var best=18.0*resources.displayMetrics.density
        var chosen:String?=null
        for((id,path) in p.marks()){
            if(!markVisible(id))continue
            var distance=Double.POSITIVE_INFINITY
            var previous:V?=null
            for(i in 0..64){
                val(u,v)=path(i/64.0);val q=p.layout.sample(u,v)
                val a=previous
                if(a!=null){
                    val ax=width/2.0+dx+a.x*k;val ay=height/2.0+dy-(a.y-center)*k
                    val bx=width/2.0+dx+q.x*k;val by=height/2.0+dy-(q.y-center)*k
                    val vx=bx-ax;val vy=by-ay
                    val t=(((x-ax)*vx+(y-ay)*vy)/(vx*vx+vy*vy).coerceAtLeast(1e-10)).coerceIn(0.0,1.0)
                    distance=min(distance,kotlin.math.hypot(x-ax-t*vx,y-ay-t*vy))
                }
                previous=q
            }
            if(distance<best){best=distance;chosen=id}
        }
        selectById(chosen)
    }
    fun selectById(id:String?,notify:Boolean=true){
        if(!notify&&id==selectedMark)return
        val p=panel?:return
        val mark=p.marks().firstOrNull{it.first==id&&markVisible(it.first)}
        selectedMark=mark?.first
        val name=selectedMark?.let{
            when {
                it.startsWith("level-")->Form.names[it.substringAfter("level-").toInt()]+" line"
                it.startsWith("grain")->"Grainline"
                it.startsWith("dart")->"Dart leg "+it.substringAfterLast("-").uppercase()
                it.startsWith("notch")->Form.names[it.split("-")[1].toInt()]+" notch "+it.substringAfterLast("-").uppercase()
                else->it.replace("edge-","").replaceFirstChar{c->c.uppercase()}+" edge"
            }
        }
        val length=mark?.second?.let{path->
            val points=(0..64).map{i->val(u,v)=path(i/64.0);p.layout.sample(u,v)}
            points.zipWithNext().sumOf{(a,b)->(b-a).norm()}
        }?:0.0
        if(notify)onMarkSelected?.invoke(selectedMark,name,length)
        invalidate()
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val density=resources.displayMetrics.density
        paint.style=Paint.Style.FILL;paint.color=Color.rgb(242,247,246)
        c.drawRoundRect(0f,0f,width.toFloat(),height.toFloat(),12*density,12*density,paint)
        val p=panel?:return
        val l=p.layout
        val margin=16*density
        val k=factor(p)
        val centerY=(p.bottom+p.top)/2
        fun x(v:V)=width/2f+dx+(v.x*k).toFloat()
        fun y(v:V)=height/2f+dy-((v.y-centerY)*k).toFloat()
        val save=c.save()
        c.clipRect(0f,0f,width.toFloat(),height.toFloat())
        paint.color=Color.rgb(218,230,226);paint.strokeWidth=density*.6f
        val grid=20*density
        var gx=0f;while(gx<width){c.drawLine(gx,0f,gx,height.toFloat(),paint);gx+=grid}
        var gy=0f;while(gy<height){c.drawLine(0f,gy,width.toFloat(),gy,paint);gy+=grid}
        val outline=Path()
        fun point(u:Double,v:Double,first:Boolean=false){val q=l.sample(u,v);if(first)outline.moveTo(x(q),y(q)) else outline.lineTo(x(q),y(q))}
        for(i in 0..48)point(i/48.0,0.0,i==0)
        for(i in 1..48)point(1.0,i/48.0)
        for(i in 1..48)point(1-i/48.0,1.0)
        for(i in 1..48)point(0.0,1-i/48.0)
        outline.close()
        paint.color=Color.rgb(255,252,241);paint.style=Paint.Style.FILL;c.drawPath(outline,paint)
        paint.style=Paint.Style.STROKE;paint.strokeWidth=2*density;paint.color=Color.rgb(22,102,88);c.drawPath(outline,paint)
        for((id,path) in p.marks()){
            if(!markVisible(id))continue
            if(id.startsWith("edge") && id!=selectedMark)continue
            paint.color=when{ id.startsWith("grain")->Color.rgb(104,66,155);id.startsWith("notch")->Color.rgb(22,102,88);else->Color.rgb(165,50,55)}
            if(id==selectedMark)paint.color=Color.rgb(210,122,25)
            paint.strokeWidth=(if(id==selectedMark)3f else 1.35f)*density
            val mark=Path()
            for(i in 0..48){val(u,v)=path(i/48.0);val q=l.sample(u,v);if(i==0)mark.moveTo(x(q),y(q))else mark.lineTo(x(q),y(q))}
            c.drawPath(mark,paint)
        }
        c.restoreToCount(save)
    }
}
