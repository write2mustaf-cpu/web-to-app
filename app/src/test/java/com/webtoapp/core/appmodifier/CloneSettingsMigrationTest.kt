package com.webtoapp.core.appmodifier

import com.google.common.truth.Truth.assertThat
import com.webtoapp.data.model.SplashConfig
import com.webtoapp.data.model.SplashType
import org.junit.Test

class CloneSettingsMigrationTest {

    @Test
    fun `current schema round trips every preserved setting`() {
        val snapshot = CloneSettingsSnapshot(
            appName = "Copy",
            packageName = "com.orig.app.copy",
            splashEnabled = true,
            splash = SplashConfig(mediaPath = "/data/splash.png", duration = 6),
            activationEnabled = true,
            activationCodes = listOf("AAA-111", "BBB-222"),
            activationRequireEveryTime = true,
            announcementEnabled = true,
            ads = CloneAdConfig.of(CloneAdItem(id = "ad1", title = "Promo", priority = 5))
        )

        val restored = CloneSettingsStore.migrate(CloneSettingsStore.toJson(snapshot))

        assertThat(restored).isNotNull()
        assertThat(restored!!.schemaVersion).isEqualTo(CloneSettingsStore.SCHEMA_VERSION)
        assertThat(restored.appName).isEqualTo("Copy")
        assertThat(restored.packageName).isEqualTo("com.orig.app.copy")
        assertThat(restored.splashEnabled).isTrue()
        assertThat(restored.splash.mediaPath).isEqualTo("/data/splash.png")
        assertThat(restored.splash.duration).isEqualTo(6)
        assertThat(restored.activationEnabled).isTrue()
        assertThat(restored.activationCodes).containsExactly("AAA-111", "BBB-222").inOrder()
        assertThat(restored.activationRequireEveryTime).isTrue()
        assertThat(restored.announcementEnabled).isTrue()
        assertThat(restored.ads.items).hasSize(1)
        assertThat(restored.ads.items.first().title).isEqualTo("Promo")
    }

    @Test
    fun `activation codes survive as models for the editor`() {
        val snapshot = CloneSettingsSnapshot(activationCodes = listOf("CODE-1"))

        assertThat(snapshot.activationCodesAsModels().map { it.code }).containsExactly("CODE-1")
    }

    @Test
    fun `legacy settings written under the old field names are migrated`() {
        val legacy = """
            {
              "schemaVersion": 1,
              "newAppName": "Old copy",
              "newPackageName": "com.orig.app.old",
              "splashEnabled": true,
              "splashConfig": {"type": "VIDEO", "mediaPath": "/data/old.mp4", "duration": 5},
              "activationEnabled": true,
              "activationCodes": [{"code": "OLD-1"}, {"code": "OLD-2"}],
              "activationRequireEveryTime": true,
              "activationDialogConfig": {"title": "T", "subtitle": "S", "inputLabel": "I", "buttonText": "B"},
              "announcementEnabled": true,
              "announcement": {"title": "News", "content": "Body"},
              "ads": {"enabled": true, "items": [{"id": "a1", "title": "Promo"}]}
            }
        """.trimIndent()

        val restored = CloneSettingsStore.migrate(legacy)

        assertThat(restored).isNotNull()
        assertThat(restored!!.schemaVersion).isEqualTo(CloneSettingsStore.SCHEMA_VERSION)
        assertThat(restored.appName).isEqualTo("Old copy")
        assertThat(restored.packageName).isEqualTo("com.orig.app.old")
        assertThat(restored.splashEnabled).isTrue()
        assertThat(restored.splash.type).isEqualTo(SplashType.VIDEO)
        assertThat(restored.splash.mediaPath).isEqualTo("/data/old.mp4")
        assertThat(restored.activationCodes).containsExactly("OLD-1", "OLD-2").inOrder()
        assertThat(restored.activationRequireEveryTime).isTrue()
        assertThat(restored.activationDialog.title).isEqualTo("T")
        assertThat(restored.announcement.title).isEqualTo("News")
        assertThat(restored.ads.items.map { it.title }).containsExactly("Promo")
    }

    @Test
    fun `legacy plain string activation codes are migrated`() {
        val restored = CloneSettingsStore.migrate(
            """{"activationEnabled":true,"activationCodes":["PLAIN-1"]}"""
        )

        assertThat(restored!!.activationCodes).containsExactly("PLAIN-1")
    }

    @Test
    fun `broken json is ignored instead of crashing the editor`() {
        assertThat(CloneSettingsStore.migrate("{not json")).isNull()
        assertThat(CloneSettingsStore.migrate("")).isNull()
        assertThat(CloneSettingsStore.migrate(null)).isNull()
    }

    @Test
    fun `missing fields fall back to defaults`() {
        val restored = CloneSettingsStore.migrate("""{"schemaVersion":2}""")

        assertThat(restored).isNotNull()
        assertThat(restored!!.appName).isEmpty()
        assertThat(restored.splashEnabled).isFalse()
        assertThat(restored.activationCodes).isEmpty()
        assertThat(restored.ads.enabled).isFalse()
    }
}
