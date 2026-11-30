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
            .5*(2*b[k]+(-a[k]+c[k])*t+(2*a[k]-5*b[k]+4*c[k]-d[k])*t*t+(-a[k]+3*b[k]-3*c[k]+d[k])*t*t*t)
        }
    }
    private fun g(x: Double)=exp(-x*x)
    fun point(y: Double, theta: Double): V {
        val (rx,rz,zc)=profile(y)
        val c=cos(theta); val s=sin(theta)
        val a=abs(atan2(s,c)); val b=PI-a
        var z=zc+rz*c
        if(c>0) {
            z+=.072*g((y-.345)/.125)*g((a-.43)/.285)*(1-.52*g(a/.16))
            z+=.018*g((y+.39)/.18)*c.pow(1.8)
        } else {
            z-=.048*g((y+.50)/.17)*g((b-.42)/.38)
            z+=.020*g((y-.02)/.12)*g(b/.45)
            z-=.020*g((y-.44)/.14)*g((b-.52)/.34)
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
data class Panel(val id:String,val title:String,val bottom:Double,val top:Double,val start:Double,val end:Double,val shoulder:Boolean=false,val princess:Boolean=false) {
    fun theta(u:Double,y:Double):Double {
        val a=if(princess) Form.princess(y) else start
        return a+(end-a)*u
    }
    fun height(u:Double,v:Double):Double {
        val t=top-(if(shoulder) .15*sin(u*PI*.5).pow(4) else 0.0)
        return bottom+(t-bottom)*v
    }
    fun wrapped(u:Double,v:Double,lift:Double=.018):V {
        val y=height(u,v)
        return Form.surface(y,theta(u,y),lift)
    }
    val middle get()=(start+end)/2
    /** Arc-length cross sections, not a certified flat sewing pattern. */
    fun flat(u:Double,v:Double,lift:Double=0.0):V {
        val y=height(u,v)
        fun arc(a:Double,b:Double):Double {
            var length=0.0; var p=Form.point(y,theta(a,y))
            for(i in 1..24){val q=Form.point(y,theta(a+(b-a)*i/24,y));length+=(q-p).norm();p=q}
            return length
        }
        val width=arc(0.0,1.0)
        val x=arc(0.0,u)-width/2
        val normal=V(sin(middle),0.0,cos(middle))
        val right=V(cos(middle),0.0,-sin(middle))
        return normal*(.85+lift)+right*x+V(0.0,y,0.0)
    }
    fun surfaceMesh(flat:Boolean=false)=grid(28,38,{u,v->if(flat) flat(u,v) else wrapped(u,v)})
    fun marks():List<Pair<String,(Double)->Pair<Double,Double>>> {
        val m=mutableListOf<Pair<String,(Double)->Pair<Double,Double>>>()
        m.add("edge-bottom" to {t:Double->t to 0.0})
        m.add("edge-top" to {t:Double->t to 1.0})
        m.add("edge-center" to {t:Double->0.0 to t})
        m.add("edge-side" to {t:Double->1.0 to t})
        m.add("grainline" to {t:Double->.5 to (.08+.84*t)})
        Form.levels.forEachIndexed { i,h -> if(h>bottom+.02 && h<top-(if(shoulder) .15 else 0.0)-.02) {
            m.add("level-"+i to {t:Double->t to ((h-bottom)/(height(t,1.0)-bottom))})
        } }
        return m
    }
}
val panels=listOf(
    Panel("front","Front bodice",-.02,.742,0.0,PI/2,true),
    Panel("back","Back bodice",-.02,.742,PI,PI*1.5,true),
    Panel("skirt","Skirt quarter",-.81,-.02,0.0,PI/2),
    Panel("princess","Back princess panel",-.48,.62,PI+.27,PI*1.5,princess=true),
    Panel("side","Side balance panel",-.65,.46,-PI*.73,-PI*.27)
)
fun smooth(t:Double):Double { val x=t.coerceIn(0.0,1.0);return x*x*(3-2*x) }
