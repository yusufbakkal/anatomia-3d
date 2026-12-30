package com.anatomi.app.engine

import android.os.Handler
import android.os.Looper
import com.google.android.filament.View

class PickingManager(
    private val view: View
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    fun pickAt(
        touchX: Float,
        touchY: Float,
        onResult: (entityId: Int) -> Unit
    ) {
        val vp = view.viewport
        if (vp.width <= 0 || vp.height <= 0) {
            onResult(0)
            return
        }
        val px = touchX.toInt().coerceIn(0, vp.width - 1)
        val py = (vp.height - touchY.toInt()).coerceIn(0, vp.height - 1)
        view.pick(px, py, mainHandler) { result ->
            onResult(result.renderable)
        }
    }
}
