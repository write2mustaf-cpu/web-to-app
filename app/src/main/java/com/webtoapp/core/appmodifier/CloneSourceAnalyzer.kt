package com.webtoapp.core.appmodifier

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.webtoapp.core.logging.AppLogger
import java.io.File
import java.util.zip.ZipFile

data class CloneSourceAnalysis(
    val packageName: String = "",
    val versionName: String = "",
    val versionCode: Long = 0L,
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
    val permissions: List<String> = emptyList(),
    val architectures: List<String> = emptyList(),
    val apkSizeBytes: Long = 0L,
    val activityCount: Int = 0,
    val serviceCount: Int = 0,
    val receiverCount: Int = 0
) {

    val riskyPermissions: List<String>
        get() = permissions.filter { permission ->
            RISKY.any { permission.endsWith(it) }
        }

    fun isPermissionRisky(permission: String): Boolean = isRisky(permission)

    companion object {
        fun isRisky(permission: String): Boolean = RISKY.any { permission.endsWith(it) }

        private val RISKY = listOf(
            ".CAMERA",
            ".RECORD_AUDIO",
            ".ACCESS_FINE_LOCATION",
            ".ACCESS_COARSE_LOCATION",
            ".ACCESS_BACKGROUND_LOCATION",
            ".READ_CONTACTS",
            ".WRITE_CONTACTS",
            ".READ_SMS",
            ".RECEIVE_SMS",
            ".SEND_SMS",
            ".READ_CALL_LOG",
            ".WRITE_CALL_LOG",
            ".CALL_PHONE",
            ".READ_PHONE_STATE",
            ".READ_PHONE_NUMBERS",
            ".READ_EXTERNAL_STORAGE",
            ".WRITE_EXTERNAL_STORAGE",
            ".MANAGE_EXTERNAL_STORAGE",
            ".READ_MEDIA_IMAGES",
            ".READ_MEDIA_VIDEO",
            ".READ_MEDIA_AUDIO",
            ".BODY_SENSORS",
            ".ACTIVITY_RECOGNITION",
            ".POST_NOTIFICATIONS",
            ".SYSTEM_ALERT_WINDOW",
            ".QUERY_ALL_PACKAGES"
        )
    }
}

object CloneSourceAnalyzer {

    private const val TAG = "CloneSourceAnalyzer"

    fun analyze(context: Context, info: InstalledAppInfo): CloneSourceAnalysis {
        val packageManager = context.packageManager
        var permissions = emptyList<String>()
        var minSdk = 0
        var targetSdk = 0
        var activityCount = 0
        var serviceCount = 0
        var receiverCount = 0

        runCatching {
            val packageInfo = packageManager.getPackageInfo(
                info.packageName,
                PackageManager.GET_PERMISSIONS or
                    PackageManager.GET_ACTIVITIES or
                    PackageManager.GET_SERVICES or
                    PackageManager.GET_RECEIVERS
            )
            permissions = packageInfo.requestedPermissions
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                ?.sorted()
                .orEmpty()
            val applicationInfo = packageInfo.applicationInfo
            if (applicationInfo != null) {
                minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    applicationInfo.minSdkVersion
                } else {
                    0
                }
                targetSdk = applicationInfo.targetSdkVersion
            }
            activityCount = packageInfo.activities?.size ?: 0
            serviceCount = packageInfo.services?.size ?: 0
            receiverCount = packageInfo.receivers?.size ?: 0
        }.onFailure { AppLogger.w(TAG, "Package inspection failed: ${it.message}") }

        return CloneSourceAnalysis(
            packageName = info.packageName,
            versionName = info.versionName,
            versionCode = info.versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            permissions = permissions,
            architectures = architecturesOf(info.apkPath),
            apkSizeBytes = info.apkSize,
            activityCount = activityCount,
            serviceCount = serviceCount,
            receiverCount = receiverCount
        )
    }

    fun architecturesOf(apkPath: String): List<String> {
        val apk = File(apkPath)
        if (!apk.isFile) return emptyList()
        return runCatching {
            ZipFile(apk).use { zip ->
                zip.entries()
                    .asSequence()
                    .mapNotNull { entry ->
                        val name = entry.name
                        if (!name.startsWith("lib/")) return@mapNotNull null
                        name.removePrefix("lib/").substringBefore('/').takeIf { it.isNotEmpty() }
                    }
                    .distinct()
                    .sorted()
                    .toList()
            }
        }.onFailure { AppLogger.w(TAG, "APK architecture scan failed: ${it.message}") }
            .getOrDefault(emptyList())
    }

    fun formatSize(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1 -> String.format(java.util.Locale.US, "%.1f MB", mb)
            kb >= 1 -> String.format(java.util.Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }
}
