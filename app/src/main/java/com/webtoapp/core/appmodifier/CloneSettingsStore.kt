package com.webtoapp.core.appmodifier

import android.content.Context
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.webtoapp.core.activation.ActivationCode
import com.webtoapp.data.model.ActivationDialogConfig
import com.webtoapp.data.model.Announcement
import com.webtoapp.data.model.RemoteActivationConfig
import com.webtoapp.data.model.SplashConfig
import com.webtoapp.util.GsonProvider

data class CloneSettingsSnapshot(
    val schemaVersion: Int = CloneSettingsStore.SCHEMA_VERSION,
    val appName: String = "",
    val packageName: String = "",
    val splashEnabled: Boolean = false,
    val splash: SplashConfig = SplashConfig(),
    val activationEnabled: Boolean = false,
    val activationCodes: List<String> = emptyList(),
    val activationRequireEveryTime: Boolean = false,
    val activationDialog: ActivationDialogConfig = ActivationDialogConfig(),
    val activationRemote: RemoteActivationConfig = RemoteActivationConfig(),
    val announcementEnabled: Boolean = false,
    val announcement: Announcement = Announcement(),
    val ads: CloneAdConfig = CloneAdConfig()
) {

    fun activationCodesAsModels(): List<ActivationCode> =
        activationCodes.map { ActivationCode(code = it) }
}

object CloneSettingsStore {

    const val SCHEMA_VERSION = 2
    private const val PREFS_NAME = "clone_settings"
    private const val KEY_PREFIX = "settings_"

    fun save(context: Context, targetPackage: String, snapshot: CloneSettingsSnapshot): Boolean {
        if (targetPackage.isBlank()) return false
        return runCatching {
            prefs(context).edit()
                .putString(KEY_PREFIX + targetPackage, toJson(snapshot.copy(schemaVersion = SCHEMA_VERSION)))
                .commit()
        }.getOrDefault(false)
    }

    fun load(context: Context, targetPackage: String): CloneSettingsSnapshot? {
        val raw = prefs(context).getString(KEY_PREFIX + targetPackage, null) ?: return null
        return migrate(raw)
    }

    fun clear(context: Context, targetPackage: String) {
        prefs(context).edit().remove(KEY_PREFIX + targetPackage).apply()
    }

    fun toJson(snapshot: CloneSettingsSnapshot): String = GsonProvider.gson.toJson(snapshot)

    fun migrate(json: String?): CloneSettingsSnapshot? {
        if (json.isNullOrBlank()) return null
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        return readSnapshot(root)
    }

    private fun readSnapshot(root: JsonObject): CloneSettingsSnapshot {
        val splashJson = root.objectOr("splash") ?: root.objectOr("splashConfig")
        val announcementJson = root.objectOr("announcement")
        val dialogJson = root.objectOr("activationDialog") ?: root.objectOr("activationDialogConfig")
        val remoteJson = root.objectOr("activationRemote") ?: root.objectOr("activationRemoteConfig")
        val adsJson = root.objectOr("ads")

        return CloneSettingsSnapshot(
            schemaVersion = SCHEMA_VERSION,
            appName = root.stringOr("appName") ?: root.stringOr("newAppName").orEmpty(),
            packageName = root.stringOr("packageName") ?: root.stringOr("newPackageName").orEmpty(),
            splashEnabled = root.booleanOr("splashEnabled"),
            splash = splashJson?.let { parse(it, SplashConfig::class.java) } ?: SplashConfig(),
            activationEnabled = root.booleanOr("activationEnabled"),
            activationCodes = root.stringList("activationCodes")
                ?: root.objectList("activationCodes")?.mapNotNull { it.stringOr("code") }
                ?: emptyList(),
            activationRequireEveryTime = root.booleanOr("activationRequireEveryTime"),
            activationDialog = dialogJson?.let { parse(it, ActivationDialogConfig::class.java) }
                ?: ActivationDialogConfig(),
            activationRemote = remoteJson?.let { parse(it, RemoteActivationConfig::class.java) }
                ?: RemoteActivationConfig(),
            announcementEnabled = root.booleanOr("announcementEnabled"),
            announcement = announcementJson?.let { parse(it, Announcement::class.java) }
                ?: Announcement(),
            ads = adsJson?.let { parse(it, CloneAdConfig::class.java) } ?: CloneAdConfig()
        )
    }

    private fun <T> parse(json: JsonObject, type: Class<T>): T? =
        runCatching { GsonProvider.gson.fromJson(json, type) }.getOrNull()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun JsonObject.stringOr(key: String): String? {
        val value = get(key) ?: return null
        if (value.isJsonNull || !value.isJsonPrimitive) return null
        return value.asString
    }

    private fun JsonObject.booleanOr(key: String): Boolean {
        val value = get(key) ?: return false
        if (value.isJsonNull || !value.isJsonPrimitive) return false
        return runCatching { value.asBoolean }.getOrDefault(false)
    }

    private fun JsonObject.objectOr(key: String): JsonObject? {
        val value = get(key) ?: return null
        if (value.isJsonNull || !value.isJsonObject) return null
        return value.asJsonObject
    }

    private fun JsonObject.objectList(key: String): List<JsonObject>? {
        val value = get(key) ?: return null
        if (value.isJsonNull || !value.isJsonArray) return null
        return value.asJsonArray.mapNotNull { element ->
            element.takeIf { it.isJsonObject }?.asJsonObject
        }
    }

    private fun JsonObject.stringList(key: String): List<String>? {
        val value = get(key) ?: return null
        if (value.isJsonNull || !value.isJsonArray) return null
        val elements = value.asJsonArray
        if (elements.any { !it.isJsonPrimitive }) return null
        return elements.mapNotNull { it.asString }
    }
}
