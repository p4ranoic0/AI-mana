package com.henrrygarcia.aimana.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberDialogState
import androidx.compose.ui.window.rememberWindowState
import com.henrrygarcia.aimana.core.AppUpdate
import com.henrrygarcia.aimana.core.BrandPalette
import com.henrrygarcia.aimana.core.BrandShade
import com.henrrygarcia.aimana.core.DirectProvider
import com.henrrygarcia.aimana.core.Rgb
import com.henrrygarcia.aimana.core.UsageHealth
import com.henrrygarcia.aimana.desktop.DesktopServices
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/// The panel process (`--panel` or `--settings`): Compose windows only, started by the tray on demand. It refreshes when
/// it opens and while it stays open, and exits when its last window closes, so all of its memory goes back to the OS.
fun runPanelApp(services: DesktopServices, startWithSettings: Boolean) = application {
    val strings = remember { Strings() }
    // null until the first refresh lands: the panel shows skeleton cards instead of an empty window.
    var rows by remember { mutableStateOf<List<PanelRow>?>(null) }
    var hero by remember { mutableStateOf<HeroText?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var relayProblem by remember { mutableStateOf<String?>(null) }
    var updated by remember { mutableStateOf<Instant?>(null) }
    var update by remember { mutableStateOf(services.updates.available()) }
    var panelOpen by remember { mutableStateOf(!startWithSettings) }
    var settingsOpen by remember { mutableStateOf(startWithSettings) }
    var refreshTick by remember { mutableStateOf(0) }
    var generation by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        val mine = ++generation
        refreshing = true
        try {
            val states = services.usage.refresh()
            // A newer refresh (e.g. after a consent change) started meanwhile: this result is stale.
            if (mine != generation) return
            val now = Instant.now()
            rows = panelRows(states, strings, now)
            hero = panelHero(states, strings, now)
            relayProblem = services.usage.relayProblem
            updated = now
            update = services.updates.refresh()
        } finally {
            if (mine == generation) refreshing = false
        }
    }

    LaunchedEffect(refreshTick) {
        while (true) {
            refresh()
            delay(services.intervalMinutes * 60_000L)
        }
    }
    var frontTick by remember { mutableStateOf(0) }
    // The tray asks an open panel to come forward instead of starting another one.
    LaunchedEffect(Unit) {
        while (true) {
            when (com.henrrygarcia.aimana.desktop.platform.PanelLauncher.takeRequest(services.paths.stateDir)) {
                "--settings" -> { settingsOpen = true; frontTick++ }
                "--panel" -> { panelOpen = true; frontTick++ }
            }
            delay(500)
        }
    }
    if (!panelOpen && !settingsOpen) exitApplication()

    if (panelOpen) {
        Window(onCloseRequest = { panelOpen = false }, title = strings["panel.title"], alwaysOnTop = true,
               state = rememberWindowState(size = DpSize(380.dp, 560.dp), position = WindowPosition(Alignment.BottomEnd))) {
            LaunchedEffect(frontTick) { window.toFront(); window.requestFocus() }
            AppTheme {
                Panel(rows, hero, refreshing, relayProblem, updated, update, strings,
                      onRefresh = { if (!refreshing) scope.launch { refresh() } }, onSettings = { settingsOpen = true })
            }
        }
    }
    if (settingsOpen) {
        Window(onCloseRequest = { settingsOpen = false }, title = strings["settings.title"],
               state = rememberWindowState(size = DpSize(440.dp, 560.dp))) {
            LaunchedEffect(frontTick) { window.toFront(); window.requestFocus() }
            AppTheme {
                Settings(services, strings, onChanged = { refreshTick++ },
                         onUpdatesChanged = { update = services.updates.available() })
            }
        }
    }
}

/// `rows == null`: still loading (skeletons). Empty: nothing connected (points to Settings). `refreshing` greys out the
/// button and spins a small indicator so a second click can't start another refresh.
@Composable
internal fun Panel(rows: List<PanelRow>?, hero: HeroText?, refreshing: Boolean, relayProblem: String?, updated: Instant?,
                   update: AppUpdate?, strings: Strings, onRefresh: () -> Unit, onSettings: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Space.cardPadding),
               verticalArrangement = Arrangement.spacedBy(Space.m)) {
            // An install that fell behind says so instead of breaking silently.
            update?.let { available ->
                Row(Modifier.fillMaxWidth().clip(InnerShape).background(MaterialTheme.colorScheme.surface)
                        .padding(start = Space.m, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(strings.format("panel.update", available.version), style = MaterialTheme.typography.bodySmall,
                         modifier = Modifier.weight(1f))
                    TextButton(onClick = { openInBrowser(available.pageUrl) }) { Text(strings["panel.updateDownload"]) }
                }
            }
            when {
                rows == null -> { SkeletonCard(strings); SkeletonCard(strings) }
                rows.isEmpty() -> EmptyCard(strings, onSettings)
                else -> {
                    hero?.let { HeroCard(it, strings) }
                    for (row in rows) ProviderCard(row, strings)
                }
            }
            relayProblem?.let { StatusText(strings.format("panel.relayProblem", it), UsageHealth.WARNING) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.cardPadding, vertical = Space.s),
            verticalAlignment = Alignment.CenterVertically) {
            Text(updated?.let { strings.format("panel.updated", clock(strings).format(it)) } ?: "",
                 style = MaterialTheme.typography.labelMedium, color = muted, modifier = Modifier.weight(1f))
            TextButton(onClick = onSettings) { Text(strings["tray.settings"]) }
            Button(onClick = onRefresh, enabled = !refreshing, contentPadding = PaddingValues(horizontal = Space.l)) {
                if (refreshing) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Space.s))
                }
                Text(strings["panel.refresh"])
            }
        }
    }
}

/// The signature card, compact: at most two rings under 140 dp (spec 8.6), the figure beside them, then one brand
/// capsule per lane. With large text the rings go on top.
@Composable
private fun HeroCard(hero: HeroText, strings: Strings) {
    val stacked = LocalDensity.current.fontScale >= 1.3f
    Column(Modifier.fillMaxWidth().panelCard().clearAndSetSemantics { contentDescription = hero.description },
           verticalArrangement = Arrangement.spacedBy(Space.m)) {
        if (stacked) {
            HeroRings(hero.rings, Modifier.align(Alignment.CenterHorizontally))
            HeroFigure(hero, strings)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                HeroRings(hero.rings)
                HeroFigure(hero, strings, Modifier.weight(1f))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) { for (capsule in hero.capsules) HeroCapsuleRow(capsule) }
    }
}

@Composable
private fun HeroFigure(hero: HeroText, strings: Strings, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(hero.title, style = MaterialTheme.typography.labelMedium, color = muted)
        Row {
            Text(hero.percent, style = MaterialTheme.typography.displaySmall, modifier = Modifier.alignByBaseline())
            Spacer(Modifier.width(Space.xs))
            Text(strings["panel.used"], style = MaterialTheme.typography.labelMedium, color = muted, modifier = Modifier.alignByBaseline())
        }
        Text(hero.featured, style = MaterialTheme.typography.titleMedium)
        hero.reset?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = muted) }
        hero.budget?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = muted) }
    }
}

private val RingSize = 96.dp
private val RingStroke = 8.dp
private val RingStep = 12.dp

@Composable
private fun HeroRings(rings: List<HeroRing>, modifier: Modifier = Modifier) {
    val dark = LocalDark.current
    val colors = rings.map { BrandPalette.color(it.providerID, shade = BrandShade.of(it.kind), dark = dark).color() }
    Canvas(modifier.size(RingSize)) {
        val stroke = RingStroke.toPx()
        rings.forEachIndexed { index, ring ->
            val inset = index * RingStep.toPx() + stroke / 2
            val diameter = size.minDimension - 2 * inset
            val topLeft = Offset(inset, inset)
            drawArc(colors[index].copy(alpha = .20f), -90f, 360f, false, topLeft, Size(diameter, diameter), style = Stroke(stroke))
            drawArc(colors[index], -90f, 360f * ring.fraction, false, topLeft, Size(diameter, diameter),
                    style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun HeroCapsuleRow(capsule: HeroCapsule) {
    val fill = BrandPalette.capsuleFill(capsule.providerID, shade = BrandShade.of(capsule.kind), dark = LocalDark.current)
    val label = BrandPalette.onColor(fill).color()
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(fill.color()).padding(horizontal = Space.m, vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically) {
        Text(capsule.provider, style = MaterialTheme.typography.labelLarge, color = label, maxLines = 1)
        Spacer(Modifier.width(Space.s))
        Text(capsule.window, style = MaterialTheme.typography.labelMedium, color = label, maxLines = 1,
             overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(capsule.percent, style = MaterialTheme.typography.labelLarge, color = label)
    }
}

/// One AI on the neutral card: brand dot and name, the figure, then one health bar per window.
@Composable
private fun ProviderCard(row: PanelRow, strings: Strings) {
    val dark = LocalDark.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().panelCard(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape)
                .background(BrandPalette.color(row.providerID, shade = BrandShade.FULL, dark = dark).color()))
            Spacer(Modifier.width(Space.s))
            Column(Modifier.weight(1f)) {
                Text(row.name, style = MaterialTheme.typography.titleMedium, color = brandName(row.providerID, dark))
                row.asOf?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = muted) }
            }
            // No reading, no figure: the message below says why (never "0 %" or a dash for missing data).
            row.headline?.let {
                Row {
                    Text(it, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.alignByBaseline())
                    Spacer(Modifier.width(Space.xs))
                    Text(strings["panel.used"], style = MaterialTheme.typography.labelMedium, color = muted,
                         modifier = Modifier.alignByBaseline())
                }
            }
        }
        for (lane in row.lanes) LaneBlock(lane, strings, dark)
        for (line in row.details) Text(line, style = MaterialTheme.typography.bodySmall, color = muted)
        row.cost?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = muted) }
        row.message?.let { StatusText(it, row.messageHealth, Palette.card(dark)) }
    }
}

/// The brand ink on the neutral card; `BrandPalette.text` is tuned for the tinted card, so check it still reads at 4.5:1.
internal fun brandNameRgb(providerID: String, dark: Boolean): Rgb? =
    BrandPalette.text(providerID, dark = dark).takeIf { com.henrrygarcia.aimana.core.ColorMath.contrast(it, Palette.card(dark)) >= 4.5 }

@Composable
private fun brandName(providerID: String, dark: Boolean) =
    brandNameRgb(providerID, dark)?.color() ?: MaterialTheme.colorScheme.onSurface

/// Title and percentage on one line, the bar, then when it resets. Read as one element: "Claude Code, 5-hour, 18% used, …".
@Composable
private fun LaneBlock(lane: LaneRow, strings: Strings, dark: Boolean) {
    val fraction = (lane.usedPercent / 100).coerceIn(0.0, 1.0).toFloat()
    Column(Modifier.clearAndSetSemantics {
               contentDescription = lane.description
               progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
           }, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(lane.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(lane.percent, style = MaterialTheme.typography.bodyMedium)
        }
        HealthBar(fraction, lane.remainingPercent, dark)
        lane.reset?.let {
            Text(strings.format("panel.resets", it), style = MaterialTheme.typography.labelMedium,
                 color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/// Green while there is quota, orange under 20% left, red under 10% (same rule as the phone apps).
@Composable
private fun HealthBar(fraction: Float, remainingPercent: Double, dark: Boolean) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape)
            .background(UsageHealth.of(remainingPercent).barColor(dark).color()))
    }
}

/// Before the first refresh: neutral blocks the shape of a provider card.
@Composable
private fun SkeletonCard(strings: Strings) {
    val block = MaterialTheme.colorScheme.surfaceVariant
    Column(Modifier.fillMaxWidth().panelCard().clearAndSetSemantics { contentDescription = strings["panel.loading"] },
           verticalArrangement = Arrangement.spacedBy(Space.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(block))
            Spacer(Modifier.width(Space.s))
            Box(Modifier.width(120.dp).height(16.dp).clip(InnerShape).background(block))
            Spacer(Modifier.weight(1f))
            Box(Modifier.width(56.dp).height(24.dp).clip(InnerShape).background(block))
        }
        repeat(2) {
            Box(Modifier.width(80.dp).height(12.dp).clip(InnerShape).background(block))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(block))
        }
    }
}

/// Nothing to show: say what fills the panel and open Settings from here.
@Composable
private fun EmptyCard(strings: Strings, onSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth().panelCard(), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(strings["panel.emptyTitle"], style = MaterialTheme.typography.titleMedium)
        Text(strings["panel.emptyBody"], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onSettings) { Text(strings["tray.settings"]) }
    }
}

/// A warning on its tinted chip, over the canvas unless `on` names the card under it.
@Composable
private fun StatusText(text: String, health: UsageHealth, on: Rgb? = null) {
    val dark = LocalDark.current
    val base = on ?: if (dark) Palette.darkCanvas else Palette.lightCanvas
    Text(text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = health.ink(dark).color(),
         modifier = Modifier.fillMaxWidth().clip(InnerShape).background(health.chipBackground(base, dark).color())
             .padding(horizontal = Space.m, vertical = Space.s))
}

@Composable
private fun Settings(services: DesktopServices, strings: Strings, onChanged: () -> Unit, onUpdatesChanged: () -> Unit) {
    var version by remember { mutableStateOf(0) }   // re-reads the consent after the notice
    var pending by remember { mutableStateOf<DirectProvider?>(null) }
    var autostartOn by remember { mutableStateOf(services.autostart?.isEnabled() == true) }
    var updatesOn by remember { mutableStateOf(services.updates.enabled) }
    var interval by remember { mutableStateOf(services.intervalMinutes) }
    var intervalMenu by remember { mutableStateOf(false) }
    var setupProblem by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        SettingsGroup(strings["settings.direct"]) {
            for (provider in DirectProvider.entries) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(strings[if (provider == DirectProvider.CLAUDE) "settings.claude" else "settings.codex"], Modifier.weight(1f))
                    Text(strings["panel.unofficial"], style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(Space.s))
                    Switch(checked = version >= 0 && services.consent.isGranted(provider), onCheckedChange = { on ->
                        if (on) pending = provider else { services.consent.revoke(provider); version++; onChanged() }
                    })
                }
            }
            Text(strings["settings.directNote"], style = MaterialTheme.typography.bodySmall,
                 color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SettingsGroup(strings["settings.groupPublishing"]) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(strings["settings.interval"], Modifier.weight(1f))
                Box {
                    OutlinedButton(onClick = { intervalMenu = true }) { Text(strings.format("settings.minutes", interval)) }
                    DropdownMenu(expanded = intervalMenu, onDismissRequest = { intervalMenu = false }) {
                        for (minutes in IntervalChoices) {
                            DropdownMenuItem(text = { Text(strings.format("settings.minutes", minutes)) }, onClick = {
                                interval = minutes
                                services.intervalMinutes = minutes
                                intervalMenu = false
                            })
                        }
                    }
                }
            }
            services.relayBinary?.let { relay ->
                val command = relaySetupCommand(relay.toString(), services.paths.isWindows, services.worker.setupOutput)
                OutlinedButton(onClick = { copied = false; setupProblem = launchRelaySetup(command) }) { Text(strings["settings.setup"]) }
                // No terminal to open it in: say why and hand over the command instead of failing silently.
                setupProblem?.let { problem ->
                    StatusText(strings.format("settings.setupFailed", problem), UsageHealth.CRITICAL)
                    val line = relaySetupLine(relay.toString(), services.worker.setupOutput)
                    SelectionContainer { Text(line, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)) }
                    TextButton(onClick = { copied = copyToClipboard(line) }) {
                        Text(strings[if (copied) "settings.copied" else "settings.copyCommand"])
                    }
                }
            }
        }
        SettingsGroup(strings["settings.groupApp"]) {
            services.autostart?.let { autostart ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(strings["settings.autostart"], Modifier.weight(1f))
                    Switch(checked = autostartOn, onCheckedChange = { on ->
                        if (on) autostart.enable() else autostart.disable()
                        autostartOn = autostart.isEnabled()
                    })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(strings["settings.updates"])
                    Text(strings["settings.updatesNote"], style = MaterialTheme.typography.bodySmall,
                         color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = updatesOn, onCheckedChange = { on ->
                    services.updates.enabled = on
                    updatesOn = on
                    onUpdatesChanged()
                })
            }
        }
    }

    pending?.let { provider ->
        DialogWindow(onCloseRequest = { pending = null },
                     title = strings[if (provider == DirectProvider.CLAUDE) "notice.claude.title" else "notice.codex.title"],
                     state = rememberDialogState(size = DpSize(480.dp, 380.dp))) {
            AppTheme {
                Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                    Text(strings[if (provider == DirectProvider.CLAUDE) "notice.claude" else "notice.codex"],
                         modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { pending = null }) { Text(strings["notice.cancel"]) }
                        Button(onClick = {
                            services.consent.grant(provider)
                            pending = null
                            version++
                            onChanged()
                        }) { Text(strings["notice.accept"]) }
                    }
                }
            }
        }
    }
}

/// `usage-relay setup` in a visible console, so the user sees what it installs. Never schedules (the tray publishes)
/// and keeps the folder chosen before, when there is one.
fun relaySetupCommand(relay: String, windows: Boolean, output: java.nio.file.Path?): List<String> {
    val setup = relaySetupArgs(relay, output)
    return if (windows) listOf("cmd", "/c", "start", "\"AI·mana setup\"", "cmd", "/k") + setup
           else listOf("x-terminal-emulator", "-e") + setup
}

private fun relaySetupArgs(relay: String, output: java.nio.file.Path?) =
    listOf(relay, "setup", "--no-schedule") + (output?.let { listOf("--output", it.toString()) } ?: emptyList())

/// The same setup as one line to paste in any terminal; arguments with spaces go in double quotes.
fun relaySetupLine(relay: String, output: java.nio.file.Path?): String =
    relaySetupArgs(relay, output).joinToString(" ") { if (it.any(Char::isWhitespace)) "\"$it\"" else it }

/// Starts the setup console; returns why it could not (no such terminal, e.g. `x-terminal-emulator` off Debian), or null.
internal fun launchRelaySetup(command: List<String>, start: (List<String>) -> Unit = { ProcessBuilder(it).start() }): String? =
    runCatching { start(command) }.exceptionOrNull()?.let { it.message ?: it.toString() }

private val IntervalChoices = listOf(1, 2, 5, 10, 15, 30, 60)

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Column(Modifier.fillMaxWidth().panelCard(), verticalArrangement = Arrangement.spacedBy(Space.s)) { content() }
    }
}

private fun copyToClipboard(text: String): Boolean = runCatching {
    java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
}.isSuccess

/// The release page in the default browser; `xdg-open` where AWT has no browser support (some Linux desktops).
private fun openInBrowser(url: String) {
    val desktop = runCatching { java.awt.Desktop.getDesktop() }.getOrNull()
    if (desktop?.isSupported(java.awt.Desktop.Action.BROWSE) == true) runCatching { desktop.browse(java.net.URI(url)) }
    else runCatching { ProcessBuilder("xdg-open", url).start() }
}
