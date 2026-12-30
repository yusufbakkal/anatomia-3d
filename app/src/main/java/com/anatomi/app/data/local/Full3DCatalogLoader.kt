package com.anatomi.app.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class MeshCatalogItem(
    val rawName: String,
    val englishName: String,
    val latinName: String,
    val systemId: String,
    val side: String
)

@Singleton
class Full3DCatalogLoader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile
    private var cachedItems: List<MeshCatalogItem>? = null

    suspend fun loadAllStructures(): List<MeshCatalogItem> = withContext(Dispatchers.IO) {
        cachedItems?.let { return@withContext it }

        val lexiconLower = HashMap<String, String>(4000)
        runCatching {
            val lexText = context.assets.open("data/lexicon.json").bufferedReader().use { it.readText() }
            val lexJson = JSONObject(lexText)
            val keys = lexJson.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val la = lexJson.optJSONObject(k)?.optString("la").orEmpty()
                if (la.isNotBlank()) {
                    lexiconLower[k.lowercase()] = la
                }
            }
        }

        val items = ArrayList<MeshCatalogItem>(3000)
        runCatching {
            val humanText = context.assets.open("data/human.json").bufferedReader().use { it.readText() }
            val maleObj = JSONObject(humanText).optJSONObject("male") ?: return@runCatching
            val sysKeys = maleObj.keys()
            while (sysKeys.hasNext()) {
                val sysId = sysKeys.next()
                val namesArr = maleObj.optJSONObject(sysId)?.optJSONArray("names") ?: continue
                for (i in 0 until namesArr.length()) {
                    val raw = namesArr.optString(i)
                    if (raw.isBlank()) continue
                    val parsed = parseMeshName(raw, lexiconLower)
                    items.add(
                        MeshCatalogItem(
                            rawName = raw,
                            englishName = parsed.english,
                            latinName = parsed.latin,
                            systemId = sysId,
                            side = parsed.side
                        )
                    )
                }
            }
        }

        val sorted = items.sortedBy { it.latinName.lowercase() }
        cachedItems = sorted
        sorted
    }

    private data class Parsed(val english: String, val latin: String, val side: String)

    private fun parseMeshName(raw: String, lex: Map<String, String>): Parsed {
        var name = raw.trim().replace(" [male-derived]", "", ignoreCase = true)
        var side = ""
        val sideRegex = Regex("\\.(ol|or|l|r)(\\.\\d+)?$", RegexOption.IGNORE_CASE)
        val m = sideRegex.find(name)
        if (m != null) {
            side = if (m.groupValues[1].lowercase().endsWith("l")) "sinister" else "dexter"
            name = name.removeRange(m.range)
        }
        name = name.replace(Regex("\\.\\d+$"), "")
            .replace(Regex("\\.[gjstie]$", RegexOption.IGNORE_CASE), "")
            .trim()
        val clean = name.removeSurrounding("(", ")").trim()
        val la = lex[name.lowercase()]
            ?: lex[clean.lowercase()]
            ?: lex[clean.replace(Regex("^(right|left)\\s+", RegexOption.IGNORE_CASE), "").lowercase()]
            ?: clean
        return Parsed(english = clean, latin = la, side = side)
    }
}
