package com.webtoapp.ui.screens

import android.net.Uri
import androidx.compose.runtime.Stable
import com.webtoapp.core.activation.ActivationCode
import com.webtoapp.core.appmodifier.AppModifyConfig
import com.webtoapp.core.appmodifier.CloneAdConfig
import com.webtoapp.core.appmodifier.CloneSettingsSnapshot
import com.webtoapp.core.appmodifier.InstalledAppInfo
import com.webtoapp.data.model.ActivationDialogConfig
import com.webtoapp.data.model.Announcement
import com.webtoapp.data.model.RemoteActivationConfig
import com.webtoapp.data.model.SplashConfig
import java.io.File

@Stable
data class AppModifierEditState(
    val newAppName: String = "",
    val newPackageName: String = "",
    val newIconUri: Uri? = null,
    val newIconPath: String? = null,

    val splashEnabled: Boolean = false,
    val splashConfig: SplashConfig = SplashConfig(),

    val splashMediaUri: Uri? = null,

    val activationEnabled: Boolean = false,
    val activationCodes: List<ActivationCode> = emptyList(),
    val activationRequireEveryTime: Boolean = false,
    val activationDialogConfig: ActivationDialogConfig = ActivationDialogConfig(),
    val activationRemoteConfig: RemoteActivationConfig = RemoteActivationConfig(),

    val announcementEnabled: Boolean = false,
    val announcement: Announcement = Announcement(),

    val ads: CloneAdConfig = CloneAdConfig(),

    val removedPermissions: List<String> = emptyList(),
    val outputFileName: String = ""
) {
    fun toConfig(originalApp: InstalledAppInfo): AppModifyConfig {
        return AppModifyConfig(
            originalApp = originalApp,
            newAppName = newAppName,
            newPackageName = newPackageName.trim().takeIf { it.isNotBlank() },
            newIconPath = newIconPath ?: newIconUri?.toString(),
            splashEnabled = splashEnabled && !splashConfig.mediaPath.isNullOrBlank(),
            splashConfig = splashConfig,
            activationEnabled = activationEnabled,
            activationCodes = activationCodes,
            activationRequireEveryTime = activationRequireEveryTime,
            activationDialogConfig = activationDialogConfig,
            activationRemoteConfig = activationRemoteConfig,
            announcementEnabled = announcementEnabled,
            announcement = announcement,
            ads = ads,
            removedPermissions = removedPermissions,
            outputFileName = outputFileName.trim().takeIf { it.isNotBlank() }
        )
    }

    fun toSnapshot(): CloneSettingsSnapshot = CloneSettingsSnapshot(
        appName = newAppName,
        packageName = newPackageName,
        splashEnabled = splashEnabled,
        splash = splashConfig,
        activationEnabled = activationEnabled,
        activationCodes = activationCodes.map { it.code },
        activationRequireEveryTime = activationRequireEveryTime,
        activationDialog = activationDialogConfig,
        activationRemote = activationRemoteConfig,
        announcementEnabled = announcementEnabled,
        announcement = announcement,
        ads = ads
    )

    companion object {

        fun fromSnapshot(
            originalApp: InstalledAppInfo,
            snapshot: CloneSettingsSnapshot
        ): AppModifierEditState = AppModifierEditState(
            newAppName = snapshot.appName.ifBlank { originalApp.appName },
            newPackageName = snapshot.packageName,
            splashEnabled = snapshot.splashEnabled,
            splashConfig = snapshot.splash,
            splashMediaUri = snapshot.splash.mediaPath?.let { path ->
                runCatching { Uri.fromFile(File(path)) }.getOrNull()
            },
            activationEnabled = snapshot.activationEnabled,
            activationCodes = snapshot.activationCodesAsModels(),
            activationRequireEveryTime = snapshot.activationRequireEveryTime,
            activationDialogConfig = snapshot.activationDialog,
            activationRemoteConfig = snapshot.activationRemote,
            announcementEnabled = snapshot.announcementEnabled,
            announcement = snapshot.announcement,
            ads = snapshot.ads
        )
    }
}
