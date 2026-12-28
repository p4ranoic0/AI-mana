package com.henrrygarcia.aimana

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ThemeContrastTest {
    private fun composite(front: Color, back: Color, alpha: Double): Color = Color(
        (front.red * alpha + back.red * (1 - alpha)).toFloat(),
        (front.green * alpha + back.green * (1 - alpha)).toFloat(),
        (front.blue * alpha + back.blue * (1 - alpha)).toFloat()
    )

    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val s = value.toDouble()
            return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return .2126 * channel(color.red) + .7152 * channel(color.green) + .0722 * channel(color.blue)
    }

    /** `minimum` is 4.5 for body text and 3.0 for large text (WCAG: 18.66 sp bold and up). */
    private fun assertAA(label: String, foreground: Color, background: Color, minimum: Double = 4.5) {
        val a = luminance(foreground)
        val b = luminance(background)
        val contrast = (maxOf(a, b) + .05) / (minOf(a, b) + .05)
        assertTrue("$label contrast is $contrast, expected at least $minimum", contrast >= minimum)
    }

    private val brands = listOf("claude", "codex", "deepseek", "openrouter", "copilot", "moonshot", "xai", "unknown")

    @Test fun themeTextPairsMeetAA() {
        val p = ContrastPalette
        val dark = p.darkCard
        assertAA("light canvas", p.lightText, p.lightCanvas)
        assertAA("light card", p.lightText, p.lightCard)
        assertAA("dark canvas", p.darkText, p.darkCanvas)
        assertAA("dark card", p.darkText, dark)
        assertAA("light secondary card", p.lightMuted, p.lightCard)
        assertAA("dark secondary card", p.darkMuted, dark)
        for ((name, ink) in listOf(
            "normal" to p.darkNormal, "warning" to p.darkWarning,
            "critical" to p.darkCritical
        )) assertAA("dark $name status", ink, dark)
    }

    /**
     * Every card is the neutral surface now: text, plan pill and status chips sit on it. Each provider's badge mark
     * (theme text colour) sits on its brand tint (BADGE_TINT) composited over that card.
     */
    @Test fun textOnNeutralCardAndBrandBadgesMeetAA() {
        val p = ContrastPalette
        val lightStatus = listOf(p.lightNormal, p.lightWarning, p.lightCritical)
        val darkStatus = listOf(p.darkNormal, p.darkWarning, p.darkCritical)
        assertAA("light plan pill", p.lightText, composite(p.lightText, p.lightCard, .08))
        assertAA("dark plan pill", p.darkText, composite(p.darkText, p.darkCard, .08))
        for (ink in lightStatus) assertAA("light status chip", ink, composite(ink, p.lightCard, .12))
        for (ink in darkStatus) assertAA("dark status chip", ink, composite(ink, p.darkCard, .15))
        for (id in brands) {
            assertAA("$id light badge", p.lightText, composite(BrandColors.full(id, false), p.lightCard, BADGE_TINT.toDouble()))
            assertAA("$id dark badge", p.darkText, composite(BrandColors.full(id, true), p.darkCard, BADGE_TINT.toDouble()))
        }
        // Detail (Claude and Codex only): the daily budget headline is 28 sp bold in the brand tone, large text.
        for (id in listOf("claude", "codex")) {
            assertAA("$id light budget", BrandColors.text(id, false), p.lightCard, 3.0)
            assertAA("$id dark budget", BrandColors.full(id, true), p.darkCard, 3.0)
        }
    }

    @Test fun neutralControlsMeetAA() {
        assertAA("light button", BrandColors.neutralDark, BrandColors.neutralLight)
        assertAA("dark button", BrandColors.neutralLight, BrandColors.neutralDark)
    }
}
