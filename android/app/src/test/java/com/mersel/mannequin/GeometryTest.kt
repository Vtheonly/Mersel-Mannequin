package com.mersel.mannequin
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class GeometryTest {
    @Test fun outwardNormals() {
        for(y in Form.levels) for(i in 0..63) {
            val t=i*PI/32
            val n=Form.normal(y,t)
            assertEquals(1.0,n.norm(),1e-7)
            assertTrue(n.dot(V(sin(t),0.0,cos(t)))>.2)
        }
    }
    @Test fun correctBackMeets() {
        for(i in 0..3) {
            val a=Form.band(i,0,1.0);val b=Form.band(i,1,0.0)
            assertEquals(a.first,b.first,1e-9);assertEquals(a.second,b.second,1e-9)
        }
    }
    @Test fun wrongBackSeparates() {
        for(i in 0..3) {
            val a=Form.band(i,0,1.0,mismatch=1.0);val b=Form.band(i,1,0.0,mismatch=1.0)
            assertTrue(abs(a.first-b.first)>.05)
            assertTrue(b.second-a.second>.06)
        }
    }
    @Test fun tiltAlternates() {
        for(i in 0..3) {
            val front=Form.band(i,0,0.0,tilt=1.0).first
            val back=Form.band(i,0,1.0,tilt=1.0).first
            assertEquals(if(i%2==0) .074 else -.074,front-back,1e-8)
        }
    }
    @Test fun pinHasInsertedTipAndExternalHead() {
        val y=-.02;val th=-PI/2;val p=Form.point(y,th);val n=Form.normal(y,th)
        val (tip,head)=Form.pin(y,th)
        assertEquals(-.012,(tip-p).dot(n),1e-8)
        assertTrue((head-p).dot(n)>.04)
    }
    @Test fun pinAxisPassesThroughAnchorAtEverySample() {
        val anchors=mutableListOf(Form.neck to (-PI/2-.14),.605 to (-PI/2+.02),-.02 to -PI/2,-.48 to -PI/2)
        for(y in Form.levels) for(i in 0..63) anchors += y to i*PI/32
        for((y,t) in anchors) for(depth in listOf(0.0,.004,.012,.02)) {
            val p=Form.point(y,t); val n=Form.normal(y,t)
            val (tip,head)=Form.pin(y,t,depth)
            val axis=head-tip
            assertEquals(0.0,(p-tip).cross(axis).norm()/axis.norm(),1e-10)
            assertEquals(-depth,(tip-p).dot(n),1e-10)
            assertTrue((head-p).dot(n)>.04)
            assertTrue((p-tip).dot(head-p)>=-1e-12)
        }
    }
    @Test fun panelsHaveMatchingTopologyAndFlatPlanes() {
        for(panel in panels) {
            val a=panel.surfaceMesh();val b=panel.surfaceMesh(true)
            assertEquals(a.p.size,b.p.size);assertArrayEquals(a.indices,b.indices)
            val n=V(sin(panel.middle),0.0,cos(panel.middle))
            b.p.forEach { assertEquals(.85,it.dot(n),1e-8) }
            panel.marks().forEach { (_,path)-> for(i in 0..20) {
                val (u,v)=path(i/20.0);assertTrue(u in 0.0..1.0);assertTrue(v in 0.0..1.0)
            } }
        }
    }
    @Test fun triangleWindingOutward() {
        val m=torso()
        for(i in m.indices.indices step 3) {
            val a=m.indices[i];val b=m.indices[i+1];val c=m.indices[i+2]
            val n=(m.p[b]-m.p[a]).cross(m.p[c]-m.p[a])
            assertTrue(n.dot(m.n[a])>0)
        }
    }
}
