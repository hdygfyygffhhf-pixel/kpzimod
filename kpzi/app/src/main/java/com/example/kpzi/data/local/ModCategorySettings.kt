package com.example.kpzi.data.local

import androidx.datastore.preferences.core.stringPreferencesKey
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

data class ModCategorySettings(
    val custom: Map<String, String> = emptyMap(),
    val assignments: Map<String, String> = emptyMap(),
    val icons: Map<String, String> = emptyMap(),
)

internal const val MAX_MOD_CATEGORY_NAME = 36
internal val MOD_CATEGORIES_KEY = stringPreferencesKey("mod_categories_v1")

internal fun modCategoryName(text: String): String = Normalizer.normalize(text.trim(), Normalizer.Form.NFC)
    .replace(Regex("\\s+"), " ")

internal fun validModCategoryName(name: String): Boolean =
    name.isNotEmpty() && name.codePointCount(0, name.length) <= MAX_MOD_CATEGORY_NAME && name.none(Char::isISOControl)

internal fun modCategoryKey(uniqueId: String): String = uniqueId.trim().lowercase(Locale.ROOT)

internal fun ModCategorySettings.encode(): String = JSONObject()
    .put("custom", JSONObject(custom))
    .put("assignments", JSONObject(assignments))
    .put("icons", JSONObject(icons))
    .toString()

internal fun parseModCategories(text: String?): ModCategorySettings {
    if (text.isNullOrBlank()) return ModCategorySettings()
    val data = runCatching { JSONObject(text) }.getOrNull() ?: return ModCategorySettings()
    fun read(key: String): Map<String, String> {
        val values = data.optJSONObject(key) ?: return emptyMap()
        return buildMap {
            for (name in values.keys()) (values.opt(name) as? String)?.let { put(name, it) }
        }
    }
    return ModCategorySettings(read("custom"), read("assignments"), read("icons"))
}
