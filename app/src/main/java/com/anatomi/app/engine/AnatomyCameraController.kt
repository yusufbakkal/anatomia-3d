package com.anatomi.app.engine

import com.anatomi.app.ui.anatomy.CameraPreset
import com.google.android.filament.Camera
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class AnatomyCameraController(
    private val camera: Camera
) {
    var yawRad: Float = 0f
        private set
    var pitchRad: Float = 0.06f
        private set
    var distance: Float = 3.55f
        private set
    var targetX: Float = 0f
        private set
    var targetY: Float = 0f
        private set
    var targetZ: Float = 0f
        private set

    private var goalYaw = yawRad
    private var goalPitch = pitchRad
    private var goalDistance = distance
    private var goalTargetX = targetX
    private var goalTargetY = targetY
    private var goalTargetZ = targetZ

    private var yawVel = 0f
    private var pitchVel = 0f
    private var isOrthographic = false
    private var lastAspect = 16.0 / 9.0

    fun setViewportSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        lastAspect = width.toDouble() / height.toDouble()
        applyProjection()
    }

    fun setOrthographic(ortho: Boolean) {
        isOrthographic = ortho
        applyProjection()
    }

    fun orbitBy(dx: Float, dy: Float) {
        val sens = 0.0055f
        goalYaw -= dx * sens
        goalPitch = (goalPitch + dy * sens).coerceIn(-1.42f, 1.42f)
        yawVel = -dx * sens * 0.35f
        pitchVel = dy * sens * 0.35f
    }

    fun panBy(dx: Float, dy: Float) {
        val scale = distance * 0.0014f
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)
        goalTargetX -= dx * scale * cosY
        goalTargetZ += dx * scale * sinY
        goalTargetY += dy * scale
        goalTargetX = goalTargetX.coerceIn(-1.4f, 1.4f)
        goalTargetY = goalTargetY.coerceIn(-1.5f, 1.5f)
        goalTargetZ = goalTargetZ.coerceIn(-1.4f, 1.4f)
    }

    fun zoomByFactor(factor: Float) {
        goalDistance = (goalDistance * factor).coerceIn(0.32f, 7.5f)
        if (isOrthographic) applyProjection()
    }

    fun focusTarget(x: Float, y: Float, z: Float, desiredDistance: Float = 1.45f) {
        goalTargetX = x
        goalTargetY = y
        goalTargetZ = z
        goalDistance = desiredDistance.coerceIn(0.4f, 4.5f)
        yawVel = 0f
        pitchVel = 0f
    }

    fun applyPreset(preset: CameraPreset) {
        yawVel = 0f
        pitchVel = 0f
        goalTargetX = 0f
        goalTargetY = 0f
        goalTargetZ = 0f
        goalDistance = 3.55f
        when (preset) {
            CameraPreset.ANTERIOR -> { goalYaw = 0f; goalPitch = 0.05f }
            CameraPreset.POSTERIOR -> { goalYaw = PI.toFloat(); goalPitch = 0.05f }
            CameraPreset.RIGHT_LATERAL -> { goalYaw = (PI / 2.0).toFloat(); goalPitch = 0.04f }
            CameraPreset.LEFT_LATERAL -> { goalYaw = (-PI / 2.0).toFloat(); goalPitch = 0.04f }
            CameraPreset.SUPERIOR -> { goalYaw = 0f; goalPitch = 1.38f }
            CameraPreset.INFERIOR -> { goalYaw = 0f; goalPitch = -1.38f }
        }
    }

    fun reset() {
        applyPreset(CameraPreset.ANTERIOR)
    }

    fun exportStateCsv(): String =
        "$yawRad,$pitchRad,$distance,$targetX,$targetY,$targetZ"

    fun restoreStateCsv(csv: String) {
        val parts = csv.split(",").mapNotNull { it.toFloatOrNull() }
        if (parts.size < 6) return
        goalYaw = parts[0]
        goalPitch = parts[1]
        goalDistance = parts[2].coerceIn(0.32f, 7.5f)
        goalTargetX = parts[3]
        goalTargetY = parts[4]
        goalTargetZ = parts[5]
    }

    fun stepFrame(dtSec: Float) {
        val clampedDt = dtSec.coerceIn(0.001f, 0.05f)
        // Inertial coasting decay
        if (kotlin.math.abs(yawVel) > 0.0002f || kotlin.math.abs(pitchVel) > 0.0002f) {
            goalYaw += yawVel * clampedDt * 24f
            goalPitch = (goalPitch + pitchVel * clampedDt * 24f).coerceIn(-1.42f, 1.42f)
            val damping = kotlin.math.exp(-8.5 * clampedDt).toFloat()
            yawVel *= damping
            pitchVel *= damping
        }

        val alpha = 1f - kotlin.math.exp(-14.0 * clampedDt).toFloat()
        yawRad += (goalYaw - yawRad) * alpha
        pitchRad += (goalPitch - pitchRad) * alpha
        distance += (goalDistance - distance) * alpha
        targetX += (goalTargetX - targetX) * alpha
        targetY += (goalTargetY - targetY) * alpha
        targetZ += (goalTargetZ - targetZ) * alpha

        val cosP = cos(pitchRad)
        val eyeX = targetX + distance * cosP * sin(yawRad)
        val eyeY = targetY + distance * sin(pitchRad)
        val eyeZ = targetZ + distance * cosP * cos(yawRad)

        camera.lookAt(
            eyeX.toDouble(), eyeY.toDouble(), eyeZ.toDouble(),
            targetX.toDouble(), targetY.toDouble(), targetZ.toDouble(),
            0.0, 1.0, 0.0
        )
        if (isOrthographic) applyProjection()
    }

    private fun applyProjection() {
        if (isOrthographic) {
            val halfH = (distance * 0.42).coerceIn(0.15, 4.0)
            val halfW = halfH * lastAspect
            camera.setProjection(
                Camera.Projection.ORTHO,
                -halfW, halfW, -halfH, halfH,
                0.05, 40.0
            )
        } else {
            camera.setProjection(38.0, lastAspect, 0.04, 50.0, Camera.Fov.VERTICAL)
        }
    }
}
