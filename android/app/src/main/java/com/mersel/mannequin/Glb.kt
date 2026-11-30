package com.mersel.mannequin

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** glTF 2.0 asset built entirely on device. Morph targets share the base vertex topology. */
object Glb {
    private fun arr(vararg a:Any)=JSONArray(a.toList())
    private fun obj(vararg a:Pair<String,Any>)=JSONObject().apply { a.forEach { (k,v)->put(k,v) } }
    private fun vectors(v:List<V>):ByteArray=ByteBuffer.allocate(v.size*12).order(ByteOrder.LITTLE_ENDIAN).apply {
        v.forEach { putFloat(it.x.toFloat());putFloat(it.y.toFloat());putFloat(it.z.toFloat()) }
    }.array()
    /** Independent, texture-free glTF probe. Five double-sided unlit triangles at z=0.
     * Uses neither production mesh generation, texture generation nor morph targets.
     * The normal renderer must show all five colors with its default front camera.
     */
    fun diagnosticProbe():ByteBuffer {
        val colors=listOf(
            floatArrayOf(.95f,.03f,.03f,1f),floatArrayOf(.03f,.65f,.05f,1f),
            floatArrayOf(.04f,.12f,.95f,1f),floatArrayOf(.95f,.45f,.02f,1f),
            floatArrayOf(.55f,.04f,.75f,1f))
        val bytes=ByteBuffer.allocate(5*36).order(ByteOrder.LITTLE_ENDIAN)
        val views=JSONArray();val access=JSONArray();val mats=JSONArray();val meshes=JSONArray();val nodes=JSONArray()
        val centers=listOf(-.55 to .45,.55 to .45,0.0 to -.12,-.55 to -.69,.55 to -.69)
        colors.forEachIndexed { i,color ->
            val (x,y)=centers[i]
            val points=listOf(V(x-.24,y-.20,0.0),V(x+.24,y-.20,0.0),V(x,y+.24,0.0))
            bytes.put(vectors(points))
            views.put(obj("buffer" to 0,"byteOffset" to i*36,"byteLength" to 36,"target" to 34962))
            access.put(obj("bufferView" to i,"componentType" to 5126,"count" to 3,"type" to "VEC3",
                "min" to arr(x-.24,y-.20,0.0),"max" to arr(x+.24,y+.24,0.0)))
            mats.put(obj("doubleSided" to true,"pbrMetallicRoughness" to obj("baseColorFactor" to JSONArray(color.toList()),
                "metallicFactor" to 0,"roughnessFactor" to 1),"extensions" to obj("KHR_materials_unlit" to JSONObject())))
            meshes.put(obj("primitives" to arr(obj("attributes" to obj("POSITION" to i),"material" to i,"mode" to 4))))
            nodes.put(obj("name" to if(i==0)"a-body" else "a-probe-"+i,"mesh" to i))
        }
        val doc=obj("asset" to obj("version" to "2.0"),"scene" to 0,
            "scenes" to arr(obj("nodes" to arr(0,1,2,3,4))),"nodes" to nodes,"meshes" to meshes,
            "materials" to mats,"accessors" to access,"bufferViews" to views,
            "buffers" to arr(obj("byteLength" to bytes.capacity())),"extensionsUsed" to arr("KHR_materials_unlit"))
        return encode(doc,bytes.array())
    }
    private fun encode(doc:JSONObject,bin:ByteArray):ByteBuffer {
        val json=doc.toString().replace("\\/","/").toByteArray(Charsets.UTF_8)
        val padded=(json.size+3)/4*4
        val total=12+8+padded+8+bin.size
        return ByteBuffer.allocateDirect(total).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x46546c67);putInt(2);putInt(total)
            putInt(padded);putInt(0x4e4f534a);put(json);repeat(padded-json.size){put(32.toByte())}
            putInt(bin.size);putInt(0x004e4942);put(bin);flip()
        }
    }
    fun create(parts:List<Part>,includeComparison:Boolean=true):ByteBuffer {
        val bytes=ByteArrayOutputStream()
        val views=JSONArray(); val access=JSONArray(); val meshes=JSONArray(); val nodes=JSONArray()
        fun accessor(data:ByteArray,count:Int,type:String,component:Int,target:Int?=null,bounds:List<V>?=null):Int {
            while(bytes.size()%4!=0) bytes.write(0)
            val off=bytes.size();bytes.write(data)
            val view=obj("buffer" to 0,"byteOffset" to off,"byteLength" to data.size)
            if(target!=null)view.put("target",target)
            val v=views.length();views.put(view)
            val a=obj("bufferView" to v,"componentType" to component,"count" to count,"type" to type)
            if(bounds!=null) {
                a.put("min",arr(bounds.minOf{it.x},bounds.minOf{it.y},bounds.minOf{it.z}))
                a.put("max",arr(bounds.maxOf{it.x},bounds.maxOf{it.y},bounds.maxOf{it.z}))
            }
            val i=access.length();access.put(a);return i
        }
        val images=JSONArray()
        fun image(bytes0:ByteArray):Int {
            while(bytes.size()%4!=0)bytes.write(0)
            val offset=bytes.size();bytes.write(bytes0)
            val i=views.length()
            views.put(obj("buffer" to 0,"byteOffset" to offset,"byteLength" to bytes0.size))
            val id=images.length();images.put(obj("bufferView" to i,"mimeType" to "image/png"))
            return id
        }
        val textures=arr(obj("sampler" to 0,"source" to image(WeaveTexture.color())),
            obj("sampler" to 0,"source" to image(WeaveTexture.normal())),
            obj("sampler" to 0,"source" to image(WeaveTexture.velvetColor())),
            obj("sampler" to 0,"source" to image(WeaveTexture.velvetNormal())))
        val primary=JSONArray();val secondary=JSONArray()
        nodes.put(obj("name" to "primary","children" to primary))
        if(includeComparison)nodes.put(obj("name" to "comparison","children" to secondary))
        val mats=JSONArray()
        SurfaceColor.entries.forEach { c->
            val o=obj("name" to c.name,"doubleSided" to true,"pbrMetallicRoughness" to obj(
                "baseColorFactor" to JSONArray(c.rgba.toList()),"metallicFactor" to c.metallic,"roughnessFactor" to c.rough))
            if(c==SurfaceColor.LINEN) {
                o.getJSONObject("pbrMetallicRoughness").put("baseColorTexture",obj("index" to 0))
                o.put("normalTexture",obj("index" to 1,"scale" to .42))
            }
            if(c==SurfaceColor.VELVET) {
                o.getJSONObject("pbrMetallicRoughness").put("baseColorTexture",obj("index" to 2))
                o.put("normalTexture",obj("index" to 3,"scale" to .24))
            }
            if(c.unlit)o.put("extensions",obj("KHR_materials_unlit" to JSONObject()))
            mats.put(o)
        }
        parts.forEach { p->
            val m=p.mesh
            val pos=accessor(vectors(m.p),m.p.size,"VEC3",5126,34962,m.p)
            val ns=m.n.map { if(it.norm()<.5) V(0.0,1.0,0.0) else it.unit() }
            val normal=accessor(vectors(ns),ns.size,"VEC3",5126,34962)
            val idx=ByteBuffer.allocate(m.indices.size*4).order(ByteOrder.LITTLE_ENDIAN).apply{m.indices.forEach{putInt(it)}}.array()
            val ia=accessor(idx,m.indices.size,"SCALAR",5125,34963)
            val attributes=obj("POSITION" to pos,"NORMAL" to normal)
            if(p.color==SurfaceColor.LINEN || p.color==SurfaceColor.VELVET) {
                val uv=ByteBuffer.allocate(m.p.size*8).order(ByteOrder.LITTLE_ENDIAN)
                m.p.forEachIndexed{i,v->
                    if(p.color==SurfaceColor.VELVET) {
                        val columns=if(p.name=="garment-body")97 else 49
                        uv.putFloat((i%columns).toFloat()/(columns-1)*12f)
                        uv.putFloat((i/columns).toFloat()/(if(columns==97)70 else 52)*10f)
                    } else if(p.name=="body") {
                        uv.putFloat((i%97)/96f*14f);uv.putFloat((i/97)/104f*18f)
                    } else {
                        uv.putFloat((v.x*16).toFloat());uv.putFloat((v.z*16).toFloat())
                    }
                }
                attributes.put("TEXCOORD_0",accessor(uv.array(),m.p.size,"VEC2",5126,34962))
            }
            val prim=obj("attributes" to attributes,"indices" to ia,"material" to p.color.ordinal,"mode" to 4)
            val mesh=obj("name" to p.name,"primitives" to arr(prim))
            if(p.morphs.isNotEmpty()){
                val targets=JSONArray()
                p.morphs.forEach { t->
                    require(t.p.size==m.p.size && t.indices.contentEquals(m.indices))
                    val delta=t.p.indices.map { t.p[it]-m.p[it] }
                    val ai=accessor(vectors(delta),delta.size,"VEC3",5126,34962,delta)
                    val dn=t.n.indices.map { t.n[it]-m.n[it] }
                    val ni=accessor(vectors(dn),dn.size,"VEC3",5126,34962)
                    targets.put(obj("POSITION" to ai,"NORMAL" to ni))
                }
                prim.put("targets",targets);mesh.put("weights",JSONArray(List(p.morphs.size){0.0}))
            }
            val mi=meshes.length();meshes.put(mesh)
            fun node(name:String,children:JSONArray) {
                children.put(nodes.length());nodes.put(obj("name" to name,"mesh" to mi))
            }
            node("a-"+p.name,primary)
            if(includeComparison&&!p.name.startsWith("garment-")&&!p.name.startsWith("panel-")&&!p.name.startsWith("selected-")&&!p.name.startsWith("pin-")&&!p.name.startsWith("corner-")&&!p.name.startsWith("badge-")&&!p.name.startsWith("equal-")) node("b-"+p.name,secondary)
        }
        if(includeComparison && secondary.length()==0)nodes.getJSONObject(1).remove("children")
        // Set explicitly after children were filled (org.json holds references).
        while(bytes.size()%4!=0) bytes.write(0)
        val bin=bytes.toByteArray()
        val doc=obj("asset" to obj("version" to "2.0","generator" to "Mersel native geometry"),
            "scene" to 0,"scenes" to arr(obj("nodes" to if(includeComparison)arr(0,1) else arr(0))),"nodes" to nodes,"meshes" to meshes,
            "materials" to mats,"accessors" to access,"bufferViews" to views,"buffers" to arr(obj("byteLength" to bin.size)),
            "images" to images,"textures" to textures,"samplers" to arr(obj("wrapS" to 10497,"wrapT" to 10497,"magFilter" to 9729,"minFilter" to 9987)),
            "extensionsUsed" to arr("KHR_materials_unlit"))
        // Android org.json escapes forward slashes; the encoder normalizes MIME strings.
        return encode(doc,bin)
    }
}
