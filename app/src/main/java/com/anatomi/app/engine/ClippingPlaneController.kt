package com.anatomi.app.engine

import com.anatomi.app.ui.anatomy.ClippingAxis

data class ClipPlaneEquation(
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val d: Float,
    val enabled: Boolean
)

class ClippingPlaneController {
    fun computePlane(axis: ClippingAxis, progress01: Float, inverted: Boolean): ClipPlaneEquation {
        if (axis == ClippingAxis.NONE) {
            return ClipPlaneEquation(0f, 0f, 0f, 0f, enabled = false)
        }
        val sign = if (inverted) -1f else 1f
        val worldCoord = when (axis) {
            ClippingAxis.AXIAL -> -1.18f + progress01.coerceIn(0f, 1f) * 2.36f
            ClippingAxis.SAGITTAL -> -0.58f + progress01.coerceIn(0f, 1f) * 1.16f
            ClippingAxis.CORONAL -> -0.35f + progress01.coerceIn(0f, 1f) * 0.70f
            ClippingAxis.NONE -> 0f
        }
        return when (axis) {
            ClippingAxis.AXIAL -> ClipPlaneEquation(0f, -sign, 0f, -sign * worldCoord, true)
            ClippingAxis.SAGITTAL -> ClipPlaneEquation(-sign, 0f, 0f, -sign * worldCoord, true)
            ClippingAxis.CORONAL -> ClipPlaneEquation(0f, 0f, -sign, -sign * worldCoord, true)
            ClippingAxis.NONE -> ClipPlaneEquation(0f, 0f, 0f, 0f, false)
        }
    }

    fun isWorldPointClipped(x: Float, y: Float, z: Float, eq: ClipPlaneEquation): Boolean {
        if (!eq.enabled) return false
        return (x * eq.nx + y * eq.ny + z * eq.nz - eq.d) < 0f
    }
}
