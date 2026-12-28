package com.henrrygarcia.aimana.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Port of AImanaCore/Models/BrandPalette.swift. Both must give the same colours: BrandPaletteTest pins the Swift values.

/** An sRGB colour with components in 0..1. Pure maths, so the palette is testable without Compose. */
data class Rgb private constructor(val r: Double, val g: Double, val b: Double) {
    companion object {
        operator fun invoke(r: Double, g: Double, b: Double) =
            Rgb(r.coerceIn(0.0, 1.0), g.coerceIn(0.0, 1.0), b.coerceIn(0.0, 1.0))

        fun hex(hex: Long) = Rgb(((hex shr 16) and 0xFF) / 255.0, ((hex shr 8) and 0xFF) / 255.0, (hex and 0xFF) / 255.0)

        /** Linear-light sRGB components of a CIELAB (D65) colour, unclamped: any outside 0..1 is out of gamut. */
        internal fun linearComponents(lab: Lab): Triple<Double, Double, Double> {
            val fy = (lab.l + 16) / 116
            val fx = fy + lab.a / 500
            val fz = fy - lab.b / 200
            fun finv(t: Double) = if (t * t * t > 0.008856) t * t * t else (t - 16.0 / 116) / 7.787
            val x = finv(fx) * 0.95047; val y = finv(fy); val z = finv(fz) * 1.08883
            return Triple(3.2404542 * x - 1.5371385 * y - 0.4985314 * z,
                -0.9692660 * x + 1.8760108 * y + 0.0415560 * z,
                0.0556434 * x - 0.2040259 * y + 1.0572252 * z)
        }

        internal fun inGamut(lab: Lab): Boolean {
            val (r, g, b) = linearComponents(lab)
            return listOf(r, g, b).all { it >= -0.0005 && it <= 1.0005 }
        }

        /** Converts from CIELAB (D65), clamping anything outside the sRGB gamut. */
        fun fromLab(lab: Lab): Rgb {
            val (lr, lg, lb) = linearComponents(lab)
            fun gamma(c: Double): Double {
                val v = c.coerceIn(0.0, 1.0)
                return if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055
            }
            return Rgb(gamma(lr), gamma(lg), gamma(lb))
        }

        private fun linear(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)

        val white = Rgb(1.0, 1.0, 1.0)
        val black = Rgb(0.0, 0.0, 0.0)
    }

    /** WCAG relative luminance. */
    val relativeLuminance get() = 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b)

    val lab: Lab get() {
        val lr = linear(r); val lg = linear(g); val lb = linear(b)
        val x = (0.4124564 * lr + 0.3575761 * lg + 0.1804375 * lb) / 0.95047
        val y = 0.2126729 * lr + 0.7151522 * lg + 0.0721750 * lb
        val z = (0.0193339 * lr + 0.1191920 * lg + 0.9503041 * lb) / 1.08883
        fun f(t: Double) = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116
        return Lab(116 * f(y) - 16, 500 * (f(x) - f(y)), 200 * (f(y) - f(z)))
    }

    /** Linear blend in sRGB: [amount] 0 keeps this, 1 gives [other]. */
    fun mixed(other: Rgb, amount: Double) = Rgb(r + (other.r - r) * amount, g + (other.g - g) * amount, b + (other.b - b) * amount)

    /** 0xAARRGGBB, opaque, for Compose's `Color(Long)`. */
    val argb: Long get() = 0xFF000000L or ((r * 255).roundToInt().toLong() shl 16) or ((g * 255).roundToInt().toLong() shl 8) or (b * 255).roundToInt().toLong()

    val hexString: String get() = "%02X%02X%02X".format((r * 255).roundToInt(), (g * 255).roundToInt(), (b * 255).roundToInt())
}

data class Lab(val l: Double, val a: Double, val b: Double)

object ColorMath {
    /** WCAG contrast ratio, 1..21. */
    fun contrast(x: Rgb, y: Rgb): Double {
        val a = x.relativeLuminance; val b = y.relativeLuminance
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    /** CIEDE2000 colour difference (Sharma, Wu & Dalal 2005). */
    fun deltaE2000(p: Lab, q: Lab): Double {
        val rad = PI / 180
        val c1 = hypot(p.a, p.b); val c2 = hypot(q.a, q.b)
        val cMean = (c1 + c2) / 2
        val g = 0.5 * (1 - sqrt(cMean.pow(7) / (cMean.pow(7) + 25.0.pow(7))))
        val a1 = (1 + g) * p.a; val a2 = (1 + g) * q.a
        val cp1 = hypot(a1, p.b); val cp2 = hypot(a2, q.b)
        fun hue(b: Double, a: Double): Double {
            if (a == 0.0 && b == 0.0) return 0.0
            val h = atan2(b, a) / rad
            return if (h >= 0) h else h + 360
        }
        val h1 = hue(p.b, a1); val h2 = hue(q.b, a2)
        val dL = q.l - p.l
        val dC = cp2 - cp1
        var dh = 0.0
        if (cp1 * cp2 != 0.0) {
            dh = h2 - h1
            if (dh > 180) dh -= 360 else if (dh < -180) dh += 360
        }
        val dH = 2 * sqrt(cp1 * cp2) * sin(dh / 2 * rad)
        val lMean = (p.l + q.l) / 2
        val cpMean = (cp1 + cp2) / 2
        var hMean = h1 + h2
        if (cp1 * cp2 != 0.0) {
            hMean = when {
                abs(h1 - h2) <= 180 -> hMean / 2
                h1 + h2 < 360 -> (h1 + h2 + 360) / 2
                else -> (h1 + h2 - 360) / 2
            }
        }
        val t = 1 - 0.17 * cos((hMean - 30) * rad) + 0.24 * cos(2 * hMean * rad) +
            0.32 * cos((3 * hMean + 6) * rad) - 0.20 * cos((4 * hMean - 63) * rad)
        val dTheta = 30 * exp(-((hMean - 275) / 25).pow(2))
        val rc = 2 * sqrt(cpMean.pow(7) / (cpMean.pow(7) + 25.0.pow(7)))
        val sl = 1 + 0.015 * (lMean - 50).pow(2) / sqrt(20 + (lMean - 50).pow(2))
        val sc = 1 + 0.045 * cpMean
        val sh = 1 + 0.015 * cpMean * t
        val rt = -sin(2 * dTheta * rad) * rc
        return sqrt((dL / sl).pow(2) + (dC / sc).pow(2) + (dH / sh).pow(2) + rt * (dC / sc) * (dH / sh))
    }
}

/** Which tone of a provider's brand colour a usage window uses. */
enum class BrandShade {
    FULL, LIGHT;

    companion object {
        /** Weekly and per-model weekly windows use the light tone; everything else the full tone. */
        fun of(kind: String): BrandShade = if (kind == "weekly" || kind.startsWith("model:")) LIGHT else FULL
    }
}

/** One brand colour per AI, and every tone derived from it, for light and dark appearance. */
object BrandPalette {
    val ink = Rgb.hex(0x0E0F13)
    val cream = Rgb.hex(0xFBF6EE)

    private val brands: Map<String, Long> = mapOf(
        "claude" to 0xD97757, "codex" to 0x0D0D0D, "deepseek" to 0x4D6BFE, "openrouter" to 0x2D2A7A,
        "copilot" to 0x8957E5, "moonshot" to 0x1C2541, "xai" to 0x3F342C,
    )
    /** AI·mana's own neutrals for extra and unknown providers: never another AI's colour. */
    private val neutrals = listOf(0x7D8796L, 0x4F9A8AL)

    fun base(providerID: String, extraIndex: Int? = null): Rgb {
        if (extraIndex != null) return Rgb.hex(neutrals[min(extraIndex, neutrals.size - 1)])
        return Rgb.hex(brands[providerID] ?: neutrals[0])
    }

    private const val DARK_CHROMA_BOOST = 3.5
    /** Brands darker than this flip their lightness in dark mode. Copilot's violet (L* ≈ 48) keeps its own colour. */
    private const val DARK_FLIP_LIGHTNESS = 35.0
    /** Tinted near-blacks (Moonshot, xAI) stop at this lightness so their hue still fits in sRGB. */
    private const val TINTED_CHROMA = 8.0
    private const val TINTED_FLIP_CAP = 78.0
    /** A dark brand with real colour (OpenRouter's indigo) lands mid-tone instead of Moonshot's pale blue. */
    private const val CHROMATIC_CHROMA = 25.0
    private const val CHROMATIC_FLIP_LIGHTNESS = 62.0

    private fun full(providerID: String, extraIndex: Int?, dark: Boolean): Rgb {
        val brand = base(providerID, extraIndex)
        if (!dark) return brand
        val lab = brand.lab
        if (lab.l >= DARK_FLIP_LIGHTNESS) return brand
        val chroma = hypot(lab.a, lab.b)
        val l = when {
            chroma > CHROMATIC_CHROMA -> CHROMATIC_FLIP_LIGHTNESS
            chroma > TINTED_CHROMA -> min(TINTED_FLIP_CAP, max(70.0, 100 - lab.l))
            else -> max(70.0, 100 - lab.l)
        }
        // Boost the faint hue, then pull chroma back until the colour fits sRGB: clamping would shift the hue.
        var scale = DARK_CHROMA_BOOST
        while (scale > 0 && !Rgb.inGamut(Lab(l, lab.a * scale, lab.b * scale))) scale -= 0.05
        scale = max(0.0, scale)
        return Rgb.fromLab(Lab(l, lab.a * scale, lab.b * scale))
    }

    fun color(providerID: String, extraIndex: Int? = null, shade: BrandShade, dark: Boolean): Rgb {
        val tone = full(providerID, extraIndex, dark)
        return when (shade) {
            BrandShade.FULL -> tone
            BrandShade.LIGHT -> if (dark) tone.mixed(ink, 0.4) else tone.mixed(Rgb.white, 0.45)
        }
    }

    /** Ink or cream, whichever reads better on a filled brand tone (a near-black Codex capsule needs cream). */
    fun onColor(fill: Rgb): Rgb = if (ColorMath.contrast(ink, fill) >= ColorMath.contrast(cream, fill)) ink else cream

    /** A filled capsule in the brand tone, nudged lighter or darker only as far as its ink/cream label needs to read at 4.5:1. */
    fun capsuleFill(providerID: String, extraIndex: Int? = null, shade: BrandShade, dark: Boolean): Rgb {
        val tone = color(providerID, extraIndex, shade, dark)
        fun nudge(target: Rgb, label: Rgb): Pair<Rgb, Double> {
            var step = 0.0
            var fill = tone
            while (ColorMath.contrast(label, fill) < 4.5 && step < 1) {
                step += 0.02
                fill = tone.mixed(target, step)
            }
            return fill to step
        }
        val lighter = nudge(Rgb.white, ink)
        val darker = nudge(Rgb.black, cream)
        return if (lighter.second <= darker.second) lighter.first else darker.first
    }

    fun cardBackground(providerID: String, extraIndex: Int? = null, dark: Boolean): Rgb {
        val tone = full(providerID, extraIndex, dark)
        return if (dark) ink.mixed(tone, 0.18) else tone.mixed(Rgb.white, 0.78)
    }

    /** The brand tone, darkened (light mode) or lightened (dark mode) until it reads at 4.5:1 on its card. */
    fun text(providerID: String, extraIndex: Int? = null, dark: Boolean): Rgb {
        val card = cardBackground(providerID, extraIndex, dark)
        val start = full(providerID, extraIndex, dark)
        val target = if (dark) Rgb.white else Rgb.black
        var step = 0.0
        var tone = start
        while (ColorMath.contrast(tone, card) < 4.5 && step < 1) {
            step += 0.05
            tone = start.mixed(target, step)
        }
        return tone
    }
}
