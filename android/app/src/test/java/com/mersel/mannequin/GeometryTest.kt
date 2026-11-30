package com.mersel.mannequin
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
class GeometryTest {
    @Test fun paperCpuFramesKeepTopologyAndFiniteCoordinates() {
        for(panel in panels) {
            val suffixes=listOf("","grainline","selection-edge-top")
            for(suffix in suffixes) {
                val base=SceneModel.panelMesh(panel,suffix,0.0)
                for(step in 1..4) {
                    val frame=SceneModel.panelMesh(panel,suffix,step/4.0)
                    org.junit.Assert.assertTrue(base.indices.contentEquals(frame.indices))
                    org.junit.Assert.assertEquals(base.p.size,frame.p.size)
                    org.junit.Assert.assertTrue(frame.p.all{it.x.isFinite()&&it.y.isFinite()&&it.z.isFinite()})
                }
            }
        }
    }
    @Test fun karakouIsConnectedOpenFabricWithClearance() {
        val parts=Karakou.parts()
        val cloth=parts.single{it.color==SurfaceColor.VELVET}
        assertTrue(parts.any{it.color==SurfaceColor.GOLD_THREAD})
        val mesh=cloth.mesh
        assertEquals(mesh.p.size,cloth.uv!!.size)
        val edges=mutableMapOf<Pair<Int,Int>,Int>()
        val neighbors=Array(mesh.p.size){mutableSetOf<Int>()}
        fun edge(a:Int,b:Int) {
            neighbors[a]+=b;neighbors[b]+=a
            val e=min(a,b) to max(a,b)
            edges[e]=(edges[e]?:0)+1
        }
        for(i in mesh.indices.indices step 3){
            val a=mesh.indices[i];val b=mesh.indices[i+1];val c=mesh.indices[i+2]
            assertTrue((mesh.p[b]-mesh.p[a]).cross(mesh.p[c]-mesh.p[a]).norm()>1e-10)
            edge(a,b);edge(b,c);edge(c,a)
            val center=(mesh.p[a]+mesh.p[b]+mesh.p[c])*(1.0/3)
            assertTrue("Triangle center intersects form",Karakou.radialClearance(center)>0.0)
        }
        assertTrue(edges.values.all{it in 1..2})
        val seen=mutableSetOf<Int>();val queue=java.util.ArrayDeque<Int>()
        queue.add(0)
        while(queue.isNotEmpty()){val i=queue.removeFirst();if(seen.add(i))neighbors[i].forEach{queue.add(it)}}
        assertEquals(mesh.p.size,seen.size)
        val border=mutableMapOf<Int,MutableSet<Int>>()
        for((e,count) in edges)if(count==1){
            border.getOrPut(e.first){mutableSetOf()}.add(e.second)
            border.getOrPut(e.second){mutableSetOf()}.add(e.first)
        }
        assertTrue(border.values.all{it.size==2})
        val visited=mutableSetOf<Int>();var loops=0
        for(i in border.keys)if(i !in visited){
            loops++;queue.add(i)
            while(queue.isNotEmpty()){val j=queue.removeFirst();if(visited.add(j))border.getValue(j).forEach{queue.add(it)}}
        }
        // Collar + front + hem form one perimeter, with two additional open cuffs.
        assertEquals(3,loops)
        for(p in mesh.p)assertTrue("Vertex penetrates form",Karakou.radialClearance(p)>=.0249)
        for(part in parts){
            assertTrue(part.mesh.p.all{it.x.isFinite()&&it.y.isFinite()&&it.z.isFinite()})
            assertTrue(part.mesh.n.all{it.norm()>.9})
        }
    }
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
    @Test fun editedBandMeshUsesExactSurfaceCoordinates() {
        for(level in 0..3)for(half in 0..1)for(tilt in listOf(-1f,-.37f,0f,.62f,1f))
            for(gap in listOf(0f,.48f,1f))for(raise in listOf(-1f,.43f,1f)) {
                val state=BandState(tilt,gap,raise)
                val mesh=state.mesh(level,half)
                for(i in 0..80) {
                    val (y,t)=state.coordinates(level,half,i/80.0)
                    val center=(0..5).fold(V(0.0,0.0,0.0)){sum,j->sum+mesh.p[i*7+j]}*(1.0/6)
                    assertTrue((center-Form.surface(y,t,.009)).norm()<1e-9)
                }
            }
    }
    @Test fun movingPinsRetainTheirInsertionAxisAndDepth() {
        for(level in listOf(1,3))for(tilt in listOf(-1f,0f,1f))for(gap in listOf(0f,.5f,1f))
            for(raise in listOf(-1f,0f,1f)) {
                val state=BandState(tilt,gap,raise)
                val (y,t)=state.sideAnchor(level)
                assertEquals(3*PI/2,t,1e-9)
                val pose=PinPose.between(Form.levels[level],-PI/2,y,t)
                val (oldTip,oldHead)=Form.pin(Form.levels[level],-PI/2)
                val (tip,head)=Form.pin(y,t)
                assertTrue((pose.map(oldTip)-tip).norm()<1e-9)
                assertTrue((pose.map(oldHead)-head).norm()<1e-9)
            }
    }
    @Test fun panelsHaveMatchingTopologyAndFlatPlanes() {
        for(panel in panels) {
            val a=panel.surfaceMesh();val b=panel.surfaceMesh(true)
            assertEquals(a.p.size,b.p.size);assertArrayEquals(a.indices,b.indices)
            val n=V(sin(panel.middle),0.0,cos(panel.middle))
            b.p.forEach { assertEquals(.90,it.dot(n),1e-8) }
            panel.marks().forEach { (_,path)-> for(i in 0..20) {
                val (u,v)=path(i/20.0);assertTrue(u in 0.0..1.0);assertTrue(v in 0.0..1.0)
            } }
        }
    }
    @Test fun tubeFramesStaySmoothAndClosedSeamsMeet() {
        val paths=listOf<Pair<Boolean,(Double)->V>>(
            true to {u->V(cos(u*2*PI),sin(u*2*PI),0.0)},
            false to {u->V(.3*cos(u*PI),u,.3*sin(u*PI))},
            true to {u->V(.4*cos(u*2*PI),.05*sin(u*4*PI),.3*sin(u*2*PI))},
            false to {u->V(.2*u,u,.04*u*u)}
        )
        val samples=160
        for((closed,path) in paths) {
            val m=tube(samples,.005,path)
            for(i in 0..samples) for(j in 0..6) {
                val idx=i*7+j
                assertEquals(.005,(m.p[idx]-path(i.toDouble()/samples)).norm(),1e-10)
                assertEquals(1.0,m.n[idx].norm(),1e-10)
                if(i>0) assertTrue(m.n[idx].dot(m.n[idx-7])>cos(.25))
            }
            for(k in m.indices.indices step 3) {
                val a=m.indices[k];val b=m.indices[k+1];val c=m.indices[k+2]
                assertTrue((m.p[b]-m.p[a]).cross(m.p[c]-m.p[a]).dot(m.n[a])>0)
            }
            if(closed) for(j in 0..6) {
                assertTrue((m.p[j]-m.p[samples*7+j]).norm()<1e-9)
                assertTrue((m.n[j]-m.n[samples*7+j]).norm()<1e-9)
            }
        }
    }
    @Test fun flatteningReducesMetricErrorAndPreservesOrientation() {
        for(panel in panels) {
            val l=panel.layout
            assertTrue(panel.id,l.rms<=l.initialRms+1e-10)
            assertTrue(panel.id,l.minAreaRatio>.079)
            assertTrue(panel.id,l.width>0 && l.height>0 && l.maximum.isFinite())
            assertTrue(panel.id,l.flatArea>0 && l.wrappedArea>0 && l.seamErrors.size==4 && l.seamErrors.all{it.isFinite()})
            for(t in listOf(0.0,.25,.5,.75,1.0)) {
                val mesh=panel.meshAt(t)
                assertTrue(panel.id,mesh.p.all{it.x.isFinite() && it.y.isFinite() && it.z.isFinite()})
            }
        }
    }
    @Test fun groupPiecesKeepIndependentProgress() {
        val s=StudioState(lesson=Lesson.PATTERN,panel=0)
        assertTrue(s.visiblePieces().size>1)
        val a=s.withUnfold(.6f)
        val b=a.copy(panel=s.visiblePieces().last()).withUnfold(.2f)
        assertEquals(.6f,b.pieceProgress[0]!!,0f)
        assertEquals(.2f,b.unfold,0f)
        assertTrue(b.unfoldSet(1f).visiblePieces().all{b.unfoldSet(1f).pieceProgress[it]==1f})
    }
    @Test fun studioStateSurvivesSerializationWithMarksAndIndependentProgress() {
        val initial=StudioState(lesson=Lesson.PATTERN).withUnfold(.4f).withMark("grainline")
        val next=initial.copy(panel=5).withUnfold(.7f).withMark("edge-side")
        val bytes=java.io.ByteArrayOutputStream()
        java.io.ObjectOutputStream(bytes).use{it.writeObject(next)}
        val restored=java.io.ObjectInputStream(java.io.ByteArrayInputStream(bytes.toByteArray())).use{
            it.readObject() as StudioState
        }
        assertEquals(next,restored)
        assertEquals("grainline",restored.copy(panel=0).selectedMark)
        assertEquals(.4f,restored.copy(panel=0).unfold,0f)
    }
    @Test fun packedBoardPiecesDoNotOverlap() {
        for(group in panels.groupBy{it.set}.values) {
            val sorted=group.sortedBy{it.flatOffset}
            sorted.zipWithNext().forEach{(a,b)->
                assertTrue(b.flatOffset-b.layout.width/2 >= a.flatOffset+a.layout.width/2+.089)
            }
        }
    }
    @Test fun capMatchesTorsoAndWindsOutward() {
        for(top in listOf(false,true)) {
            val y=if(top)Form.high else Form.low
            val cap=torsoCap(y,top)
            for(i in 0 until 96) {
                assertTrue((cap.p[i+1]-Form.point(y,i*2*PI/96)).norm()<1e-9)
                val a=cap.indices[3*i];val b=cap.indices[3*i+1];val c=cap.indices[3*i+2]
                assertTrue((cap.p[b]-cap.p[a]).cross(cap.p[c]-cap.p[a]).dot(cap.n[a])>0)
            }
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
