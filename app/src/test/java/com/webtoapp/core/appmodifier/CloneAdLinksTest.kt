package com.webtoapp.core.appmodifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloneAdLinksTest {

    @Test
    fun `auto kind detects scheme based links`() {
        assertEquals(CloneAdLinkKind.EMAIL, CloneAdLink.detectKind("mailto:a@b.com"))
        assertEquals(CloneAdLinkKind.PHONE, CloneAdLink.detectKind("tel:+123"))
        assertEquals(CloneAdLinkKind.SMS, CloneAdLink.detectKind("sms:+123"))
        assertEquals(CloneAdLinkKind.TELEGRAM, CloneAdLink.detectKind("tg://resolve?domain=x"))
        assertEquals(CloneAdLinkKind.WHATSAPP, CloneAdLink.detectKind("whatsapp://send?text=hi"))
        assertEquals(CloneAdLinkKind.STORE, CloneAdLink.detectKind("market://details?id=x"))
    }

    @Test
    fun `auto kind detects host based links`() {
        assertEquals(CloneAdLinkKind.TELEGRAM, CloneAdLink.detectKind("https://t.me/channel"))
        assertEquals(CloneAdLinkKind.WHATSAPP, CloneAdLink.detectKind("https://wa.me/123"))
        assertEquals(CloneAdLinkKind.STORE, CloneAdLink.detectKind("https://play.google.com/store/apps/details?id=x"))
        assertEquals(CloneAdLinkKind.STORE, CloneAdLink.detectKind("https://apps.apple.com/app/id1"))
        assertEquals(CloneAdLinkKind.WEB, CloneAdLink.detectKind("https://example.com/page"))
    }

    @Test
    fun `explicit kind overrides detection`() {
        val link = CloneAdLink(url = "https://example.com", kind = CloneAdLinkKind.COPY)
        assertEquals(CloneAdLinkKind.COPY, link.resolvedKind())
        assertTrue(link.isCopyOnly())
    }

    @Test
    fun `web links are only secure over https`() {
        assertTrue(CloneAdLink(url = "https://example.com").isSecure())
        assertFalse(CloneAdLink(url = "http://example.com").isSecure())
        assertTrue(CloneAdLink(url = "mailto:a@b.com").isSecure())
        assertTrue(CloneAdLink(url = "tel:123").isSecure())
    }

    @Test
    fun `usable requires a scheme`() {
        assertTrue(CloneAdLink(url = "https://example.com").isUsable())
        assertFalse(CloneAdLink(url = "example.com").isUsable())
        assertFalse(CloneAdLink(url = "   ").isUsable())
    }

    @Test
    fun `visibility honours language version sdk and window`() {
        val now = 1_700_000_000_000L
        val link = CloneAdLink(
            url = "https://example.com",
            languages = listOf("en", "ar"),
            minAppVersionCode = 10,
            minSdk = 24,
            startAtMs = now - 1000,
            endAtMs = now + 1000
        )
        assertTrue(link.visibleFor("en", 12, 30, now))
        assertTrue(link.visibleFor("AR", 10, 24, now))
        assertFalse(link.visibleFor("de", 12, 30, now))
        assertFalse(link.visibleFor("en", 9, 30, now))
        assertFalse(link.visibleFor("en", 12, 23, now))
        assertFalse(link.visibleFor("en", 12, 30, now + 5000))
        assertFalse(link.visibleFor("en", 12, 30, now - 5000))
    }

    @Test
    fun `disabled links are never visible`() {
        val link = CloneAdLink(url = "https://example.com", enabled = false)
        assertFalse(link.visibleFor("en", 1, 30))
    }

    @Test
    fun `item exposes only visible links ordered by position`() {
        val item = CloneAdItem(
            title = "t",
            links = listOf(
                CloneAdLink(id = "b", url = "https://b.example", order = 2),
                CloneAdLink(id = "a", url = "https://a.example", order = 1),
                CloneAdLink(id = "c", url = "https://c.example", order = 3, languages = listOf("de"))
            )
        )
        val visible = item.visibleLinks("en", 1, 30)
        assertEquals(listOf("a", "b"), visible.map { it.id })
    }

    @Test
    fun `batch import parses titles urls and normalises scheme`() {
        val links = CloneAdLink.parseBatch(
            """
            # comment
            Docs|https://example.com/docs
            https://example.com/plain
            Telegram|t.me/channel
            """.trimIndent()
        )
        assertEquals(3, links.size)
        assertEquals("Docs", links[0].title)
        assertEquals("https://example.com/docs", links[0].url)
        assertEquals("https://example.com/plain", links[1].url)
        assertEquals("example.com", links[1].title)
        assertEquals("https://t.me/channel", links[2].url)
    }

    @Test
    fun `batch import caps at the technical ceiling`() {
        val text = (1..40).joinToString("\n") { "https://example.com/$it" }
        assertEquals(CloneAdLink.MAX_LINKS, CloneAdLink.parseBatch(text).size)
    }

    @Test
    fun `sanitize trims drops unusable and renumbers order`() {
        val item = CloneAdItem(
            title = "x",
            links = listOf(
                CloneAdLink(title = "  keep  ", url = " https://ok.example ", order = 7),
                CloneAdLink(title = "drop", url = "not-a-url", order = 8),
                CloneAdLink(title = "second", url = "https://second.example", order = 9)
            )
        )
        val sanitized = item.sanitized()
        assertEquals(2, sanitized.links.size)
        assertEquals("keep", sanitized.links[0].title)
        assertEquals("https://ok.example", sanitized.links[0].url)
        assertEquals(listOf(0, 1), sanitized.links.map { it.order })
    }

    @Test
    fun `links count as content`() {
        assertTrue(CloneAdItem(title = "", links = listOf(CloneAdLink(url = "https://a.example"))).hasContent())
        assertFalse(CloneAdItem(title = "").hasContent())
    }

    @Test
    fun `button steps survive sanitize and are capped`() {
        val button = CloneAdButton(
            label = " Go ",
            steps = (1..30).map { CloneAdStep(type = CloneAdStepType.WAIT, delayMs = 99_999L) }
        )
        val sanitized = button.sanitized()
        assertEquals("Go", sanitized.label)
        assertEquals(CloneAdButton.MAX_STEPS, sanitized.steps.size)
        assertTrue(sanitized.steps.all { it.delayMs == CloneAdStep.MAX_DELAY_MS })
    }

    @Test
    fun `variables are deduplicated and capped`() {
        val item = CloneAdItem(
            title = "x",
            variables = (1..20).map { CloneAdVariable(name = "v${it % 15}", defaultValue = "$it") }
        )
        val sanitized = item.sanitized()
        assertEquals(CloneAdItem.MAX_VARIABLES, sanitized.variables.size)
        assertEquals(sanitized.variables.map { it.name }.distinct().size, sanitized.variables.size)
    }

    @Test
    fun `runtime json round trips links steps and style`() {
        val config = CloneRuntimeConfig(
            targetPackage = "com.example.clone",
            ads = CloneAdConfig(
                enabled = true,
                items = listOf(
                    CloneAdItem(
                        id = "ad1",
                        title = "Promo",
                        style = CloneAdStyle.IOS,
                        linkLayout = CloneAdLinkLayout.CHIPS,
                        links = listOf(
                            CloneAdLink(
                                id = "l1",
                                title = "Docs",
                                url = "https://example.com",
                                shape = CloneAdLinkShape.CHIP,
                                openMode = CloneAdLinkOpenMode.IN_APP,
                                fallbackUrl = "https://fallback.example"
                            )
                        ),
                        buttons = listOf(
                            CloneAdButton(
                                label = "Open",
                                style = CloneAdButtonStyle.CONFIRM,
                                icon = "🚀",
                                steps = listOf(
                                    CloneAdStep(
                                        type = CloneAdStepType.OPEN_LINK,
                                        target = "l1",
                                        retries = 2,
                                        condition = CloneAdCondition(
                                            variable = "activation_valid",
                                            op = CloneAdConditionOp.EQUALS,
                                            value = "1"
                                        )
                                    ),
                                    CloneAdStep(type = CloneAdStepType.CLOSE)
                                )
                            )
                        ),
                        variables = listOf(CloneAdVariable(name = "activation_valid", defaultValue = "0"))
                    )
                )
            )
        )

        val restored = CloneRuntimeConfig.fromJson(config.toJson())
        assertNotNull(restored)
        val item = restored!!.ads.items.single()
        assertEquals(CloneAdStyle.IOS, item.style)
        assertEquals(CloneAdLinkLayout.CHIPS, item.linkLayout)
        assertEquals("l1", item.links.single().id)
        assertEquals(CloneAdLinkOpenMode.IN_APP, item.links.single().openMode)
        assertEquals("https://fallback.example", item.links.single().fallbackUrl)
        assertEquals(CloneAdButtonStyle.CONFIRM, item.buttons.single().style)
        assertEquals("🚀", item.buttons.single().icon)
        assertEquals(2, item.buttons.single().steps.size)
        assertEquals(CloneAdStepType.OPEN_LINK, item.buttons.single().steps[0].type)
        assertEquals(2, item.buttons.single().steps[0].retries)
        assertEquals("activation_valid", item.buttons.single().steps[0].condition.variable)
        assertEquals("activation_valid", item.variables.single().name)
    }

    @Test
    fun `intent actions survive the runtime config round trip`() {
        val steps = listOf(
            CloneAdStep(type = CloneAdStepType.OPEN_STORE, target = "com.example.app"),
            CloneAdStep(type = CloneAdStepType.DIAL, target = "+15551234"),
            CloneAdStep(type = CloneAdStepType.SEND_SMS, target = "+15551234", value = "hi"),
            CloneAdStep(type = CloneAdStepType.SEND_EMAIL, target = "a@b.c", value = "body"),
            CloneAdStep(type = CloneAdStepType.SHOW_TOAST, value = "saved")
        )
        val config = CloneRuntimeConfig(
            ads = CloneAdConfig(
                enabled = true,
                items = listOf(
                    CloneAdItem(
                        title = "Intents",
                        buttons = listOf(CloneAdButton(label = "Go", steps = steps))
                    )
                )
            )
        )

        val restored = CloneRuntimeConfig.fromJson(config.toJson())
        assertNotNull(restored)
        val restoredSteps = restored!!.ads.items.single().buttons.single().steps

        assertEquals(steps.map { it.type }, restoredSteps.map { it.type })
        assertEquals("com.example.app", restoredSteps[0].target)
        assertEquals("+15551234", restoredSteps[1].target)
        assertEquals("hi", restoredSteps[2].value)
        assertEquals("a@b.c", restoredSteps[3].target)
        assertEquals("saved", restoredSteps[4].value)
    }

    @Test
    fun `every step type has a distinct name and no runtime constant drifts`() {
        val names = CloneAdStepType.entries.map { it.name }
        assertEquals(names.size, names.toSet().size)
        listOf("OPEN_STORE", "DIAL", "SEND_SMS", "SEND_EMAIL", "SHOW_TOAST").forEach { expected ->
            assertTrue("missing $expected", expected in names)
        }
    }

    @Test
    fun `button events default to click and survive the round trip`() {
        val config = CloneRuntimeConfig(
            ads = CloneAdConfig(
                enabled = true,
                items = listOf(
                    CloneAdItem(
                        title = "Events",
                        buttons = listOf(
                            CloneAdButton(label = "Tap", steps = listOf(CloneAdStep(type = CloneAdStepType.SHOW_TOAST))),
                            CloneAdButton(
                                label = "Hold",
                                event = CloneAdButtonEvent.LONG_CLICK,
                                steps = listOf(CloneAdStep(type = CloneAdStepType.DIAL, target = "100"))
                            ),
                            CloneAdButton(
                                label = "Boot",
                                event = CloneAdButtonEvent.ON_SHOW,
                                steps = listOf(CloneAdStep(type = CloneAdStepType.SHOW_TOAST))
                            )
                        )
                    )
                )
            )
        )

        val restored = CloneRuntimeConfig.fromJson(config.toJson())
        assertNotNull(restored)
        val buttons = restored!!.ads.items.single().buttons
        assertEquals(CloneAdButtonEvent.CLICK, buttons[0].event)
        assertEquals(CloneAdButtonEvent.LONG_CLICK, buttons[1].event)
        assertEquals(CloneAdButtonEvent.ON_SHOW, buttons[2].event)
    }

    @Test
    fun `timer events keep their delay and are clamped`() {
        val button = CloneAdButton(
            label = "Later",
            event = CloneAdButtonEvent.TIMER,
            eventDelayMs = 2500L,
            steps = listOf(CloneAdStep(type = CloneAdStepType.SHOW_TOAST, value = "tick"))
        )
        val config = CloneRuntimeConfig(
            ads = CloneAdConfig(enabled = true, items = listOf(CloneAdItem(title = "T", buttons = listOf(button))))
        )

        val restored = CloneRuntimeConfig.fromJson(config.toJson())!!.ads.items.single().buttons.single()

        assertEquals(CloneAdButtonEvent.TIMER, restored.event)
        assertEquals(2500L, restored.eventDelayMs)
        assertEquals(120_000L, button.copy(eventDelayMs = 900_000L).sanitized().eventDelayMs)
        assertEquals(0L, button.copy(eventDelayMs = -5L).sanitized().eventDelayMs)
    }
}
