package com.mersel.mannequin

import com.google.android.filament.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Exact position updates for unlit balance-line tubes, retaining original pickable entities. */
internal class DynamicBand(
    private val engine:Engine, rm:RenderableManager, instance:Int, mesh:Mesh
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
    var state:BandState?=null
        private set
    init {
        val data=ByteBuffer.allocateDirect(mesh.indices.size*2).order(ByteOrder.nativeOrder())
        mesh.indices.forEach{data.putShort(it.toShort())};data.flip()
        indices.setBuffer(engine,data)
        rm.setGeometryAt(instance,0,RenderableManager.PrimitiveType.TRIANGLES,vertices,indices)
        rm.setAxisAlignedBoundingBox(instance,Box(0f,0f,0f,1f,1f,1f))
    }
    fun upload(mesh:Mesh,next:BandState) {
        val data=ByteBuffer.allocateDirect(mesh.p.size*60).order(ByteOrder.nativeOrder())
        mesh.p.forEach{p->
            data.putFloat(p.x.toFloat()).putFloat(p.y.toFloat()).putFloat(p.z.toFloat())
            // Unlit, untextured band material: neutral tangent, white color, zero UVs.
            data.putFloat(0f).putFloat(0f).putFloat(0f).putFloat(1f)
            repeat(4){data.putFloat(1f)}
            repeat(4){data.putFloat(0f)}
        }
        data.flip()
        vertices.setBufferAt(engine,0,data)
        state=next
    }
    fun close(){
        engine.destroyVertexBuffer(vertices)
        engine.destroyIndexBuffer(indices)
    }
}
