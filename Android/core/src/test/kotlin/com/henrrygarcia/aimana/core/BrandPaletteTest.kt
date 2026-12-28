package com.henrrygarcia.aimana.core

import java.io.File
import kotlin.math.abs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.atan2
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class BrandPaletteTest {
    private val brands = mapOf("claude" to 0xD97757L, "codex" to 0x0D0D0DL, "deepseek" to 0x4D6BFEL, "openrouter" to 0x2D2A7AL,
        "copilot" to 0x8957E5L, "moonshot" to 0x1C2541L, "xai" to 0x3F342CL)
    private val darkBrands = listOf("codex", "moonshot", "xai")

    /** Same fixture as the Swift `PolicyParityFixtureTests`, generated from the Swift palette: the copies cannot drift. */
    @Test fun matchesTheSharedPaletteFixture() {
        val root = Json.parseToJsonElement(File("../../AImana/Fixtures/parity/brand-palette.json").readText()).jsonObject
        val cases = root.getValue("cases").jsonArray.map { it.jsonObject }
        assertTrue(cases.size >= 40)
        for (item in cases) {
            val id = item.getValue("id").jsonPrimitive.content
            val extra = item["extraIndex"]?.jsonPrimitive?.int
            val dark = item.getValue("dark").jsonPrimitive.boolean
            val shade = if (item.getValue("shade").jsonPrimitive.content == "light") BrandShade.LIGHT else BrandShade.FULL
            val label = "$id#${extra ?: "-"} $shade dark=$dark"
            val color = BrandPalette.color(id, extra, shade, dark)
            assertClose("color $label", item.getValue("color").jsonPrimitive.content, color)
            assertClose("onColor $label", item.getValue("onColor").jsonPrimitive.content, BrandPalette.onColor(color))
            assertClose("capsuleFill $label", item.getValue("capsuleFill").jsonPrimitive.content, BrandPalette.capsuleFill(id, extra, shade, dark))
            item["cardBackground"]?.let { assertClose("cardBackground $label", it.jsonPrimitive.content, BrandPalette.cardBackground(id, extra, dark)) }
            item["text"]?.let { assertClose("text $label", it.jsonPrimitive.content, BrandPalette.text(id, extra, dark)) }
        }
    }

    /** Each 8-bit channel within 1: both sides round from doubles. */
    private fun assertClose(label: String, hex: String, actual: Rgb) {
        val expected = Rgb.hex(hex.toLong(16))
        val off = maxOf(abs(expected.r - actual.r), abs(expected.g - actual.g), abs(expected.b - actual.b)) * 255
        assertTrue("$label: expected $hex, got ${actual.hexString}", off <= 1.0001)
    }

    @Test fun deltaE2000MatchesSharmaReference() {
        assertEquals(2.0425, ColorMath.deltaE2000(Lab(50.0, 2.6772, -79.7751), Lab(50.0, 0.0, -82.7485)), 0.001)
    }

    @Test fun eachProviderResolvesToItsBrand() {
        for ((id, hex) in brands) assertEquals(id, Rgb.hex(hex), BrandPalette.color(id, shade = BrandShade.FULL, dark = false))
    }

    @Test fun allBrandsStayApart() {
        for (dark in listOf(false, true)) {
            val ids = brands.keys.sorted()
            for ((i, x) in ids.withIndex()) for (y in ids.drop(i + 1)) {
                val d = ColorMath.deltaE2000(BrandPalette.color(x, shade = BrandShade.FULL, dark = dark).lab, BrandPalette.color(y, shade = BrandShade.FULL, dark = dark).lab)
                assertTrue("$x vs $y = $d dark=$dark", d >= 10)
            }
        }
    }

    @Test fun darkModeKeepsEachBrandsHue() {
        fun hue(lab: Lab) = (atan2(lab.b, lab.a) * 180 / Math.PI).let { if (it < 0) it + 360 else it }
        for ((id, hex) in brands) {
            val brand = Rgb.hex(hex).lab
            if (hypot(brand.a, brand.b) <= 15) continue
            var diff = abs(hue(BrandPalette.color(id, shade = BrandShade.FULL, dark = true).lab) - hue(brand))
            if (diff > 180) diff = 360 - diff
            assertTrue("$id hue moved $diff", diff <= 12)
        }
    }

    @Test fun darkBrandsLightenInDarkMode() {
        for (id in darkBrands) assertTrue(id, BrandPalette.color(id, shade = BrandShade.FULL, dark = true).lab.l >= 70)
    }

    @Test fun textAndCapsulesAreReadable() {
        for (dark in listOf(false, true)) for (id in brands.keys + "unknown") {
            assertTrue("$id text dark=$dark", ColorMath.contrast(BrandPalette.text(id, dark = dark), BrandPalette.cardBackground(id, dark = dark)) >= 4.5)
            for (shade in BrandShade.entries) {
                val fill = BrandPalette.capsuleFill(id, shade = shade, dark = dark)
                assertTrue("$id $shade dark=$dark", ColorMath.contrast(BrandPalette.onColor(fill), fill) >= 4.5)
            }
        }
    }

    @Test fun extrasUseTwoNeutralsAndUnknownUsesTheFirst() {
        val first = BrandPalette.base("anything", 0); val second = BrandPalette.base("anything", 1)
        assertTrue(ColorMath.deltaE2000(first.lab, second.lab) >= 12)
        assertEquals(second, BrandPalette.base("anything", 3))
        assertEquals(first, BrandPalette.base("unknown-provider"))
    }

    @Test fun windowKindsPickTheirShade() {
        for (kind in listOf("session", "model-session:Opus", "spend-limit", "free-requests", "monthly")) assertEquals(kind, BrandShade.FULL, BrandShade.of(kind))
        for (kind in listOf("weekly", "model:Opus")) assertEquals(kind, BrandShade.LIGHT, BrandShade.of(kind))
    }
}
