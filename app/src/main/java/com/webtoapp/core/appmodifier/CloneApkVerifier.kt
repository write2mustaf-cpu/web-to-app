package com.webtoapp.core.appmodifier

import com.webtoapp.core.apkbuilder.ZipAligner
import com.webtoapp.core.logging.AppLogger
import java.io.File
import java.util.zip.ZipFile

data class CloneVerificationIssue(
    val key: String,
    val message: String,
    val blocking: Boolean
)

data class CloneVerificationResult(
    val issues: List<CloneVerificationIssue>,
    val packageName: String? = null,
    val launcherActivity: String? = null,
    val signed: Boolean = false,
    val aligned: Boolean = false
) {

    val blockingIssues: List<CloneVerificationIssue> get() = issues.filter { it.blocking }

    val passed: Boolean get() = blockingIssues.isEmpty()

    fun summary(): String = issues.joinToString("\n") { issue ->
        (if (issue.blocking) "FAIL " else "WARN ") + issue.key + ": " + issue.message
    }
}

data class CloneVerificationRequest(
    val apkFile: File,
    val expectedPackage: String,
    val expectLauncherInjection: Boolean,
    val expectConfigAsset: Boolean,
    val expectedMediaAssets: List<String> = emptyList(),
    val expectCloneLauncherDex: Boolean = false
)

object CloneApkVerifier {

    private const val TAG = "CloneApkVerifier"
    private const val CLONE_LAUNCHER_DESCRIPTOR = "Lcom/webtoapp/clone/CloneLauncherActivity;"

    fun verify(request: CloneVerificationRequest): CloneVerificationResult {
        val issues = mutableListOf<CloneVerificationIssue>()
        val apk = request.apkFile

        if (!apk.isFile) {
            return CloneVerificationResult(
                listOf(
                    CloneVerificationIssue(
                        key = "apk",
                        message = "APK was not written to ${apk.absolutePath}",
                        blocking = true
                    )
                )
            )
        }
        if (apk.length() <= 0L) {
            return CloneVerificationResult(
                listOf(CloneVerificationIssue("apk", "APK is empty", blocking = true))
            )
        }

        var packageName: String? = null
        var launcherActivity: String? = null
        var signed = false

        try {
            ZipFile(apk).use { zip ->
                val entries = zip.entries().asSequence()
                    .filterNot { it.isDirectory }
                    .associateBy { it.name }

                val manifestEntry = entries["AndroidManifest.xml"]
                if (manifestEntry == null) {
                    issues += CloneVerificationIssue(
                        "manifest", "AndroidManifest.xml is missing", blocking = true
                    )
                } else {
                    val manifestBytes = zip.getInputStream(manifestEntry).readBytes()
                    if (manifestBytes.isEmpty()) {
                        issues += CloneVerificationIssue(
                            "manifest", "AndroidManifest.xml is empty", blocking = true
                        )
                    } else {
                        val inspection = CloneManifestRewriter().inspect(manifestBytes)
                        if (inspection == null) {
                            issues += CloneVerificationIssue(
                                "manifest", "AndroidManifest.xml could not be parsed", blocking = true
                            )
                        } else {
                            packageName = inspection.packageName
                            launcherActivity = inspection.launcherActivity
                            if (inspection.packageName != request.expectedPackage) {
                                issues += CloneVerificationIssue(
                                    "identity",
                                    "Manifest package is ${inspection.packageName} but ${request.expectedPackage} was requested",
                                    blocking = true
                                )
                            }
                            if (!inspection.hasApplication) {
                                issues += CloneVerificationIssue(
                                    "manifest", "<application> is missing", blocking = true
                                )
                            }
                            if (inspection.launcherActivity == null) {
                                issues += CloneVerificationIssue(
                                    "entry",
                                    "No MAIN/LAUNCHER activity is declared; the copy would not appear in the launcher",
                                    blocking = true
                                )
                            }
                            if (request.expectLauncherInjection && !inspection.hasCloneLauncher) {
                                issues += CloneVerificationIssue(
                                    "entry",
                                    "Launch screen activity was not injected into the manifest",
                                    blocking = true
                                )
                            }
                        }
                    }
                }

                if (entries["resources.arsc"] == null) {
                    issues += CloneVerificationIssue(
                        "resources", "resources.arsc is missing", blocking = true
                    )
                }

                val dexEntries = entries.keys.filter { it.matches(Regex("^classes\\d*\\.dex$")) }
                if (dexEntries.isEmpty()) {
                    issues += CloneVerificationIssue("dex", "No classes.dex in APK", blocking = true)
                }

                if (request.expectCloneLauncherDex) {
                    val hasLauncherClass = dexEntries.any { name ->
                        entries[name]?.let { entry ->
                            dexContains(zip.getInputStream(entry).readBytes(), CLONE_LAUNCHER_DESCRIPTOR)
                        } ?: false
                    }
                    if (!hasLauncherClass) {
                        issues += CloneVerificationIssue(
                            "dex",
                            "Injected launch-screen classes are missing from the DEX",
                            blocking = true
                        )
                    }
                }

                if (request.expectConfigAsset) {
                    val configEntry = entries[CloneRuntimeConfig.ASSET_PATH]
                    if (configEntry == null) {
                        issues += CloneVerificationIssue(
                            "config", "${CloneRuntimeConfig.ASSET_PATH} is missing", blocking = true
                        )
                    } else {
                        val json = zip.getInputStream(configEntry).bufferedReader().use { it.readText() }
                        val runtimeConfig = CloneRuntimeConfig.fromJson(json)
                        if (runtimeConfig == null) {
                            issues += CloneVerificationIssue(
                                "config", "clone_config.json could not be parsed", blocking = true
                            )
                        } else if (runtimeConfig.targetPackage != request.expectedPackage) {
                            issues += CloneVerificationIssue(
                                "config",
                                "clone_config.json targets ${runtimeConfig.targetPackage} instead of ${request.expectedPackage}",
                                blocking = true
                            )
                        } else if (runtimeConfig.needsLaunchScreen() &&
                            runtimeConfig.labels.launchFailedTitle.isBlank()
                        ) {
                            issues += CloneVerificationIssue(
                                "config",
                                "clone_config.json carries a launch screen but no runtime labels",
                                blocking = true
                            )
                        }
                    }
                }

                request.expectedMediaAssets.forEach { asset ->
                    val entry = entries[asset]
                    if (entry == null || entry.size == 0L) {
                        issues += CloneVerificationIssue(
                            "media", "Embedded media $asset is missing", blocking = true
                        )
                    }
                }

                signed = entries.keys.any { name ->
                    name.startsWith("META-INF/") &&
                        (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA") ||
                            name.endsWith(".EC"))
                } || hasApkSigningBlock(apk)

                if (!signed) {
                    issues += CloneVerificationIssue(
                        "signature", "APK carries no v1 or v2 signature", blocking = true
                    )
                }
            }
        } catch (e: Exception) {
            AppLogger.e(TAG, "Verification failed: ${e.message}", e)
            issues += CloneVerificationIssue(
                "apk", "APK could not be opened: ${e.message ?: e::class.java.simpleName}", blocking = true
            )
        }

        val aligned = runCatching { ZipAligner.verifyAlignment(apk) }.getOrDefault(false)
        if (!aligned) {
            issues += CloneVerificationIssue(
                "alignment",
                "Stored entries are not 4-byte aligned; Android 11+ may refuse to parse resources",
                blocking = false
            )
        }

        return CloneVerificationResult(
            issues = issues,
            packageName = packageName,
            launcherActivity = launcherActivity,
            signed = signed,
            aligned = aligned
        )
    }

    private fun dexContains(dex: ByteArray, needle: String): Boolean {
        val target = needle.toByteArray(Charsets.US_ASCII)
        if (dex.size < target.size) return false
        val limit = dex.size - target.size
        var i = 0
        while (i <= limit) {
            if (dex[i] == target[0]) {
                var matched = true
                var j = 1
                while (j < target.size) {
                    if (dex[i + j] != target[j]) {
                        matched = false
                        break
                    }
                    j++
                }
                if (matched) return true
            }
            i++
        }
        return false
    }

    private fun hasApkSigningBlock(apk: File): Boolean {
        return try {
            java.io.RandomAccessFile(apk, "r").use { raf ->
                val length = raf.length()
                if (length < 32) return false
                raf.seek(length - 16)
                val tail = ByteArray(16)
                raf.readFully(tail)
                val magic = byteArrayOf(
                    0x41, 0x50, 0x4B, 0x20, 0x53, 0x69, 0x67, 0x20,
                    0x42, 0x6C, 0x6F, 0x63, 0x6B, 0x20, 0x34, 0x32
                )
                magic.indices.all { tail[it] == magic[it] }
            }
        } catch (e: Exception) {
            false
        }
    }
}
