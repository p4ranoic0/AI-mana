package com.henrrygarcia.aimana

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InterfaceRulesTest {
    /** Spec 3.1: no text style under 12 sp, and figures use tabular digits. */
    @Test fun typographyNeverGoesUnderTwelveSp() {
        val t = AimanaTypography
        val styles = mapOf("displayLarge" to t.displayLarge, "displayMedium" to t.displayMedium, "displaySmall" to t.displaySmall,
            "headlineLarge" to t.headlineLarge, "headlineMedium" to t.headlineMedium, "headlineSmall" to t.headlineSmall,
            "titleLarge" to t.titleLarge, "titleMedium" to t.titleMedium, "titleSmall" to t.titleSmall,
            "bodyLarge" to t.bodyLarge, "bodyMedium" to t.bodyMedium, "bodySmall" to t.bodySmall,
            "labelLarge" to t.labelLarge, "labelMedium" to t.labelMedium, "labelSmall" to t.labelSmall)
        for ((name, style) in styles) assertTrue("$name is ${style.fontSize}", style.fontSize.value >= 12f)
        for (style in listOf(t.displayLarge, t.headlineLarge, t.bodyMedium, t.labelLarge, t.labelMedium))
            assertEquals("tnum", style.fontFeatureSettings)
    }

    /** Bug 1: a widget's screen is pushed over Home; anything else opens Home itself. */
    @Test fun widgetIntentOpensItsScreenOverHome() {
        assertEquals("costs", initialRoute("costs", null))
        assertEquals("detail/codex", initialRoute("detail", "codex"))
        assertEquals("detail/claude", initialRoute("detail", null))
        assertNull(initialRoute(null, null))
        assertNull(initialRoute("unknown", "claude"))
    }

    /** Bug 6: only a confirmed, valid and changed amount is saved. */
    @Test fun copilotAmountIsSavedOnlyWhenValidAndChanged() {
        assertEquals(39.5, copilotAmountToSave("39.50", null)!!, 0.0)
        assertEquals(39.5, copilotAmountToSave(" 39,5 ", 10.0)!!, 0.0)
        assertNull("unchanged", copilotAmountToSave("39.50", 39.5))
        assertNull("intermediate text", copilotAmountToSave("39.", 39.0))
        assertNull("not a number", copilotAmountToSave("abc", null))
        assertNull("empty", copilotAmountToSave("", null))
        assertNull("negative", copilotAmountToSave("-5", null))
        assertNull("infinite", copilotAmountToSave("Infinity", null))
    }
}
