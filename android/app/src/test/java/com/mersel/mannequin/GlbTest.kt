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
        assertEquals(2,j.getJSONArray("images").length())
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
    @Test fun editOnlyAffectsSelectedBand() {
        val s=StudioState(selected=2).edit{it.copy(tilt=.5f)}
        assertEquals(.5f,s.bands[2].tilt,0f);assertEquals(0f,s.bands[1].tilt,0f)
        assertTrue(s.correct().bands.all{it==BandState()})
    }
}
