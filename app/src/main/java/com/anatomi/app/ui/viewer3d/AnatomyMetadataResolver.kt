package com.anatomi.app.ui.viewer3d

import android.content.Context
import androidx.compose.ui.graphics.Color
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class TissueMaterialSpec(
    val color: Color,
    val roughness: Float,
    val metallic: Float,
    val reflectance: Float = 0.45f
)

data class Nearby3DStructure(
    val rawName: String,
    val latinName: String,
    val systemId: String
)

data class Picked3DStructure(
    val rawName: String,
    val englishName: String,
    val latinName: String,
    val latinBase: String,
    val side: String,
    val systemId: String,
    val systemLatin: String,
    val systemTr: String,
    val definition: String,
    val regionSectionId: String = "bones",
    val regionLabel: String = "Ossa",
    val neighbors: List<Nearby3DStructure> = emptyList()
)

@Singleton
class AnatomyMetadataResolver @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile
    private var loaded = false
    private val lexiconLower = HashMap<String, String>(4096)
    private val definitionsLower = HashMap<String, String>(4096)

    suspend fun ensureLoaded() = withContext(Dispatchers.IO) {
        if (loaded) return@withContext
        runCatching {
            val lexText = context.assets.open("data/lexicon.json").bufferedReader().use { it.readText() }
            val lexJson = JSONObject(lexText)
            val keys = lexJson.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val la = lexJson.optJSONObject(k)?.optString("la").orEmpty()
                if (la.isNotBlank()) lexiconLower[k.lowercase()] = la
            }
        }
        runCatching {
            val defText = context.assets.open("data/definitions.json").bufferedReader().use { it.readText() }
            val defJson = JSONObject(defText)
            val keys = defJson.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val rawVal = defJson.opt(k)
                val text = when (rawVal) {
                    is String -> rawVal
                    is JSONObject -> rawVal.optString("text")
                    else -> ""
                }
                if (text.isNotBlank()) definitionsLower[k.lowercase()] = text
            }
        }
        loaded = true
    }

    fun resolvePicked(
        systemId: String,
        rawName: String,
        neighbors: List<Nearby3DStructure> = emptyList()
    ): Picked3DStructure {
        var name = rawName.trim().replace(" [male-derived]", "", ignoreCase = true)
        var sideCode = ""
        val sideMatch = SIDE_REGEX.find(name)
        if (sideMatch != null) {
            val code = sideMatch.groupValues[1].lowercase()
            sideCode = if (code.endsWith("l")) "sinister" else "dexter"
            name = name.removeRange(sideMatch.range)
        }
        name = name.replace(TRAILING_NUM_REGEX, "")
            .replace(TRAILING_TAG_REGEX, "")
            .trimEnd('\'', '"')
            .trim()
        val cleanParen = name.removeSurrounding("(", ")").trim()

        val latinBase = lexiconLower[name.lowercase()]
            ?: lexiconLower[cleanParen.lowercase()]
            ?: lexiconLower[cleanParen.replace(LEADING_SIDE_REGEX, "").lowercase()]
            ?: cleanParen

        val sideTr = when (sideCode) {
            "sinister" -> "Sol"
            "dexter" -> "Sağ"
            else -> ""
        }
        val latinWithSide = if (sideCode.isNotBlank() && !latinBase.lowercase().contains(sideCode)) {
            "$latinBase ($sideCode)"
        } else {
            latinBase
        }
        val definition = definitionsLower[name.lowercase()]
            ?: definitionsLower[cleanParen.lowercase()]
            ?: ""

        val (sysLatin, sysTr) = systemLabels(systemId)
        val (regId, regLabel) = regionTag(systemId, rawName)

        return Picked3DStructure(
            rawName = rawName,
            englishName = cleanParen.ifBlank { rawName },
            latinName = latinWithSide,
            latinBase = latinBase,
            side = sideTr,
            systemId = systemId,
            systemLatin = sysLatin,
            systemTr = sysTr,
            definition = definition,
            regionSectionId = regId,
            regionLabel = regLabel,
            neighbors = neighbors
        )
    }

    companion object {
        private val SIDE_REGEX = Regex("\\.(ol|or|l|r)(\\.\\d+)?$", RegexOption.IGNORE_CASE)
        private val TRAILING_NUM_REGEX = Regex("\\.\\d+$")
        private val TRAILING_TAG_REGEX = Regex("\\.[gjstie]$", RegexOption.IGNORE_CASE)
        private val LEADING_SIDE_REGEX = Regex("^(right|left)\\s+", RegexOption.IGNORE_CASE)

        private val COVER_RE = Regex(
            "fascia|aponeuros|retinacul|peritone|pleura|dura mater|pericardi|omentum|epicardium|adipose|sheath|bursa|septum",
            RegexOption.IGNORE_CASE
        )
        private val DEEP_MUSCLE_RE = Regex(
            "profund|intercost|interosse|transvers|multifid|rotator|subscap|supraspin|infraspin|piriform|obturator|iliacus|psoas|quadratus|supinator|pronator|brachialis|coracobrach|pectoralis minor|serratus|rhomboid|levator|scalen|longus|subclav|popliteus|tibialis posterior|soleus|vastus intermedius|adductor|pectineus|gluteus minimus|gluteus medius|internal oblique|erector|semispinal|splenius|diaphragm|pelvic|perine|pterygoid|buccinator|geniogloss|hyogloss|mylohyoid|thyrohyoid|sternothyroid|omohyoid|cricothyroid|pharyng",
            RegexOption.IGNORE_CASE
        )

        fun glbSystemForLayer(layerId: String): String = when (layerId) {
            "kas_deep", "kas_superficial", "cover" -> "kas"
            else -> layerId
        }

        fun classifySubLayer(systemId: String, rawName: String): String {
            if (systemId == "kas") {
                if (COVER_RE.containsMatchIn(rawName) || rawName.contains("ligament", ignoreCase = true)) {
                    return "cover"
                }
                if (DEEP_MUSCLE_RE.containsMatchIn(rawName)) {
                    return "kas_deep"
                }
                return "kas_superficial"
            }
            if ((systemId == "ic-organlar" || systemId == "lenf") && COVER_RE.containsMatchIn(rawName)) {
                return "cover"
            }
            return systemId
        }

        fun resolveTissueMaterial(systemId: String, subLayer: String, rawName: String): TissueMaterialSpec {
            val lower = rawName.lowercase()
            return when {
                subLayer == "cover" -> TissueMaterialSpec(Color(0x94E3DFD5), roughness = 0.55f, metallic = 0.0f)
                subLayer == "kas_deep" -> TissueMaterialSpec(Color(0xFF9F342E), roughness = 0.56f, metallic = 0.03f)
                subLayer == "kas_superficial" -> {
                    if (lower.contains("tendon") || lower.contains("aponeuros")) {
                        TissueMaterialSpec(Color(0xFFDFD7C8), roughness = 0.44f, metallic = 0.03f)
                    } else {
                        TissueMaterialSpec(Color(0xFFC95047), roughness = 0.52f, metallic = 0.03f)
                    }
                }
                systemId == "iskelet" -> TissueMaterialSpec(Color(0xFFE6D7B9), roughness = 0.54f, metallic = 0.04f)
                systemId == "eklem" -> {
                    if (lower.contains("cartilage") || lower.contains("menisc") || lower.contains("disc") || lower.contains("labrum")) {
                        TissueMaterialSpec(Color(0xFF9AD8E6), roughness = 0.36f, metallic = 0.05f)
                    } else {
                        TissueMaterialSpec(Color(0xFFD8D0BE), roughness = 0.48f, metallic = 0.04f)
                    }
                }
                systemId == "dolasim" -> when {
                    Regex("vein|vena|venous|sinus|azygos|jugular|saphen|cephalic|basilic|cava").containsMatchIn(lower) ->
                        TissueMaterialSpec(Color(0xFF336EC4), roughness = 0.34f, metallic = 0.08f)
                    Regex("heart|atrium|ventric|pericard|coronary|myocard").containsMatchIn(lower) ->
                        TissueMaterialSpec(Color(0xFFA82A32), roughness = 0.36f, metallic = 0.06f)
                    else -> TissueMaterialSpec(Color(0xFFD9383F), roughness = 0.34f, metallic = 0.08f)
                }
                systemId == "sinir" -> when {
                    Regex("brain|cereb|gyrus|lobe|cortex|pons|medulla|thalam|hippocamp|amygdala").containsMatchIn(lower) ->
                        TissueMaterialSpec(Color(0xFFDDB6AA), roughness = 0.50f, metallic = 0.04f)
                    Regex("eye|lens|cornea|sclera|iris|retina|optic").containsMatchIn(lower) ->
                        TissueMaterialSpec(Color(0xFFE5EEF5), roughness = 0.25f, metallic = 0.05f)
                    else -> TissueMaterialSpec(Color(0xFFEBC049), roughness = 0.46f, metallic = 0.05f)
                }
                systemId == "ic-organlar" -> when {
                    lower.contains("liver") || lower.contains("hepar") -> TissueMaterialSpec(Color(0xFF8A4036), 0.36f, 0.05f)
                    lower.contains("lung") || lower.contains("pulmo") -> TissueMaterialSpec(Color(0xFFCA8D8D), 0.46f, 0.03f)
                    lower.contains("trachea") || lower.contains("bronch") || lower.contains("larynx") -> TissueMaterialSpec(Color(0xFF9AC6D4), 0.42f, 0.04f)
                    lower.contains("kidney") || lower.contains("renal") -> TissueMaterialSpec(Color(0xFF914946), 0.38f, 0.05f)
                    Regex("stomach|gaster|colon|intestin|duoden|rectum|esophag").containsMatchIn(lower) -> TissueMaterialSpec(Color(0xFFD29B7E), 0.44f, 0.04f)
                    else -> TissueMaterialSpec(Color(0xFFC88362), 0.44f, 0.04f)
                }
                systemId == "lenf" -> TissueMaterialSpec(Color(0xFF59BE68), roughness = 0.42f, metallic = 0.05f)
                systemId == "deri" -> TissueMaterialSpec(Color(0x58D6A489), roughness = 0.70f, metallic = 0.0f)
                else -> TissueMaterialSpec(Color(0xFFE6D7B9), roughness = 0.54f, metallic = 0.04f)
            }
        }

        private fun systemLabels(systemId: String): Pair<String, String> = when (systemId) {
            "iskelet" -> "Systema skeletale" to "İskelet Sistemi"
            "eklem" -> "Systema articulare" to "Eklemler ve Bağlar"
            "kas" -> "Systema musculare" to "Kas Sistemi"
            "dolasim" -> "Systema cardiovasculare" to "Dolaşım Sistemi"
            "sinir" -> "Systema nervosum" to "Sinir Sistemi"
            "ic-organlar" -> "Systemata visceralia" to "İç Organlar"
            "lenf" -> "Systema lymphoideum" to "Lenfatik Sistem"
            "deri" -> "Integumentum commune" to "Deri"
            else -> systemId to systemId
        }

        private fun regionTag(systemId: String, rawName: String): Pair<String, String> {
            val nm = rawName.lowercase()
            return when (systemId) {
                "iskelet" -> when {
                    Regex("frontal|parietal|temporal|occipital|mandib|maxilla|sphenoid|zygomatic|ethmoid|nasal|lacrimal|vomer|hyoid|tooth").containsMatchIn(nm) ->
                        "bones" to "Ossa cranii"
                    Regex("humer|radi|ulna|clavic|scapul|carpal|metacarp|hand").containsMatchIn(nm) ->
                        "bones" to "Ossa membri sup."
                    Regex("femur|tibia|fibula|patella|tarsal|metatars|foot|talus|calcane").containsMatchIn(nm) ->
                        "bones" to "Ossa membri inf."
                    else -> "bones" to "Ossa trunci"
                }
                "eklem" -> "joints" to "Articulationes"
                "kas" -> "muscles" to "Systema musculare"
                "dolasim" -> "vessels" to "Cardiovasculare"
                "sinir" -> "nerves" to "Systema nervosum"
                "lenf" -> "lymph" to "Lymphoideum"
                else -> "viscera" to "Visceralia"
            }
        }
    }
}
