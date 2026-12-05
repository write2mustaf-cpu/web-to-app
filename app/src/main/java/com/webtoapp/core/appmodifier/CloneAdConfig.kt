package com.webtoapp.core.appmodifier

import java.util.UUID

enum class CloneAdFormat {
    FULLSCREEN,
    DIALOG,
    BOTTOM_SHEET,
    BANNER,
    TOAST,
    CAROUSEL
}

enum class CloneAdTemplate {
    NONE,
    WELCOME,
    UPDATE,
    ACTIVATION,
    PROMO,
    MAINTENANCE
}

enum class CloneAdTrigger {
    FIRST_LAUNCH,
    EVERY_LAUNCH,
    EVERY_N_LAUNCHES,
    ONCE,
    ON_UPDATE,
    SCHEDULED
}

enum class CloneAdAction {
    OPEN_URL,
    OPEN_APP,
    COPY_TEXT,
    SHARE,
    CLOSE,
    CONTINUE
}

enum class CloneAdTheme {
    SYSTEM,
    LIGHT,
    DARK
}

enum class CloneAdBackgroundType {
    COLOR,
    GRADIENT,
    IMAGE
}

enum class CloneAdAnimation {
    NONE,
    FADE,
    SLIDE_UP,
    SCALE
}

data class CloneAdBackground(
    val type: CloneAdBackgroundType = CloneAdBackgroundType.COLOR,
    val color: Int = 0xFF1F2430.toInt(),
    val gradientStart: Int = 0xFF2B5CFF.toInt(),
    val gradientEnd: Int = 0xFF8E2BFF.toInt(),
    val imageAsset: String? = null
)

enum class CloneAdButtonEvent {
    CLICK,
    LONG_CLICK,
    DOUBLE_CLICK,
    ON_SHOW,
    ON_CLOSE,
    TIMER
}

data class CloneAdButton(
    val label: String = "",
    val action: CloneAdAction = CloneAdAction.CLOSE,
    val value: String = "",
    val style: CloneAdButtonStyle = CloneAdButtonStyle.PRIMARY,
    val icon: String = "",
    val steps: List<CloneAdStep> = emptyList(),
    val event: CloneAdButtonEvent = CloneAdButtonEvent.CLICK,
    val eventDelayMs: Long = 0L
) {

    fun sanitized(): CloneAdButton = copy(
        label = label.trim().take(40),
        value = value.trim().take(2048),
        icon = icon.trim().take(8),
        eventDelayMs = eventDelayMs.coerceIn(0L, 120_000L),
        steps = steps.take(MAX_STEPS).map { it.sanitized() }
    )

    companion object {
        const val MAX_STEPS = 20
    }
}

data class CloneAdActivationInput(
    val enabled: Boolean = false,
    val placeholder: String = "",
    val buttonLabel: String = "",
    val codes: List<String> = emptyList(),
    val successMessage: String = "",
    val failureMessage: String = ""
)

data class CloneAdSlide(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val imageAsset: String? = null,
    val videoAsset: String? = null,
    val backgroundColor: Int = 0xFF101522.toInt()
)

data class CloneAdSchedule(
    val trigger: CloneAdTrigger = CloneAdTrigger.EVERY_LAUNCH,
    val everyNLaunches: Int = 3,
    val delayMs: Long = 0L,
    val displayDurationMs: Long = 0L,
    val countdownSeconds: Int = 0,
    val closeDelayMs: Long = 0L,
    val allowNeverShowAgain: Boolean = true,
    val startAtMs: Long? = null,
    val endAtMs: Long? = null
)

data class CloneAdTargeting(
    val minAppVersionCode: Long = 0L,
    val maxAppVersionCode: Long = 0L,
    val minAndroidSdk: Int = 0,
    val maxAndroidSdk: Int = 0,
    val languages: List<String> = emptyList()
)

data class CloneAdAppearance(
    val theme: CloneAdTheme = CloneAdTheme.SYSTEM,
    val enterAnimation: CloneAdAnimation = CloneAdAnimation.FADE,
    val exitAnimation: CloneAdAnimation = CloneAdAnimation.FADE,
    val cornerRadiusDp: Int = 20,
    val elevationDp: Int = 12,
    val dimAlpha: Float = 0.6f,
    val accentColor: Int? = null,
    val showCloseButton: Boolean = true
)

fun newCloneAdId(): String = UUID.randomUUID().toString().take(8)

data class CloneAdItem(
    val id: String = newCloneAdId(),
    val name: String = "",
    val enabled: Boolean = true,
    val priority: Int = 0,
    val format: CloneAdFormat = CloneAdFormat.DIALOG,
    val template: CloneAdTemplate = CloneAdTemplate.NONE,
    val title: String = "",
    val body: String = "",
    val bodyIsHtml: Boolean = false,
    val mediaAsset: String? = null,
    val mediaIsVideo: Boolean = false,
    val background: CloneAdBackground = CloneAdBackground(),
    val buttons: List<CloneAdButton> = emptyList(),
    val activationInput: CloneAdActivationInput = CloneAdActivationInput(),
    val slides: List<CloneAdSlide> = emptyList(),
    val schedule: CloneAdSchedule = CloneAdSchedule(),
    val targeting: CloneAdTargeting = CloneAdTargeting(),
    val appearance: CloneAdAppearance = CloneAdAppearance(),
    val links: List<CloneAdLink> = emptyList(),
    val linkLayout: CloneAdLinkLayout = CloneAdLinkLayout.LIST,
    val style: CloneAdStyle = CloneAdStyle.MATERIAL,
    val variables: List<CloneAdVariable> = emptyList()
) {

    fun hasContent(): Boolean =
        title.isNotBlank() || body.isNotBlank() || slides.isNotEmpty() ||
            mediaAsset != null || activationInput.enabled || buttons.isNotEmpty() ||
            links.any { it.isUsable() }

    fun sanitized(): CloneAdItem = copy(
        buttons = buttons.filter { it.label.isNotBlank() }.take(MAX_BUTTONS).map { it.sanitized() },
        links = links
            .filter { it.isUsable() }
            .map { it.sanitized() }
            .sortedBy { it.order }
            .take(CloneAdLink.MAX_LINKS)
            .mapIndexed { index, link -> link.copy(order = index) },
        variables = variables
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name }
            .take(MAX_VARIABLES),
        slides = slides.filter { it.title.isNotBlank() || it.body.isNotBlank() || it.imageAsset != null },
        schedule = schedule.copy(everyNLaunches = schedule.everyNLaunches.coerceAtLeast(1)),
        appearance = appearance.copy(
            cornerRadiusDp = appearance.cornerRadiusDp.coerceIn(0, 48),
            elevationDp = appearance.elevationDp.coerceIn(0, 32),
            dimAlpha = appearance.dimAlpha.coerceIn(0f, 0.9f)
        )
    )

    companion object {
        const val MAX_BUTTONS = 3
        const val MAX_ITEMS = 12
        const val MAX_VARIABLES = 12
    }
}

data class CloneAdConfig(
    val enabled: Boolean = false,
    val items: List<CloneAdItem> = emptyList()
) {

    fun sanitized(): CloneAdConfig = copy(
        items = items.take(CloneAdItem.MAX_ITEMS).map { it.sanitized() }
    )

    fun activeItems(): List<CloneAdItem> = items
        .filter { it.enabled && it.hasContent() }
        .sortedByDescending { it.priority }

    companion object {

        fun of(vararg items: CloneAdItem): CloneAdConfig =
            CloneAdConfig(enabled = items.isNotEmpty(), items = items.toList())

        fun preset(template: CloneAdTemplate, appName: String): CloneAdItem {
            val base = CloneAdItem(template = template, name = template.name)
            return when (template) {
                CloneAdTemplate.NONE -> base
                CloneAdTemplate.WELCOME -> base.copy(
                    format = CloneAdFormat.DIALOG,
                    title = appName,
                    body = "Welcome! Tap continue to start.",
                    buttons = listOf(CloneAdButton(label = "Continue", action = CloneAdAction.CONTINUE)),
                    schedule = CloneAdSchedule(trigger = CloneAdTrigger.FIRST_LAUNCH),
                    appearance = CloneAdAppearance(theme = CloneAdTheme.SYSTEM)
                )
                CloneAdTemplate.UPDATE -> base.copy(
                    format = CloneAdFormat.BOTTOM_SHEET,
                    title = "What's new",
                    body = "Bug fixes and performance improvements.",
                    buttons = listOf(
                        CloneAdButton(label = "Got it", action = CloneAdAction.CONTINUE)
                    ),
                    schedule = CloneAdSchedule(trigger = CloneAdTrigger.ON_UPDATE),
                    appearance = CloneAdAppearance(theme = CloneAdTheme.SYSTEM)
                )
                CloneAdTemplate.ACTIVATION -> base.copy(
                    format = CloneAdFormat.DIALOG,
                    title = "Activation required",
                    body = "Enter your activation code to unlock this app.",
                    activationInput = CloneAdActivationInput(
                        enabled = true,
                        placeholder = "Activation code",
                        buttonLabel = "Activate"
                    ),
                    schedule = CloneAdSchedule(trigger = CloneAdTrigger.FIRST_LAUNCH),
                    appearance = CloneAdAppearance(theme = CloneAdTheme.SYSTEM)
                )
                CloneAdTemplate.PROMO -> base.copy(
                    format = CloneAdFormat.CAROUSEL,
                    title = "Discover more",
                    body = "",
                    slides = listOf(
                        CloneAdSlide(title = "Slide 1", body = "Add an image and a short description."),
                        CloneAdSlide(title = "Slide 2", body = "Add an image and a short description.")
                    ),
                    buttons = listOf(
                        CloneAdButton(label = "Open", action = CloneAdAction.OPEN_URL, value = "https://"),
                        CloneAdButton(label = "Close", action = CloneAdAction.CLOSE)
                    ),
                    schedule = CloneAdSchedule(trigger = CloneAdTrigger.EVERY_LAUNCH)
                )
                CloneAdTemplate.MAINTENANCE -> base.copy(
                    format = CloneAdFormat.FULLSCREEN,
                    title = "Maintenance",
                    body = "The service is under maintenance. Please try again later.",
                    buttons = listOf(CloneAdButton(label = "Close", action = CloneAdAction.CLOSE)),
                    schedule = CloneAdSchedule(trigger = CloneAdTrigger.SCHEDULED),
                    appearance = CloneAdAppearance(theme = CloneAdTheme.DARK)
                )
            }
        }
    }
}

fun CloneAdItem.hasContent(): Boolean =
    title.isNotBlank() || body.isNotBlank() || slides.isNotEmpty() ||
        mediaAsset != null || activationInput.enabled || buttons.isNotEmpty() ||
        links.any { it.isUsable() }
