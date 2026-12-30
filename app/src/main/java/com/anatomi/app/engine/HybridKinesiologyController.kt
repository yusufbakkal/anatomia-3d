package com.anatomi.app.engine

import android.opengl.Matrix
import com.anatomi.app.data.local.entity.JointPivotConfigDto
import com.google.android.filament.Engine
import com.google.android.filament.gltfio.FilamentAsset
import kotlin.math.PI
import kotlin.math.sin

class HybridKinesiologyController(
    private val engine: Engine
) {
    private val baseLocalTransforms = HashMap<Int, FloatArray>()
    private var activeConfig: JointPivotConfigDto? = null
    private var matchedEntities: List<Int> = emptyList()
    private var activeAsset: FilamentAsset? = null

    fun bindJoint(
        config: JointPivotConfigDto?,
        asset: FilamentAsset?,
        entityNameMap: Map<Int, String>
    ) {
        restoreAllTransforms()
        activeConfig = config
        activeAsset = asset
        if (config == null || asset == null) {
            matchedEntities = emptyList()
            return
        }
        val patterns = config.childMeshPatterns.map { Regex(it, RegexOption.IGNORE_CASE) }
        val tm = engine.transformManager
        matchedEntities = entityNameMap.entries
            .filter { (_, name) -> patterns.any { it.containsMatchIn(name) } }
            .map { it.key }
            .filter { tm.getInstance(it) != 0 }

        for (e in matchedEntities) {
            val ti = tm.getInstance(e)
            val mat = FloatArray(16)
            tm.getTransform(ti, mat)
            baseLocalTransforms[e] = mat
        }
    }

    fun applyProgress(progress01: Float) {
        val cfg = activeConfig ?: return
        val asset = activeAsset
        // Mode 1: embedded glTF Animator clip if present
        val animator = asset?.instance?.animator
        if (animator != null && animator.animationCount > 0) {
            val dur = animator.getAnimationDuration(0).coerceAtLeast(0.1f)
            animator.applyAnimation(0, progress01.coerceIn(0f, 1f) * dur)
            animator.updateBoneMatrices()
            return
        }

        // Mode 2: Procedural Pivot Motor via Filament TransformManager for static Z-Anatomy bones
        if (matchedEntities.isEmpty()) return
        val phase = 0.5f - 0.5f * kotlin.math.cos(progress01 * 2.0 * PI).toFloat()
        val angleDeg = cfg.minAngleDeg + (cfg.maxAngleDeg - cfg.minAngleDeg) * phase

        val pivotToOrigin = FloatArray(16)
        val rotMat = FloatArray(16)
        val originToPivot = FloatArray(16)
        val temp1 = FloatArray(16)
        val deltaMat = FloatArray(16)
        val finalMat = FloatArray(16)

        Matrix.setIdentityM(pivotToOrigin, 0)
        Matrix.translateM(pivotToOrigin, 0, -cfg.pivotX, -cfg.pivotY, -cfg.pivotZ)

        Matrix.setRotateM(rotMat, 0, angleDeg, cfg.axisX, cfg.axisY, cfg.axisZ)

        Matrix.setIdentityM(originToPivot, 0)
        Matrix.translateM(originToPivot, 0, cfg.pivotX, cfg.pivotY, cfg.pivotZ)

        Matrix.multiplyMM(temp1, 0, rotMat, 0, pivotToOrigin, 0)
        Matrix.multiplyMM(deltaMat, 0, originToPivot, 0, temp1, 0)

        val tm = engine.transformManager
        tm.openLocalTransformTransaction()
        try {
            for (entity in matchedEntities) {
                val base = baseLocalTransforms[entity] ?: continue
                val ti = tm.getInstance(entity)
                if (ti == 0) continue
                Matrix.multiplyMM(finalMat, 0, deltaMat, 0, base, 0)
                tm.setTransform(ti, finalMat)
            }
        } finally {
            tm.commitLocalTransformTransaction()
        }
    }

    fun restoreAllTransforms() {
        if (baseLocalTransforms.isEmpty()) return
        val tm = engine.transformManager
        tm.openLocalTransformTransaction()
        try {
            for ((entity, mat) in baseLocalTransforms) {
                val ti = tm.getInstance(entity)
                if (ti != 0) tm.setTransform(ti, mat)
            }
        } finally {
            tm.commitLocalTransformTransaction()
        }
        baseLocalTransforms.clear()
        matchedEntities = emptyList()
    }
}
