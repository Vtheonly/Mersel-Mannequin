package com.mersel.mannequin

import android.os.Build
import android.os.Bundle
import java.io.Serializable

internal data class StudioSession(
    val state:StudioState,val undo:ArrayList<StudioState>,val redo:ArrayList<StudioState>,
    val toolsExpanded:Boolean,val presentation:Boolean,val camera:DoubleArray?
):Serializable

internal fun readStudioSession(bundle:Bundle?):StudioSession? {
    if(bundle==null)return null
    return if(Build.VERSION.SDK_INT>=33)bundle.getSerializable("studio-session",StudioSession::class.java)
    else {
        @Suppress("DEPRECATION")
        bundle.getSerializable("studio-session") as? StudioSession
    }
}
