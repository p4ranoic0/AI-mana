package com.henrrygarcia.aimana

import androidx.compose.ui.graphics.Color

/** Opaque dark surfaces and readable status inks shared by the dashboard, detail and costs. */
internal object ContrastPalette {
    val darkCanvas = Color(0xFF171A18)
    val darkCard = Color(0xFF303632)
    val darkText = Color(0xFFF1EEE8)
    val darkMuted = Color(0xFFB5B9B3)
    val lightCanvas = Color(0xFFF6F2EC)
    val lightCard = Color(0xFFFFFCF7)
    val lightText = Color(0xFF282A27)
    val lightMuted = Color(0xFF51554F)
    val pastelInk = Color(0xFF202321)
    val darkNormal = Color(0xFF84D49B)
    val darkWarning = Color(0xFFFFC58B)
    val darkCritical = Color(0xFFFFA8AE)
    /** Light-mode status inks, the same as iOS StatusPalette. */
    val lightNormal = Color(0xFF0D662E)
    val lightWarning = Color(0xFF874505)
    val lightCritical = Color(0xFFA6141F)
    /** Only the "AI" of the wordmark keeps the icon's coral; controls use the neutral primary. */
    val coral = Color(0xFFE17865)
    val darkOutline = Color(0xFF777D76)
    /** The 1 dp card edge in light mode, where card and canvas are almost the same cream. */
    val lightHairline = Color(0xFFE4DDD2)
    val darkAccent = Color(0xFFFF9C86)
    val lightAccent = Color(0xFFAB4637)
}
