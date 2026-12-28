package com.henrrygarcia.aimana.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.henrrygarcia.aimana.core.BrandPalette
import com.henrrygarcia.aimana.core.Rgb
import com.henrrygarcia.aimana.core.UsageHealth

/// AI·mana's palette, same hex values as the phone apps: warm canvas, ink/cream controls. The only hex in the panel.
internal object Palette {
    val lightCanvas = Rgb.hex(0xF6F2EC); val darkCanvas = Rgb.hex(0x171A18)
    val lightCard = Rgb.hex(0xFFFCF7); val darkCard = Rgb.hex(0x303632)
    val lightText = Rgb.hex(0x282A27); val darkText = Rgb.hex(0xF1EEE8)
    val lightMuted = Rgb.hex(0x51554F); val darkMuted = Rgb.hex(0xB5B9B3)
    fun card(dark: Boolean) = if (dark) darkCard else lightCard
}

/// Spacing scale shared with the phone apps (spec 3.3). The panel is 380 dp wide, so its cards pad 14, not 20.
internal object Space {
    val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp; val xxl = 32.dp
    val cardPadding = 14.dp
}

internal val CardShape = RoundedCornerShape(22.dp)
internal val InnerShape = RoundedCornerShape(12.dp)

private const val TABULAR = "tnum"

/// Spec 3.1, sized for the panel: nothing under 12 sp, tabular digits wherever a figure changes. `headlineLarge` is the
/// card figure (24 on the desktop, 32 on phones); `displaySmall` is the hero figure.
internal val PanelTypography = Typography().run {
    copy(
        displaySmall = TextStyle(fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR),
        headlineLarge = TextStyle(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR),
        titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
        bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
        labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = TABULAR),
        labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = TABULAR),
    )
}

internal val LocalDark = staticCompositionLocalOf { false }

@Composable
internal fun AppTheme(dark: Boolean = androidx.compose.foundation.isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val ink = BrandPalette.ink.color(); val cream = BrandPalette.cream.color()
    val scheme = if (dark) darkColorScheme(primary = cream, onPrimary = ink, background = Palette.darkCanvas.color(),
                                           surface = Palette.darkCard.color(), onBackground = Palette.darkText.color(),
                                           onSurface = Palette.darkText.color(), onSurfaceVariant = Palette.darkMuted.color(),
                                           surfaceVariant = Palette.darkText.color().copy(alpha = .10f),
                                           outlineVariant = Palette.darkText.color().copy(alpha = .12f),
                                           error = UsageHealth.CRITICAL.ink(true).color())
                 else lightColorScheme(primary = ink, onPrimary = cream, background = Palette.lightCanvas.color(),
                                       surface = Palette.lightCard.color(), onBackground = Palette.lightText.color(),
                                       onSurface = Palette.lightText.color(), onSurfaceVariant = Palette.lightMuted.color(),
                                       surfaceVariant = Palette.lightText.color().copy(alpha = .08f),
                                       outlineVariant = Palette.lightText.color().copy(alpha = .10f),
                                       error = UsageHealth.CRITICAL.ink(false).color())
    CompositionLocalProvider(LocalDark provides dark) {
        MaterialTheme(colorScheme = scheme, typography = PanelTypography) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
        }
    }
}

/// The one card treatment (spec 3.3): theme surface, no shadow, a 1 dp hairline only in light mode, where card and
/// canvas are almost the same colour.
@Composable
internal fun Modifier.panelCard(): Modifier {
    val outline = if (LocalDark.current) Color.Transparent else MaterialTheme.colorScheme.outlineVariant
    return clip(CardShape).background(MaterialTheme.colorScheme.surface).border(BorderStroke(1.dp, outline), CardShape)
        .padding(Space.cardPadding)
}

internal fun Rgb.color() = Color(argb.toInt())
