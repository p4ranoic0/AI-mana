package com.henrrygarcia.aimana

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.henrrygarcia.aimana.core.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@Composable internal fun CostsScreen(state: AppState) {
    val locale = LocalLocale.current.platformLocale
    val now = rememberNow(state)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = CardPadding, vertical = Space.l),
        verticalArrangement = Arrangement.spacedBy(Space.l)) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(stringResource(R.string.costs), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.cost_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val reports = state.relay?.costs.orEmpty()
        if (reports.isEmpty()) EmptyStateCard(stringResource(R.string.no_costs), stringResource(R.string.no_costs_hint))
        else reports.forEach { report -> CostReportCard(report, locale, now, state.relay?.provider(report.providerID)?.first?.plan) }
        Spacer(Modifier.height(Space.m))
    }
}

/** Section title on the left, its period ("30 days") on the right in caption: no "·" joining them. */
@Composable private fun PeriodTitle(title: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Caption(stringResource(R.string.thirty_days))
    }
}

@Composable internal fun CostReportCard(report: CostReport, locale: Locale, now: Instant, plan: String? = null) {
    val zone = if (now == DemoData.referenceTime) DemoData.demoZone else ZoneId.systemDefault(); val day = now.atZone(zone).toLocalDate()
    SoftCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ProviderBadge(report.providerID, 32)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(if (report.providerID == "claude") R.string.provider_claude else R.string.provider_codex),
                style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            plan?.let { PlanPill(planName(it)) }
        }
        val today = report.total(1, day); val week = report.total(7, day); val month = report.total(30, day)
        // Three figures with dividers, no tile backgrounds (no card inside the card).
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            CostFigure(stringResource(R.string.today), today, locale, Modifier.weight(1f))
            VerticalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
            CostFigure(stringResource(R.string.seven_days), week, locale, Modifier.weight(1f))
            VerticalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .08f))
            CostFigure(stringResource(R.string.thirty_days), month, locale, Modifier.weight(1f))
        }
        if (month.unpricedTokens > 0) Caption(stringResource(R.string.unpriced_tokens, UsageFormat.tokenCount(month.unpricedTokens, locale)))
        PeriodTitle(stringResource(R.string.daily_estimate))
        CostBarChart(report, now, locale)
        val models = report.models(30, day)
        if (models.isNotEmpty()) {
            PeriodTitle(stringResource(R.string.top_models))
            models.take(5).forEach { model ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(modelName(model.model), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Caption(stringResource(R.string.model_tokens, UsageFormat.tokenCount(model.tokens.total, locale)))
                    }
                    Text(model.usd?.let { UsageFormat.moneyDisplay(it, locale) } ?: stringResource(R.string.unpriced),
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Caption(stringResource(R.string.api_disclaimer))
    }
}

@Composable private fun CostFigure(title: String, total: CostTotal, locale: Locale, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Caption(title)
        Text(UsageFormat.moneyDisplay(total.usd, locale), style = MaterialTheme.typography.titleLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable private fun CostBarChart(report: CostReport, now: Instant, locale: Locale) {
    val zone = if (now == DemoData.referenceTime) DemoData.demoZone else ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    val days = report.days.associateBy { runCatching { LocalDate.parse(it.day) }.getOrNull() }
    val points = (29 downTo 0).map { today.minusDays(it.toLong()) to (days[today.minusDays(it.toLong())]?.usd ?: 0.0) }
    val max = points.maxOfOrNull { it.second }?.coerceAtLeast(.01) ?: 1.0
    val color = BrandColors.full(report.providerID, isDarkTheme())
    val description = listOf(stringResource(R.string.daily_estimate), stringResource(R.string.thirty_days),
        "${stringResource(R.string.today)} ${UsageFormat.moneyDisplay(points.last().second, locale)}").joinToString(", ")
    Canvas(Modifier.fillMaxWidth().height(112.dp).semantics { contentDescription = description }) {
        val gap = 3.dp.toPx(); val barW = (size.width - gap * 29) / 30
        points.forEachIndexed { i, p ->
            val h = (p.second / max).toFloat() * size.height * .9f
            drawRoundRect(color.copy(alpha = if (i == 29) 1f else .55f), Offset(i * (barW + gap), size.height - h), Size(barW, h),
                CornerRadius(2.dp.toPx()))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Caption(dateLabel(points.first().first.atStartOfDay(zone).toInstant(), locale))
        Caption(dateLabel(points[14].first.atStartOfDay(zone).toInstant(), locale))
        Caption(dateLabel(now, locale))
    }
}
