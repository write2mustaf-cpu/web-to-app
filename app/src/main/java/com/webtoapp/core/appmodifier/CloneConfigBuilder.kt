package com.webtoapp.core.appmodifier

import com.webtoapp.core.i18n.Strings
import com.webtoapp.data.model.SplashOrientation
import com.webtoapp.data.model.SplashType

object CloneConfigBuilder {

    fun buildRuntimeConfig(
        config: AppModifyConfig,
        media: CloneMediaPlan,
        targetPackage: String
    ): CloneRuntimeConfig {
        val splash = config.splashConfig
        val ads = config.ads.sanitized()
        val splashAsset = if (config.splashEnabled && !splash.mediaPath.isNullOrBlank()) {
            media.register(splash.mediaPath, splash.type == SplashType.VIDEO)
        } else null

        val runtimeAds = CloneAdConfig(
            enabled = ads.enabled && ads.activeItems().isNotEmpty(),
            items = ads.items.map { item ->
                item.copy(
                    mediaAsset = media.register(item.mediaAsset, item.mediaIsVideo),
                    background = item.background.copy(
                        imageAsset = media.register(item.background.imageAsset)
                    ),
                    slides = item.slides.map { slide ->
                        slide.copy(
                            imageAsset = media.register(slide.imageAsset),
                            videoAsset = media.register(slide.videoAsset, isVideo = true)
                        )
                    }
                )
            }
        )

        val announcement = CloneRuntimeAnnouncement(
            enabled = config.announcementEnabled && config.announcement.title.isNotBlank(),
            title = config.announcement.title,
            content = config.announcement.content,
            contentIsHtml = config.announcement.contentIsHtml,
            linkUrl = config.announcement.linkUrl.orEmpty(),
            linkText = config.announcement.linkText.orEmpty(),
            showOnce = config.announcement.showOnce
        )

        val activation = CloneRuntimeActivation(
            enabled = config.activationEnabled,
            codes = config.activationCodes.map { it.code },
            requireEveryTime = config.activationRequireEveryTime,
            dialog = CloneRuntimeActivationDialog(
                title = config.activationDialogConfig.title,
                subtitle = config.activationDialogConfig.subtitle,
                inputLabel = config.activationDialogConfig.inputLabel,
                buttonText = config.activationDialogConfig.buttonText
            ),
            remote = CloneRuntimeRemoteActivation(
                enabled = config.activationRemoteConfig.enabled,
                verifyUrl = config.activationRemoteConfig.verifyUrl,
                offlinePolicy = config.activationRemoteConfig.offlinePolicy.name
            )
        )

        return CloneRuntimeConfig(
            targetPackage = targetPackage,
            appVersionCode = config.originalApp.versionCode,
            splash = CloneRuntimeSplash(
                enabled = splashAsset != null,
                asset = splashAsset,
                type = if (splash.type == SplashType.VIDEO) "VIDEO" else "IMAGE",
                durationSec = splash.duration,
                clickToSkip = splash.clickToSkip,
                orientation = if (splash.orientation == SplashOrientation.LANDSCAPE) "LANDSCAPE" else "PORTRAIT",
                fillScreen = splash.fillScreen,
                enableAudio = splash.enableAudio,
                videoStartMs = splash.videoStartMs,
                videoEndMs = splash.videoEndMs,
                showCountdown = splash.showCountdown
            ),
            activation = activation,
            announcement = announcement,
            ads = runtimeAds,
            labels = CloneRuntimeLabels(
                neverShowAgain = Strings.cloneRuntimeNeverShowAgain,
                closeCountdown = Strings.cloneRuntimeCloseCountdown,
                activationTitle = Strings.cloneRuntimeActivationTitle,
                activationSubtitle = Strings.cloneRuntimeActivationSubtitle,
                activationInputLabel = Strings.activationCode,
                activationButton = Strings.activate,
                activationInvalid = Strings.cloneRuntimeActivationInvalid,
                activationSuccess = Strings.activationSuccess,
                launchFailedTitle = Strings.cloneRuntimeLaunchFailedTitle,
                launchFailedMessage = Strings.cloneRuntimeLaunchFailedMessage,
                copyLog = Strings.cloneCopyLog,
                logCopied = Strings.cloneLogCopied,
                logEmpty = Strings.cloneLogEmpty,
                retry = Strings.retry,
                close = Strings.close,
                cancel = Strings.cancel,
                linkFailed = Strings.cloneRuntimeLinkFailed,
                linkUnsafe = Strings.cloneRuntimeLinkUnsafe,
                linksTitle = Strings.cloneRuntimeLinksTitle
            )
        )
    }

    fun hasAnyEnhancement(config: AppModifyConfig): Boolean {
        val hasSplash = config.splashEnabled && !config.splashConfig.mediaPath.isNullOrBlank()
        val hasActivation = config.activationEnabled &&
            (config.activationCodes.isNotEmpty() || config.activationRemoteConfig.enabled)
        val hasAnnouncement = config.announcementEnabled && config.announcement.title.isNotBlank()
        val hasAds = config.ads.enabled && config.ads.activeItems().isNotEmpty()
        return hasSplash || hasActivation || hasAnnouncement || hasAds
    }

    fun enhancementSummary(config: AppModifyConfig): List<String> {
        val items = mutableListOf<String>()
        if (config.splashEnabled && !config.splashConfig.mediaPath.isNullOrBlank()) items += "splash"
        if (config.activationEnabled &&
            (config.activationCodes.isNotEmpty() || config.activationRemoteConfig.enabled)
        ) {
            items += "activation"
        }
        if (config.announcementEnabled && config.announcement.title.isNotBlank()) items += "announcement"
        if (config.ads.enabled && config.ads.activeItems().isNotEmpty()) items += "ads"
        return items
    }
}
