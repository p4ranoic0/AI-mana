package com.henrrygarcia.aimana.desktop.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.henrrygarcia.aimana.core.DemoData
import com.henrrygarcia.aimana.core.ProviderState
import java.io.File
import java.util.Locale
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assume.assumeTrue
import org.junit.Test

/// Renders the panel with demo data to PNGs for a visual check. Runs only with AIMANA_RENDER=<dir>.
class PanelRenderTest {
    @Test fun renderDemoPanel() {
        val dir = System.getenv("AIMANA_RENDER")
        assumeTrue(dir != null)
        val strings = Strings(Locale.forLanguageTag("es"))
        val envelope = DemoData.envelope()
        val states = envelope.entries.map { ProviderState(it.providerID, envelope.provider(it.providerID).first, null) }
        val rows = panelRows(states, strings, DemoData.referenceTime, DemoData.demoZone).mapIndexed { index, row ->
            // A low and an almost-spent lane, so the orange and red bars show too.
            if (index != 1) row else row.copy(lanes = row.lanes.mapIndexed { i, lane ->
                when (i) { 0 -> lane.copy(percent = "85%", usedPercent = 85.0, remainingPercent = 15.0)
                           1 -> lane.copy(percent = "94%", usedPercent = 94.0, remainingPercent = 6.0); else -> lane }
            })
        }
        val hero = panelHero(states, strings, DemoData.referenceTime, DemoData.demoZone)
        fun render(name: String, dark: Boolean, fontScale: Float = 1f, content: @androidx.compose.runtime.Composable () -> Unit) {
            val scene = ImageComposeScene(380 * 2, 560 * 2, Density(2f, fontScale)) { AppTheme(dark) { content() } }
            File(dir, "$name.png").writeBytes(scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes)
            scene.close()
        }
        for (dark in listOf(false, true)) {
            val suffix = if (dark) "oscuro" else "claro"
            render("panel-$suffix", dark) { Panel(rows, hero, false, null, DemoData.referenceTime, null, strings, {}, {}) }
            render("panel-cargando-$suffix", dark) { Panel(null, null, true, null, null, null, strings, {}, {}) }
            render("panel-vacio-$suffix", dark) { Panel(emptyList(), null, false, null, DemoData.referenceTime, null, strings, {}, {}) }
        }
        // Four lanes and enlarged text: the hero stacks its two rings over the figure.
        render("panel-texto-grande", false, 1.4f) { Panel(rows, hero, false, null, DemoData.referenceTime, null, strings, {}, {}) }
    }
}
