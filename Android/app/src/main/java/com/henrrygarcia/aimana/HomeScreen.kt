package com.henrrygarcia.aimana

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.henrrygarcia.aimana.core.*
import com.henrrygarcia.aimana.core.DisplayMode as UsageDisplayMode
import java.time.Instant
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun HomeScreen(state: AppState, choose: () -> Unit, refresh: () -> Unit,
                                      changeMode: (UsageDisplayMode) -> Unit, detail: (String) -> Unit, openSettings: () -> Unit) {
    val locale = LocalLocale.current.platformLocale
    val now = rememberNow(state)
    val relay = state.relay
    PullToRefreshBox(isRefreshing = state.loading && relay != null, onRefresh = refresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = CardPadding, vertical = Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.l)) {
            BrandHeader(refreshing = state.loading, refresh = refresh)
            state.update?.let { UpdateCard(it) }
            ModeToggle(state, changeMode)
            // Without a relay file, direct readings from this phone's own sign-ins are enough to show the dashboard.
            if (state.uri == null && !state.demo && relay == null && !state.loading) ConnectCard(choose, state.fileError)
            else if (state.fileError && relay == null) ConnectCard(choose, true)
            else if (state.loading && relay == null) HomeSkeleton()
            else if (relay == null) ConnectCard(choose, false)
            else Dashboard(state, relay, now, locale, ErrorActions(choose, refresh, openSettings), detail)
            Spacer(Modifier.height(Space.m))
        }
    }
}

@Composable private fun Dashboard(state: AppState, relay: RelayEnvelope, now: Instant, locale: Locale, actions: ErrorActions,
                                  detail: (String) -> Unit) {
    val usages = listOfNotNull(relay.provider("claude").first, relay.provider("codex").first)
    OverviewSummary.from(usages, state.mode)?.let { OverviewHero(it, now, locale) }
    for (id in listOf("claude", "codex")) {
        val note = state.notes[id]?.let { error ->
            stringResource(R.string.fallback_note, providerShortName(id, id), stringResource(ProviderPresentation.errorText(error)))
        }
        val usage = relay.provider(id).first
        if (usage != null) ProviderCard(usage, state.mode, now, locale, note) { detail(id) }
        else relay.provider(id).second?.let { error ->
            ErrorCard(id, stringResource(if (id == "claude") R.string.provider_claude else R.string.provider_codex), error, actions)
        }
    }
    // API balances (keys on this phone, or the relay's): name, lanes and balances, no detail screen.
    relay.entries.filter { it.providerID != "claude" && it.providerID != "codex" }.forEach { entry ->
        // A failing key must not hide behind the relay's balance.
        val note = state.notes[entry.providerID]?.let { error ->
            stringResource(R.string.fallback_note, apiName(entry.providerID), stringResource(ProviderPresentation.errorText(error)))
        }
        val usage = entry.usage
        if (usage != null) ProviderCard(usage, state.mode, now, locale, note, onClick = null)
        else entry.error?.let { error -> ErrorCard(entry.providerID, apiName(entry.providerID), error, actions) }
    }
}

/** First load: a hero and two provider cards made of neutral blocks of the same shape. */
@Composable private fun HomeSkeleton() {
    val description = stringResource(R.string.loading_usage)
    Column(Modifier.clearAndSetSemantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(Space.l)) {
        SoftCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                SkeletonBlock(RING_SIZE.dp, RING_SIZE.dp, CircleShape)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    SkeletonBlock(96.dp, 12.dp); SkeletonBlock(140.dp, 20.dp); SkeletonBlock(110.dp, 12.dp)
                    SkeletonBlock(null, 24.dp, CircleShape); SkeletonBlock(null, 24.dp, CircleShape)
                }
            }
        }
        repeat(2) {
            SoftCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkeletonBlock(38.dp, 38.dp, CircleShape); SkeletonBlock(140.dp, 20.dp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SkeletonBlock(100.dp, 16.dp); SkeletonBlock(80.dp, 32.dp)
                }
                SkeletonBlock(null, 8.dp, CircleShape)
                SkeletonBlock(120.dp, 24.dp, CircleShape)
                SkeletonBlock(160.dp, 12.dp)
            }
        }
    }
}

@Composable private fun ConnectCard(choose: () -> Unit, error: Boolean) {
    SoftCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.connect), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.setup_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.step_one_numbered, stringResource(R.string.step_one)))
        Text(stringResource(R.string.step_two_numbered, stringResource(R.string.step_two)))
        if (error) Text(stringResource(R.string.file_access), color = statusInk(QuotaStatus.CRITICAL))
        Button(onClick = choose) { Text(stringResource(R.string.choose_file)) }
        Caption(stringResource(R.string.connect_direct_hint))
    }
}

/** The signature card: concentric rings and one brand capsule per lane. */
@Composable private fun OverviewHero(summary: OverviewSummary, now: Instant, locale: Locale) {
    val featured = summary.highlighted
    val kindTitle = windowTitle(featured.window)
    val providerShort = providerShortName(featured.providerID, featured.providerName)
    val reset = countdownText(featured.window.resetsAt, now)
    val budget = featured.window.takeIf { it.kind == "weekly" }?.let { DailyBudget.from(it, now = now) }
    val fontScale = LocalDensity.current.fontScale
    val description = heroDescription(summary, locale)
    SoftCard(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        val ringSize = (RING_SIZE * fontScale).dp
        if (fontScale >= 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
                OverviewRings(summary, Modifier.size(ringSize).align(Alignment.CenterHorizontally), locale)
                OverviewDetails(summary, providerShort, kindTitle, reset, budget, locale)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                OverviewRings(summary, Modifier.size(ringSize), locale)
                OverviewDetails(summary, providerShort, kindTitle, reset, budget, locale, Modifier.weight(1f))
            }
        }
    }
}

/** Same wording as iOS OverviewHero: "Highest usage now: Codex Weekly, 61 %. Claude 5h, 18 % used. …". */
@Composable private fun heroDescription(summary: OverviewSummary, locale: Locale): String {
    val featured = summary.highlighted
    val word = usedWord(summary.mode)
    val head = stringResource(if (summary.mode == UsageDisplayMode.USED) R.string.mode_highest else R.string.mode_lowest)
    val lanes = summary.lanes.map { lane ->
        "${providerShortName(lane.providerID, lane.providerName)} ${windowTitle(lane.window)}, " +
            "${UsageFormat.percent(lane.displayPercent, locale)} $word"
    }
    return "$head: ${providerShortName(featured.providerID, featured.providerName)} ${windowTitle(featured.window)}, " +
        "${UsageFormat.percent(featured.displayPercent, locale)}. " + lanes.joinToString(". ")
}

@Composable private fun OverviewDetails(summary: OverviewSummary, providerShort: String, kindTitle: String,
                                         reset: String, budget: DailyBudget?, locale: Locale, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Caption(stringResource(if (summary.mode == UsageDisplayMode.USED) R.string.mode_highest else R.string.mode_lowest))
        Text(stringResource(R.string.overview_featured, providerShort, kindTitle), style = MaterialTheme.typography.titleLarge)
        Caption(stringResource(R.string.reset_in, reset))
        budget?.takeIf { it.status == DailyBudget.Status.SPREAD }?.let {
            Caption(stringResource(R.string.daily_budget_compact, UsageFormat.percent(it.perDayPercent, locale)))
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs), modifier = Modifier.padding(top = Space.xs)) {
            val dark = isDarkTheme()
            summary.lanes.forEach { lane ->
                val (fill, label) = BrandColors.capsule(lane.providerID, lane.window.kind, dark)
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(fill).padding(horizontal = 10.dp, vertical = Space.xs),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(providerShortName(lane.providerID, lane.providerName), style = MaterialTheme.typography.labelLarge,
                        color = label, maxLines = 1)
                    Spacer(Modifier.width(6.dp))
                    Text(windowCompact(lane.window), style = MaterialTheme.typography.labelMedium, color = label, maxLines = 1)
                    Spacer(Modifier.weight(1f))
                    Text(UsageFormat.percent(lane.displayPercent, locale), style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, color = label)
                }
            }
        }
    }
}

private const val RING_SIZE = 144
private const val RING_STROKE = 7f
private const val RING_GAP = 12.5f

@Composable private fun OverviewRings(summary: OverviewSummary, modifier: Modifier, locale: Locale) {
    val scale = LocalDensity.current.fontScale
    val dark = isDarkTheme()
    val lanes = summary.lanes.take(4)
    val colors = lanes.map { BrandColors.lane(it.providerID, it.window.kind, dark) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = (RING_STROKE * scale).dp.toPx()
            lanes.forEachIndexed { index, lane ->
                val inset = (index * RING_GAP * scale).dp.toPx() + sw / 2
                val diameter = size.minDimension - 2 * inset
                val color = colors[index]
                drawArc(color.copy(alpha = .20f), -90f, 360f, false, topLeft = Offset(inset, inset),
                    size = Size(diameter, diameter), style = Stroke(sw))
                drawArc(color, -90f, (360f * lane.displayPercent.coerceIn(0.0, 100.0) / 100).toFloat(), false,
                    topLeft = Offset(inset, inset), size = Size(diameter, diameter), style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
        Column(Modifier.width((54 * scale).dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(UsageFormat.percent(summary.highlighted.displayPercent, locale),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
            Text(usedWord(summary.mode), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Spec 3.4: name, window and figure on one line, bar, status chip, pace, reset; other windows below. */
@Composable private fun ProviderCard(usage: UsageInfo, mode: UsageDisplayMode, now: Instant, locale: Locale, note: String?,
                                     onClick: (() -> Unit)?) {
    val primary = usage.primary
    SoftCard(Modifier.fillMaxWidth(), onClick = onClick, onClickLabel = stringResource(R.string.open_details)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ProviderBadge(usage.providerID)
            Spacer(Modifier.width(10.dp))
            Text(usage.providerName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            usage.plan?.let { PlanPill(planName(it)) }
        }
        if (primary != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(windowTitle(primary), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).alignByBaseline())
                Text(UsageFormat.percent(mode.percent(primary), locale), style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.alignByBaseline())
                Caption(usedWord(mode), Modifier.alignByBaseline())
            }
            HealthBar(primary, mode, usage.providerName, now, locale)
            StatusBlock(primary, usage.lastUpdated, now)
            primary.resetsAt?.let { Caption(stringResource(R.string.reset_in, countdownText(it, now))) }
            usage.windows.filter { it != primary }.forEach { window ->
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
                WindowRow(window, usage.providerName, usage.lastUpdated, mode, now, locale, compact = true)
            }
            if (usage.details.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
                usage.details.forEach { val (label, value) = detailParts(it, locale); DetailRow(label, value) }
            }
        } else {
            // Prepaid balances have no lanes: the balances are the reading. One label, then each currency's amount.
            usage.details.groupBy { detailParts(it, locale).first }.forEach { (label, details) ->
                Caption(label)
                details.forEach { Text(detailParts(it, locale).second, style = MaterialTheme.typography.headlineLarge) }
            }
        }
        UpdatedLine(usage, now)
        // Says why, when it can be told, so an old number is not mistaken for something broken on this phone.
        when (staleReason(usage, now)) {
            StaleReason.PUBLISHER_SILENT -> stringResource(R.string.stale_publisher,
                relativeAge((now.epochSecond - usage.relayPublishedAt!!.epochSecond).coerceAtLeast(0)))
            StaleReason.NO_RECENT_USE -> stringResource(R.string.stale_no_recent_use)
            null -> null
        }?.let { Caption(it) }
        if (usage.providerID == "claude" || usage.providerID == "codex") Caption(stringResource(ProviderPresentation.sourceText(usage.providerID)))
        note?.let { FallbackNote(it) }
    }
}

/** "Updated 2m ago", with a neutral "Outdated" chip when the reading or a window is old. */
@Composable internal fun UpdatedLine(usage: UsageInfo, now: Instant) {
    val age = (now.epochSecond - usage.lastUpdated.epochSecond).coerceAtLeast(0)
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
        Caption(if (age < 60) stringResource(R.string.updated_just_now) else stringResource(R.string.updated, relativeAge(age)))
        if (age > 3600 || usage.windows.any { it.isOutdated(now) }) StatusChip(QuotaStatus.STALE, stringResource(R.string.status_outdated))
    }
}
