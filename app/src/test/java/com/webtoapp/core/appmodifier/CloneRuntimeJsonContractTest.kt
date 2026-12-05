package com.webtoapp.core.appmodifier

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertTrue
import org.junit.Test

class CloneRuntimeJsonContractTest {

    private val json: JsonObject by lazy {
        JsonParser.parseString(maximalConfig().toJson()).asJsonObject
    }

    @Test
    fun `root keys the runtime reads are present`() {
        listOf("targetPackage", "appVersionCode", "splash", "activation", "announcement", "ads")
            .forEach { key -> assertTrue("missing root key $key", json.has(key)) }
    }

    @Test
    fun `ad item keys the runtime reads are present`() {
        val item = adItem()
        listOf(
            "id", "name", "enabled", "priority", "format", "template", "title", "body", "bodyIsHtml",
            "background", "buttons", "links", "linkLayout", "style", "slides", "schedule", "targeting",
            "appearance", "variables", "activationInput"
        ).forEach { key -> assertTrue("missing item key $key", item.has(key)) }
    }

    @Test
    fun `button keys the runtime reads are present`() {
        val button = adItem().getAsJsonArray("buttons")[0].asJsonObject
        listOf("label", "action", "value", "style", "icon", "steps", "event", "eventDelayMs")
            .forEach { key -> assertTrue("missing button key $key", button.has(key)) }
    }

    @Test
    fun `step keys the runtime reads are present`() {
        val step = adItem().getAsJsonArray("buttons")[0].asJsonObject
            .getAsJsonArray("steps")[0].asJsonObject
        listOf("type", "target", "value", "delayMs", "retries", "condition")
            .forEach { key -> assertTrue("missing step key $key", step.has(key)) }
        val condition = step.getAsJsonObject("condition")
        listOf("variable", "op", "value")
            .forEach { key -> assertTrue("missing condition key $key", condition.has(key)) }
    }

    @Test
    fun `schedule keys the runtime reads are present`() {
        val schedule = adItem().getAsJsonObject("schedule")
        listOf(
            "trigger", "everyNLaunches", "delayMs", "displayDurationMs", "countdownSeconds",
            "closeDelayMs", "allowNeverShowAgain", "startAtMs", "endAtMs"
        ).forEach { key -> assertTrue("missing schedule key $key", schedule.has(key)) }
    }

    @Test
    fun `targeting keys the runtime reads are present`() {
        val targeting = adItem().getAsJsonObject("targeting")
        listOf("minAppVersionCode", "maxAppVersionCode", "minAndroidSdk", "maxAndroidSdk", "languages")
            .forEach { key -> assertTrue("missing targeting key $key", targeting.has(key)) }
    }

    @Test
    fun `appearance keys the runtime reads are present`() {
        val appearance = adItem().getAsJsonObject("appearance")
        listOf(
            "theme", "enterAnimation", "exitAnimation", "cornerRadiusDp", "elevationDp",
            "dimAlpha", "accentColor", "showCloseButton"
        ).forEach { key -> assertTrue("missing appearance key $key", appearance.has(key)) }
    }

    private fun adItem(): JsonObject = json.getAsJsonObject("ads")
        .getAsJsonArray("items")[0].asJsonObject

    private fun maximalConfig(): CloneRuntimeConfig = CloneRuntimeConfig(
        targetPackage = "com.example.target",
        appVersionCode = 42L,
        ads = CloneAdConfig(
            enabled = true,
            items = listOf(
                CloneAdItem(
                    name = "Launch",
                    priority = 7,
                    format = CloneAdFormat.CAROUSEL,
                    title = "Title",
                    body = "Body",
                    linkLayout = CloneAdLinkLayout.CHIPS,
                    style = CloneAdStyle.IOS,
                    buttons = listOf(
                        CloneAdButton(
                            label = "Go",
                            action = CloneAdAction.OPEN_URL,
                            value = "https://example.com",
                            style = CloneAdButtonStyle.CONFIRM,
                            icon = "🚀",
                            event = CloneAdButtonEvent.TIMER,
                            eventDelayMs = 3000L,
                            steps = listOf(
                                CloneAdStep(
                                    type = CloneAdStepType.OPEN_STORE,
                                    target = "com.example.app",
                                    value = "v",
                                    delayMs = 500L,
                                    retries = 2,
                                    condition = CloneAdCondition(
                                        variable = "activation_valid",
                                        op = CloneAdConditionOp.EQUALS,
                                        value = "1"
                                    )
                                )
                            )
                        )
                    ),
                    links = listOf(CloneAdLink(id = "l1", title = "Link", url = "https://example.com")),
                    schedule = CloneAdSchedule(
                        trigger = CloneAdTrigger.EVERY_N_LAUNCHES,
                        everyNLaunches = 4,
                        delayMs = 1000L,
                        displayDurationMs = 5000L,
                        countdownSeconds = 3,
                        closeDelayMs = 2000L,
                        allowNeverShowAgain = false,
                        startAtMs = 1000L,
                        endAtMs = 2000L
                    ),
                    targeting = CloneAdTargeting(
                        minAppVersionCode = 1L,
                        maxAppVersionCode = 99L,
                        minAndroidSdk = 23,
                        maxAndroidSdk = 35,
                        languages = listOf("en", "ar")
                    ),
                    appearance = CloneAdAppearance(
                        theme = CloneAdTheme.DARK,
                        enterAnimation = CloneAdAnimation.SLIDE_UP,
                        exitAnimation = CloneAdAnimation.SCALE,
                        cornerRadiusDp = 24,
                        elevationDp = 16,
                        dimAlpha = 0.7f,
                        accentColor = 0xFF112233.toInt(),
                        showCloseButton = false
                    )
                )
            )
        )
    )
}
