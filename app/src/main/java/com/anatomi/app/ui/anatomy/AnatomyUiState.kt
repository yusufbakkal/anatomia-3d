package com.anatomi.app.ui.anatomy

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.anatomi.app.data.local.entity.JointPivotConfigDto
import com.anatomi.app.data.local.entity.LandmarkPinDto
import com.anatomi.app.data.local.entity.SavedBookmarkEntity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

enum class BodyGender(val key: String, val labelTr: String) {
    MALE("male", "Erkek"),
    FEMALE("female", "Kadın")
}

enum class RenderQualityProfile(
    val labelTr: String,
    val msaaSamples: Int,
    val ssaoEnabled: Boolean,
    val minScale: Float,
    val useHighDetailLod: Boolean
) {
    LOW("Düşük", 1, false, 0.65f, false),
    MEDIUM("Orta", 2, false, 0.80f, false),
    HIGH("Yüksek", 4, true, 0.90f, true),
    ULTRA("Ultra", 4, true, 1.00f, true)
}

enum class StudioBackgroundTheme(val labelTr: String, val linearRgb: FloatArray, val uiBg: Color) {
    STUDIO_DARK("Stüdyo Koyu", floatArrayOf(0.022f, 0.028f, 0.035f), Color(0xFF14181C)),
    AMOLED_BLACK("AMOLED Siyah", floatArrayOf(0.0f, 0.0f, 0.0f), Color(0xFF000000)),
    CLINICAL_LIGHT("Klinik Açık", floatArrayOf(0.76f, 0.78f, 0.80f), Color(0xFFECEFF1))
}

enum class CameraPreset(val labelTr: String) {
    ANTERIOR("Ön"),
    POSTERIOR("Arka"),
    LEFT_LATERAL("Sol"),
    RIGHT_LATERAL("Sağ"),
    SUPERIOR("Üst"),
    INFERIOR("Alt")
}

enum class ClippingAxis(val labelTr: String) {
    NONE("Kapalı"),
    AXIAL("Aksiyel"),
    SAGITTAL("Sagital"),
    CORONAL("Koronal")
}

enum class AnnotationTool(val labelTr: String) {
    PEN("Kalem"),
    ARROW("Ok"),
    TEXT("Etiket"),
    ERASER("Silgi")
}

@Immutable
data class AnatomySystemLayer(
    val id: String,
    val labelTr: String,
    val labelLatin: String,
    val glbFileName: String,
    val legacyGlbSystem: String,
    val accentColor: Color
)

@Immutable
data class AnatomyRegionFilter(
    val id: String,
    val labelTr: String
)

@Immutable
data class SelectedAnatomyPart(
    val rawMeshName: String,
    val nodeId: String,
    val latinName: String,
    val turkishName: String,
    val englishName: String,
    val side: String,
    val systemId: String,
    val regionId: String,
    val hierarchyPath: String,
    val structureType: String,
    val description: String,
    val origin: String,
    val insertion: String,
    val innervation: String,
    val bloodSupply: String,
    val action: String,
    val clinicalNotes: String,
    val relatedNodeIds: ImmutableList<String> = persistentListOf(),
    val landmarkPins: ImmutableList<LandmarkPinDto> = persistentListOf()
)

@Immutable
data class SearchResultItem(
    val rawMeshName: String,
    val nodeId: String,
    val latinName: String,
    val turkishName: String,
    val englishName: String,
    val systemId: String
)

@Immutable
data class ProjectedPin(
    val id: String,
    val label: String,
    val kind: String,
    val screenX: Float,
    val screenY: Float,
    val visible: Boolean
)

@Immutable
data class AnatomyUiState(
    val gender: BodyGender = BodyGender.MALE,
    val activeSystemIds: ImmutableSet<String> = persistentSetOf("skeleton"),
    val activeRegionId: String? = null,
    val depthLayerLevel: Int = 3,
    val selectedParts: ImmutableList<SelectedAnatomyPart> = persistentListOf(),
    val multiSelectMode: Boolean = false,
    val hiddenMeshNames: ImmutableSet<String> = persistentSetOf(),
    val fadedMeshNames: ImmutableSet<String> = persistentSetOf(),
    val isolatedMeshName: String? = null,
    val fadeOthers: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val searchQuery: String = "",
    val searchResults: ImmutableList<SearchResultItem> = persistentListOf(),
    val isOrthographic: Boolean = false,
    val qualityProfile: RenderQualityProfile = RenderQualityProfile.HIGH,
    val backgroundTheme: StudioBackgroundTheme = StudioBackgroundTheme.STUDIO_DARK,
    val showPins: Boolean = false,
    val showBoneAttachments: Boolean = false,
    val clipAxis: ClippingAxis = ClippingAxis.NONE,
    val clipInverted: Boolean = false,
    val showRadiologyPip: Boolean = false,
    val activeJointConfig: JointPivotConfigDto? = null,
    val availableJoints: ImmutableList<JointPivotConfigDto> = persistentListOf(),
    val kinesiologyPlaying: Boolean = false,
    val kinesiologyLoop: Boolean = true,
    val kinesiologySpeed: Float = 1.0f,
    val kinesiologyXRayMuscles: Boolean = false,
    val annotationMode: Boolean = false,
    val annotationTool: AnnotationTool = AnnotationTool.PEN,
    val annotationColorHex: Long = 0xFF2DD4BF,
    val annotationStrokeWidth: Float = 6f,
    val loadingMessage: String? = null,
    val downloadProgress: Float? = null,
    val errorMessage: String? = null,
    val statusNotice: String? = null,
    val bookmarks: ImmutableList<SavedBookmarkEntity> = persistentListOf(),
    val showLayersDrawer: Boolean = false,
    val showKinesiologyPanel: Boolean = false,
    val showClippingPanel: Boolean = false,
    val showBookmarksSheet: Boolean = false,
    val showSettingsDialog: Boolean = false
)

object AnatomyCatalog12 {
    val systems: ImmutableList<AnatomySystemLayer> = persistentListOf(
        AnatomySystemLayer("skeleton", "İskelet", "Systema skeletale", "skeleton.glb", "iskelet", Color(0xFFE6D7B9)),
        AnatomySystemLayer("joints_ligaments", "Eklem & Bağ", "Articulationes", "joints_ligaments.glb", "eklem", Color(0xFF9AD0D8)),
        AnatomySystemLayer("muscles", "Kaslar", "Systema musculare", "muscles.glb", "kas", Color(0xFFCC5248)),
        AnatomySystemLayer("arteries", "Arterler", "Arteriae", "arteries.glb", "dolasim", Color(0xFFD9383F)),
        AnatomySystemLayer("veins", "Venler", "Venae", "veins.glb", "dolasim", Color(0xFF336EC4)),
        AnatomySystemLayer("lymphatics", "Lenfatik", "Lymphoideum", "lymphatics.glb", "lenf", Color(0xFF59BE68)),
        AnatomySystemLayer("cns", "Merkezi Sinir", "Systema nervosum centrale", "cns.glb", "sinir", Color(0xFFDDB6AA)),
        AnatomySystemLayer("pns", "Periferik Sinir", "Systema nervosum periphericum", "pns.glb", "sinir", Color(0xFFEBC049)),
        AnatomySystemLayer("sensory", "Duyu Organları", "Organa sensuum", "sensory.glb", "sinir", Color(0xFF7DD3FC)),
        AnatomySystemLayer("visceral", "İç Organlar", "Visceralia", "visceral.glb", "ic-organlar", Color(0xFFC88362)),
        AnatomySystemLayer("reproductive", "Üreme Sistemi", "Systema genitale", "reproductive_male.glb", "ic-organlar", Color(0xFFF472B6)),
        AnatomySystemLayer("integumentary_contour", "Deri (Kadın)", "Integumentum commune", "integumentary_contour.glb", "deri", Color(0xFFD6A489))
    )

    val regions: ImmutableList<AnatomyRegionFilter> = persistentListOf(
        AnatomyRegionFilter("head_neck", "Baş-Boyun"),
        AnatomyRegionFilter("thorax", "Toraks"),
        AnatomyRegionFilter("abdomen_pelvis", "Abdomen-Pelvis"),
        AnatomyRegionFilter("spine_back", "Sırt/Omurga"),
        AnatomyRegionFilter("upper_limb", "Üst Ekstremite"),
        AnatomyRegionFilter("lower_limb", "Alt Ekstremite")
    )

    fun byId(id: String): AnatomySystemLayer =
        systems.firstOrNull { it.id == id } ?: systems.first()

    fun legacySystemToModern(legacy: String): String = when (legacy) {
        "iskelet" -> "skeleton"
        "eklem" -> "joints_ligaments"
        "kas", "kas_deep", "kas_superficial", "cover" -> "muscles"
        "dolasim" -> "arteries"
        "sinir" -> "pns"
        "lenf" -> "lymphatics"
        "ic-organlar" -> "visceral"
        "deri" -> "integumentary_contour"
        else -> legacy
    }
}
