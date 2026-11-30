package com.mersel.mannequin

import kotlin.math.*

/** Coordinates inherited from the HTML rig: front +Z, back -Z, profile -X. */
data class V(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: V) = V(x+o.x,y+o.y,z+o.z)
    operator fun minus(o: V) = V(x-o.x,y-o.y,z-o.z)
    operator fun times(k: Double) = V(x*k,y*k,z*k)
    fun dot(o: V) = x*o.x+y*o.y+z*o.z
    fun cross(o: V) = V(y*o.z-z*o.y,z*o.x-x*o.z,x*o.y-y*o.x)
    fun norm() = sqrt(dot(this))
    fun unit() = this * (1.0/norm().coerceAtLeast(1e-12))
    fun mix(o: V, t: Double) = this*(1-t)+o*t
}
data class Mesh(val p: List<V>, val n: List<V>, val indices: IntArray) {
    init { require(p.size==n.size && indices.all { it in p.indices }) }
}
object Form {
    const val low = -.82
    const val high = .89
    const val neck = .742
    val levels = listOf(.34,-.02,-.26,-.48)
    val names = listOf("Bust","Waist","High hip","Hip")
    private val keys = arrayOf(
        doubleArrayOf(-.82,.372,.246,-.004),doubleArrayOf(-.78,.402,.268,-.006),
        doubleArrayOf(-.64,.425,.284,-.010),doubleArrayOf(-.48,.422,.280,-.010),
        doubleArrayOf(-.26,.354,.242,.002),doubleArrayOf(-.02,.256,.194,.012),
        doubleArrayOf(.18,.304,.218,.006),doubleArrayOf(.34,.366,.236,-.002),
        doubleArrayOf(.48,.404,.228,-.008),doubleArrayOf(.58,.408,.210,-.004),
        doubleArrayOf(.65,.345,.186,.004),doubleArrayOf(.71,.215,.156,.012),
        doubleArrayOf(.75,.146,.138,.016),doubleArrayOf(.89,.125,.123,.018))
    fun profile(y0: Double): DoubleArray {
        val y=y0.coerceIn(low,high)
        val i=(0 until keys.lastIndex).first { y<=keys[it+1][0] }
        val a=keys[max(0,i-1)]; val b=keys[i]; val c=keys[i+1]; val d=keys[min(keys.lastIndex,i+2)]
        val t=(y-b[0])/(c[0]-b[0])
        return DoubleArray(3) { j ->
            val k=j+1
            val span=c[0]-b[0]
            val m0=(c[k]-a[k])/(c[0]-a[0])*span
            val m1=(d[k]-b[k])/(d[0]-b[0])*span
            (2*t*t*t-3*t*t+1)*b[k]+(t*t*t-2*t*t+t)*m0+(-2*t*t*t+3*t*t)*c[k]+(t*t*t-t*t)*m1
        }
    }
    private fun g(x: Double)=exp(-x*x)
    fun point(y: Double, theta: Double): V {
        val (rx,rz,zc)=profile(y)
        val c=cos(theta); val s=sin(theta)
        val a=abs(atan2(s,c)); val b=PI-a
        var z=zc+rz*c
        if(c>0) {
            z+=.072*g((y-.345)/.125)*g((a-.43)/.285)*(1-.52*g(a/.16))*smooth(c/.25)
            z+=.018*g((y+.39)/.18)*c.pow(1.8)
        } else {
            val blend=smooth(-c/.25)
            z+=blend*(-.048*g((y+.50)/.17)*g((b-.42)/.38)+.020*g((y-.02)/.12)*g(b/.45)-.020*g((y-.44)/.14)*g((b-.52)/.34))
        }
        return V(rx*(1-.045*g((y-.52)/.14)*s.pow(4))*s,y,z)
    }
    fun normal(y: Double, th: Double): V {
        val dt=point(y,th+.001)-point(y,th-.001)
        val dy=point(min(high,y+.001),th)-point(max(low,y-.001),th)
        return dt.cross(dy).unit()
    }
    fun surface(y: Double, th: Double, lift: Double=.006)=point(y,th)+normal(y,th)*lift
    fun princess(y: Double): Double = PI+.27+if(y>=-.02) .35*((y+.02)/.64).coerceIn(0.0,1.0).pow(.88) else .22*sin(((-.02-y)/.46).coerceIn(0.0,1.0)*PI/2)
    /** Each half is independently editable; back mismatch shifts and trims center endpoints. */
    fun band(level: Int, half: Int, u: Double, tilt: Double=0.0, mismatch: Double=0.0, raise: Double=0.0): Pair<Double,Double> {
        require(level in 0..3 && half in 0..1 && u in 0.0..1.0)
        require(tilt in -1.0..1.0 && mismatch in 0.0..1.0 && raise in -.08.. .08)
        val gap=.035*mismatch
        val th=if(half==0) (PI-gap)*u else PI+gap+(PI-gap)*u
        val sign=if(level%2==0) 1.0 else -1.0
        val distance=abs(th-PI)
        val shift=(if(half==0) 1 else -1)*sign*mismatch*(.035+.022*sin(min(PI/2,distance)))*g(distance/1.25)
        val y=levels[level]+raise+sign*.037*tilt*cos(th)+shift
        return y to th
    }
    fun pin(y: Double, theta: Double, depth: Double=.012): Pair<V,V> {
        require(depth.isFinite() && depth >= 0.0)
        val p=point(y,theta); val n=normal(y,theta)
        val tangent=(point(y,theta+.001)-point(y,theta-.001)).unit()
        // Both ends lie on one oblique axis through the intended surface anchor.
        // Depth is measured along the local surface normal, not along the shaft.
        val axis=n*.052+tangent*.028
        val normalTravel=axis.dot(n)
        require(normalTravel > 1e-12)
        val tip=p-axis*(depth/normalTravel)
        val head=p+axis
        return tip to head
    }
}
fun grid(nx: Int, ny: Int, sample:(Double,Double)->V, normals:((Double,Double)->V)?=null): Mesh {
    val p=ArrayList<V>(); val n=ArrayList<V>()
    for(j in 0..ny) for(i in 0..nx) {
        val u=i.toDouble()/nx; val v=j.toDouble()/ny
        p+=sample(u,v)
        n+=normals?.invoke(u,v) ?: ((sample((u+.001).coerceAtMost(1.0),v)-sample((u-.001).coerceAtLeast(0.0),v)).cross(sample(u,(v+.001).coerceAtMost(1.0))-sample(u,(v-.001).coerceAtLeast(0.0)))).unit()
    }
    val idx=IntArray(nx*ny*6); var k=0
    for(j in 0 until ny) for(i in 0 until nx) {
        val a=j*(nx+1)+i; val b=a+1; val c=a+nx+1; val d=c+1
        idx[k++]=a;idx[k++]=b;idx[k++]=c;idx[k++]=b;idx[k++]=d;idx[k++]=c
    }
    return Mesh(p,n,idx)
}
fun torso()=grid(96,104,{u,v->Form.point(Form.low+(Form.high-Form.low)*v,u*2*PI)},{u,v->Form.normal(Form.low+(Form.high-Form.low)*v,u*2*PI)})
/** Close the exact elliptical perimeter instead of leaving an exposed circular gap. */
fun torsoCap(y:Double,top:Boolean):Mesh {
    val count=96
    val n=V(0.0,if(top) 1.0 else -1.0,0.0)
    val p=listOf(V(0.0,y,Form.profile(y)[2]))+List(count){Form.point(y,it*2*PI/count)}
    val indices=IntArray(count*3)
    for(i in 0 until count) {
        val a=i+1;val b=(i+1)%count+1
        indices[3*i]=0;indices[3*i+1]=if(top) a else b;indices[3*i+2]=if(top) b else a
    }
    return Mesh(p,List(p.size){n},indices)
}
/** A narrow round ribbon (closed cross section) gives a pickable 3D line. */
fun tube(samples: Int, radius: Double, path:(Double)->V): Mesh {
    require(samples>=2 && radius.isFinite() && radius>0.0)
    val centers=List(samples+1){path(it.toDouble()/samples)}
    val closed=(centers.first()-centers.last()).norm()<1e-9
    val tangents=List(samples+1){i->
        val delta=when {
            closed && (i==0 || i==samples)->centers[1]-centers[samples-1]
            else->centers[min(samples,i+1)]-centers[max(0,i-1)]
        }
        require(delta.norm()>1e-12){"Degenerate tube tangent at sample $i"}
        delta.unit()
    }
    val first=tangents.first()
    val ref=if(abs(first.y)>.92) V(1.0,0.0,0.0) else V(0.0,1.0,0.0)
    var a=first.cross(ref).unit()
    val axes=mutableListOf(a)
    for(i in 1..samples) {
        val prev=tangents[i-1]; val next=tangents[i]
        val v=prev.cross(next); val d=prev.dot(next).coerceIn(-1.0,1.0)
        // Minimal rotation between successive tangents (parallel transport).
        if(1+d>1e-8) a=a+v.cross(a)+v.cross(v.cross(a))*(1.0/(1+d))
        a=(a-next*a.dot(next)).unit()
        axes+=a
    }
    // Close a loop without a twist discontinuity at its duplicated seam.
    val twist=if(closed) atan2(first.dot(axes.last().cross(axes.first())),axes.last().dot(axes.first())) else 0.0
    fun radial(u:Double,v:Double):V {
        val i=(v*samples).roundToInt().coerceIn(0,samples)
        val angle=u*2*PI+twist*v
        val x=axes[i]; val y=tangents[i].cross(x)
        return x*cos(angle)+y*sin(angle)
    }
    return grid(6,samples,{u,v->centers[(v*samples).roundToInt()]+radial(u,v)*radius},{u,v->radial(u,v)})
}
fun lathe(profile: List<Pair<Double,Double>>, centerZ: Double=0.0): Mesh {
    return grid(64,profile.lastIndex,{u,v->
        val q=v*profile.lastIndex; val i=min(q.toInt(),profile.lastIndex-1); val t=q-i
        val y=profile[i].first*(1-t)+profile[i+1].first*t
        val r=profile[i].second*(1-t)+profile[i+1].second*t
        V(r*sin(u*2*PI),y,centerZ+r*cos(u*2*PI))
    })
}
fun sphere(c:V,r:Double)=grid(20,12,{u,v->
    val a=u*2*PI; val b=(v-.5)*PI
    c+V(sin(a)*cos(b),sin(b),cos(a)*cos(b))*r
})
data class Panel(
    val id:String,val title:String,val bottom:Double,val top:Double,val start:Double,val end:Double,
    val shoulder:Boolean=false,val princess:Boolean=false,
    val set:String=id,val boardAngle:Double=(start+end)/2,val boardX:Double=0.0,
    val curvedStart:Boolean=false,val curvedEnd:Boolean=false,val waistDart:Boolean=false
) {
    private fun seam(y:Double):Double = if(start>=PI || end>PI) Form.princess(y) else
        .43+.18*smooth((y+.02)/.65)+.17*smooth((-.02-y)/.65)
    fun theta(u:Double,y:Double):Double {
        val a=if(princess||curvedStart) seam(y) else start
        val b=if(curvedEnd) seam(y) else end
        return a+(b-a)*u
    }
    fun height(u:Double,v:Double):Double {
        val q=if(end==0.0||end==PI) 1-u else u
        val t=top-(if(shoulder) .15*sin(q*PI*.5).pow(4) else 0.0)
        return bottom+(t-bottom)*v
    }
    val middle get()=boardAngle
    val radial get()=V(sin(boardAngle),0.0,cos(boardAngle))
    val across get()=V(cos(boardAngle),0.0,-sin(boardAngle))
    fun wrapped(u:Double,v:Double,lift:Double=.014):V {
        val y=height(u,v)
        return Form.surface(y,theta(u,y),lift)
    }
    val layout:PatternLayout by lazy { PatternLayout.solve(this) }
    val flatOffset:Double by lazy {
        val group=panels.filter{it.set==set}.sortedBy{it.boardX}
        val gap=.09
        val total=group.sumOf{it.layout.width}+gap*(group.size-1)
        var x=-total/2
        for(piece in group) {
            if(piece.id==id)break
            x+=piece.layout.width+gap
        }
        x+layout.width/2
    }
    fun flat(u:Double,v:Double,lift:Double=0.0):V {
        val q=layout.sample(u,v)
        return radial*(.90+lift)+across*(q.x+flatOffset)+V(0.0,q.y,0.0)
    }
    fun stage(u:Double,v:Double,progress:Double,lift:Double=0.0):V {
        val t=progress.coerceIn(0.0,1.0)
        val a=wrapped(u,v,.014+lift)
        val b=flat(u,v,lift)
        // Detach before bending; all panels in a set move out toward the same board.
        val separation=radial*.20
        if(t<=.25) return a+separation*smooth(t/.25)
        val f=smooth((t-.25)/.75)
        return (a+separation).mix(b,f)+radial*(.11*sin(PI*f))
    }
    // Barycentric samples on the exact same mesh triangles, including intermediate stages.
    fun markPoint(u:Double,v:Double,t:Double):V {
        val x=u.coerceIn(0.0,1.0)*PatternLayout.NX
        val y=v.coerceIn(0.0,1.0)*PatternLayout.NY
        val i=min(x.toInt(),PatternLayout.NX-1);val j=min(y.toInt(),PatternLayout.NY-1)
        val fx=x-i;val fy=y-j
        fun p(a:Int,b:Int)=stage(a.toDouble()/PatternLayout.NX,b.toDouble()/PatternLayout.NY,t)
        val a=p(i,j);val b=p(i+1,j);val c=p(i,j+1);val d=p(i+1,j+1)
        val point=if(fx+fy<=1)a*(1-fx-fy)+b*fx+c*fy else b*(1-fy)+c*(1-fx)+d*(fx+fy-1)
        val n=if(fx+fy<=1)(b-a).cross(c-a).unit() else (d-b).cross(c-b).unit()
        return point+n*.006
    }
    fun surfaceMesh(flat:Boolean=false)=meshAt(if(flat) 1.0 else 0.0)
    fun meshAt(t:Double)=grid(PatternLayout.NX,PatternLayout.NY,{u,v->stage(u,v,t)})
    fun marks():List<Pair<String,(Double)->Pair<Double,Double>>> {
        val m=mutableListOf<Pair<String,(Double)->Pair<Double,Double>>>()
        m.add("edge-bottom" to {t:Double->t to 0.0})
        m.add("edge-top" to {t:Double->t to 1.0})
        m.add("edge-center" to {t:Double->0.0 to t})
        m.add("edge-side" to {t:Double->1.0 to t})
        m.add("grainline" to {t:Double->.5 to (.12+.76*t)})
        m.add("grain-arrow-a" to {t:Double->(.5-.035*t) to (.88-.05*t)})
        m.add("grain-arrow-b" to {t:Double->(.5+.035*t) to (.88-.05*t)})
        Form.levels.forEachIndexed { i,h -> if(h>bottom+.02 && h<top-(if(shoulder) .15 else 0.0)-.02) {
            val at:(Double)->Pair<Double,Double> = {u->u to ((h-bottom)/(height(u,1.0)-bottom))}
            m.add("level-"+i to at)
            // Matching notch strokes on each seam. These are construction marks, not seam allowances.
            m.add("notch-"+i+"-a" to {t:Double->val(u,v)=at(.04*t);u to (v+.025*t).coerceAtMost(1.0)})
            m.add("notch-"+i+"-b" to {t:Double->val(u,v)=at(1-.04*t);u to (v+.025*t).coerceAtMost(1.0)})
        } }
        if(waistDart) {
            m.add("dart-a" to {t:Double->(.36+.14*t) to (.03+.48*t)})
            m.add("dart-b" to {t:Double->(.64-.14*t) to (.03+.48*t)})
        }
        return m
    }
}
val panels=listOf(
    Panel("front","Front bodice · right",-.02,.742,0.0,PI/2,true,set="Front bodice",boardAngle=0.0,boardX=.43,waistDart=true),
    Panel("back","Back bodice · right",-.02,.742,PI,PI*1.5,true,set="Back bodice",boardAngle=PI,boardX=.43,waistDart=true),
    Panel("skirt","Skirt front · right",-.81,-.02,0.0,PI/2,set="Front skirt",boardAngle=0.0,boardX=.48),
    Panel("princess","Back princess · side",-.48,.62,PI+.27,PI*1.5,princess=true,set="Back princess",boardAngle=PI+.65,boardX=.36),
    Panel("side","Side balance panel",-.65,.46,-PI*.73,-PI*.27,set="Side balance"),
    Panel("frontLeft","Front bodice · left",-.02,.742,-PI/2,0.0,true,set="Front bodice",boardAngle=0.0,boardX=-.43,waistDart=true),
    Panel("backLeft","Back bodice · left",-.02,.742,PI/2,PI,true,set="Back bodice",boardAngle=PI,boardX=-.43,waistDart=true),
    Panel("skirtLeft","Skirt front · left",-.81,-.02,-PI/2,0.0,set="Front skirt",boardAngle=0.0,boardX=-.48),
    Panel("skirtBack","Skirt back · right",-.81,-.02,PI,PI*1.5,set="Back skirt",boardAngle=PI,boardX=.48),
    Panel("skirtBackLeft","Skirt back · left",-.81,-.02,PI/2,PI,set="Back skirt",boardAngle=PI,boardX=-.48),
    Panel("princessCenter","Back princess · center",-.48,.62,PI,PI+.85,set="Back princess",boardAngle=PI+.65,boardX=-.36,curvedEnd=true),
    Panel("frontPrincessCenter","Front princess · center",-.02,.62,0.0,.9,set="Front princess",boardAngle=.65,boardX=-.36,curvedEnd=true),
    Panel("frontPrincessSide","Front princess · side",-.02,.62,.43,PI/2,set="Front princess",boardAngle=.65,boardX=.36,curvedStart=true),
    Panel("yokeUpper","Back yoke · upper",.44,.70,PI,PI*1.5,set="Back yoke",boardAngle=PI+.65,boardX=-.43),
    Panel("yokeLower","Back yoke · lower",-.02,.44,PI,PI*1.5,set="Back yoke",boardAngle=PI+.65,boardX=.43),
    Panel("waistbandFront","Waistband · front",-.07,.05,-PI/2,PI/2,set="Waistband",boardAngle=0.0,boardX=0.0),
    Panel("hipPanel","High hip panel",-.48,-.02,-PI/2,0.0,set="Hip study"),
    Panel("bustPanel","Bust shaping study",.18,.49,0.0,.85,set="Bust study",waistDart=true)
)
fun smooth(t:Double):Double { val x=t.coerceIn(0.0,1.0);return x*x*(3-2*x) }
