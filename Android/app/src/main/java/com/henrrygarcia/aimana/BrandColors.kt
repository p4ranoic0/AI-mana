package com.henrrygarcia.aimana

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.henrrygarcia.aimana.core.BrandPalette
import com.henrrygarcia.aimana.core.BrandShade
import com.henrrygarcia.aimana.core.Rgb

/** Same brand colours as iOS (core BrandPalette), resolved for the app's light or dark theme. */
internal object BrandColors {
    /** AI·mana's neutral for general controls: ink in light mode, cream in dark. Never an AI's colour. */
    val neutralLight = BrandPalette.ink.compose()
    val neutralDark = BrandPalette.cream.compose()

    fun lane(providerID: String, kind: String, dark: Boolean) =
        BrandPalette.color(providerID, shade = BrandShade.of(kind), dark = dark).compose()
    fun full(providerID: String, dark: Boolean) = BrandPalette.color(providerID, shade = BrandShade.FULL, dark = dark).compose()
    fun light(providerID: String, dark: Boolean) = BrandPalette.color(providerID, shade = BrandShade.LIGHT, dark = dark).compose()
    fun text(providerID: String, dark: Boolean) = BrandPalette.text(providerID, dark = dark).compose()

    /** A filled capsule for a lane and the ink/cream label that reads on it at 4.5:1. */
    fun capsule(providerID: String, kind: String, dark: Boolean): Pair<Color, Color> {
        val fill = BrandPalette.capsuleFill(providerID, shade = BrandShade.of(kind), dark = dark)
        return fill.compose() to BrandPalette.onColor(fill).compose()
    }
}

internal fun Rgb.compose() = Color(argb)

@Composable internal fun isDarkTheme() = LocalAimanaColors.current.dark
