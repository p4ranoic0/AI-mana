package com.henrrygarcia.aimana

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.henrrygarcia.aimana.core.QuotaStatus

/** What the Material scheme cannot say: whether the app is dark (brand and status inks depend on it). */
@Immutable internal data class AimanaColors(val dark: Boolean)

internal val LocalAimanaColors = staticCompositionLocalOf { AimanaColors(dark = false) }

/** Spacing scale shared with iOS (SoftTheme.Space) and the desktop panel. */
internal object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

internal val CardShape = RoundedCornerShape(22.dp)
internal val InnerShape = RoundedCornerShape(12.dp)
internal val CardPadding = 20.dp

private const val TABULAR = "tnum"

/**
 * Spec 3.1: one type scale, nothing under 12 sp. Every style uses tabular digits: percentages, amounts and
 * countdowns appear in almost all of them, and the feature changes nothing in text without digits.
 */
internal val AimanaTypography: Typography = Typography().let { base ->
    fun style(size: Int, weight: FontWeight, line: Int) =
        TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = TABULAR)
    base.copy(
        displayLarge = style(56, FontWeight.Bold, 60),     // display: the one big figure of Detail
        headlineLarge = style(32, FontWeight.Bold, 36),    // metric: provider figures and balances
        headlineMedium = style(28, FontWeight.Bold, 34),                   // title: screen titles
        titleLarge = style(20, FontWeight.SemiBold, 26),                   // headline: provider names, sections
        bodyLarge = style(16, FontWeight.Normal, 22),                      // body
        bodyMedium = style(14, FontWeight.SemiBold, 20),   // callout: "42 % used"
        labelLarge = style(13, FontWeight.SemiBold, 18),   // label: chips, capsules, plan
        labelMedium = style(12, FontWeight.Normal, 16),    // caption: legends, axes, "Updated…"
        labelSmall = style(12, FontWeight.Normal, 16),     // Material's 11 sp default is under the floor
        bodySmall = style(12, FontWeight.Normal, 16),
    )
}

@Composable internal fun AimanaTheme(dark: Boolean, content: @Composable () -> Unit) {
    val p = ContrastPalette
    val text = if (dark) p.darkText else p.lightText
    // Controls use AI·mana's neutral ink/cream: each AI owns its brand colour, so no control borrows one.
    val scheme = if (dark) darkColorScheme(primary = BrandColors.neutralDark, onPrimary = BrandColors.neutralLight,
        background = p.darkCanvas, surface = p.darkCard, onSurface = text, onBackground = text,
        secondaryContainer = text.copy(alpha = 0.14f), onSecondaryContainer = text, onSurfaceVariant = p.darkMuted,
        outline = p.darkOutline, outlineVariant = p.darkOutline)
    else lightColorScheme(primary = BrandColors.neutralLight, onPrimary = BrandColors.neutralDark,
        background = p.lightCanvas, surface = p.lightCard, onSurface = text, onBackground = text,
        secondaryContainer = text.copy(alpha = 0.10f), onSecondaryContainer = text, onSurfaceVariant = p.lightMuted,
        outline = p.lightMuted.copy(alpha = 0.5f), outlineVariant = p.lightHairline)
    CompositionLocalProvider(LocalAimanaColors provides AimanaColors(dark)) {
        MaterialTheme(colorScheme = scheme, typography = AimanaTypography, content = content)
    }
}

/** Status ink (green, amber, red) for the health chip; only status chips and errors use it. */
internal fun statusInk(status: QuotaStatus, dark: Boolean, muted: Color): Color = when (status) {
    QuotaStatus.FAST, QuotaStatus.LOW -> if (dark) ContrastPalette.darkWarning else ContrastPalette.lightWarning
    QuotaStatus.CRITICAL, QuotaStatus.DEPLETED -> if (dark) ContrastPalette.darkCritical else ContrastPalette.lightCritical
    QuotaStatus.STALE -> muted
    else -> if (dark) ContrastPalette.darkNormal else ContrastPalette.lightNormal
}

@Composable internal fun statusInk(status: QuotaStatus): Color =
    statusInk(status, LocalAimanaColors.current.dark, MaterialTheme.colorScheme.onSurfaceVariant)
