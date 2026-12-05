package com.webtoapp.core.appmodifier

import android.content.Context
import android.net.Uri
import com.webtoapp.core.logging.AppLogger
import java.io.File
import java.util.UUID

object CloneAdMediaStore {

    private const val TAG = "CloneAdMediaStore"
    private const val DIR_NAME = "clone_ad_media"
    private const val BUFFER_SIZE = 16384

    fun saveFromUri(context: Context, uri: Uri): String? {
        return try {
            val dir = directory(context)
            val temp = File(dir, "media_${UUID.randomUUID()}.part")
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().buffered(BUFFER_SIZE).use { output ->
                    input.copyTo(output, BUFFER_SIZE)
                }
            } ?: return null
            if (temp.length() <= 0L) {
                temp.delete()
                return null
            }
            val extension = CloneMediaPlan.sniffExtension(temp)
            val target = File(dir, "media_${UUID.randomUUID()}.$extension")
            if (!temp.renameTo(target)) {
                temp.delete()
                return null
            }
            target.absolutePath
        } catch (e: Exception) {
            AppLogger.e(TAG, "Failed to import ad media", e)
            null
        }
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.absolutePath.contains(DIR_NAME)) file.delete()
        }
    }

    fun cleanupUnused(context: Context, used: Set<String>): Int {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.isDirectory) return 0
        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file.absolutePath !in used && file.delete()) deleted++
        }
        return deleted
    }

    private fun directory(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }
}
