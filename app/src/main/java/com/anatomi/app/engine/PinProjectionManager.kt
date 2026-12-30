package com.anatomi.app.engine

import android.opengl.Matrix
import com.anatomi.app.data.local.entity.LandmarkPinDto
import com.anatomi.app.ui.anatomy.ProjectedPin
import com.google.android.filament.Camera
import com.google.android.filament.View
import kotlin.math.abs

class PinProjectionManager {
    private val viewMat = FloatArray(16)
    private val projMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val viewMatD = DoubleArray(16)
    private val projMatD = DoubleArray(16)
    private val worldVec = FloatArray(4)
    private val clipVec = FloatArray(4)

    fun projectPins(
        pins: List<LandmarkPinDto>,
        bodyScale: Float,
        bodyOffsetY: Float,
        camera: Camera,
        view: View
    ): List<ProjectedPin> {
        val vp = view.viewport
        if (pins.isEmpty() || vp.width <= 0 || vp.height <= 0) return emptyList()

        camera.getViewMatrix(viewMatD)
        camera.getProjectionMatrix(projMatD)
        for (i in 0 until 16) {
            viewMat[i] = viewMatD[i].toFloat()
            projMat[i] = projMatD[i].toFloat()
        }
        Matrix.multiplyMM(vpMat, 0, projMat, 0, viewMat, 0)

        val placed = ArrayList<ProjectedPin>(pins.size)
        for (pin in pins) {
            worldVec[0] = pin.x * bodyScale
            worldVec[1] = pin.y * bodyScale + bodyOffsetY
            worldVec[2] = pin.z * bodyScale
            worldVec[3] = 1f
            Matrix.multiplyMV(clipVec, 0, vpMat, 0, worldVec, 0)
            val w = clipVec[3]
            if (w <= 0.01f) continue
            val ndcX = clipVec[0] / w
            val ndcY = clipVec[1] / w
            val ndcZ = clipVec[2] / w
            if (ndcX < -1.05f || ndcX > 1.05f || ndcY < -1.05f || ndcY > 1.05f || ndcZ < -1f || ndcZ > 1f) continue

            val sx = (ndcX * 0.5f + 0.5f) * vp.width
            val sy = (1f - (ndcY * 0.5f + 0.5f)) * vp.height
            val overlaps = placed.any { abs(it.screenX - sx) < 64f && abs(it.screenY - sy) < 34f }
            placed.add(
                ProjectedPin(
                    id = pin.id,
                    label = pin.label,
                    kind = pin.kind,
                    screenX = sx,
                    screenY = sy,
                    visible = !overlaps
                )
            )
        }
        return placed
    }
}

class BoneAttachmentLayerController {
    fun filterAttachmentPins(allPins: List<LandmarkPinDto>, showAttachments: Boolean): List<LandmarkPinDto> {
        if (!showAttachments) return emptyList()
        return allPins.filter { it.kind == "origin" || it.kind == "insertion" }
    }
}
