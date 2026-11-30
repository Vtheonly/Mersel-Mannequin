package com.mersel.mannequin

import kotlin.math.abs

/** Rigid change of pose for a pin whose meshes were authored in world coordinates. */
internal class PinPose private constructor(
    private val origin:V, private val target:V, private val from:List<V>, private val to:List<V>
) {
    private fun rotate(v:V)=to[0]*from[0].dot(v)+to[1]*from[1].dot(v)+to[2]*from[2].dot(v)
    fun map(v:V)=target+rotate(v-origin)
    fun matrix():FloatArray {
        val x=rotate(V(1.0,0.0,0.0));val y=rotate(V(0.0,1.0,0.0));val z=rotate(V(0.0,0.0,1.0))
        val p=target-rotate(origin)
        return floatArrayOf(x.x.toFloat(),x.y.toFloat(),x.z.toFloat(),0f,
            y.x.toFloat(),y.y.toFloat(),y.z.toFloat(),0f,
            z.x.toFloat(),z.y.toFloat(),z.z.toFloat(),0f,
            p.x.toFloat(),p.y.toFloat(),p.z.toFloat(),1f)
    }
    companion object {
        private fun basis(y:Double,t:Double):List<V> {
            val (tip,head)=Form.pin(y,t)
            val axis=(head-tip).unit()
            val ref=if(abs(axis.y)<.9)V(0.0,1.0,0.0) else V(1.0,0.0,0.0)
            val across=axis.cross(ref).unit()
            return listOf(axis,across,axis.cross(across).unit())
        }
        fun between(y0:Double,t0:Double,y1:Double,t1:Double)=PinPose(
            Form.point(y0,t0),Form.point(y1,t1),basis(y0,t0),basis(y1,t1))
    }
}
