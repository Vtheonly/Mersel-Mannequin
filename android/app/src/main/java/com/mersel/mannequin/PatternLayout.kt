package com.mersel.mannequin

import kotlin.math.*

/**
 * A discrete metric flattening of the exact wrapped triangulated panel.
 * Minimize relative squared edge-length changes, with a positive-area barrier.
 * A doubly curved sheet cannot generally be flattened without distortion.
 * Dart markings are illustrative guides, not cuts or validated sewing blocks.
 */
class PatternLayout private constructor(
    private val p:List<V>,val initialRms:Double,val rms:Double,val maximum:Double,
    val width:Double,val height:Double,val minAreaRatio:Double,
    val wrappedArea:Double,val flatArea:Double,val seamErrors:List<Double>
) {
    fun sample(u:Double,v:Double):V {
        val x=u.coerceIn(0.0,1.0)*NX;val y=v.coerceIn(0.0,1.0)*NY
        val i=min(x.toInt(),NX-1);val j=min(y.toInt(),NY-1)
        val a=j*(NX+1)+i;val b=a+1;val c=a+NX+1;val d=c+1
        val fx=x-i;val fy=y-j
        // Same diagonal and barycentric correspondence as grid().
        return if(fx+fy<=1) p[a]*(1-fx-fy)+p[b]*fx+p[c]*fy
        else p[b]*(1-fy)+p[c]*(1-fx)+p[d]*(fx+fy-1)
    }
    companion object {
        const val NX=24;const val NY=32
        private data class Edge(val a:Int,val b:Int,val len:Double)
        fun solve(panel:Panel):PatternLayout {
            val mesh=grid(NX,NY,{u,v->panel.wrapped(u,v)})
            val edges=linkedMapOf<Pair<Int,Int>,Edge>()
            fun add(a0:Int,b0:Int) {
                val a=min(a0,b0);val b=max(a0,b0)
                val length=(mesh.p[a]-mesh.p[b]).norm()
                require(length>1e-8)
                edges.putIfAbsent(a to b,Edge(a,b,length))
            }
            for(i in mesh.indices.indices step 3) {
                val a=mesh.indices[i];val b=mesh.indices[i+1];val c=mesh.indices[i+2]
                add(a,b);add(b,c);add(c,a)
            }
            val p=mesh.p.map{V(0.0,it.y,0.0)}.toMutableList()
            for(j in 0..NY) {
                val row=j*(NX+1);val arc=DoubleArray(NX+1)
                for(i in 1..NX) arc[i]=arc[i-1]+(mesh.p[row+i]-mesh.p[row+i-1]).norm()
                for(i in 0..NX) p[row+i]=V(arc[i]-arc.last()/2,p[row+i].y,0.0)
            }
            fun signed(a:V,b:V,c:V)=(b-a).cross(c-a).z
            val ref=DoubleArray(mesh.indices.size/3){i->
                val a=mesh.indices[3*i];val b=mesh.indices[3*i+1];val c=mesh.indices[3*i+2]
                signed(p[a],p[b],p[c])
            }
            require(ref.all{it>1e-10}){"Initial pattern has reversed triangles: "+panel.id}
            fun cost(q:List<V>):Double = edges.values.sumOf { e->
                val err=(q[e.a]-q[e.b]).norm()/e.len-1
                err*err
            }/edges.size
            fun areaRatio(q:List<V>):Double=ref.indices.minOf{i->
                signed(q[mesh.indices[3*i]],q[mesh.indices[3*i+1]],q[mesh.indices[3*i+2]])/ref[i]
            }
            val initial=cost(p);var current=initial
            var step=.28
            // Jacobi relative-length corrections with backtracking and an orientation barrier.
            repeat(110) {
                val dx=DoubleArray(p.size);val dy=DoubleArray(p.size);val w=DoubleArray(p.size)
                for(e in edges.values) {
                    val d=p[e.b]-p[e.a];val len=d.norm().coerceAtLeast(1e-10)
                    val k=(len-e.len)/(len*e.len*e.len)
                    dx[e.a]+=d.x*k;dy[e.a]+=d.y*k;dx[e.b]-=d.x*k;dy[e.b]-=d.y*k
                    val weight=1/(e.len*e.len);w[e.a]+=weight;w[e.b]+=weight
                }
                var accepted=false;var attempt=step
                for(retry in 0..7) {
                    val q=p.indices.map{i->V(p[i].x+attempt*dx[i]/w[i],p[i].y+attempt*dy[i]/w[i],0.0)}
                    val next=cost(q)
                    if(next<=current && areaRatio(q)>.08) {
                        for(i in p.indices)p[i]=q[i]
                        current=next;step=min(.6,attempt*1.08);accepted=true;break
                    }
                    attempt*=.5
                }
                if(!accepted)step=max(.00001,attempt)
            }
            val minX=p.minOf{it.x};val maxX=p.maxOf{it.x};val minY=p.minOf{it.y};val maxY=p.maxOf{it.y}
            val originalCenter=(panel.bottom+panel.top)/2
            val center=V((minX+maxX)/2,(minY+maxY)/2-originalCenter,0.0)
            val maxErr=edges.values.maxOf{e->abs((p[e.a]-p[e.b]).norm()/e.len-1)}
            fun area(q:List<V>)=(mesh.indices.indices step 3).sumOf{i->
                val a=q[mesh.indices[i]];val b=q[mesh.indices[i+1]];val c=q[mesh.indices[i+2]]
                (b-a).cross(c-a).norm()/2
            }
            fun seamLength(q:List<V>,ids:List<Int>)=ids.zipWithNext().sumOf{(a,b)->(q[b]-q[a]).norm()}
            val seams=listOf((0..NX).toList(),(0..NX).map{NY*(NX+1)+it},
                (0..NY).map{it*(NX+1)},(0..NY).map{it*(NX+1)+NX})
            val errors=seams.map{seamLength(p,it)/seamLength(mesh.p,it)-1}
            return PatternLayout(p.map{it-center},sqrt(initial),sqrt(current),maxErr,maxX-minX,maxY-minY,areaRatio(p),area(mesh.p),area(p),errors)
        }
    }
}
