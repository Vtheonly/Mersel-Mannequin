package com.mersel.mannequin

import java.lang.ref.SoftReference
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** CPU geometry is immutable across activity recreation; GPU resources remain per renderer.
 * A soft cache can be reclaimed under memory pressure. Each loader gets its own buffer cursor. */
internal object StudioAsset {
    private var cached=SoftReference<ByteBuffer>(null)
    @Synchronized fun buffer():ByteBuffer {
        val source=cached.get()?:Glb.create(SceneModel.all()).also{cached=SoftReference(it)}
        return source.duplicate().order(ByteOrder.LITTLE_ENDIAN).apply{position(0)}
    }
}
