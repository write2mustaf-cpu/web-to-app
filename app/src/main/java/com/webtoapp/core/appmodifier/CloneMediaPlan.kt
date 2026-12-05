package com.webtoapp.core.appmodifier

import com.webtoapp.core.logging.AppLogger
import java.io.File

data class CloneMediaEntry(
    val assetName: String,
    val source: File,
    val isVideo: Boolean
)

class CloneMediaPlan {

    private val bySource = LinkedHashMap<String, String>()
    private val entries = ArrayList<CloneMediaEntry>()

    val media: List<CloneMediaEntry> get() = entries.toList()

    fun register(path: String?, isVideo: Boolean = false): String? {
        val raw = path?.trim().orEmpty()
        if (raw.isBlank()) return null
        val file = File(raw)
        if (!file.isFile || file.length() == 0L) {
            AppLogger.w(TAG, "Clone media missing or empty: $raw")
            return null
        }
        bySource[file.absolutePath]?.let { return it }

        val ext = sniffExtension(file)
        val assetName = "clone_media/media_${entries.size}.$ext"
        val resolvedVideo = isVideo || ext in VIDEO_EXTENSIONS
        bySource[file.absolutePath] = assetName
        entries += CloneMediaEntry(assetName = assetName, source = file, isVideo = resolvedVideo)
        return assetName
    }

    companion object {

        private const val TAG = "CloneMediaPlan"

        private val VIDEO_EXTENSIONS = setOf("mp4", "webm", "mkv", "3gp", "mov", "avi")

        private val IMAGE_EXTENSIONS = setOf("png", "jpg", "gif", "webp", "bmp")

        fun sniffExtension(file: File): String {
            val header = ByteArray(12)
            val read = runCatching {
                file.inputStream().use { it.read(header) }
            }.getOrDefault(-1)
            if (read >= 4) {
                if (header[0] == 0x89.toByte() && header[1] == 0x50.toByte() &&
                    header[2] == 0x4E.toByte() && header[3] == 0x47.toByte()
                ) {
                    return "png"
                }
                if (header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte()) return "jpg"
                if (header[0] == 0x47.toByte() && header[1] == 0x49.toByte() &&
                    header[2] == 0x46.toByte()
                ) {
                    return "gif"
                }
                if (header[0] == 0x42.toByte() && header[1] == 0x4D.toByte()) return "bmp"
                if (header[0] == 0x1A.toByte() && header[1] == 0x45.toByte() &&
                    header[2] == 0xDF.toByte() && header[3] == 0xA3.toByte()
                ) {
                    return "webm"
                }
                if (header[0] == 0x52.toByte() && header[1] == 0x49.toByte() &&
                    header[2] == 0x46.toByte() && header[3] == 0x46.toByte()
                ) {
                    return when (ascii(header, 8, 4, read)) {
                        "WEBP" -> "webp"
                        "AVI " -> "avi"
                        else -> "webp"
                    }
                }
                if (ascii(header, 4, 4, read) == "ftyp") return "mp4"
            }
            return file.extension.lowercase()
                .takeIf { it in IMAGE_EXTENSIONS || it in VIDEO_EXTENSIONS }
                ?: "bin"
        }

        private fun ascii(bytes: ByteArray, offset: Int, length: Int, read: Int): String {
            if (read < offset + length) return ""
            return String(bytes, offset, length, Charsets.US_ASCII)
        }
    }
}
