package com.anatomi.app.ui.anatomy

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import com.anatomi.app.data.local.entity.LandmarkPinDto
import com.anatomi.app.engine.AnatomySceneController
import io.github.sceneview.Scene
import io.github.sceneview.SceneView
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberEnvironmentLoader
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberOnGestureListener
import io.github.sceneview.rememberRenderer
import io.github.sceneview.rememberScene
import io.github.sceneview.rememberView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ScreenCaptureManager {
    fun captureSceneView(
        context: Context,
        surfaceView: SurfaceView?,
        saveToGallery: Boolean,
        onCaptured: (String?) -> Unit
    ) {
        if (surfaceView == null || surfaceView.width <= 0 || surfaceView.height <= 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            onCaptured(null)
            return
        }
        val bitmap = Bitmap.createBitmap(surfaceView.width, surfaceView.height, Bitmap.Config.ARGB_8888)
        runCatching {
            PixelCopy.request(
                surfaceView,
                bitmap,
                { result ->
                    if (result != PixelCopy.SUCCESS) {
                        bitmap.recycle()
                        onCaptured(null)
                        return@request
                    }
                    val savedPath = saveBitmap(context, bitmap, saveToGallery)
                    bitmap.recycle()
                    onCaptured(savedPath)
                },
                Handler(Looper.getMainLooper())
            )
        }.onFailure {
            bitmap.recycle()
            onCaptured(null)
        }
    }

    private fun saveBitmap(context: Context, bitmap: Bitmap, toGallery: Boolean): String? {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val name = "anatomia_3d_$ts.png"
        return runCatching {
            if (toGallery && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Anatomia3D")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
                "Pictures/Anatomia3D/$name"
            } else {
                val dir = File(context.filesDir, "thumbnails").apply { mkdirs() }
                val file = File(dir, name)
                file.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 85, out)
                }
                file.absolutePath
            }
        }.getOrNull()
    }
}

@Composable
fun Anatomy3DViewport(
    state: AnatomyUiState,
    viewModel: AnatomyViewModel,
    cameraYawState: MutableState<Float>,
    cameraPitchState: MutableState<Float>,
    clipProgressState: MutableState<Float>,
    kinesiologyProgressState: MutableState<Float>,
    projectedPinsState: MutableState<List<ProjectedPin>>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val engine = rememberEngine()
    val view = rememberView(engine)
    val scene = rememberScene(engine)
    val renderer = rememberRenderer(engine)
    val modelLoader = rememberModelLoader(engine)
    val materialLoader = rememberMaterialLoader(engine)
    val environmentLoader = rememberEnvironmentLoader(engine)
    val cameraNode = rememberCameraNode(engine)

    var sceneViewRef by remember { mutableStateOf<SceneView?>(null) }

    val controller = remember(engine, view, scene, cameraNode) {
        AnatomySceneController(
            context = context,
            engine = engine,
            view = view,
            scene = scene,
            camera = cameraNode.camera,
            assetProvider = viewModel.assetProvider
        )
    }

    // Bind non-recomposition ViewModel callbacks
    DisposableEffect(controller) {
        viewModel.onCameraPresetRequested = { preset -> controller.cameraController.applyPreset(preset) }
        viewModel.onCameraResetRequested = { controller.cameraController.reset() }
        viewModel.onCameraZoomRequested = { factor -> controller.cameraController.zoomByFactor(factor) }
        viewModel.onFocusRawMeshRequested = { raw -> controller.focusPartByRawName(viewModel.uiState.value.gender, raw) }
        viewModel.onExportCameraCsv = { controller.cameraController.exportStateCsv() }
        viewModel.onRestoreCameraCsv = { csv -> controller.cameraController.restoreStateCsv(csv) }
        viewModel.onCaptureSnapshotRequested = { callback ->
            ScreenCaptureManager.captureSceneView(context, sceneViewRef, saveToGallery = false, onCaptured = callback)
        }
        onDispose {
            viewModel.onCameraPresetRequested = null
            viewModel.onCameraResetRequested = null
            viewModel.onCameraZoomRequested = null
            viewModel.onFocusRawMeshRequested = null
            viewModel.onExportCameraCsv = null
            viewModel.onRestoreCameraCsv = null
            viewModel.onCaptureSnapshotRequested = null
            controller.destroy()
        }
    }

    // Load compiled .filamat shaders & .ktx studio IBL/skybox once
    LaunchedEffect(controller) {
        controller.initOptionalCompiledShaders()
        controller.qualityController.applyBackground(state.backgroundTheme)
    }

    // Apply quality & background theme updates
    LaunchedEffect(state.qualityProfile) {
        controller.qualityController.applyProfile(state.qualityProfile)
    }
    LaunchedEffect(state.backgroundTheme) {
        controller.qualityController.applyBackground(state.backgroundTheme)
    }
    LaunchedEffect(state.isOrthographic) {
        controller.cameraController.setOrthographic(state.isOrthographic)
    }

    // Lazy-load only active systems (opens with skeleton first for fast startup)
    var loadedRevision by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.gender, state.activeSystemIds, state.qualityProfile) {
        val needed = state.activeSystemIds.ifEmpty { setOf("skeleton") }
        val targetLod = if (state.qualityProfile.useHighDetailLod) {
            com.anatomi.app.engine.ModelLod.LOD0
        } else {
            com.anatomi.app.engine.ModelLod.LOD1
        }
        for (sysId in needed) {
            val layer = AnatomyCatalog12.byId(sysId)
            viewModel.setLoadingState("${layer.labelTr} yükleniyor…")
            runCatching {
                controller.ensureSystemLoaded(state.gender, sysId, targetLod)
            }.onFailure { err ->
                viewModel.setErrorState(err.localizedMessage ?: "Model yükleme hatası")
            }
        }
        viewModel.setLoadingState(null)
        loadedRevision += 1f
    }

    // Bind joint kinesiology config
    LaunchedEffect(state.activeJointConfig, state.gender, loadedRevision) {
        controller.bindKinesiologyJoint(state.gender, state.activeJointConfig)
    }
    LaunchedEffect(state.kinesiologyPlaying, state.kinesiologyLoop, state.kinesiologySpeed) {
        controller.kinesiologyPlaying = state.kinesiologyPlaying
        controller.kinesiologyLoop = state.kinesiologyLoop
        controller.kinesiologySpeed = state.kinesiologySpeed
    }
    LaunchedEffect(kinesiologyProgressState.value) {
        if (!state.kinesiologyPlaying) {
            controller.kinesiologyProgress01 = kinesiologyProgressState.value
            controller.kinesiologyController.applyProgress(kinesiologyProgressState.value)
        }
    }

    // Sync clipping state & apply visibility/material swaps
    LaunchedEffect(
        loadedRevision,
        state.gender,
        state.activeSystemIds,
        state.activeRegionId,
        state.depthLayerLevel,
        state.selectedParts,
        state.hiddenMeshNames,
        state.fadedMeshNames,
        state.isolatedMeshName,
        state.fadeOthers,
        state.kinesiologyXRayMuscles,
        state.clipAxis,
        state.clipInverted,
        clipProgressState.value
    ) {
        controller.clipAxis = state.clipAxis
        controller.clipInverted = state.clipInverted
        controller.clipProgress01 = clipProgressState.value
        controller.applySceneVisibilityAndMaterials(
            gender = state.gender,
            activeSystemIds = state.activeSystemIds,
            activeRegionId = state.activeRegionId,
            depthLayerLevel = state.depthLayerLevel,
            selectedRawNames = state.selectedParts.map { it.rawMeshName }.toSet(),
            hiddenMeshNames = state.hiddenMeshNames,
            fadedMeshNames = state.fadedMeshNames,
            isolatedMeshName = state.isolatedMeshName,
            fadeOthers = state.fadeOthers,
            kinesiologyXRayMuscles = state.kinesiologyXRayMuscles
        )
    }

    val activePins: List<LandmarkPinDto> = remember(state.selectedParts, state.showPins, state.showBoneAttachments) {
        if (!state.showPins && !state.showBoneAttachments) emptyList()
        else {
            val all = state.selectedParts.flatMap { it.landmarkPins }
            if (state.showBoneAttachments && !state.showPins) {
                controller.boneAttachmentController.filterAttachmentPins(all, true)
            } else {
                all
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { sz ->
                controller.cameraController.setViewportSize(sz.width, sz.height)
            }
    ) {
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            view = view,
            scene = scene,
            renderer = renderer,
            modelLoader = modelLoader,
            materialLoader = materialLoader,
            environmentLoader = environmentLoader,
            cameraNode = cameraNode,
            cameraManipulator = null,
            isOpaque = true,
            onGestureListener = rememberOnGestureListener(
                onSingleTapConfirmed = { motionEvent, _ ->
                    if (!state.annotationMode) {
                        controller.pickingManager.pickAt(motionEvent.x, motionEvent.y) { entityId ->
                            val part = controller.findPartByEntity(entityId)
                            if (part != null) {
                                viewModel.onMeshPicked(part.rawName, part.legacyGlbSystem, part.modernSystemId)
                            } else {
                                viewModel.clearSelection()
                            }
                        }
                    }
                },
                onDoubleTap = { motionEvent, _ ->
                    if (!state.annotationMode) {
                        controller.pickingManager.pickAt(motionEvent.x, motionEvent.y) { entityId ->
                            val part = controller.findPartByEntity(entityId)
                            if (part != null) {
                                controller.cameraController.focusTarget(
                                    part.worldCenterX,
                                    part.worldCenterY,
                                    part.worldCenterZ,
                                    1.2f
                                )
                                viewModel.onMeshPicked(part.rawName, part.legacyGlbSystem, part.modernSystemId)
                            } else {
                                controller.cameraController.reset()
                            }
                        }
                    }
                },
                onScroll = { _, e2, _, distance ->
                    if (!state.annotationMode) {
                        if (e2.pointerCount >= 2) {
                            controller.cameraController.panBy(-distance.x, -distance.y)
                        } else {
                            controller.cameraController.orbitBy(-distance.x, -distance.y)
                        }
                    }
                },
                onScale = { detector, _, _ ->
                    if (!state.annotationMode) {
                        val factor = detector.scaleFactor.coerceIn(0.8f, 1.25f)
                        controller.cameraController.zoomByFactor(1f / factor)
                    }
                }
            ),
            onViewCreated = { sceneViewRef = this },
            onFrame = { frameTimeNanos ->
                controller.onFrame(frameTimeNanos)
                cameraYawState.value = controller.cameraController.yawRad
                cameraPitchState.value = controller.cameraController.pitchRad
                if (controller.kinesiologyPlaying) {
                    kinesiologyProgressState.value = controller.kinesiologyProgress01
                }
                if (activePins.isNotEmpty()) {
                    projectedPinsState.value = controller.projectPins(state.gender, activePins)
                } else if (projectedPinsState.value.isNotEmpty()) {
                    projectedPinsState.value = emptyList()
                }
            }
        )
    }
}
