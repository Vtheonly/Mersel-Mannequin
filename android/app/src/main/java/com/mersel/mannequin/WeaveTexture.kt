package com.mersel.mannequin

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.CRC32
import java.util.zip.DeflaterOutputStream
import kotlin.math.*

/** Deterministic, tiling woven linen texture, generated without Android-only APIs. */
object WeaveTexture {
    private const val SIZE=128
    private const val CELLS=8
    private fun relief(x:Double,y:Double):Double {
        val u=x*CELLS/SIZE;val v=y*CELLS/SIZE
        val parity=(floor(u).toInt()+floor(v).toInt()) and 1
        val warp=cos(2*PI*u)
        val weft=cos(2*PI*v)
        return if(parity==0) .68*warp+.32*weft else .32*warp+.68*weft
    }
    private fun png(pixel:(Int,Int)->IntArray):ByteArray {
        val out=ByteArrayOutputStream();val d=DataOutputStream(out)
        d.write(byteArrayOf(137.toByte(),80,78,71,13,10,26,10))
        fun chunk(name:String,bytes:ByteArray) {
            val type=name.toByteArray(Charsets.US_ASCII)
            d.writeInt(bytes.size);d.write(type);d.write(bytes)
            val crc=CRC32();crc.update(type);crc.update(bytes);d.writeInt(crc.value.toInt())
        }
        val header=ByteArrayOutputStream()
        DataOutputStream(header).use{it.writeInt(SIZE);it.writeInt(SIZE);it.write(byteArrayOf(8,2,0,0,0))}
        chunk("IHDR",header.toByteArray())
        val compressed=ByteArrayOutputStream()
        DeflaterOutputStream(compressed).use{z->
            for(y in 0 until SIZE) {
                z.write(0)
                for(x in 0 until SIZE)pixel(x,y).forEach{z.write(it.coerceIn(0,255))}
            }
        }
        chunk("IDAT",compressed.toByteArray());chunk("IEND",byteArrayOf())
        return out.toByteArray()
    }
    // Low-amplitude, seamless pile variation; not a photographed textile.
    private fun pile(x:Double,y:Double):Double {
        val a=2*PI*x/SIZE;val b=2*PI*y/SIZE
        return .50*sin(27*a+13*b)+.30*cos(19*a-31*b)+.20*sin(43*a+37*b)
    }
    fun velvetColor()=png{x,y->
        val v=(229+17*pile(x+.5,y+.5)).roundToInt()
        intArrayOf(v,v,v)
    }
    fun velvetNormal()=png{x,y->
        val dx=pile(x+1.0,y+.5)-pile(x-1.0,y+.5)
        val dy=pile(x+.5,y+1.0)-pile(x+.5,y-1.0)
        val n=V(-.08*dx,-.08*dy,1.0).unit()
        intArrayOf(((n.x*.5+.5)*255).roundToInt(),((n.y*.5+.5)*255).roundToInt(),((n.z*.5+.5)*255).roundToInt())
    }
    fun color()=png{x,y->
        val v=(237+10*relief(x+.5,y+.5)).roundToInt()
        intArrayOf(v,(v*.985).roundToInt(),(v*.96).roundToInt())
    }
    fun normal()=png{x,y->
        val a=relief(x+1.0,y+.5)-relief(x-1.0,y+.5)
        val b=relief(x+.5,y+1.0)-relief(x+.5,y-1.0)
        val n=V(-.19*a,-.19*b,1.0).unit()
        intArrayOf(((n.x*.5+.5)*255).roundToInt(),((n.y*.5+.5)*255).roundToInt(),((n.z*.5+.5)*255).roundToInt())
    }
}
