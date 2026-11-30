package com.mersel.mannequin

import kotlin.math.*

/** One connected, single-sided-in-topology cloth sheet, with two sewn sleeve
 * openings and a continuous collar/front/hem boundary. No body or cuff caps.
 * Rendering is double-sided; there is no artificial solid garment interior.
 */
object Karakou {
    private const val NX=96
    private const val NY=72
    private const val ROWS=56
    private const val OPEN=.063
    private const val HEM=-.29
    private const val CLEARANCE=.025
    private data class Hole(val side:Int,val x0:Int,val x1:Int,val y0:Int=43,val y1:Int=65)
    private val holes=listOf(Hole(1,17,31),Hole(-1,65,79))
    private data class Shell(val mesh:Mesh,val uv:List<Pair<Double,Double>>,
        val points:List<V>,val normals:List<V>,val sleeveRings:Map<Int,List<List<Int>>>)
    private val shell:Shell by lazy { buildShell() }
    private val pieces:List<Part> by lazy { buildParts() }

    private fun raw(u:Double,v:Double):V {
        val theta=OPEN+(2*PI-2*OPEN)*u
        val front=abs(atan2(sin(theta),cos(theta)))
        val top=.746-.205*exp(-front*front/.24)
        val y=HEM+(top-HEM)*v
        // Small ease and drape, instead of copying every contour of the rigid form.
        val waist=exp(-((y+.035)/.15).pow(2))
        val ease=.037+.010*waist+.019*(1-v).pow(3)+
            .006*cos(9*theta+.7*sin(PI*v))*sin(PI*v).pow(2)
        return Form.surface(y,theta,ease)
    }

    /** Radial depth at the given height and angle, using the actual non-elliptical
     * form surface. Its cross sections are star-shaped around profile center Z.
     */
    private fun bodyRadius(y:Double,angle:Double,zc:Double):Double {
        var lo=0.0;var hi=2*PI
        repeat(17){
            val mid=(lo+hi)/2
            val p=Form.point(y,mid)
            val a=atan2(p.x,p.z-zc).let{if(it<0)it+2*PI else it}
            if(a<angle)lo=mid else hi=mid
        }
        val p=Form.point(y,(lo+hi)/2)
        return hypot(p.x,p.z-zc)
    }
    internal fun radialClearance(p:V):Double {
        if(p.y<Form.low || p.y>Form.high)return Double.POSITIVE_INFINITY
        val zc=Form.profile(p.y)[2]
        val angle=atan2(p.x,p.z-zc).let{if(it<0)it+2*PI else it}
        return hypot(p.x,p.z-zc)-bodyRadius(p.y,angle,zc)
    }
    private fun outside(p:V):V {
        if(p.y<Form.low || p.y>Form.high)return p
        val zc=Form.profile(p.y)[2]
        val a=atan2(p.x,p.z-zc).let{if(it<0)it+2*PI else it}
        val r=hypot(p.x,p.z-zc)
        val needed=bodyRadius(p.y,a,zc)+CLEARANCE
        return if(r>=needed)p else V(needed*sin(a),p.y,zc+needed*cos(a))
    }
    private fun id(i:Int,j:Int)=j*(NX+1)+i
    private fun boundary(h:Hole):List<Pair<Int,Int>> = buildList {
        for(i in h.x0 until h.x1)add(i to h.y0)
        for(j in h.y0 until h.y1)add(h.x1 to j)
        for(i in h.x1 downTo h.x0+1)add(i to h.y1)
        for(j in h.y1 downTo h.y0+1)add(h.x0 to j)
    }
    private fun buildShell():Shell {
        val p=MutableList((NX+1)*(NY+1)){i->raw((i%(NX+1)).toDouble()/NX,(i/(NX+1)).toDouble()/NY)}
        val uv=MutableList(p.size){i->((i%(NX+1)).toDouble()/NX*12) to ((i/(NX+1)).toDouble()/NY*10)}
        val idx=mutableListOf<Int>()
        fun quad(a:Int,b:Int,c:Int,d:Int){idx.addAll(listOf(a,b,c,b,d,c))}
        for(j in 0 until NY)for(i in 0 until NX) {
            if(holes.any{i in it.x0 until it.x1 && j in it.y0 until it.y1})continue
            quad(id(i,j),id(i+1,j),id(i,j+1),id(i+1,j+1))
        }
        val sleeveRings=mutableMapOf<Int,List<List<Int>>>()
        for(h in holes) {
            val border=boundary(h)
            val root=border.map{(i,j)->id(i,j)}
            val center=root.map{p[it]}.reduce{a,b->a+b}*(1.0/root.size)
            val rings=mutableListOf(root)
            val halfX=(h.x1-h.x0)/2.0;val halfY=(h.y1-h.y0)/2.0
            val mx=(h.x0+h.x1)/2.0;val my=(h.y0+h.y1)/2.0
            // A rotated, gently tapered tube lofted from the exact existing
            // armhole vertices, not a separate cylinder pushed into the torso.
            for(row in 1..ROWS) {
                val t=row.toDouble()/ROWS
                val blend=smooth((t/.43).coerceIn(0.0,1.0))
                val cx=center.x+h.side*(.30*t+.035*sin(PI*t))
                val cy=center.y-.91*t+.105*sin(PI*t)
                val cz=center.z+.012*sin(PI*t)
                val axis=V(h.side*(.30+.035*PI*cos(PI*t)),-.91+.105*PI*cos(PI*t),.012*PI*cos(PI*t)).unit()
                val up=V(-h.side*axis.y,h.side*axis.x,0.0).unit()
                // Increasing body u runs toward the back on the right armhole
                // and toward the front on the left. Preserve that orientation
                // when rotating the ring into the sleeve's local frame.
                val across=up.cross(axis).unit()
                val rr=.139-.053*t+.013*exp(-((t-.40)/.16).pow(2))
                val ring=border.mapIndexed{k,(i,j)->
                    val du=(i-mx)/halfX;val dv=(j-my)/halfY
                    val len=hypot(du,dv)
                    val a=dv/len;val b=du/len
                    val wave=.008*sin(5*atan2(b,a)+3*t)*sin(PI*t).pow(2)
                    val round=up*(a*(rr+wave))+across*(b*(rr*.88+wave))
                    val original=p[root[k]]-center
                    val point=V(cx,cy,cz)+original.mix(round,blend)
                    val index=p.size;p+=point
                    uv+=(k.toDouble()/root.size*5) to (t*8)
                    index
                }
                val previous=rings.last()
                for(k in root.indices) {
                    val next=(k+1)%root.size
                    quad(previous[k],previous[next],ring[k],ring[next])
                }
                rings+=ring
            }
            sleeveRings[h.side]=rings
        }
        // Boundary-constrained Taubin relaxation: smooth the sewn junction and
        // suppress stair-stepped curvature without the shrinkage of plain Laplacian.
        val used=idx.toSet()
        val neighbors=Array(p.size){mutableSetOf<Int>()}
        val counts=mutableMapOf<Long,Int>()
        fun edge(a:Int,b:Int) {
            neighbors[a]+=b;neighbors[b]+=a
            val key=(min(a,b).toLong() shl 32) or max(a,b).toLong()
            counts[key]=(counts[key]?:0)+1
        }
        for(k in idx.indices step 3){edge(idx[k],idx[k+1]);edge(idx[k+1],idx[k+2]);edge(idx[k+2],idx[k])}
        val fixed=mutableSetOf<Int>()
        for((key,count) in counts)if(count==1){fixed+=(key shr 32).toInt();fixed+=key.toInt()}
        // Fixed outer opening and cuffs, but the armhole junction is interior
        // to the shared mesh and therefore gets relaxed on both sides.
        fun pass(weight:Double) {
            val next=p.toMutableList()
            for(i in used)if(i !in fixed && neighbors[i].isNotEmpty()) {
                val mean=neighbors[i].map{p[it]}.reduce{a,b->a+b}*(1.0/neighbors[i].size)
                next[i]=p[i]+(mean-p[i])*weight
            }
            for(i in used)p[i]=next[i]
        }
        repeat(9){pass(.50);pass(-.52)}
        // Depth projection after relaxation prevents the smoothing from sinking
        // through the dress form. This is geometric fit, not cloth physics.
        for(i in used)p[i]=outside(p[i])
        val n=MutableList(p.size){V(0.0,0.0,0.0)}
        for(k in idx.indices step 3){
            val a=idx[k];val b=idx[k+1];val c=idx[k+2]
            val normal=(p[b]-p[a]).cross(p[c]-p[a])
            n[a]=n[a]+normal;n[b]=n[b]+normal;n[c]=n[c]+normal
        }
        val ordered=used.sorted()
        val mapping=IntArray(p.size){-1}
        ordered.forEachIndexed{i,old->mapping[old]=i}
        val normals=n.map{it.unit()}
        val mesh=Mesh(ordered.map{p[it]},ordered.map{normals[it]},idx.map{mapping[it]}.toIntArray())
        return Shell(mesh,ordered.map{uv[it]},p,normals,sleeveRings)
    }

    // All embroidery is sampled from the FINAL relaxed mesh, not the unsmoothed
    // analytic body. This keeps the thread on the cloth as the surface changes.
    private fun sample(a:Int,b:Int,c:Int,d:Int,x:Double,y:Double,lift:Double):V {
        val s=shell
        fun interp(points:List<V>):V=if(x+y<=1)points[a]*(1-x-y)+points[b]*x+points[c]*y
            else points[b]*(1-y)+points[c]*(1-x)+points[d]*(x+y-1)
        return interp(s.points)+interp(s.normals).unit()*lift
    }
    private fun body(u:Double,v:Double,lift:Double):V {
        val x=u.coerceIn(0.0,1.0)*NX;val y=v.coerceIn(0.0,1.0)*NY
        val i=min(x.toInt(),NX-1);val j=min(y.toInt(),NY-1)
        return sample(id(i,j),id(i+1,j),id(i,j+1),id(i+1,j+1),x-i,y-j,lift)
    }
    private fun sleeve(side:Int,u:Double,v:Double,lift:Double):V {
        val rings=shell.sleeveRings.getValue(side)
        val x=(u-floor(u))*rings[0].size
        val i=x.toInt().coerceAtMost(rings[0].lastIndex)
        val next=(i+1)%rings[0].size
        val y=v.coerceIn(0.0,1.0)*ROWS;val j=min(y.toInt(),ROWS-1)
        return sample(rings[j][i],rings[j][next],rings[j+1][i],rings[j+1][next],x-i,y-j,lift)
    }
    private fun combine(meshes:List<Mesh>):Mesh {
        val p=mutableListOf<V>();val n=mutableListOf<V>();val idx=mutableListOf<Int>()
        for(m in meshes){val base=p.size;p+=m.p;n+=m.n;idx+=m.indices.map{it+base}}
        return Mesh(p,n,idx.toIntArray())
    }
    private fun buildParts():List<Part> {
        val gold=mutableListOf<Mesh>()
        fun thread(samples:Int=72,r:Double=.0038,path:(Double)->V){gold+=tube(samples,r,path)}
        for(k in 0..2) {
            thread(144,.0044){u->body(u,k*.012,.006)}
            thread(144,.0040){u->body(u,1-k*.012,.006)}
        }
        for(side in listOf(-1,1)){
            fun pos(u:Double,v:Double)=body(if(side>0)u else 1-u,v,.006)
            for(k in 0..2)thread(100,.0042){v->pos(k*.009,v)}
            // Dense paired vines, curling petals and leaf outlines in the front panels.
            for(row in 0..3){
                val v=.09+row*.205
                thread(60,.0041){t->pos(.035+.095*sin(PI*t),v+.17*t)}
                for(leaf in 0..3) {
                    val cy=v+.025+leaf*.037
                    val cx=.061+.043*sin(PI*leaf/4)
                    thread(42,.0031){t->
                        val a=2*PI*t
                        pos(cx+.020*cos(a),cy+.022*sin(a)+.015*cos(a))
                    }
                }
                thread(60,.0033){t->
                    val a=2*PI*t
                    val r=.012+.009*cos(5*a)
                    pos(.047+r*cos(a),v+.085+1.3*r*sin(a))
                }
            }
            for(k in 0..3)thread(120,.0042){u->sleeve(side,u,1-k*.027,.006)}
            for(k in 0..2)thread(120,.0033){u->sleeve(side,u,.68+k*.078+.024*sin(8*PI*u),.006)}
        }
        // Back detailing kept restrained, as on many real tailored jackets.
        for(side in listOf(-1,1))for(k in 0..1) {
            thread(70,.0035){t->body(.5+side*(.018+.025*k+.034*sin(PI*t)),.16+.62*t,.006)}
        }
        val s=shell
        return listOf(Part("garment-body",s.mesh,SurfaceColor.VELVET,uv=s.uv),
            Part("garment-embroidery",combine(gold),SurfaceColor.GOLD_THREAD))
    }
    fun parts():List<Part> = pieces
}
