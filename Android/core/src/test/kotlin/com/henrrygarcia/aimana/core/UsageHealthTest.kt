package com.henrrygarcia.aimana.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Same thresholds and colours as iOS UsageSeverity / StatusPalette. */
class UsageHealthTest {
    @Test fun thresholdsMatchIOS() {
        assertEquals(UsageHealth.NORMAL, UsageHealth.of(50.0))
        assertEquals(UsageHealth.NORMAL, UsageHealth.of(20.0))
        assertEquals(UsageHealth.WARNING, UsageHealth.of(19.0))
        assertEquals(UsageHealth.CRITICAL, UsageHealth.of(9.0))
        assertEquals(UsageHealth.CRITICAL, UsageHealth.of(0.0))
    }

    @Test fun barColoursAreTheIOSSystemColours() {
        assertEquals(Rgb.hex(0x34C759), UsageHealth.NORMAL.barColor(dark = false))
        assertEquals(Rgb.hex(0xFF9F0A), UsageHealth.WARNING.barColor(dark = true))
        assertEquals(Rgb.hex(0xFF3B30), UsageHealth.CRITICAL.barColor(dark = false))
    }

    @Test fun statusChipReadsOnEveryBrandCard() {
        for (id in listOf("claude", "codex", "deepseek", "openrouter", "copilot", "moonshot", "xai"))
            for (dark in listOf(false, true))
                for (health in UsageHealth.entries) {
                    val ratio = ColorMath.contrast(health.ink(dark), health.chipBackground(BrandPalette.cardBackground(id, dark = dark), dark))
                    assertTrue("$id dark=$dark $health: $ratio", ratio >= 4.5)
                }
    }
}
