package com.anatomi.app.ui.anatomy

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt

@Composable
fun AnatomyScreen(
    viewModel: AnatomyViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    // High-frequency 60/120Hz states kept isolated from top-level AnatomyUiState
    val cameraYawState = remember { mutableFloatStateOf(0f) }
    val cameraPitchState = remember { mutableFloatStateOf(0.06f) }
    val clipProgressState = remember { mutableFloatStateOf(0.5f) }
    val kinesiologyProgressState = remember { mutableFloatStateOf(0.25f) }
    val projectedPinsState = remember { mutableStateOf<List<ProjectedPin>>(emptyList()) }

    val hasLocalOverlay = state.showLayersDrawer ||
        state.showKinesiologyPanel ||
        state.showClippingPanel ||
        state.annotationMode ||
        state.searchQuery.isNotBlank()

    BackHandler(enabled = hasLocalOverlay) {
        when {
            state.annotationMode -> viewModel.toggleAnnotationMode()
            state.showLayersDrawer -> viewModel.setShowLayersDrawer(false)
            state.showKinesiologyPanel -> viewModel.setShowKinesiologyPanel(false)
            state.showClippingPanel -> viewModel.setShowClippingPanel(false)
            state.searchQuery.isNotBlank() -> viewModel.updateSearchQuery("")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(state.backgroundTheme.uiBg)
    ) {
        // 1. Native Filament 3D Stage (fills 100% of screen; ≥85% unobstructed)
        Anatomy3DViewport(
            state = state,
            viewModel = viewModel,
            cameraYawState = cameraYawState,
            cameraPitchState = cameraPitchState,
            clipProgressState = clipProgressState,
            kinesiologyProgressState = kinesiologyProgressState,
            projectedPinsState = projectedPinsState,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Projected 3D->2D Landmark & Bone Attachment Pins (Origo=Red, Insertio=Blue, Landmark=Gold)
        if (projectedPinsState.value.isNotEmpty()) {
            Box(modifier = Modifier.fillMaxSize()) {
                projectedPinsState.value.filter { it.visible }.forEach { pin ->
                    val pinColor = when (pin.kind) {
                        "origin" -> Color(0xFFEF4444)
                        "insertion" -> Color(0xFF3B82F6)
                        else -> HudGold
                    }
                    Surface(
                        modifier = Modifier.offset {
                            IntOffset(pin.screenX.roundToInt() - 40, pin.screenY.roundToInt() - 18)
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = HudBg,
                        border = BorderStroke(1.dp, pinColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(pinColor))
                            Spacer(Modifier.width(4.dp))
                            Text(pin.label, color = Color.White, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 3. Annotation Canvas Mode (locks 3D camera while drawing)
        if (state.annotationMode) {
            AnnotationCanvasOverlay(
                tool = state.annotationTool,
                colorHex = state.annotationColorHex,
                strokeWidth = state.annotationStrokeWidth,
                onSelectTool = viewModel::setAnnotationTool,
                onSelectColor = viewModel::setAnnotationColor,
                onExit = viewModel::toggleAnnotationMode
            )
        } else {
            // 4. Top Floating Toolbar (FTS Search + Layers + Annotation + Bookmarks + Reset + Settings)
            TopFloatingToolbar(
                searchQuery = state.searchQuery,
                searchResults = state.searchResults,
                annotationMode = state.annotationMode,
                showLayersDrawer = state.showLayersDrawer,
                onSearchChange = viewModel::updateSearchQuery,
                onSelectSearchResult = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.openSearchResult(it)
                },
                onToggleLayers = { viewModel.setShowLayersDrawer(!state.showLayersDrawer) },
                onToggleAnnotation = viewModel::toggleAnnotationMode,
                onOpenBookmarks = { viewModel.setShowBookmarksSheet(true) },
                onOpenSettings = { viewModel.setShowSettingsDialog(true) },
                onReset = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.resetScene()
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )

            // 5. Right Side: 3D Orientation Gizmo + Quick Tool Column
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 68.dp, end = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrientationGizmo(
                    yawProvider = { cameraYawState.floatValue },
                    pitchProvider = { cameraPitchState.floatValue },
                    onSelectPreset = { preset ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.onCameraPresetRequested?.invoke(preset)
                    }
                )
                HudIconBtn(Icons.Default.ZoomIn, "Yakınlaştır", false) { viewModel.onCameraZoomRequested?.invoke(0.8f) }
                HudIconBtn(Icons.Default.ZoomOut, "Uzaklaştır", false) { viewModel.onCameraZoomRequested?.invoke(1.25f) }
                HudIconBtn(Icons.Default.Animation, "Eklem Kinezyolojisi", state.showKinesiologyPanel) {
                    viewModel.setShowKinesiologyPanel(!state.showKinesiologyPanel)
                    viewModel.setShowClippingPanel(false)
                }
                HudIconBtn(Icons.Default.ContentCut, "Kesit Anatomisi", state.showClippingPanel || state.clipAxis != ClippingAxis.NONE) {
                    viewModel.setShowClippingPanel(!state.showClippingPanel)
                    viewModel.setShowKinesiologyPanel(false)
                }
                HudIconBtn(Icons.Default.PushPin, "Origo/Insertio & Pinler", state.showPins || state.showBoneAttachments) {
                    viewModel.toggleBoneAttachments()
                }
            }

            // 6. Draggable 2D Radiology PiP synchronized to Clipping Slider
            if (state.showRadiologyPip && state.clipAxis != ClippingAxis.NONE) {
                RadiologyPipWindow(
                    axis = state.clipAxis,
                    progressProvider = { clipProgressState.floatValue },
                    onClose = viewModel::toggleRadiologyPip
                )
            }

            // 7. Bottom Floating Panel Stack (Kinesiology / Clipping / Selection Card / Compact System Dock)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    state.showKinesiologyPanel -> {
                        KinesiologyControlPanel(
                            availableJoints = state.availableJoints,
                            activeJoint = state.activeJointConfig,
                            playing = state.kinesiologyPlaying,
                            loop = state.kinesiologyLoop,
                            speed = state.kinesiologySpeed,
                            xrayMuscles = state.kinesiologyXRayMuscles,
                            progressProvider = { kinesiologyProgressState.floatValue },
                            onProgressChange = { kinesiologyProgressState.floatValue = it },
                            onSelectJoint = viewModel::selectJoint,
                            onTogglePlay = viewModel::toggleKinesiologyPlaying,
                            onToggleLoop = viewModel::toggleKinesiologyLoop,
                            onSpeedChange = viewModel::setKinesiologySpeed,
                            onToggleXRayMuscles = viewModel::toggleKinesiologyXRayMuscles,
                            onClose = { viewModel.setShowKinesiologyPanel(false) }
                        )
                    }

                    state.showClippingPanel -> {
                        CrossSectionOverlay(
                            axis = state.clipAxis,
                            inverted = state.clipInverted,
                            showPip = state.showRadiologyPip,
                            progressProvider = { clipProgressState.floatValue },
                            onSelectAxis = viewModel::setClipAxis,
                            onProgressChange = { clipProgressState.floatValue = it },
                            onToggleInvert = viewModel::toggleClipInverted,
                            onTogglePip = viewModel::toggleRadiologyPip,
                            onClose = { viewModel.setShowClippingPanel(false) }
                        )
                    }

                    state.selectedParts.isNotEmpty() -> {
                        DissectionAndInfoSheet(
                            selectedParts = state.selectedParts,
                            fadeOthers = state.fadeOthers,
                            isolatedMeshName = state.isolatedMeshName,
                            multiSelectMode = state.multiSelectMode,
                            canUndo = state.canUndo,
                            canRedo = state.canRedo,
                            onHide = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.hideSelected()
                            },
                            onFade = viewModel::fadeSelected,
                            onFadeOthers = viewModel::toggleFadeOthers,
                            onIsolate = viewModel::isolateSelected,
                            onShowRelated = viewModel::showRelatedStructures,
                            onToggleMultiSelect = viewModel::toggleMultiSelect,
                            onUndo = viewModel::undoDissection,
                            onRedo = viewModel::redoDissection,
                            onReset = viewModel::resetScene,
                            onSpeak = viewModel::speakText,
                            onClose = viewModel::clearSelection
                        )
                    }

                    else -> {
                        // Compact Bottom System Dock (Gender + 12 Systems)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = HudBg,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                        ) {
                            LazyRow(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item(key = "gender") {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (state.gender == BodyGender.FEMALE) Color(0xFFEC4899).copy(alpha = 0.24f)
                                                else Color.White.copy(alpha = 0.08f)
                                            )
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.toggleGender()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            if (state.gender == BodyGender.MALE) Icons.Default.Male else Icons.Default.Female,
                                            contentDescription = state.gender.labelTr,
                                            tint = if (state.gender == BodyGender.FEMALE) Color(0xFFF472B6) else Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                items(AnatomyCatalog12.systems, key = { it.id }) { sys ->
                                    val active = sys.id in state.activeSystemIds
                                    Surface(
                                        modifier = Modifier.clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.toggleSystem(sys.id)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (active) sys.accentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.04f),
                                        border = BorderStroke(1.dp, if (active) sys.accentColor else Color.White.copy(alpha = 0.08f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(sys.accentColor))
                                            Text(
                                                sys.labelTr,
                                                color = if (active) Color.White else Color.White.copy(alpha = 0.48f),
                                                fontSize = 11.sp,
                                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 8. Slide-in 12-System & 6-Region Drawer
            if (state.showLayersDrawer) {
                SystemLayersDrawer(
                    gender = state.gender,
                    activeSystems = state.activeSystemIds,
                    activeRegionId = state.activeRegionId,
                    depthLayerLevel = state.depthLayerLevel,
                    onToggleGender = viewModel::toggleGender,
                    onToggleSystem = viewModel::toggleSystem,
                    onSelectRegion = viewModel::setRegionFilter,
                    onDepthChange = viewModel::setDepthLayerLevel,
                    onClose = { viewModel.setShowLayersDrawer(false) },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                )
            }
        }

        // Loading / Notice / Error Toasts
        state.loadingMessage?.let { msg ->
            Surface(
                modifier = Modifier.align(Alignment.Center),
                shape = RoundedCornerShape(14.dp),
                color = HudBg,
                border = BorderStroke(1.dp, HudTeal.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = HudTeal)
                    Text(msg, color = Color.White, fontSize = 13.sp)
                }
            }
        }

        state.statusNotice?.let { msg ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 66.dp),
                shape = RoundedCornerShape(20.dp),
                color = HudBg,
                border = BorderStroke(1.dp, HudTeal)
            ) {
                Text(msg, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
            }
        }

        state.errorMessage?.let { err ->
            Surface(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xE63B1414),
                border = BorderStroke(1.dp, Color(0xFFEF4444))
            ) {
                Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(err, color = Color.White, fontSize = 12.sp)
                    TextButton(onClick = { viewModel.setErrorState(null) }) {
                        Text("Kapat", color = HudTeal)
                    }
                }
            }
        }

        if (state.showBookmarksSheet) {
            BookmarksDialog(
                bookmarks = state.bookmarks,
                onSaveNew = viewModel::saveCurrentBookmark,
                onRestore = viewModel::restoreBookmark,
                onDelete = viewModel::deleteBookmark,
                onDismiss = { viewModel.setShowBookmarksSheet(false) }
            )
        }

        if (state.showSettingsDialog) {
            SettingsAndAttributionDialog(
                quality = state.qualityProfile,
                backgroundTheme = state.backgroundTheme,
                isOrthographic = state.isOrthographic,
                onQualityChange = viewModel::setQualityProfile,
                onBackgroundChange = viewModel::setBackgroundTheme,
                onToggleOrtho = viewModel::toggleOrthographic,
                onDismiss = { viewModel.setShowSettingsDialog(false) }
            )
        }
    }
}
