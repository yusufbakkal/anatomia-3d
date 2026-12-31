package com.anatomi.app.engine

import android.util.Log
import com.anatomi.app.ui.anatomy.RenderQualityProfile
import com.anatomi.app.ui.anatomy.StudioBackgroundTheme
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.View
import com.google.android.filament.utils.KTX1Loader
import java.nio.ByteBuffer

class RenderQualityController(
    private val engine: Engine,
    private val view: View,
    private val scene: Scene
) {
    private var colorGrading: ColorGrading? = null
    private var currentSkybox: Skybox? = null
    private var currentIndirectLight: IndirectLight? = null
    private var studioSkyboxBytes: ByteBuffer? = null

    fun initProgrammaticFallbackIbl() {
        if (currentIndirectLight != null) return
        val shBands = floatArrayOf(
            0.36f, 0.38f, 0.42f,
            0.04f, 0.05f, 0.06f,
            0.18f, 0.19f, 0.21f,
            0.02f, 0.02f, 0.03f,
            0.01f, 0.01f, 0.01f,
            0.03f, 0.03f, 0.04f,
            -0.02f, -0.02f, -0.01f,
            0.02f, 0.02f, 0.02f,
            0.03f, 0.02f, 0.02f
        )
        val ibl = IndirectLight.Builder()
            .irradiance(3, shBands)
            .intensity(32_000f)
            .build(engine)
        scene.indirectLight = ibl
        currentIndirectLight = ibl
    }

    fun loadKtxStudioEnvironment(iblBuf: ByteBuffer?, skyboxBuf: ByteBuffer?) {
        if (iblBuf != null) {
            runCatching {
                val ktxIbl = KTX1Loader.createIndirectLight(engine, iblBuf).apply {
                    intensity = 34_000f
                }
                val prev = currentIndirectLight
                scene.indirectLight = ktxIbl
                currentIndirectLight = ktxIbl
                if (prev != null) runCatching { engine.destroyIndirectLight(prev) }
                Log.i("RenderQuality", "Loaded environments/studio_ibl.ktx")
            }.onFailure {
                Log.w("RenderQuality", "Failed to load studio_ibl.ktx, keeping SH fallback", it)
                initProgrammaticFallbackIbl()
            }
        } else {
            initProgrammaticFallbackIbl()
        }
        studioSkyboxBytes = skyboxBuf
    }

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
        val next: Skybox = if (theme == StudioBackgroundTheme.STUDIO_DARK && studioSkyboxBytes != null) {
            runCatching {
                val dup = studioSkyboxBytes!!.duplicate().apply { rewind() }
                KTX1Loader.createSkybox(engine, dup)
            }.getOrElse {
                val rgb = theme.linearRgb
                Skybox.Builder().color(rgb[0], rgb[1], rgb[2], 1.0f).build(engine)
            }
        } else {
            val rgb = theme.linearRgb
            Skybox.Builder().color(rgb[0], rgb[1], rgb[2], 1.0f).build(engine)
        }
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
        currentIndirectLight?.let { runCatching { engine.destroyIndirectLight(it) } }
        currentIndirectLight = null
    }
}
