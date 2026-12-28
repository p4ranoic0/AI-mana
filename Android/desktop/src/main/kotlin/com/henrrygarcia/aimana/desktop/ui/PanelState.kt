package com.henrrygarcia.aimana.desktop.ui

import com.henrrygarcia.aimana.core.DailyBudget
import com.henrrygarcia.aimana.core.DisplayMode
import com.henrrygarcia.aimana.core.OverviewSummary
import com.henrrygarcia.aimana.core.ProviderState
import com.henrrygarcia.aimana.core.StaleReason
import com.henrrygarcia.aimana.core.UsageHealth
import com.henrrygarcia.aimana.core.staleReason
import com.henrrygarcia.aimana.core.providers.UsageError
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

/// `kind` and `remainingPercent` drive the brand tone and the health bar; `usedPercent` is the bar's fill.
/// `description` is what a screen reader says for the lane's bar (spec 4.8).
data class LaneRow(val title: String, val percent: String, val reset: String?, val kind: String = "session",
                   val usedPercent: Double = 0.0, val remainingPercent: Double = 100.0, val description: String = "")

/// One provider in the panel. `headline` is null when there is no reading: the panel never shows 0 % for missing data.
data class PanelRow(val providerID: String, val name: String, val headline: String?, val lanes: List<LaneRow>, val message: String?,
                    val details: List<String> = emptyList(), val cost: String? = null, val asOf: String? = null) {
    /// Red when the card has nothing else to show, amber when the last reading stays on screen beside the message.
    val messageHealth: UsageHealth
        get() = if (headline == null && details.isEmpty()) UsageHealth.CRITICAL else UsageHealth.WARNING
}

fun panelRows(states: List<ProviderState>, strings: Strings, now: Instant, zone: ZoneId = ZoneId.systemDefault()): List<PanelRow> =
    states.map { state ->
        val name = if (state.providerID == "claude") "Claude Code" else "OpenAI Codex"
        val current = state.usage?.windows.orEmpty().filter { !it.isOutdated(now) }
        val time = clock(strings, zone)
        val lanes = current.map { window ->
            val title = laneTitle(window.kind, strings)
            val percent = "${window.displayUsedPercent.roundToInt()}%"
            val reset = window.resetsAt?.let { time.format(it) }
            LaneRow(title, percent, reset, window.kind, window.displayUsedPercent, window.remainingPercent,
                    laneDescription(name, title, percent, reset, strings))
        }
        val headline = current.maxByOrNull { it.displayUsedPercent }?.let { "${it.displayUsedPercent.roundToInt()}%" }
        val error = state.error?.let { errorText(it, state.providerID, strings, time) }
        val details = state.usage?.details.orEmpty().mapNotNull { detailText(it, strings) }
        val cost = state.usage?.cost?.total(7, java.time.LocalDate.now(zone))?.takeIf { it.usd > 0 }
            ?.let { strings.format("panel.cost7", money(it.usd, "USD", strings)) }
        val stale = state.usage?.let { usage ->
            when (staleReason(usage, now)) {
                StaleReason.PUBLISHER_SILENT -> strings.format("stale.publisher", elapsed(usage.relayPublishedAt!!, now))
                StaleReason.NO_RECENT_USE -> strings["stale.noRecentUse"]
                null -> null
            }
        }
        val message = when {
            state.isFallback && error != null -> strings.format("panel.fallback", error)
            error != null -> error
            stale != null -> stale
            headline == null && details.isEmpty() -> strings["panel.noData"]
            else -> null
        }
        PanelRow(state.providerID, name, headline, lanes, message, details, cost,
                 state.usage?.let { strings.format("panel.asOf", age(it.lastUpdated, now, zone, strings)) })
    }

/// "45m", "3h", "2d": how long ago.
private fun elapsed(since: Instant, now: Instant): String {
    val seconds = (now.epochSecond - since.epochSecond).coerceAtLeast(0)
    return when { seconds < 3600 -> "${seconds / 60}m"; seconds < 86_400 -> "${seconds / 3600}h"; else -> "${seconds / 86_400}d" }
}

/// A time of day in the UI language's own format (15:30, 3:30 PM).
internal fun clock(strings: Strings, zone: ZoneId = ZoneId.systemDefault()): DateTimeFormatter =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(strings.locale).withZone(zone)

/// When the reading was taken: the time today, otherwise the date too.
private fun age(at: Instant, now: Instant, zone: ZoneId, strings: Strings): String {
    val sameDay = at.atZone(zone).toLocalDate() == now.atZone(zone).toLocalDate()
    val format = if (sameDay) clock(strings, zone)
                 else DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(strings.locale).withZone(zone)
    return format.format(at)
}

/// "Claude Code, 5-hour, 18% used, resets at 16:15".
private fun laneDescription(name: String, title: String, percent: String, reset: String?, strings: Strings): String =
    listOfNotNull(name, title, "$percent ${strings["panel.used"]}",
                  reset?.let { strings.format("panel.resets", it).replaceFirstChar { c -> c.lowercase(strings.locale) } })
        .joinToString(", ")

/// One brand capsule of the hero: "Claude 5-hour 18%".
data class HeroCapsule(val providerID: String, val kind: String, val provider: String, val window: String, val percent: String)
/// A ring of the compact hero; `fraction` is 0…1 of the window used.
data class HeroRing(val providerID: String, val kind: String, val fraction: Float)

/// The hero card's content ("Highest use now"), from the same `OverviewSummary` the phones use.
data class HeroText(val title: String, val percent: String, val featured: String, val reset: String?, val budget: String?,
                    val rings: List<HeroRing>, val capsules: List<HeroCapsule>, val description: String)

/// Under 140 dp only two rings fit legibly (spec 8.6): the highlighted lane and the first other one, in lane order.
internal const val COMPACT_RING_LIMIT = 2

fun panelHero(states: List<ProviderState>, strings: Strings, now: Instant, zone: ZoneId = ZoneId.systemDefault()): HeroText? {
    // Lanes whose reset already passed would show a percentage that is no longer true, as in the cards.
    val usages = states.mapNotNull { state -> state.usage?.let { it.copy(windows = it.windows.filter { w -> !w.isOutdated(now) }) } }
    val summary = OverviewSummary.from(usages, DisplayMode.USED) ?: return null
    val top = summary.highlighted
    fun short(id: String) = if (id == "claude") "Claude" else "Codex"
    fun pct(value: Double) = "${value.roundToInt()}%"
    val shown = (listOf(top) + summary.lanes.filter { it != top }).take(COMPACT_RING_LIMIT).toSet()
    val rings = summary.lanes.filter { it in shown }.map {
        HeroRing(it.providerID, it.window.kind, (it.displayPercent / 100).coerceIn(0.0, 1.0).toFloat())
    }
    val capsules = summary.lanes.map { HeroCapsule(it.providerID, it.window.kind, short(it.providerID), laneTitle(it.window.kind, strings), pct(it.displayPercent)) }
    val featured = "${short(top.providerID)} ${laneTitle(top.window.kind, strings)}"
    val reset = top.window.resetsAt?.let { strings.format("panel.resets", clock(strings, zone).format(it)) }
    val budget = DailyBudget.from(top.window, now = now, zone = zone)?.takeIf { it.status == DailyBudget.Status.SPREAD }
        ?.let { strings.format("hero.budget", pct(it.perDayPercent)) }
    val title = strings["hero.highest"]
    val description = "$title: $featured, ${pct(top.displayPercent)} ${strings["panel.used"]}. " +
        capsules.joinToString(", ") { "${it.provider} ${it.window} ${it.percent}" }
    return HeroText(title, pct(top.displayPercent), featured, reset, budget, rings, capsules, description)
}

private fun money(amount: Double, currency: String?, strings: Strings): String =
    java.text.NumberFormat.getCurrencyInstance(strings.locale).apply {
        runCatching { this.currency = java.util.Currency.getInstance(currency ?: "USD") }
    }.format(amount)

/// Credits and paid usage that come with the quota (same kinds as the Apple app).
private fun detailText(detail: com.henrrygarcia.aimana.core.UsageDetail, strings: Strings): String? = when (detail.kind) {
    "cloudCredits" -> detail.limit?.let { strings.format("detail.cloudCredits", money(detail.remaining, detail.currency, strings), money(it, detail.currency, strings)) }
    "extraUsage" -> detail.used?.let { used ->
        detail.limit?.let { strings.format("detail.extraUsage", money(used, detail.currency, strings), money(it, detail.currency, strings)) }
            ?: strings.format("detail.extraUsageNoCap", money(used, detail.currency, strings))
    }
    "creditBalance" -> strings.format("detail.creditBalance", money(detail.remaining, detail.currency, strings))
    "resetCredits" -> strings.format("detail.resetCredits", detail.remaining.toInt())
    else -> null
}

internal fun laneTitle(kind: String, strings: Strings): String = when {
    kind == "session" -> strings["lane.session"]
    kind == "weekly" -> strings["lane.weekly"]
    kind.startsWith("model-session:") -> "${strings["lane.session"]} · ${kind.removePrefix("model-session:")}"
    kind.startsWith("model:") -> "${strings["lane.weekly"]} · ${kind.removePrefix("model:")}"
    else -> kind
}

private fun errorText(error: UsageError, providerID: String, strings: Strings, time: DateTimeFormatter): String = when (error) {
    UsageError.Unauthenticated -> strings[if (providerID == "claude") "error.unauthenticated.claude" else "error.unauthenticated.codex"]
    is UsageError.RateLimited -> error.until?.let { strings.format("error.rateLimited", time.format(it)) } ?: strings["error.rateLimitedNow"]
    UsageError.Decoding -> strings["error.decoding"]
    UsageError.Network -> strings["error.network"]
    is UsageError.Server -> strings.format("error.server", error.status)
    UsageError.RelayUnavailable -> strings["error.relayUnavailable"]
    UsageError.UnsupportedCredentialStore -> strings["error.keyring"]
}
