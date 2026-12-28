package com.henrrygarcia.aimana

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.henrrygarcia.aimana.core.*
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@Composable internal fun DetailScreen(state: AppState, id: String, back: () -> Unit) {
    BackHandler(onBack = back)
    val usage = state.relay?.provider(id)?.first
    val now = rememberNow(state)
    val locale = LocalLocale.current.platformLocale
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = CardPadding, vertical = Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.l)) {
        IconButton(onClick = back, modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = MaterialTheme.colorScheme.onSurface)
        }
        if (usage == null) EmptyStateCard(stringResource(R.string.no_reading_title), stringResource(R.string.no_reading))
        else DetailContent(state, id, usage, now, locale)
        Spacer(Modifier.height(Space.m))
    }
}

@Composable private fun DetailContent(state: AppState, id: String, usage: UsageInfo, now: Instant, locale: Locale) {
    val primary = usage.primary
    SoftCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProviderBadge(id, 32)
            Spacer(Modifier.width(10.dp))
            Text(usage.providerName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            usage.plan?.let { PlanPill(planName(it)) }
        }
        if (primary != null) {
            // The window above the screen's one big figure, "used" beside it: no "·" joining them.
            Column {
                Caption(windowTitle(primary))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    Text(UsageFormat.percent(state.mode.percent(primary), locale), style = MaterialTheme.typography.displayLarge,
                        modifier = Modifier.alignByBaseline())
                    Caption(usedWord(state.mode), Modifier.alignByBaseline())
                }
            }
            StatusBlock(primary, usage.lastUpdated, now)
        }
        UpdatedLine(usage, now)
        Caption(stringResource(ProviderPresentation.sourceText(id)))
    }
    val zone = if (state.demo) DemoData.demoZone else ZoneId.systemDefault()
    val budgets = usage.windows.mapNotNull { window ->
        DailyBudget.from(window, usage.history, usage.providerID, now, zone)?.let { window to it }
    }
    if (budgets.isNotEmpty()) {
        SectionTitle(stringResource(R.string.daily_budget_title))
        SoftCard(Modifier.fillMaxWidth()) {
            budgets.forEachIndexed { index, (window, budget) ->
                if (index > 0) HorizontalDivider()
                Text(windowTitle(window), style = MaterialTheme.typography.bodyMedium)
                Text(budgetHeadline(budget, locale), style = MaterialTheme.typography.headlineMedium,
                    color = if (isDarkTheme()) BrandColors.full(id, true) else BrandColors.text(id, false))
                Caption(budgetCaption(budget, now))
                budget.todayFraction?.let { fraction ->
                    LinearProgressIndicator(progress = { fraction.coerceIn(0.0, 1.0).toFloat() }, Modifier.fillMaxWidth(),
                        color = BrandColors.lane(id, window.kind, isDarkTheme()))
                    budget.todayBudgetPercent?.let { budgetPct ->
                        Caption(stringResource(R.string.budget_today, UsageFormat.percent(budget.usedToday ?: 0.0, locale),
                            UsageFormat.percent(budgetPct, locale)))
                    }
                }
            }
            Caption(stringResource(R.string.budget_explanation))
        }
    }
    SectionTitle(stringResource(R.string.burndown))
    for (window in usage.windows.filter { it.kind == "session" || it.kind == "weekly" }) {
        val curve = Burndown.from(usage.providerID, window, usage.history, state.mode, usage.lastUpdated)
        SoftCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(windowTitle(window), style = MaterialTheme.typography.bodyMedium)
                Text("${UsageFormat.percent(state.mode.percent(window), locale)} ${usedWord(state.mode)}",
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (curve != null && curve.actual.isNotEmpty()) BurndownChart(curve, window, usage.providerID, locale, now, state)
            else Text(stringResource(R.string.no_history), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SectionTitle(stringResource(R.string.windows))
    SoftCard(Modifier.fillMaxWidth()) {
        usage.windows.forEachIndexed { index, window ->
            if (index > 0) HorizontalDivider()
            WindowRow(window, usage.providerName, usage.lastUpdated, state.mode, now, locale)
        }
        usage.details.forEach { detail ->
            HorizontalDivider()
            val (label, value) = detailParts(detail, locale)
            DetailRow(label, value)
        }
    }
    SectionTitle(stringResource(R.string.history))
    SoftCard(Modifier.fillMaxWidth()) {
        val start = now.minusSeconds(7 * 86400L)
        val points = usage.history.filter { it.providerID == usage.providerID && it.kind == "weekly" }
            .flatMap { it.points }.filter { it.t.isAfter(start) && !it.t.isAfter(now) }.sortedBy { it.t }
        if (points.size >= 2) HistoryChart(points, usage.providerID)
        else Text(stringResource(R.string.no_history), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    usage.cost?.let { report ->
        SectionTitle(stringResource(R.string.estimated_cost))
        CostReportCard(report, locale, now)
    }
}

@Composable internal fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = Space.xs))
}

@Composable private fun YAxis(height: androidx.compose.ui.unit.Dp, color: Color) {
    Column(Modifier.width(38.dp).height(height), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
        Caption(stringResource(R.string.axis_100), color = color)
        Caption(stringResource(R.string.axis_50), color = color)
        Caption(stringResource(R.string.axis_0), color = color)
    }
}

@Composable private fun BurndownChart(curve: Burndown, window: UsageWindow, providerID: String, locale: Locale, now: Instant,
                                      state: AppState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val axis = MaterialTheme.colorScheme.onSurface.copy(alpha = .13f)
    val dark = isDarkTheme()
    // Actual use in the brand tone; the projection in its lighter tone, dashed, so the two never read as different AIs.
    val actualColor = BrandColors.full(providerID, dark)
    val projectionColor = BrandColors.light(providerID, dark)
    val reset = stringResource(R.string.reset_in, countdownText(curve.end, now))
    // TalkBack gets the values, not just the title (as iOS).
    val description = listOf(stringResource(R.string.burndown), windowTitle(window),
        "${UsageFormat.percent(state.mode.percent(window), locale)} ${usedWord(state.mode)}", reset).joinToString(", ")
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            YAxis(154.dp, muted)
            Spacer(Modifier.width(6.dp))
            Canvas(Modifier.weight(1f).height(154.dp).semantics { contentDescription = description }) {
                fun y(value: Double) = size.height * (1f - value.coerceIn(0.0, 100.0).toFloat() / 100f)
                listOf(0.0, 50.0, 100.0).forEach { val yy = y(it); drawLine(axis, Offset(0f, yy), Offset(size.width, yy), 1.dp.toPx()) }
                val span = (curve.end.epochSecond - curve.start.epochSecond).coerceAtLeast(1)
                fun xy(p: ChartPoint) =
                    Offset(((p.time.epochSecond - curve.start.epochSecond).toFloat() / span).coerceIn(0f, 1f) * size.width, y(p.percent))
                fun path(points: List<ChartPoint>) = Path().apply {
                    points.forEachIndexed { i, p -> val at = xy(p); if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y) }
                }
                if (curve.guide.size >= 2) drawPath(path(curve.guide), muted.copy(alpha = .48f),
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))))
                if (curve.actual.size >= 2) drawPath(path(curve.actual), actualColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                if (curve.projection.size >= 2) drawPath(path(curve.projection), projectionColor, style = Stroke(2.dp.toPx(),
                    cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))))
                curve.current?.let { p ->
                    val at = xy(p)
                    drawLine(muted.copy(alpha = .6f), Offset(at.x, 0f), Offset(at.x, size.height), 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
                    drawCircle(actualColor, 4.dp.toPx(), at)
                }
            }
        }
        val mid = curve.start.plusSeconds((curve.end.epochSecond - curve.start.epochSecond) / 2)
        Row(Modifier.fillMaxWidth().padding(start = 44.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Caption(axisTime(curve.start, window, locale)); Caption(axisTime(mid, window, locale)); Caption(axisTime(curve.end, window, locale))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.xs),
            modifier = Modifier.padding(top = Space.xs)) {
            LegendEntry(stringResource(R.string.actual)) { LegendDot(actualColor) }
            LegendEntry(stringResource(R.string.even_pace)) { LegendLine(muted.copy(alpha = .55f), dotted = true) }
            LegendEntry(stringResource(R.string.projection)) { LegendLine(projectionColor, dotted = false) }
        }
        Caption(reset)
    }
}

@Composable private fun HistoryChart(points: List<HistoryPoint>, providerID: String) {
    val lineColor = BrandColors.full(providerID, isDarkTheme())
    val locale = LocalLocale.current.platformLocale
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = .13f)
    val first = points.first(); val last = points.last()
    val description = listOf(stringResource(R.string.history), stringResource(R.string.history_range),
        "${UsageFormat.percent(first.used, locale)} → ${UsageFormat.percent(last.used, locale)}").joinToString(", ")
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            YAxis(142.dp, muted)
            Spacer(Modifier.width(6.dp))
            Canvas(Modifier.weight(1f).height(142.dp).semantics { contentDescription = description }) {
                listOf(0.0, 50.0, 100.0).forEach { v ->
                    val y = size.height * (1f - v.toFloat() / 100f); drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                val start = first.t.epochSecond; val span = (last.t.epochSecond - start).coerceAtLeast(1)
                fun at(p: HistoryPoint) = Offset((p.t.epochSecond - start).toFloat() / span * size.width,
                    (1f - p.used.coerceIn(0.0, 100.0).toFloat() / 100f) * size.height)
                val path = Path(); points.forEachIndexed { i, p -> val o = at(p); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
                drawPath(path, lineColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
                points.forEachIndexed { i, p -> if (i % (points.size / 8).coerceAtLeast(1) == 0) drawCircle(lineColor, 2.7.dp.toPx(), at(p)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 44.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Caption(dateLabel(first.t, locale)); Caption(dateLabel(midPoint(first.t, last.t), locale)); Caption(dateLabel(last.t, locale))
        }
        Caption(stringResource(R.string.history_range))
    }
}

/** A legend swatch and its word, kept together when the legend wraps. */
@Composable private fun LegendEntry(label: String, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { swatch(); Caption(label) }
}

@Composable internal fun LegendDot(color: Color) { Box(Modifier.size(8.dp).clip(CircleShape).background(color)) }
@Composable internal fun LegendLine(color: Color, dotted: Boolean) {
    Canvas(Modifier.width(16.dp).height(8.dp)) {
        val dash = if (dotted) floatArrayOf(2.dp.toPx(), 3.dp.toPx()) else floatArrayOf(4.dp.toPx(), 3.dp.toPx())
        drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(dash))
    }
}
