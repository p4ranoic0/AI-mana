package com.henrrygarcia.aimana

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.henrrygarcia.aimana.core.*
import com.henrrygarcia.aimana.core.DisplayMode as UsageDisplayMode
import java.time.Instant
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

internal fun statusIcon(status: QuotaStatus) = when (status) {
    QuotaStatus.FAST, QuotaStatus.LOW, QuotaStatus.CRITICAL, QuotaStatus.DEPLETED -> Icons.Filled.Warning
    QuotaStatus.STALE -> Icons.Filled.Info
    else -> Icons.Filled.CheckCircle
}

/** The quota status as a chip: icon + word in the status colour, on a faint fill of that colour. */
@Composable internal fun StatusChip(status: QuotaStatus, label: String) {
    val color = statusInk(status)
    val tint = color.copy(alpha = if (isDarkTheme()) .15f else .12f)
    Row(Modifier.clip(CircleShape).background(tint).padding(horizontal = 10.dp, vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        Icon(statusIcon(status), null, tint = color, modifier = Modifier.size(16.dp))
        Text(label, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

/** Home, Costs and Settings. Refreshing is pull-to-refresh and the button in Home's header, not a tab. */
@Composable
internal fun AppBottomBar(route: String?, navigate: (String) -> Unit) {
    val selectedHome = route == "home" || route?.startsWith("detail/") == true
    Surface(
        // Edge to edge: the bar sits above the system navigation bar, not under it.
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.m, vertical = Space.s),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        shadowElevation = 0.dp
    ) {
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = Space.s).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically) {
            BottomItem(stringResource(R.string.home_tab), AppIcon.GRID, selectedHome, Modifier.weight(1f)) { navigate("home") }
            BottomItem(stringResource(R.string.costs_tab), AppIcon.CHART, route == "costs", Modifier.weight(1f)) { navigate("costs") }
            BottomItem(stringResource(R.string.settings_tab), AppIcon.GEAR, route == "settings", Modifier.weight(1f)) {
                navigate("settings")
            }
        }
    }
}

/** Tab icons, 24 dp with a 2 dp outline and no fill: material-icons-core has no grid, bar chart or gear. */
internal enum class AppIcon(vectorBuilder: () -> ImageVector) {
    GRID({ outlineIcon("grid") {
        for ((x, y) in listOf(3f to 3f, 14f to 3f, 3f to 14f, 14f to 14f)) {
            moveTo(x + 1.5f, y); horizontalLineToRelative(4f); arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, 1.5f)
            verticalLineToRelative(4f); arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, 1.5f); horizontalLineToRelative(-4f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f); verticalLineToRelative(-4f)
            arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f); close()
        }
    } }),
    CHART({ outlineIcon("chart") {
        moveTo(6f, 20f); verticalLineTo(13f)
        moveTo(12f, 20f); verticalLineTo(4f)
        moveTo(18f, 20f); verticalLineTo(9f)
    } }),
    GEAR({ outlineIcon("gear") {
        // Eight teeth around the hub, as before, on the 24-unit grid.
        for (index in 0..32) {
            val angle = -Math.PI / 2 + index * Math.PI / 16
            val radius = if (index % 4 == 1 || index % 4 == 2) 10f else 7.5f
            val x = 12f + radius * cos(angle).toFloat()
            val y = 12f + radius * sin(angle).toFloat()
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
        moveTo(15f, 12f); arcToRelative(3f, 3f, 0f, true, true, -6f, 0f); arcToRelative(3f, 3f, 0f, true, true, 6f, 0f); close()
    } });

    val vector: ImageVector by lazy(vectorBuilder)
}

private fun outlineIcon(name: String, pathBuilder: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
        fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = pathBuilder
    ).build()

@Composable internal fun BottomItem(label: String, icon: AppIcon, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(CircleShape).selectable(selected = selected, role = Role.Tab, onClick = onClick).padding(vertical = Space.s),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        val ink = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        Icon(icon.vector, null, tint = ink, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/**
 * Brand tint behind the provider's mark, composited on the neutral card. Lighter than iOS's 30 % so the mark,
 * in the theme's text colour, stays at 4.5:1 on every brand (BrandColors.text only reads on the old brand cards).
 */
internal const val BADGE_TINT = .24f

/** The provider's mark on its brand tint over the neutral card. */
@Composable internal fun ProviderBadge(id: String, size: Int = 38) {
    val dark = isDarkTheme()
    Box(Modifier.size(size.dp).clip(CircleShape).background(BrandColors.full(id, dark).copy(alpha = BADGE_TINT)),
        contentAlignment = Alignment.Center) {
        Text(when (id) { "claude" -> "✦"; "codex" -> "</>"; else -> apiName(id).take(1) },
            style = if (id == "claude") MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** The plan name ("Max", "Plus") as a quiet neutral pill. */
@Composable internal fun PlanPill(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
            .padding(horizontal = 10.dp, vertical = 6.dp))
}

/** In light mode card and canvas are both cream: a hairline keeps the card's edge. Dark cards stand out on their own. */
@Composable internal fun cardBorder(): BorderStroke? =
    if (isDarkTheme()) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

/** The one card: neutral surface, radius 22, no shadow. Clickable only when it leads somewhere. */
@Composable internal fun SoftCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onClickLabel: String? = null,
                                  content: @Composable ColumnScope.() -> Unit) {
    // The clip comes before clickable so the ripple follows the card's corners.
    val clickable = if (onClick == null) Modifier
        else Modifier.clip(CardShape).clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
    Surface(modifier.then(clickable), shape = CardShape, color = MaterialTheme.colorScheme.surface, border = cardBorder()) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(Space.m), content = content)
    }
}

/** Title, explanation and an optional action: every empty or missing state uses it. */
@Composable internal fun EmptyStateCard(title: String, body: String, action: (@Composable () -> Unit)? = null) {
    SoftCard(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action?.invoke()
    }
}

@Composable internal fun BrandHeader(refreshing: Boolean, refresh: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row {
                // The wordmark is a logo, not text: it keeps its 34 sp at every size (spec 3.1).
                Text(stringResource(R.string.brand_ai), color = ContrastPalette.coral, fontWeight = FontWeight.Black,
                    fontSize = 34.sp, lineHeight = 38.sp)
                Text(stringResource(R.string.brand_mana), color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 38.sp)
            }
            Text(stringResource(R.string.tagline), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RefreshButton(refreshing, refresh)
    }
}

@Composable private fun RefreshButton(refreshing: Boolean, refresh: () -> Unit) {
    val description = stringResource(R.string.refresh_label)
    IconButton(onClick = refresh, enabled = !refreshing, modifier = Modifier.semantics { contentDescription = description }) {
        if (refreshing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else Icon(Icons.Filled.Refresh, null, tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable internal fun ModeToggle(state: AppState, change: (UsageDisplayMode) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
        .padding(3.dp).selectableGroup()) {
        ToggleItem(stringResource(R.string.used_title), state.mode == UsageDisplayMode.USED, Modifier.weight(1f)) {
            change(UsageDisplayMode.USED)
        }
        ToggleItem(stringResource(R.string.remaining_title), state.mode == UsageDisplayMode.REMAINING, Modifier.weight(1f)) {
            change(UsageDisplayMode.REMAINING)
        }
    }
}

@Composable internal fun ToggleItem(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
        .selectable(selected = selected, role = Role.Tab, onClick = onClick).padding(vertical = 10.dp),
        contentAlignment = Alignment.Center) {
        Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable internal fun usedWord(mode: UsageDisplayMode) =
    stringResource(if (mode == UsageDisplayMode.USED) R.string.used else R.string.remaining)

/**
 * The health meter: green while there is quota, orange under 20 % left, red under 10 % (same as iOS UsageBar).
 * TalkBack reads it as a progress bar with provider, window, percent and reset.
 */
@Composable internal fun HealthBar(window: UsageWindow, mode: UsageDisplayMode, providerName: String, now: Instant,
                                   locale: Locale, height: Dp = 8.dp) {
    val value = mode.percent(window).coerceIn(0.0, 100.0).toFloat()
    val color = healthColor(UsageHealth.of(window.remainingPercent), isDarkTheme())
    val label = "$providerName, ${windowTitle(window)}"
    val reset = window.resetsAt?.let { stringResource(R.string.reset_in, countdownText(it, now)) }
    val state = listOfNotNull("${UsageFormat.percent(value.toDouble(), locale)} ${usedWord(mode)}", reset).joinToString(", ")
    BoxWithConstraints(Modifier.fillMaxWidth().height(height).clip(CircleShape)
        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .07f))
        .clearAndSetSemantics {
            contentDescription = label
            stateDescription = state
            progressBarRangeInfo = ProgressBarRangeInfo(value / 100f, 0f..1f)
        }) {
        Box(Modifier.width(maxWidth * value / 100f).fillMaxHeight().background(color))
    }
}

internal fun healthColor(health: UsageHealth, dark: Boolean) = health.barColor(dark).compose()

/** The status chip, then the pace on its own line (spec 3.4: no "·" joining them). */
@Composable internal fun StatusBlock(window: UsageWindow, updated: Instant, now: Instant) {
    val state = quotaStatus(window, updated, now)
    val pace = if (state == QuotaStatus.FAST || state == QuotaStatus.ON_PACE) UsagePace.from(window, now) else null
    val label = when (state) {
        QuotaStatus.FAST -> stringResource(R.string.fast_pace)
        QuotaStatus.ON_PACE -> stringResource(R.string.on_pace)
        QuotaStatus.LOW -> stringResource(R.string.status_low)
        QuotaStatus.CRITICAL -> stringResource(R.string.status_critical)
        QuotaStatus.DEPLETED -> stringResource(R.string.status_depleted)
        QuotaStatus.STALE -> stringResource(R.string.status_stale)
        QuotaStatus.AVAILABLE -> stringResource(R.string.status_available)
    }
    StatusChip(state, label)
    val line = when (state) {
        QuotaStatus.FAST -> pace?.exhaustsAt?.let {
            stringResource(R.string.pace_fast, countdownText(it, now)) + stringResource(R.string.before_reset)
        }
        QuotaStatus.ON_PACE -> stringResource(R.string.pace_on, pace?.projectedUsedAtReset?.toInt() ?: 0)
        else -> null
    }
    line?.let { Caption(it) }
}

@Composable internal fun Caption(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, modifier, style = MaterialTheme.typography.labelMedium, color = color)

@Composable internal fun WindowRow(window: UsageWindow, providerName: String, updated: Instant, mode: UsageDisplayMode,
                                   now: Instant, locale: Locale, compact: Boolean = false) {
    val status = quotaStatus(window, updated, now)
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) Space.xs else Space.s), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(windowTitle(window), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text("${UsageFormat.percent(mode.percent(window), locale)} ${usedWord(mode)}",
                style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
        HealthBar(window, mode, providerName, now, locale, height = 6.dp)
        if (status == QuotaStatus.STALE) Caption(stringResource(R.string.status_stale))
        else if (window.resetsAt != null) Caption(stringResource(R.string.reset_in, countdownText(window.resetsAt, now)))
        if (window.kind == "weekly") {
            DailyBudget.from(window, now = now)?.takeIf { it.status == DailyBudget.Status.SPREAD }?.let {
                Caption(stringResource(R.string.daily_budget_compact, UsageFormat.percent(it.perDayPercent, locale)))
            }
        }
    }
}

/** A balance or spend: label and amount as two pieces; `big` makes the amount the card's figure. */
@Composable internal fun DetailRow(label: String, value: String, big: Boolean = false) {
    if (big) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Caption(label)
            Text(value, style = MaterialTheme.typography.headlineLarge)
        }
    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Neutral block in the shape of the text or figure it stands for, while the first reading loads. */
@Composable internal fun SkeletonBlock(width: Dp?, height: Dp, shape: Shape = InnerShape) {
    val base = if (width == null) Modifier.fillMaxWidth() else Modifier.width(width)
    Box(base.height(height).clip(shape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = .07f)))
}

/** The card of a provider that failed to read: its name and the reason, with the file picker when that is the cure. */
/** What an error card's button can do: open the relay picker, refresh, or open Settings to sign in or replace a key. */
internal class ErrorActions(val chooseRelay: () -> Unit, val retry: () -> Unit, val openSettings: () -> Unit)

/** No reading at all, so the error is red (critical); a note beside the last reading is amber instead (FallbackNote). */
@Composable internal fun ErrorCard(id: String, name: String, error: String, actions: ErrorActions) {
    val action = ProviderPresentation.errorAction(id, error)
    SoftCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProviderBadge(id)
            Text(name, style = MaterialTheme.typography.titleLarge)
        }
        Text(stringResource(ProviderPresentation.errorText(error)), color = statusInk(QuotaStatus.CRITICAL))
        TextButton(onClick = when (action) {
            ErrorAction.CHOOSE_RELAY -> actions.chooseRelay
            ErrorAction.RETRY -> actions.retry
            ErrorAction.SIGN_IN, ErrorAction.REPLACE_KEY -> actions.openSettings
        }) { Text(stringResource(ProviderPresentation.actionText(action))) }
    }
}

/** A fallback note inside its card: this reading came from the relay because direct access failed. */
@Composable internal fun FallbackNote(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // Amber (warning): the last reading stays on screen; red is only for an error card with no data (M-4).
        Icon(Icons.Filled.Warning, null, tint = statusInk(QuotaStatus.LOW), modifier = Modifier.size(14.dp))
        Caption(text, color = statusInk(QuotaStatus.LOW))
    }
}

/**
 * The clock the screens count down against. Demo: the fixed reference time, so captures match between launches.
 * Otherwise it ticks every minute, so countdowns, "Updated" and "outdated" move while the app stays open.
 */
@Composable internal fun rememberNow(state: AppState): Instant {
    if (state.demo) return DemoData.referenceTime
    val now by produceState(Instant.now(), state.relay) {
        while (true) { value = Instant.now(); kotlinx.coroutines.delay(60_000) }
    }
    return now
}
