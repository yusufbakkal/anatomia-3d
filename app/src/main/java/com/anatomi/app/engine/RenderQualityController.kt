package com.anatomi.app.engine

import com.anatomi.app.ui.anatomy.RenderQualityProfile
import com.anatomi.app.ui.anatomy.StudioBackgroundTheme
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.View

class RenderQualityController(
    private val engine: Engine,
    private val view: View,
    private val scene: Scene
) {
    private var colorGrading: ColorGrading? = null
    private var currentSkybox: Skybox? = null

    fun applyProfile(profile: RenderQualityProfile) {
        if (colorGrading == null) {
            colorGrading = ColorGrading.Builder()
                .toneMapping(ColorGrading.ToneMapping.ACES)
                .build(engine)
            view.colorGrading = colorGrading
        }

        view.multiSampleAntiAliasingOptions = View.MultiSampleAntiAliasingOptions().apply {
            enabled = profile.msaaSamples > 1
            sampleCount = profile.msaaSamples
        }

        view.ambientOcclusionOptions = View.AmbientOcclusionOptions().apply {
            enabled = profile.ssaoEnabled
            radius = 0.28f
            bias = 0.0005f
            intensity = 1.15f
            quality = if (profile == RenderQualityProfile.ULTRA) View.QualityLevel.HIGH else View.QualityLevel.MEDIUM
        }

        view.dynamicResolutionOptions = View.DynamicResolutionOptions().apply {
            enabled = profile != RenderQualityProfile.ULTRA
            minScale = profile.minScale
            maxScale = 1.0f
            quality = View.QualityLevel.MEDIUM
        }

        view.antiAliasing = View.AntiAliasing.FXAA
        view.dithering = View.Dithering.TEMPORAL
    }

    fun applyBackground(theme: StudioBackgroundTheme) {
        val prev = currentSkybox
        val rgb = theme.linearRgb
        val next = Skybox.Builder()
            .color(rgb[0], rgb[1], rgb[2], 1.0f)
            .build(engine)
        scene.skybox = next
        currentSkybox = next
        if (prev != null) {
            runCatching { engine.destroySkybox(prev) }
        }
    }

    fun destroy() {
        colorGrading?.let { runCatching { engine.destroyColorGrading(it) } }
        colorGrading = null
        currentSkybox?.let { runCatching { engine.destroySkybox(it) } }
        currentSkybox = null
    }
}
