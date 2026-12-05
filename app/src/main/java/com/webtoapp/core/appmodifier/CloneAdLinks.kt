package com.webtoapp.core.appmodifier

import java.net.URI
import java.util.Locale
import java.util.UUID

enum class CloneAdLinkKind {
    AUTO,
    WEB,
    APP,
    STORE,
    EMAIL,
    PHONE,
    SMS,
    TELEGRAM,
    WHATSAPP,
    SHARE,
    COPY
}

enum class CloneAdLinkOpenMode {
    IN_APP,
    BROWSER,
    CUSTOM_TAB,
    APP
}

enum class CloneAdLinkShape {
    BUTTON,
    TEXT,
    CARD,
    CHIP
}

enum class CloneAdLinkLayout {
    LIST,
    GRID,
    CHIPS
}

enum class CloneAdStyle {
    ANDROID,
    MATERIAL,
    MODERN,
    MINIMAL,
    IOS
}

enum class CloneAdButtonStyle {
    PRIMARY,
    SECONDARY,
    OUTLINE,
    TEXT,
    CONFIRM,
    CANCEL
}

enum class CloneAdStepType {
    OPEN_LINK,
    OPEN_URL,
    OPEN_APP,
    OPEN_STORE,
    DIAL,
    SEND_SMS,
    SEND_EMAIL,
    SHOW_TOAST,
    COPY_TEXT,
    SHARE,
    CLOSE,
    CONTINUE,
    NEXT_STAGE,
    SET_VARIABLE,
    SHOW_LINKS,
    HIDE_LINKS,
    VALIDATE_ACTIVATION,
    WAIT,
    IF_VARIABLE,
    ELSE,
    END_IF,
    STOP,
    RETURN_RESULT
}

enum class CloneAdVariableType {
    STRING,
    INT,
    BOOL
}

enum class CloneAdConditionOp {
    EQUALS,
    NOT_EQUALS,
    CONTAINS,
    GREATER,
    LESS,
    IS_EMPTY,
    IS_NOT_EMPTY
}

fun newCloneLinkId(): String = UUID.randomUUID().toString().take(8)

data class CloneAdCondition(
    val variable: String = "",
    val op: CloneAdConditionOp = CloneAdConditionOp.EQUALS,
    val value: String = ""
)

data class CloneAdStep(
    val type: CloneAdStepType = CloneAdStepType.CLOSE,
    val target: String = "",
    val value: String = "",
    val delayMs: Long = 0L,
    val retries: Int = 0,
    val condition: CloneAdCondition = CloneAdCondition()
) {

    fun sanitized(): CloneAdStep = copy(
        delayMs = delayMs.coerceIn(0L, MAX_DELAY_MS),
        retries = retries.coerceIn(0, MAX_RETRIES)
    )

    companion object {
        const val MAX_DELAY_MS = 30_000L
        const val MAX_RETRIES = 3
    }
}

data class CloneAdVariable(
    val name: String = "",
    val type: CloneAdVariableType = CloneAdVariableType.STRING,
    val defaultValue: String = ""
)

data class CloneAdLink(
    val id: String = newCloneLinkId(),
    val title: String = "",
    val url: String = "",
    val description: String = "",
    val icon: String = "",
    val color: Int? = null,
    val shape: CloneAdLinkShape = CloneAdLinkShape.BUTTON,
    val order: Int = 0,
    val enabled: Boolean = true,
    val kind: CloneAdLinkKind = CloneAdLinkKind.AUTO,
    val openMode: CloneAdLinkOpenMode = CloneAdLinkOpenMode.CUSTOM_TAB,
    val appPackage: String = "",
    val fallbackUrl: String = "",
    val languages: List<String> = emptyList(),
    val minAppVersionCode: Long = 0L,
    val minSdk: Int = 0,
    val startAtMs: Long? = null,
    val endAtMs: Long? = null
) {

    fun resolvedKind(): CloneAdLinkKind = if (kind == CloneAdLinkKind.AUTO) detectKind(url) else kind

    fun isSecure(): Boolean {
        val scheme = schemeOf(url)
        return when (resolvedKind()) {
            CloneAdLinkKind.WEB, CloneAdLinkKind.STORE, CloneAdLinkKind.TELEGRAM, CloneAdLinkKind.WHATSAPP ->
                scheme == "https"
            else -> scheme.isNotEmpty()
        }
    }

    fun isCopyOnly(): Boolean = resolvedKind() == CloneAdLinkKind.COPY

    fun isUsable(): Boolean = url.isNotBlank() && schemeOf(url).isNotEmpty()

    fun visibleFor(
        language: String,
        appVersionCode: Long,
        sdkInt: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!enabled || !isUsable()) return false
        if (languages.isNotEmpty() && languages.none { it.equals(language, ignoreCase = true) }) return false
        if (minAppVersionCode > 0 && appVersionCode < minAppVersionCode) return false
        if (minSdk > 0 && sdkInt < minSdk) return false
        if (startAtMs != null && nowMs < startAtMs) return false
        if (endAtMs != null && nowMs > endAtMs) return false
        return true
    }

    fun sanitized(): CloneAdLink = copy(
        title = title.trim().take(80),
        url = url.trim().take(2048),
        description = description.trim().take(240),
        icon = icon.trim().take(8),
        fallbackUrl = fallbackUrl.trim().take(2048),
        appPackage = appPackage.trim().take(160),
        order = order.coerceIn(0, MAX_LINKS)
    )

    companion object {
        const val MAX_LINKS = 20

        fun schemeOf(url: String): String {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return ""
            val schemeEnd = trimmed.indexOf("://").takeIf { it > 0 } ?: trimmed.indexOf(':')
            if (schemeEnd <= 0) return ""
            val scheme = trimmed.substring(0, schemeEnd).lowercase(Locale.ROOT)
            return if (scheme.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }) scheme else ""
        }

        fun detectKind(url: String): CloneAdLinkKind {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return CloneAdLinkKind.WEB
            val scheme = schemeOf(trimmed)
            when (scheme) {
                "mailto" -> return CloneAdLinkKind.EMAIL
                "tel" -> return CloneAdLinkKind.PHONE
                "sms", "smsto" -> return CloneAdLinkKind.SMS
                "tg" -> return CloneAdLinkKind.TELEGRAM
                "whatsapp" -> return CloneAdLinkKind.WHATSAPP
                "market" -> return CloneAdLinkKind.STORE
                "share" -> return CloneAdLinkKind.SHARE
                "copy" -> return CloneAdLinkKind.COPY
            }
            val host = hostOf(trimmed)
            return when {
                host.isEmpty() -> CloneAdLinkKind.WEB
                host == "t.me" || host.endsWith(".telegram.org") || host == "telegram.me" ->
                    CloneAdLinkKind.TELEGRAM
                host == "wa.me" || host.endsWith("whatsapp.com") -> CloneAdLinkKind.WHATSAPP
                host == "play.google.com" || host.endsWith(".play.google.com") -> CloneAdLinkKind.STORE
                host == "apps.apple.com" || host == "itunes.apple.com" -> CloneAdLinkKind.STORE
                else -> CloneAdLinkKind.WEB
            }
        }

        fun hostOf(url: String): String {
            val trimmed = url.trim()
            return runCatching { URI(trimmed).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        }

        fun normalize(url: String): String {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return ""
            if (schemeOf(trimmed).isEmpty() && !trimmed.startsWith("//")) {
                return "https://$trimmed"
            }
            return trimmed
        }

        fun parseBatch(text: String): List<CloneAdLink> = text
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapIndexed { index, line ->
                val separator = line.indexOf('|')
                val (title, rawUrl) = if (separator > 0) {
                    line.substring(0, separator).trim() to line.substring(separator + 1).trim()
                } else {
                    "" to line
                }
                val url = normalize(rawUrl)
                CloneAdLink(
                    title = title.ifBlank { defaultTitleFor(detectKind(url), url) },
                    url = url,
                    order = index
                )
            }
            .filter { it.url.isNotBlank() }
            .take(MAX_LINKS)
            .toList()

        fun defaultTitleFor(kind: CloneAdLinkKind, url: String): String = when (kind) {
            CloneAdLinkKind.EMAIL -> url.substringAfter("mailto:").substringBefore('?')
            CloneAdLinkKind.PHONE -> url.substringAfter("tel:")
            CloneAdLinkKind.SMS -> url.substringAfter("sms:").substringBefore('?')
            CloneAdLinkKind.TELEGRAM -> "@" + url.trimEnd('/').substringAfterLast('/')
            CloneAdLinkKind.WHATSAPP -> url.trimEnd('/').substringAfterLast('/')
            CloneAdLinkKind.STORE -> url.substringAfter("id=", "").ifBlank { url }
            CloneAdLinkKind.SHARE, CloneAdLinkKind.COPY -> url
            else -> hostOf(url).ifBlank { url }
        }
    }
}

fun CloneAdItem.visibleLinks(language: String, appVersionCode: Long, sdkInt: Int): List<CloneAdLink> =
    links
        .filter { it.visibleFor(language, appVersionCode, sdkInt) }
        .sortedBy { it.order }
        .take(CloneAdLink.MAX_LINKS)
