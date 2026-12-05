package com.webtoapp.core.appmodifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CloneSourceAnalyzerTest {

    @Test
    fun `architectures are read from the apk lib directory`() {
        val apk = File.createTempFile("clone-src", ".apk").apply { deleteOnExit() }
        ZipOutputStream(apk.outputStream()).use { zip ->
            listOf(
                "AndroidManifest.xml",
                "classes.dex",
                "lib/arm64-v8a/libfoo.so",
                "lib/arm64-v8a/libbar.so",
                "lib/x86/libfoo.so",
                "assets/readme.txt"
            ).forEach { name ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
        }

        assertEquals(listOf("arm64-v8a", "x86"), CloneSourceAnalyzer.architecturesOf(apk.absolutePath))
    }

    @Test
    fun `missing apk yields no architectures`() {
        assertTrue(CloneSourceAnalyzer.architecturesOf("/definitely/not/here.apk").isEmpty())
    }

    @Test
    fun `non apk file yields no architectures`() {
        val broken = File.createTempFile("clone-src-broken", ".apk").apply {
            deleteOnExit()
            writeText("not a zip")
        }
        assertTrue(CloneSourceAnalyzer.architecturesOf(broken.absolutePath).isEmpty())
    }

    @Test
    fun `risky permissions are detected by suffix`() {
        assertTrue(CloneSourceAnalysis.isRisky("android.permission.CAMERA"))
        assertTrue(CloneSourceAnalysis.isRisky("android.permission.READ_SMS"))
        assertTrue(CloneSourceAnalysis.isRisky("android.permission.QUERY_ALL_PACKAGES"))
        assertFalse(CloneSourceAnalysis.isRisky("android.permission.INTERNET"))
        assertFalse(CloneSourceAnalysis.isRisky("android.permission.VIBRATE"))
    }

    @Test
    fun `analysis exposes the risky subset of its permissions`() {
        val analysis = CloneSourceAnalysis(
            permissions = listOf(
                "android.permission.INTERNET",
                "android.permission.CAMERA",
                "android.permission.VIBRATE",
                "android.permission.ACCESS_FINE_LOCATION"
            )
        )
        assertEquals(
            listOf("android.permission.CAMERA", "android.permission.ACCESS_FINE_LOCATION"),
            analysis.riskyPermissions
        )
    }

    @Test
    fun `size formatting switches units`() {
        assertEquals("512 B", CloneSourceAnalyzer.formatSize(512))
        assertEquals("2 KB", CloneSourceAnalyzer.formatSize(2048))
        assertEquals("1.5 MB", CloneSourceAnalyzer.formatSize(1_572_864))
    }
}
