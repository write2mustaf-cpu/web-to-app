package com.webtoapp.core.appmodifier

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import com.webtoapp.core.apkbuilder.ApkInstaller
import com.webtoapp.core.apkbuilder.ApkTemplate
import com.webtoapp.core.apkbuilder.ArscEditor
import com.webtoapp.core.apkbuilder.AxmlEditor
import com.webtoapp.core.apkbuilder.AxmlRebuilder
import com.webtoapp.core.apkbuilder.JarSigner
import com.webtoapp.core.apkbuilder.ZipAligner
import com.webtoapp.core.apkbuilder.ZipUtils
import com.webtoapp.core.i18n.Strings
import com.webtoapp.core.logging.AppLogger
import com.webtoapp.util.AppConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

internal fun apkUsesSignatureBoundEncryption(sourceApk: File): Boolean {
    return try {
        ZipFile(sourceApk).use { zip ->
            val entry = zip.getEntry("assets/${com.webtoapp.core.crypto.CryptoConstants.ENCRYPTION_META_FILE}")
                ?: return false
            val meta = zip.getInputStream(entry).bufferedReader().use { it.readText() }
            val parsed = com.webtoapp.util.GsonProvider.gson.fromJson(
                meta,
                com.webtoapp.core.crypto.EncryptionMetadataRuntime::class.java
            )
            parsed != null && parsed.keyMode != "EMBEDDED"
        }
    } catch (e: Exception) {
        AppLogger.w("AppCloner", "Encryption metadata check failed: ${e.message}")
        false
    }
}

class AppCloner(private val context: Context) {

    companion object {
        private val SANITIZE_FILENAME_REGEX = AppConstants.SANITIZE_FILENAME_REGEX
        private const val CLONE_DEX_ASSET = "clone_host/clone_host.dex"
    }

    private sealed class BuildOutcome {
        data class Success(val apkPath: String) : BuildOutcome()
        data class Failure(val message: String) : BuildOutcome()
    }

    private val axmlEditor = AxmlEditor()
    private val axmlRebuilder = AxmlRebuilder()
    private val arscEditor = ArscEditor()
    private val manifestRewriter = CloneManifestRewriter()
    private val signer = JarSigner(context)

    private val outputDir = File(context.getExternalFilesDir(null), "cloned_apks").apply { mkdirs() }
    private val tempDir = File(context.cacheDir, "clone_temp").apply { mkdirs() }

    private val ICON_PATHS = listOf(
        "res/mipmap-mdpi-v4/ic_launcher.png" to 48,
        "res/mipmap-hdpi-v4/ic_launcher.png" to 72,
        "res/mipmap-xhdpi-v4/ic_launcher.png" to 96,
        "res/mipmap-xxhdpi-v4/ic_launcher.png" to 144,
        "res/mipmap-xxxhdpi-v4/ic_launcher.png" to 192
    )

    private val ROUND_ICON_PATHS = listOf(
        "res/mipmap-mdpi-v4/ic_launcher_round.png" to 48,
        "res/mipmap-hdpi-v4/ic_launcher_round.png" to 72,
        "res/mipmap-xhdpi-v4/ic_launcher_round.png" to 96,
        "res/mipmap-xxhdpi-v4/ic_launcher_round.png" to 144,
        "res/mipmap-xxxhdpi-v4/ic_launcher_round.png" to 192
    )

    suspend fun cloneAndInstall(
        config: AppModifyConfig,
        onProgress: (Int, String) -> Unit = { _, _ -> }
    ): AppModifyResult = withContext(Dispatchers.IO) {

        val report = CloneBuildReport()
        report.begin()

        val progress: suspend (Int, String) -> Unit = { value, label ->
            withContext(Dispatchers.Main) {
                runCatching { onProgress(value, label) }
                    .onFailure { AppLogger.e("AppCloner", "Progress callback error: ${it.message}") }
            }
        }

        try {
            report.start("preflight", Strings.cloneStepPreflight)
            val preflightError = preflightError(config)
            if (preflightError != null) {
                report.failed("preflight", preflightError)
                report.finish()
                return@withContext AppModifyResult.Error(preflightError, report)
            }

            val sourceApk = File(config.originalApp.apkPath)
            val newPackageName = resolveClonePackageName(config)
            if (newPackageName == null) {
                val message = resolveClonePackageError(config)
                report.failed("preflight", message)
                report.finish()
                return@withContext AppModifyResult.Error(message, report)
            }

            val hasEnhancements = CloneConfigBuilder.hasAnyEnhancement(config)
            val dex = if (hasEnhancements) loadCloneHostDex() else null
            if (hasEnhancements && dex == null) {
                report.failed("payload", Strings.cloneErrorEnhancementUnavailable)
                report.finish()
                return@withContext AppModifyResult.Error(
                    Strings.cloneErrorEnhancementUnavailable,
                    report
                )
            }

            val plan = CloneCompatibility.plan(
                hasEnhancements = hasEnhancements,
                canInstallInApp = ApkInstaller.canInstallFromThisApp(context)
            )
            report.done(
                "preflight",
                "${config.originalApp.packageName} → $newPackageName · " +
                    "sdk=${plan.environment.sdkInt} · ${plan.environment.manufacturer}"
            )
            report.note(
                Strings.cloneNoteStrategy(
                    plan.strategies.joinToString(" → ") { it.name }
                )
            )
            report.note(
                Strings.cloneNoteIncluded(
                    CloneConfigBuilder.enhancementSummary(config).joinToString(" · ")
                )
            )

            progress(10, Strings.cloneStepRepackaging)

            var lastFailure: String? = null
            for (strategy in plan.strategies) {
                report.start("build", Strings.cloneStepRepackaging)
                val outcome = attemptBuild(
                    config = config,
                    strategy = strategy,
                    newPackageName = newPackageName,
                    sourceApk = sourceApk,
                    dex = dex,
                    report = report,
                    progress = progress
                )
                if (outcome is BuildOutcome.Success && hasEnhancements && strategy != CloneStrategy.FULL) {
                    lastFailure = Strings.cloneErrorEnhancementUnavailable
                    report.note(Strings.cloneNoteStrategyFailed(strategy.name, lastFailure))
                    File(outcome.apkPath).delete()
                    continue
                }
                if (outcome is BuildOutcome.Success) {
                    report.done("build", "${strategy.name} · ${File(outcome.apkPath).length()} bytes")
                    val apkFile = applyOutputName(File(outcome.apkPath), config.outputFileName)
                    progress(90, Strings.cloneStepInstalling)
                    report.start("install", Strings.cloneStepInstalling)
                    val installerLaunched = withContext(Dispatchers.Main) {
                        runCatching { ApkInstaller.install(context, apkFile) }
                            .getOrDefault(false)
                    }
                    report.done(
                        "install",
                        if (installerLaunched) Strings.cloneStepInstallerOpened
                        else Strings.cloneStepInstallerManual
                    )
                    report.finish()
                    progress(100, Strings.done)
                    return@withContext AppModifyResult.CloneSuccess(
                        apkPath = apkFile.absolutePath,
                        installerLaunched = installerLaunched,
                        strategy = strategy,
                        report = report
                    )
                }
                lastFailure = (outcome as BuildOutcome.Failure).message
                report.note(Strings.cloneNoteStrategyFailed(strategy.name, lastFailure))
            }

            report.failed("build", lastFailure ?: Strings.failed)
            report.finish()
            AppModifyResult.Error(lastFailure ?: Strings.failed, report)
        } catch (e: Exception) {
            AppLogger.e("AppCloner", "Clone failed", e)
            report.failed("build", e.message ?: e.javaClass.simpleName)
            report.finish()
            AppModifyResult.Error(e.message ?: Strings.failed, report)
        } finally {
            cleanupStaleTempDirs()
        }
    }

    private fun preflightError(config: AppModifyConfig): String? {
        if (config.originalApp.hasSplitApks) return Strings.appModifierSplitApkUnsupported
        val sourceApk = File(config.originalApp.apkPath)
        if (!sourceApk.isFile || sourceApk.length() <= 0L) return Strings.cloneErrorSourceMissing
        if (apkUsesSignatureBoundEncryption(sourceApk)) {
            return Strings.appModifierCloneEncryptedUnsupported
        }
        return null
    }

    private fun applyOutputName(apk: File, requested: String?): File {
        val raw = requested?.trim().orEmpty()
        if (raw.isEmpty()) return apk
        val safe = raw
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_', '.')
        if (safe.isEmpty()) return apk
        val fileName = if (safe.endsWith(".apk", ignoreCase = true)) safe else "$safe.apk"
        val target = File(outputDir, fileName)
        return runCatching {
            if (target.exists()) target.delete()
            apk.copyTo(target, overwrite = true)
            apk.delete()
            target
        }.getOrElse {
            AppLogger.w("AppCloner", "Could not rename output to $fileName: ${it.message}")
            apk
        }
    }

    private suspend fun attemptBuild(
        config: AppModifyConfig,
        strategy: CloneStrategy,
        newPackageName: String,
        sourceApk: File,
        dex: ByteArray?,
        report: CloneBuildReport,
        progress: suspend (Int, String) -> Unit
    ): BuildOutcome {
        val workDir = File(tempDir, "build_${strategy.name}_${System.nanoTime()}").apply { mkdirs() }
        val unsignedApk = File(workDir, "unsigned.apk")
        val signedApk = File(
            outputDir,
            "${sanitizeFileName(config.newAppName)}_${newPackageName.takeLast(8)}.apk"
        )
        var iconBitmap: Bitmap? = null
        var succeeded = false

        try {
            signedApk.delete()
            progress(20, Strings.cloneStepIdentity)
            iconBitmap = runCatching {
                config.newIconPath?.let { loadBitmapFromPath(it) }
                    ?: config.originalApp.icon?.let { drawableToBitmap(it) }
            }.getOrNull()

            val media = CloneMediaPlan()
            val runtimeConfig = if (strategy == CloneStrategy.FULL) {
                CloneConfigBuilder.buildRuntimeConfig(config, media, newPackageName)
            } else null

            progress(35, Strings.cloneStepRepackaging)
            val launcherActivity = modifyApk(
                sourceApk = sourceApk,
                outputApk = unsignedApk,
                originalPackageName = config.originalApp.packageName,
                newPackageName = newPackageName,
                originalAppName = config.originalApp.appName,
                newAppName = config.newAppName,
                iconBitmap = iconBitmap,
                injectDex = dex.takeIf { strategy == CloneStrategy.FULL },
                runtimeConfig = runtimeConfig,
                mediaEntries = if (strategy == CloneStrategy.FULL) media.media else emptyList(),
                useManifestRewriter = strategy == CloneStrategy.FULL,
                removedPermissions = config.removedPermissions.toSet()
            )

            if (strategy == CloneStrategy.FULL && launcherActivity.isNullOrBlank()) {
                return BuildOutcome.Failure(Strings.cloneErrorLauncherNotFound)
            }

            progress(55, Strings.cloneStepAlign)
            if (!ZipAligner.alignInPlace(unsignedApk)) {
                report.note(Strings.cloneNoteAlignFailed)
            }

            progress(70, Strings.cloneStepSigning)
            val signed = runCatching { signer.sign(unsignedApk, signedApk) }.getOrDefault(false)
            if (!signed || !signedApk.isFile || signedApk.length() <= 0L) {
                return BuildOutcome.Failure(Strings.cloneErrorSignFailed)
            }
            debugApkStructure(signedApk)

            progress(80, Strings.cloneStepVerifying)
            val verification = CloneApkVerifier.verify(
                CloneVerificationRequest(
                    apkFile = signedApk,
                    expectedPackage = newPackageName,
                    expectLauncherInjection = strategy == CloneStrategy.FULL,
                    expectConfigAsset = strategy == CloneStrategy.FULL,
                    expectedMediaAssets = media.media.map { "assets/${it.assetName}" },
                    expectCloneLauncherDex = strategy == CloneStrategy.FULL && dex != null
                )
            )
            if (!verification.passed) {
                return BuildOutcome.Failure(verification.blockingIssues.joinToString("; ") { it.message })
            }
            verification.issues.filterNot { it.blocking }.forEach { issue ->
                report.note("${issue.key}: ${issue.message}")
            }
            report.note(Strings.cloneNoteVerified(verification.launcherActivity ?: "-"))

            succeeded = true
            return BuildOutcome.Success(signedApk.absolutePath)
        } catch (e: Exception) {
            AppLogger.e("AppCloner", "Build attempt ${strategy.name} failed", e)
            return BuildOutcome.Failure(e.message ?: e.javaClass.simpleName)
        } finally {
            iconBitmap?.recycle()
            unsignedApk.delete()
            workDir.deleteRecursively()
            if (!succeeded) signedApk.delete()
        }
    }

    private fun loadCloneHostDex(): ByteArray? {
        return try {
            context.assets.open(CLONE_DEX_ASSET).use { it.readBytes() }
        } catch (e: Exception) {
            AppLogger.w("AppCloner", "clone_host dex asset not found: ${e.message}")
            null
        }
    }

    private fun resolveClonePackageName(config: AppModifyConfig): String? {
        val requested = config.newPackageName?.trim().orEmpty()
        val candidate = requested.ifBlank {
            ClonePackageNames.generate(config.originalApp.packageName)
        }
        if (!ClonePackageNames.isValid(candidate)) return null
        if (candidate == config.originalApp.packageName) return null
        if (isPackageInstalled(candidate)) return null
        return candidate
    }

    private fun resolveClonePackageError(config: AppModifyConfig): String {
        val requested = config.newPackageName?.trim().orEmpty()
        if (requested.isNotBlank() && !ClonePackageNames.isValid(requested)) {
            return Strings.packageNameInvalidFormat
        }
        return Strings.appModifierPackageInUse
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
        }.isSuccess
    }

    private fun modifyApk(
        sourceApk: File,
        outputApk: File,
        originalPackageName: String,
        newPackageName: String,
        originalAppName: String,
        newAppName: String,
        iconBitmap: Bitmap?,
        injectDex: ByteArray? = null,
        runtimeConfig: CloneRuntimeConfig? = null,
        mediaEntries: List<CloneMediaEntry> = emptyList(),
        useManifestRewriter: Boolean = false,
        removedPermissions: Set<String> = emptySet()
    ): String? {
        var originalLauncherActivity: String? = null

        ZipFile(sourceApk).use { zipIn ->
            ZipOutputStream(FileOutputStream(outputApk)).use { zipOut ->
                val entries = zipIn.entries().toList()
                    .sortedWith(compareBy<ZipEntry> { it.name != "resources.arsc" })
                val entryNames = entries.map { it.name }.toSet()

                val existingDexNumbers = entryNames.mapNotNull { name ->
                    if (name.matches(Regex("^classes\\d*\\.dex$"))) {
                        if (name == "classes.dex") 1
                        else name.removePrefix("classes").removeSuffix(".dex").toIntOrNull()
                    } else null
                }.sorted()
                val nextDexNumber = (existingDexNumbers.maxOrNull() ?: 0) + 1
                val newDexName = "classes${nextDexNumber}.dex"

                entries.forEach { entry ->
                    when {

                        isV1SignatureEntry(entry.name) -> {
                        }

                        entry.name == "AndroidManifest.xml" -> {
                            val originalData = zipIn.getInputStream(entry).readBytes()
                            var modifiedData: ByteArray
                            if (useManifestRewriter) {
                                val rewriteResult = manifestRewriter.rewrite(
                                    originalData,
                                    originalPackageName,
                                    newPackageName,
                                    removedPermissions
                                )
                                modifiedData = rewriteResult.axmlData
                                originalLauncherActivity = rewriteResult.originalLauncherActivity
                            } else if (originalPackageName == "com.webtoapp") {
                                modifiedData = axmlEditor.modifyPackageName(originalData, newPackageName)
                            } else {
                                modifiedData = axmlRebuilder.expandAndModify(
                                    originalData,
                                    originalPackageName,
                                    newPackageName
                                )
                            }

                            if (newAppName.isNotBlank()) {
                                modifiedData = axmlRebuilder.setAppLabel(modifiedData, newAppName)
                            }
                            writeEntryDeflated(zipOut, entry.name, modifiedData)
                        }

                        entry.name == "resources.arsc" -> {
                            try {
                                val originalData = zipIn.getInputStream(entry).readBytes()
                                var modifiedData = arscEditor.modifyAppName(
                                    originalData, originalAppName, newAppName
                                )
                                modifiedData = arscEditor.modifyIconPathsToPng(modifiedData)
                                writeEntryStored(zipOut, entry.name, modifiedData)
                            } catch (e: Exception) {
                                AppLogger.e("AppCloner", "Failed to modify resources.arsc: ${e.message}", e)
                                copyEntry(zipIn, zipOut, entry)
                            }
                        }

                        runtimeConfig != null && entry.name == CloneRuntimeConfig.ASSET_PATH -> {
                        }

                        runtimeConfig != null && entry.name.startsWith("assets/clone_media/") -> {
                        }

                        runtimeConfig != null && (
                            entry.name == "assets/splash_media.png" ||
                                entry.name == "assets/splash_media.mp4"
                            ) -> {
                        }

                        iconBitmap != null && isIconEntry(entry.name) -> {
                            replaceIconEntry(zipOut, entry.name, iconBitmap)
                        }

                        else -> {
                            copyEntry(zipIn, zipOut, entry)
                        }
                    }
                }

                if (injectDex != null) {
                    writeEntryDeflated(zipOut, newDexName, injectDex)
                }

                if (runtimeConfig != null) {
                    val finalConfig = runtimeConfig.withLauncherActivity(originalLauncherActivity)
                    writeEntryDeflated(
                        zipOut,
                        CloneRuntimeConfig.ASSET_PATH,
                        finalConfig.toJson().toByteArray(Charsets.UTF_8)
                    )
                }

                mediaEntries.forEach { media ->
                    if (media.source.isFile) {
                        writeEntryDeflated(
                            zipOut,
                            "assets/${media.assetName}",
                            media.source.readBytes()
                        )
                    }
                }

                if (iconBitmap != null &&
                    entryNames.contains("res/drawable/ic_launcher_foreground.xml")
                ) {
                    addAdaptiveIconPngs(zipOut, iconBitmap, entryNames)
                }
            }
        }
        return originalLauncherActivity
    }

    private fun cleanupStaleTempDirs() {
        runCatching {
            tempDir.listFiles()?.forEach { dir ->
                if (dir.isDirectory && System.currentTimeMillis() - dir.lastModified() > 60 * 60 * 1000L) {
                    dir.deleteRecursively()
                }
            }
        }
    }

    private fun isV1SignatureEntry(entryName: String): Boolean {
        if (!entryName.startsWith("META-INF/")) return false
        if (entryName == "META-INF/MANIFEST.MF") return true
        val fileName = entryName.removePrefix("META-INF/")
        if (fileName.contains('/')) return false
        return fileName.endsWith(".SF") || fileName.endsWith(".RSA") ||
            fileName.endsWith(".DSA") || fileName.endsWith(".EC")
    }

    private fun isIconEntry(entryName: String): Boolean {
        if (ICON_PATHS.any { it.first == entryName } ||
            ROUND_ICON_PATHS.any { it.first == entryName }
        ) {
            return true
        }
        val iconPatterns = listOf(
            "ic_launcher.png",
            "ic_launcher_round.png",
            "ic_launcher_foreground.png",
            "ic_launcher_background.png"
        )
        return iconPatterns.any { pattern ->
            entryName.endsWith(pattern) &&
                (entryName.contains("mipmap") || entryName.contains("drawable"))
        }
    }

    private fun replaceIconEntry(zipOut: ZipOutputStream, entryName: String, bitmap: Bitmap) {
        var size = ICON_PATHS.find { it.first == entryName }?.second
            ?: ROUND_ICON_PATHS.find { it.first == entryName }?.second

        if (size == null) {
            size = when {
                entryName.contains("xxxhdpi") -> 192
                entryName.contains("xxhdpi") -> 144
                entryName.contains("xhdpi") -> 96
                entryName.contains("hdpi") -> 72
                entryName.contains("mdpi") -> 48
                entryName.contains("ldpi") -> 36
                else -> 96
            }
        }

        val iconBytes = when {
            entryName.contains("round") -> createRoundIcon(bitmap, size)
            entryName.contains("foreground") -> createAdaptiveForegroundIcon(bitmap, size)
            entryName.contains("background") -> ApkTemplate.createSolidBackgroundIcon(bitmap, size)
            else -> scaleBitmapToPng(bitmap, size)
        }

        writeEntryStored(zipOut, entryName, iconBytes)
    }

    private fun loadBitmapFromPath(path: String): Bitmap? {
        return try {
            val cap = com.webtoapp.util.BoundedBitmaps.ICON_MAX_DIMENSION * 2
            when {
                path.startsWith("/") -> com.webtoapp.util.BoundedBitmaps.decodeBoundedBitmapFile(path, cap)
                path.startsWith("content://") || path.startsWith("file://") -> {
                    context.contentResolver.openInputStream(Uri.parse(path))?.use {
                        com.webtoapp.util.BoundedBitmaps.decodeBoundedBitmapStream(it, cap)
                    }
                }
                else -> com.webtoapp.util.BoundedBitmaps.decodeBoundedBitmapFile(path, cap)
            }
        } catch (e: Exception) {
            AppLogger.e("AppCloner", "Failed to load icon: ${e.message}")
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 192
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 192
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun createAdaptiveForegroundIcon(bitmap: Bitmap, size: Int): ByteArray {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val safeZoneSize = (size * 72f / 108f).toInt()
        val padding = (size - safeZoneSize) / 2f

        val scale = Math.min(safeZoneSize.toFloat() / bitmap.width, safeZoneSize.toFloat() / bitmap.height)
        val scaledWidth = (bitmap.width * scale).toInt()
        val scaledHeight = (bitmap.height * scale).toInt()

        val left = padding + (safeZoneSize - scaledWidth) / 2f
        val top = padding + (safeZoneSize - scaledHeight) / 2f

        val destRect = android.graphics.RectF(left, top, left + scaledWidth, top + scaledHeight)
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
        }
        canvas.drawBitmap(bitmap, null, destRect, paint)

        val baos = ByteArrayOutputStream()
        output.compress(Bitmap.CompressFormat.PNG, 100, baos)
        output.recycle()
        return baos.toByteArray()
    }

    private fun scaleBitmapToPng(bitmap: Bitmap, size: Int): ByteArray {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val scale = Math.min(size.toFloat() / bitmap.width, size.toFloat() / bitmap.height)
        val scaledWidth = (bitmap.width * scale).toInt()
        val scaledHeight = (bitmap.height * scale).toInt()

        val left = (size - scaledWidth) / 2f
        val top = (size - scaledHeight) / 2f

        val destRect = android.graphics.RectF(left, top, left + scaledWidth, top + scaledHeight)
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
        }
        canvas.drawBitmap(bitmap, null, destRect, paint)

        val baos = ByteArrayOutputStream()
        output.compress(Bitmap.CompressFormat.PNG, 100, baos)
        output.recycle()
        return baos.toByteArray()
    }

    private fun createRoundIcon(bitmap: Bitmap, size: Int): ByteArray {
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val scale = Math.min(size.toFloat() / bitmap.width, size.toFloat() / bitmap.height)
        val scaledWidth = (bitmap.width * scale).toInt()
        val scaledHeight = (bitmap.height * scale).toInt()

        val left = (size - scaledWidth) / 2f
        val top = (size - scaledHeight) / 2f

        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
        }
        canvas.drawBitmap(
            bitmap,
            null,
            android.graphics.RectF(left, top, left + scaledWidth, top + scaledHeight),
            paint
        )

        val maskPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
        }
        canvas.drawOval(android.graphics.RectF(0f, 0f, size.toFloat(), size.toFloat()), maskPaint)

        val baos = ByteArrayOutputStream()
        output.compress(Bitmap.CompressFormat.PNG, 100, baos)
        output.recycle()
        return baos.toByteArray()
    }

    private fun writeEntryDeflated(zipOut: ZipOutputStream, name: String, data: ByteArray) {
        ZipUtils.writeEntryDeflated(zipOut, name, data)
    }

    private fun writeEntryStored(zipOut: ZipOutputStream, name: String, data: ByteArray) {
        ZipUtils.writeEntryStored(zipOut, name, data)
    }

    private fun copyEntry(zipIn: ZipFile, zipOut: ZipOutputStream, entry: ZipEntry) {
        ZipUtils.copyEntryPreserveMethod(zipIn, zipOut, entry)
    }

    private fun addAdaptiveIconPngs(
        zipOut: ZipOutputStream,
        bitmap: Bitmap,
        existingEntryNames: Set<String>
    ) {
        val foregroundPng = "res/drawable/ic_launcher_foreground.png"
        if (!existingEntryNames.contains(foregroundPng)) {
            writeEntryDeflated(zipOut, foregroundPng, scaleBitmapToPng(bitmap, 108))
        }
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(SANITIZE_FILENAME_REGEX, "_").take(50)
    }

    private fun debugApkStructure(apkFile: File) {
        try {
            val pm = context.packageManager
            val flags = PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or
                PackageManager.GET_PROVIDERS
            val info = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            if (info == null) {
                AppLogger.e("AppCloner", "getPackageArchiveInfo returned null: ${apkFile.absolutePath}")
                return
            }
            val appInfo = info.applicationInfo
            val flagsApp = appInfo?.flags ?: 0
            val isDebuggable = (flagsApp and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            val isTestOnly = (flagsApp and ApplicationInfo.FLAG_TEST_ONLY) != 0
            AppLogger.d(
                "AppCloner",
                "Parsed cloned APK: packageName=${info.packageName}, " +
                    "versionName=${info.versionName}, " +
                    "activities=${info.activities?.size ?: 0}, " +
                    "services=${info.services?.size ?: 0}, " +
                    "providers=${info.providers?.size ?: 0}, " +
                    "debuggable=$isDebuggable, testOnly=$isTestOnly, appFlags=0x${flagsApp.toString(16)}"
            )
        } catch (e: Exception) {
            AppLogger.e("AppCloner", "Exception while parsing cloned APK: ${apkFile.absolutePath}", e)
        }
    }
}
