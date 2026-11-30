package com.mersel.mannequin

import com.google.android.filament.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Shared unlit dynamic geometry for construction lines and paper panels. */
internal class DynamicBand(
    private val engine:Engine, private val rm:RenderableManager, private val instance:Int, mesh:Mesh
) {
    private val vertices=VertexBuffer.Builder().vertexCount(mesh.p.size).bufferCount(1)
        .attribute(VertexBuffer.VertexAttribute.POSITION,0,VertexBuffer.AttributeType.FLOAT3,0,60)
        .attribute(VertexBuffer.VertexAttribute.TANGENTS,0,VertexBuffer.AttributeType.FLOAT4,12,60)
        .attribute(VertexBuffer.VertexAttribute.COLOR,0,VertexBuffer.AttributeType.FLOAT4,28,60)
        .attribute(VertexBuffer.VertexAttribute.UV0,0,VertexBuffer.AttributeType.FLOAT2,44,60)
        .attribute(VertexBuffer.VertexAttribute.UV1,0,VertexBuffer.AttributeType.FLOAT2,52,60)
        .build(engine)
    private val indices=IndexBuffer.Builder().indexCount(mesh.indices.size)
        .bufferType(IndexBuffer.Builder.IndexType.USHORT).build(engine)
    private val vertexCount=mesh.p.size
    var state:BandState?=null
        private set
    init {
        require(mesh.p.size<=65536){"Dynamic geometry exceeds 16-bit index range"}
        val data=ByteBuffer.allocateDirect(mesh.indices.size*2).order(ByteOrder.nativeOrder())
        mesh.indices.forEach{data.putShort(it.toShort())};data.flip()
        indices.setBuffer(engine,data)
        rm.setGeometryAt(instance,0,RenderableManager.PrimitiveType.TRIANGLES,vertices,indices)
    }
    fun upload(mesh:Mesh,next:BandState) {
        uploadInterpolated(mesh,mesh,0.0)
        state=next
    }
    fun uploadInterpolated(a:Mesh,b:Mesh,f:Double) {
        require(a.p.size==vertexCount && b.p.size==vertexCount && f in 0.0..1.0)
        val data=ByteBuffer.allocateDirect(vertexCount*60).order(ByteOrder.nativeOrder())
        var minX=Double.POSITIVE_INFINITY;var minY=minX;var minZ=minX
        var maxX=Double.NEGATIVE_INFINITY;var maxY=maxX;var maxZ=maxX
        for(i in 0 until vertexCount) {
            val p=a.p[i].mix(b.p[i],f)
            minX=minOf(minX,p.x);minY=minOf(minY,p.y);minZ=minOf(minZ,p.z)
            maxX=maxOf(maxX,p.x);maxY=maxOf(maxY,p.y);maxZ=maxOf(maxZ,p.z)
            data.putFloat(p.x.toFloat()).putFloat(p.y.toFloat()).putFloat(p.z.toFloat())
            // Unlit, untextured band material: neutral tangent, white color, zero UVs.
            data.putFloat(0f).putFloat(0f).putFloat(0f).putFloat(1f)
            repeat(4){data.putFloat(1f)}
            repeat(4){data.putFloat(0f)}
        }
        data.flip()
        vertices.setBufferAt(engine,0,data)
        rm.setAxisAlignedBoundingBox(instance,Box(
            ((minX+maxX)/2).toFloat(),((minY+maxY)/2).toFloat(),((minZ+maxZ)/2).toFloat(),
            ((maxX-minX)/2+.001).toFloat(),((maxY-minY)/2+.001).toFloat(),((maxZ-minZ)/2+.001).toFloat()))
    }
    fun close(){
        engine.destroyVertexBuffer(vertices)
        engine.destroyIndexBuffer(indices)
    }
}
