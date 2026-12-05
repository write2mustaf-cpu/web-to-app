package com.webtoapp.core.appmodifier

import com.webtoapp.util.GsonProvider

data class CloneRuntimeSplash(
    val enabled: Boolean = false,
    val asset: String? = null,
    val type: String = "IMAGE",
    val durationSec: Int = 3,
    val clickToSkip: Boolean = true,
    val orientation: String = "PORTRAIT",
    val fillScreen: Boolean = true,
    val enableAudio: Boolean = false,
    val videoStartMs: Long = 0L,
    val videoEndMs: Long = 5000L,
    val showCountdown: Boolean = true
)

data class CloneRuntimeActivationDialog(
    val title: String = "",
    val subtitle: String = "",
    val inputLabel: String = "",
    val buttonText: String = ""
)

data class CloneRuntimeRemoteActivation(
    val enabled: Boolean = false,
    val verifyUrl: String = "",
    val offlinePolicy: String = "ALLOW_CACHED"
)

data class CloneRuntimeActivation(
    val enabled: Boolean = false,
    val codes: List<String> = emptyList(),
    val requireEveryTime: Boolean = false,
    val dialog: CloneRuntimeActivationDialog = CloneRuntimeActivationDialog(),
    val remote: CloneRuntimeRemoteActivation = CloneRuntimeRemoteActivation()
)

data class CloneRuntimeAnnouncement(
    val enabled: Boolean = false,
    val title: String = "",
    val content: String = "",
    val contentIsHtml: Boolean = false,
    val linkUrl: String = "",
    val linkText: String = "",
    val showOnce: Boolean = true
)

data class CloneRuntimeLabels(
    val neverShowAgain: String = "",
    val closeCountdown: String = "",
    val activationTitle: String = "",
    val activationSubtitle: String = "",
    val activationInputLabel: String = "",
    val activationButton: String = "",
    val activationInvalid: String = "",
    val activationSuccess: String = "",
    val launchFailedTitle: String = "",
    val launchFailedMessage: String = "",
    val copyLog: String = "",
    val logCopied: String = "",
    val logEmpty: String = "",
    val retry: String = "",
    val close: String = "",
    val cancel: String = "",
    val linkFailed: String = "",
    val linkUnsafe: String = "",
    val linksTitle: String = ""
)

data class CloneRuntimeConfig(
    val schemaVersion: Int = SCHEMA_VERSION,
    val targetPackage: String = "",
    val originalLauncherActivity: String? = null,
    val appVersionCode: Long = 0L,
    val splash: CloneRuntimeSplash = CloneRuntimeSplash(),
    val activation: CloneRuntimeActivation = CloneRuntimeActivation(),
    val announcement: CloneRuntimeAnnouncement = CloneRuntimeAnnouncement(),
    val ads: CloneAdConfig = CloneAdConfig(),
    val labels: CloneRuntimeLabels = CloneRuntimeLabels()
) {

    fun needsLaunchScreen(): Boolean =
        splash.enabled && !splash.asset.isNullOrBlank() ||
            activation.enabled && (activation.codes.isNotEmpty() || activation.remote.enabled) ||
            announcement.enabled && announcement.title.isNotBlank() ||
            ads.enabled && ads.activeItems().isNotEmpty()

    fun withLauncherActivity(activity: String?): CloneRuntimeConfig =
        copy(originalLauncherActivity = activity?.takeIf { it.isNotBlank() })

    fun toJson(): String = GsonProvider.gson.toJson(this)

    companion object {

        const val SCHEMA_VERSION = 2
        const val ASSET_PATH = "assets/clone_config.json"

        fun fromJson(json: String?): CloneRuntimeConfig? {
            if (json.isNullOrBlank()) return null
            return runCatching {
                GsonProvider.gson.fromJson(json, CloneRuntimeConfig::class.java)
            }.getOrNull()
        }
    }
}
