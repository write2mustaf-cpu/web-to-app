package com.webtoapp.core.appmodifier

import com.google.common.truth.Truth.assertThat
import com.webtoapp.core.activation.ActivationCode
import com.webtoapp.data.model.Announcement
import com.webtoapp.data.model.SplashConfig
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CloneConfigContractTest {

    private val originalApp = InstalledAppInfo(
        packageName = "com.orig.app",
        appName = "Orig",
        versionName = "1.0",
        versionCode = 7,
        icon = null,
        apkPath = File("absent.apk").path,
        isSystemApp = false,
        installedTime = 0,
        updatedTime = 0,
        apkSize = 0,
        hasSplitApks = false
    )

    private fun config(
        splash: Boolean = false,
        activation: Boolean = false,
        announcement: Boolean = false,
        ads: CloneAdConfig = CloneAdConfig()
    ) = AppModifyConfig(
        originalApp = originalApp,
        newAppName = "Copy",
        splashEnabled = splash,
        splashConfig = SplashConfig(mediaPath = "/tmp/missing_splash.png", duration = 4),
        activationEnabled = activation,
        activationCodes = listOf(ActivationCode(code = "ABC-123")),
        announcementEnabled = announcement,
        announcement = Announcement(title = "Hello", content = "World"),
        ads = ads
    )

    @Test
    fun `runtime config targets the new package and uses schema version 2`() {
        val runtime = CloneConfigBuilder.buildRuntimeConfig(
            config(activation = true),
            CloneMediaPlan(),
            "com.orig.app.copy"
        )

        assertThat(runtime.schemaVersion).isEqualTo(2)
        assertThat(runtime.targetPackage).isEqualTo("com.orig.app.copy")
        assertThat(runtime.activation.enabled).isTrue()
        assertThat(runtime.activation.codes).containsExactly("ABC-123")
    }

    @Test
    fun `runtime config always carries the labels the launcher needs`() {
        val runtime = CloneConfigBuilder.buildRuntimeConfig(
            config(announcement = true),
            CloneMediaPlan(),
            "com.orig.app.copy"
        )

        assertThat(runtime.labels.activationTitle).isNotEmpty()
        assertThat(runtime.labels.activationSubtitle).isNotEmpty()
        assertThat(runtime.labels.activationInputLabel).isNotEmpty()
        assertThat(runtime.labels.activationButton).isNotEmpty()
        assertThat(runtime.labels.activationInvalid).isNotEmpty()
        assertThat(runtime.labels.launchFailedTitle).isNotEmpty()
        assertThat(runtime.labels.launchFailedMessage).isNotEmpty()
        assertThat(runtime.labels.copyLog).isNotEmpty()
        assertThat(runtime.labels.retry).isNotEmpty()
        assertThat(runtime.labels.close).isNotEmpty()
        assertThat(runtime.labels.cancel).isNotEmpty()
        assertThat(runtime.labels.neverShowAgain).isNotEmpty()
        assertThat(runtime.labels.closeCountdown).contains("%d")
    }

    @Test
    fun `json round trip keeps the labels block the runtime parses`() {
        val runtime = CloneConfigBuilder.buildRuntimeConfig(
            config(activation = true, ads = CloneAdConfig.of(CloneAdItem(title = "Promo"))),
            CloneMediaPlan(),
            "com.orig.app.copy"
        )

        val json = runtime.toJson()
        assertThat(json).contains("\"labels\"")
        assertThat(json).contains("\"launchFailedTitle\"")
        assertThat(json).contains("\"activationInputLabel\"")
        assertThat(json).contains("\"closeCountdown\"")

        val parsed = CloneRuntimeConfig.fromJson(json)
        assertThat(parsed).isNotNull()
        assertThat(parsed!!.labels.activationTitle).isEqualTo(runtime.labels.activationTitle)
        assertThat(parsed.labels.retry).isEqualTo(runtime.labels.retry)
        assertThat(parsed.ads.items).hasSize(1)
        assertThat(parsed.ads.items.first().title).isEqualTo("Promo")
    }

    @Test
    fun `splash without an embedded asset is disabled instead of failing the build`() {
        val media = CloneMediaPlan()
        val runtime = CloneConfigBuilder.buildRuntimeConfig(
            config(splash = true),
            media,
            "com.orig.app.copy"
        )

        assertThat(runtime.splash.enabled).isFalse()
        assertThat(runtime.splash.asset).isNull()
        assertThat(media.media).isEmpty()
    }

    @Test
    fun `enhancement detection matches what the build embeds`() {
        assertThat(CloneConfigBuilder.hasAnyEnhancement(config())).isFalse()
        assertThat(CloneConfigBuilder.hasAnyEnhancement(config(activation = true))).isTrue()
        assertThat(CloneConfigBuilder.hasAnyEnhancement(config(announcement = true))).isTrue()
        assertThat(
            CloneConfigBuilder.hasAnyEnhancement(
                config(ads = CloneAdConfig.of(CloneAdItem(title = "Promo")))
            )
        ).isTrue()
        assertThat(
            CloneConfigBuilder.hasAnyEnhancement(
                config(ads = CloneAdConfig(enabled = true, items = listOf(CloneAdItem())))
            )
        ).isFalse()
    }

    @Test
    fun `needs launch screen follows the enabled blocks`() {
        assertThat(config().let {
            CloneConfigBuilder.buildRuntimeConfig(it, CloneMediaPlan(), "com.x.y")
        }.needsLaunchScreen()).isFalse()

        val withAd = CloneConfigBuilder.buildRuntimeConfig(
            config(ads = CloneAdConfig.of(CloneAdItem(title = "Promo"))),
            CloneMediaPlan(),
            "com.x.y"
        )
        assertThat(withAd.needsLaunchScreen()).isTrue()
    }

    @Test
    fun `active ads are filtered and ordered by priority`() {
        val config = CloneAdConfig(
            enabled = true,
            items = listOf(
                CloneAdItem(id = "low", title = "Low", priority = 1),
                CloneAdItem(id = "off", title = "Off", enabled = false, priority = 99),
                CloneAdItem(id = "empty", title = ""),
                CloneAdItem(id = "high", title = "High", priority = 10)
            )
        )

        assertThat(config.activeItems().map { it.id }).containsExactly("high", "low").inOrder()
    }

    @Test
    fun `sanitized ad items clamp appearance and drop empty buttons`() {
        val item = CloneAdItem(
            title = "Promo",
            buttons = listOf(
                CloneAdButton(label = "OK"),
                CloneAdButton(label = ""),
                CloneAdButton(label = "A"),
                CloneAdButton(label = "B"),
                CloneAdButton(label = "C")
            ),
            appearance = CloneAdAppearance(cornerRadiusDp = 999, elevationDp = -4, dimAlpha = 3f),
            schedule = CloneAdSchedule(everyNLaunches = 0)
        ).sanitized()

        assertThat(item.buttons.map { it.label }).containsExactly("OK", "A", "B")
        assertThat(item.appearance.cornerRadiusDp).isEqualTo(48)
        assertThat(item.appearance.elevationDp).isEqualTo(0)
        assertThat(item.appearance.dimAlpha).isEqualTo(0.9f)
        assertThat(item.schedule.everyNLaunches).isEqualTo(1)
    }

    @Test
    fun `ad presets produce displayable items`() {
        CloneAdTemplate.entries.forEach { template ->
            val item = CloneAdConfig.preset(template, "My app")
            assertThat(item.template).isEqualTo(template)
            if (template != CloneAdTemplate.NONE) {
                assertThat(item.hasContent()).isTrue()
            }
        }
    }
}
