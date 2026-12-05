package com.webtoapp.core.appmodifier

import android.content.Context
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.webtoapp.core.logging.AppLogger
import com.webtoapp.util.GsonProvider
import java.util.UUID

data class ClonePreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val settings: CloneSettingsSnapshot = CloneSettingsSnapshot(),
    val removedPermissions: List<String> = emptyList(),
    val outputFileName: String? = null
)

object ClonePresetStore {

    private const val TAG = "ClonePresetStore"
    private const val PREFS_NAME = "clone_presets"
    private const val KEY = "presets_json"
    const val MAX_PRESETS = 30

    fun load(context: Context): List<ClonePreset> {
        val raw = prefs(context).getString(KEY, null) ?: return emptyList()
        return runCatching { decode(raw) }
            .onFailure { AppLogger.w(TAG, "Preset load failed: ${it.message}") }
            .getOrDefault(emptyList())
    }

    fun save(context: Context, presets: List<ClonePreset>): Boolean = runCatching {
        prefs(context).edit().putString(KEY, encode(presets)).commit()
    }.getOrDefault(false)

    fun add(context: Context, preset: ClonePreset): List<ClonePreset> {
        val existing = load(context).filterNot { it.name.equals(preset.name, ignoreCase = true) }
        val merged = (listOf(preset) + existing).take(MAX_PRESETS)
        save(context, merged)
        return merged
    }

    fun remove(context: Context, id: String): List<ClonePreset> {
        val remaining = load(context).filterNot { it.id == id }
        save(context, remaining)
        return remaining
    }

    fun encode(presets: List<ClonePreset>): String {
        val root = JsonObject()
        root.addProperty("schemaVersion", 1)
        root.add("presets", GsonProvider.gson.toJsonTree(presets))
        return root.toString()
    }

    fun decode(json: String?): List<ClonePreset> {
        if (json.isNullOrBlank()) return emptyList()
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return emptyList()
        val array = root.get("presets")?.takeIf { it.isJsonArray }?.asJsonArray
            ?: return emptyList()
        return runCatching {
            GsonProvider.gson.fromJson(array, Array<ClonePreset>::class.java)
                ?.map { preset -> preset.copy(name = preset.name.trim()) }
                ?.filter { it.name.isNotEmpty() }
                ?.take(MAX_PRESETS)
                ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun mergeImport(current: List<ClonePreset>, imported: List<ClonePreset>): List<ClonePreset> {
        if (imported.isEmpty()) return current
        val byName = current.associateBy { it.name.lowercase() }.toMutableMap()
        imported.forEach { byName[it.name.lowercase()] = it }
        return byName.values.sortedByDescending { it.createdAt }.take(MAX_PRESETS)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
