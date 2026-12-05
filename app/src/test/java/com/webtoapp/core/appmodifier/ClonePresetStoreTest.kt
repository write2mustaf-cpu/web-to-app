package com.webtoapp.core.appmodifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClonePresetStoreTest {

    private fun preset(name: String, createdAt: Long = 1L) = ClonePreset(
        id = "id-$name",
        name = name,
        createdAt = createdAt,
        settings = CloneSettingsSnapshot(
            appName = "$name app",
            packageName = "com.example.$name",
            splashEnabled = true,
            activationEnabled = true,
            ads = CloneAdConfig(enabled = true, items = listOf(CloneAdItem(title = "Promo")))
        ),
        removedPermissions = listOf("android.permission.CAMERA"),
        outputFileName = "$name.apk"
    )

    @Test
    fun `encode and decode round trip keeps the settings`() {
        val presets = listOf(preset("alpha"), preset("beta", 2L))
        val restored = ClonePresetStore.decode(ClonePresetStore.encode(presets))

        assertEquals(2, restored.size)
        val alpha = restored.first { it.name == "alpha" }
        assertEquals("com.example.alpha", alpha.settings.packageName)
        assertTrue(alpha.settings.splashEnabled)
        assertTrue(alpha.settings.activationEnabled)
        assertTrue(alpha.settings.ads.enabled)
        assertEquals("Promo", alpha.settings.ads.items.single().title)
        assertEquals(listOf("android.permission.CAMERA"), alpha.removedPermissions)
        assertEquals("alpha.apk", alpha.outputFileName)
    }

    @Test
    fun `decode rejects garbage without throwing`() {
        assertTrue(ClonePresetStore.decode("").isEmpty())
        assertTrue(ClonePresetStore.decode("not json").isEmpty())
        assertTrue(ClonePresetStore.decode("""{"schemaVersion":1}""").isEmpty())
        assertTrue(ClonePresetStore.decode("""{"presets":"wrong type"}""").isEmpty())
    }

    @Test
    fun `decode drops unnamed entries`() {
        val json = ClonePresetStore.encode(listOf(preset("keep"), preset("   ")))
        val restored = ClonePresetStore.decode(json)
        assertEquals(listOf("keep"), restored.map { it.name })
    }

    @Test
    fun `merge import replaces presets with the same name`() {
        val current = listOf(preset("alpha", 10L), preset("beta", 20L))
        val imported = listOf(preset("alpha", 30L).copy(outputFileName = "new.apk"))

        val merged = ClonePresetStore.mergeImport(current, imported)

        assertEquals(2, merged.size)
        assertEquals("new.apk", merged.first { it.name == "alpha" }.outputFileName)
        assertEquals("beta", merged.first { it.name == "beta" }.name)
    }

    @Test
    fun `merge import keeps the newest presets within the cap`() {
        val current = (1..ClonePresetStore.MAX_PRESETS).map { preset("old$it", it.toLong()) }
        val imported = listOf(preset("fresh", 9_999L))

        val merged = ClonePresetStore.mergeImport(current, imported)

        assertEquals(ClonePresetStore.MAX_PRESETS, merged.size)
        assertEquals("fresh", merged.first().name)
    }

    @Test
    fun `decode caps the number of presets`() {
        val many = (1..(ClonePresetStore.MAX_PRESETS + 10)).map { preset("p$it", it.toLong()) }
        val restored = ClonePresetStore.decode(ClonePresetStore.encode(many))
        assertEquals(ClonePresetStore.MAX_PRESETS, restored.size)
    }
}
