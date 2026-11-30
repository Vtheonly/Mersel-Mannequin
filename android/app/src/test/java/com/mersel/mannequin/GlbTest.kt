package com.mersel.mannequin
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
class GlbTest {
    @Test fun validHeaderAndCpuAnimationAssetContract() {
        val parts=SceneModel.all()
        val b=Glb.create(parts)
        assertEquals(0x46546c67,b.int);assertEquals(2,b.int);assertEquals(b.capacity(),b.int)
        val len=b.int;assertEquals(0x4e4f534a,b.int)
        val bytes=ByteArray(len);b.get(bytes);val raw=String(bytes)
        assertTrue(raw.contains("image/png"))
        assertFalse(raw.contains("image\\/png"))
        val j=JSONObject(raw)
        assertEquals(parts.size,j.getJSONArray("meshes").length())
        assertEquals(4,j.getJSONArray("images").length())
        val velvet=j.getJSONArray("materials").getJSONObject(SurfaceColor.VELVET.ordinal)
        assertTrue(velvet.has("normalTexture"))
        assertTrue(velvet.getJSONObject("pbrMetallicRoughness").has("baseColorTexture"))
        val body=j.getJSONArray("meshes").getJSONObject(parts.indexOfFirst{it.name=="body"})
        assertTrue(body.getJSONArray("primitives").getJSONObject(0).getJSONObject("attributes").has("TEXCOORD_0"))
        val linen=j.getJSONArray("materials").getJSONObject(SurfaceColor.LINEN.ordinal)
        assertTrue(linen.has("normalTexture"))
        assertTrue(linen.getJSONObject("pbrMetallicRoughness").has("baseColorTexture"))
        val views=j.getJSONArray("bufferViews")
        val binarySize=b.int;assertEquals(0x004e4942,b.int);assertEquals(binarySize,b.remaining())
        for(i in 0 until views.length()) {
            val v=views.getJSONObject(i);assertTrue(v.getInt("byteOffset")+v.getInt("byteLength")<=binarySize)
        }
        assertEquals(panels.size,parts.count{p->panels.any{p.name=="panel-"+it.id}})
        for(color in listOf(SurfaceColor.PAPER,SurfaceColor.PAPER_ALT)) {
            val material=j.getJSONArray("materials").getJSONObject(color.ordinal)
            assertTrue(material.getJSONObject("extensions").has("KHR_materials_unlit"))
        }
        for(panel in panels) {
            val selected=parts.filter{it.name.startsWith("panel-"+panel.id+"-selection-")}
            assertEquals(4,selected.size)
            assertTrue(selected.all{it.color==SurfaceColor.PIECE_SELECT && it.morphs.isEmpty()})
        }
        // No production glTF morph variants: the previous unlit shader aborted
        // on the 256 vertex uniform vector limit in the Android emulator.
        for(i in 0 until j.getJSONArray("meshes").length()) {
            val mesh=j.getJSONArray("meshes").getJSONObject(i)
            assertFalse(mesh.has("weights"))
            assertFalse(mesh.getJSONArray("primitives").getJSONObject(0).has("targets"))
        }
        assertTrue(parts.any{it.name=="garment-body"})
        assertEquals(8,parts.count{it.name.startsWith("pin-")})
        val bands=parts.filter{it.name.startsWith("band-")||it.name.startsWith("selected-")}
        assertEquals(16,bands.size)
        assertTrue(bands.all{it.morphs.isEmpty()})
    }
    @Test fun exportStandaloneKarakouGlb() {
        val garment=Karakou.parts()
        val dressed=SceneModel.all().filter{it.name in setOf("body","wood","stand","bottom-cap","top-cap") || it.name.startsWith("garment-")}
        for((name,parts) in listOf("karakou-jacket.glb" to garment,"karakou-on-mannequin.glb" to dressed)) {
            val buffer=Glb.create(parts,includeComparison=false)
            val bytes=ByteArray(buffer.remaining());buffer.get(bytes)
            val header=java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            assertEquals(0x46546c67,header.int);assertEquals(2,header.int);assertEquals(bytes.size,header.int)
            val length=header.int;assertEquals(0x4e4f534a,header.int)
            val json=ByteArray(length);header.get(json)
            val doc=JSONObject(String(json,Charsets.UTF_8))
            assertEquals(1,doc.getJSONArray("scenes").getJSONObject(0).getJSONArray("nodes").length())
            assertEquals(parts.size+1,doc.getJSONArray("nodes").length())
            System.getenv("KARAKOU_EXPORT_DIR")?.let{dir->
                java.io.File(dir).apply{mkdirs()}
                java.io.File(dir,name).writeBytes(bytes)
            }
        }
    }
    @Test fun editOnlyAffectsSelectedBand() {
        val s=StudioState(selected=2).edit{it.copy(tilt=.5f)}
        assertEquals(.5f,s.bands[2].tilt,0f);assertEquals(0f,s.bands[1].tilt,0f)
        assertTrue(s.correct().bands.all{it==BandState()})
    }
}
