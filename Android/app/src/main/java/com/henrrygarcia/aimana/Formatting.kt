package com.henrrygarcia.aimana

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.henrrygarcia.aimana.core.*
import com.henrrygarcia.aimana.core.DisplayMode as UsageDisplayMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

internal fun money(value: Double, currency: String?, locale: Locale): String = runCatching {
    NumberFormat.getCurrencyInstance(locale).apply { this.currency = java.util.Currency.getInstance(currency ?: "USD"); maximumFractionDigits = 2 }
        .format(if (value.isFinite()) value else 0.0)
}.getOrElse { "${NumberFormat.getNumberInstance(locale).format(value)} ${currency.orEmpty()}" }

internal fun apiName(id: String) = when (id) {
    "deepseek" -> "DeepSeek"; "moonshot" -> "Moonshot (Kimi)"; "xai" -> "xAI"; "openrouter" -> "OpenRouter"; "copilot" -> "GitHub Copilot"
    else -> id
}

@Composable internal fun planName(plan:String):String=when(plan.lowercase(Locale.ROOT)) {
    "free"->stringResource(R.string.plan_free);"plus"->stringResource(R.string.plan_plus);"pro"->stringResource(R.string.plan_pro)
    "max"->stringResource(R.string.plan_max);"team"->stringResource(R.string.plan_team);"enterprise"->stringResource(R.string.plan_enterprise);else->plan
}
internal fun providerShortName(id:String,fallback:String)=when(id){"claude"->"Claude";"codex"->"Codex";else->fallback}
@Composable internal fun windowTitle(window:UsageWindow):String=when {
    window.kind=="session"->stringResource(R.string.window_session_title)
    window.kind=="weekly"->stringResource(R.string.window_weekly_title)
    window.kind.startsWith("model-session:")->stringResource(R.string.window_session_model,window.kind.removePrefix("model-session:"))
    window.kind.startsWith("model:")->stringResource(R.string.window_weekly_model,window.kind.removePrefix("model:"))
    window.kind=="monthly"->stringResource(R.string.window_monthly)
    window.kind=="spend-limit"->stringResource(R.string.window_spend_limit)
    window.kind=="free-requests"->stringResource(R.string.window_free_requests)
    else->window.kind
}
@Composable internal fun windowCompact(window:UsageWindow):String=when(window.kind){"session"->window.windowMinutes?.let{stringResource(R.string.compact_hours,it/60)}?:"";"weekly"->window.windowMinutes?.let{stringResource(R.string.compact_days,it/1440)}?:"";else->window.kind.substringAfter(':')}
@Composable internal fun countdownText(reset:Instant?,now:Instant):String {
    if(reset==null)return ""
    val minutes=ceil((reset.epochSecond-now.epochSecond).coerceAtLeast(0)/60.0).toLong()
    val days=minutes/1440;val hours=minutes/60%24;val mins=minutes%60
    val d=stringResource(R.string.unit_day);val h=stringResource(R.string.unit_hour);val m=stringResource(R.string.unit_minute)
    return when { days>0&&hours>0->"$days$d $hours$h";days>0&&mins>0->"$days$d $mins$m";days>0->"$days$d";hours>0&&mins>0->"$hours$h $mins$m";hours>0->"$hours$h";else->"${mins.coerceAtLeast(1)}$m"}
}
internal fun relativeAge(seconds:Long)=when{seconds<3600->"${seconds/60}m";seconds<86400->"${seconds/3600}h";else->"${seconds/86400}d"}
@Composable internal fun budgetHeadline(budget:DailyBudget,locale:Locale):String=when(budget.status){
    DailyBudget.Status.SPREAD->stringResource(R.string.budget_per_day,UsageFormat.percent(budget.perDayPercent,locale))
    DailyBudget.Status.LAST_DAY->stringResource(R.string.budget_until_reset,UsageFormat.percent(budget.perDayPercent,locale))
    DailyBudget.Status.DEPLETED->stringResource(R.string.budget_used_up)
    DailyBudget.Status.OUTDATED->stringResource(R.string.status_outdated)
}
@Composable internal fun budgetCaption(budget:DailyBudget,now:Instant):String=when(budget.status){
    DailyBudget.Status.SPREAD->stringResource(R.string.budget_next,countdownText(budget.resetsAt,now))
    DailyBudget.Status.LAST_DAY,DailyBudget.Status.DEPLETED->stringResource(R.string.reset_in,countdownText(budget.resetsAt,now))
    DailyBudget.Status.OUTDATED->stringResource(R.string.budget_refresh)
}
internal fun axisTime(time:Instant,window:UsageWindow,locale:Locale):String {
    val z=time.atZone(ZoneId.systemDefault())
    return if((window.windowMinutes ?: 10080)<=1440) DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT).withLocale(locale).format(z)
    else DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(z)
}
internal fun dateLabel(time:Instant,locale:Locale)=DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(time.atZone(ZoneId.systemDefault()))
internal fun dateLabel(date:LocalDate,locale:Locale)=DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)
internal fun midPoint(a:Instant,b:Instant)=a.plusSeconds((b.epochSecond-a.epochSecond)/2)
internal fun modelName(id: String): String {
    val parts = id.split('-').toMutableList()
    if (parts.lastOrNull()?.length == 8 && parts.last().all(Char::isDigit)) parts.removeAt(parts.lastIndex)
    if (parts.firstOrNull() == "claude" && parts.size >= 2) {
        val family = parts[1].replaceFirstChar { it.uppercase() }
        val version = parts.drop(2).filter { it.all(Char::isDigit) }.joinToString(".")
        return if (version.isEmpty()) family else "$family $version"
    }
    if (parts.firstOrNull() == "gpt") return (listOf("GPT") + parts.drop(1).map { it.replaceFirstChar { c -> c.uppercase() } }).joinToString("-")
    return id
}
/** A balance or spend line as (label, amount), shown as two pieces instead of "label · amount". */
@Composable internal fun detailParts(detail:UsageDetail,locale:Locale):Pair<String,String> = when(detail.kind){
    "extraUsage"->stringResource(R.string.extra_usage) to UsageFormat.moneyDisplay(detail.used ?: detail.remaining,locale)
    "creditBalance"->stringResource(R.string.balance_label) to money(detail.remaining,detail.currency,locale)
    "monthlySpend"->stringResource(R.string.monthly_spend) to money(detail.used ?: 0.0,detail.currency,locale)
    else->detail.kind to "${NumberFormat.getNumberInstance(locale).format(detail.remaining)} ${detail.currency.orEmpty()}".trim()
}

/** The screen a widget asked for (`open_screen`, `provider` extras), or null for Home. */
internal fun initialRoute(openScreen: String?, provider: String?): String? = when (openScreen) {
    "costs" -> "costs"
    "detail" -> "detail/${provider ?: "claude"}"
    else -> null
}

/**
 * The Copilot custom amount to store after the user confirms the field, or null when nothing should be saved:
 * the text is not a non-negative number, or it equals what is already stored.
 */
internal fun copilotAmountToSave(text: String, saved: Double?): Double? {
    val value = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 } ?: return null
    return value.takeIf { it != saved }
}
