package com.henrrygarcia.aimana.core

import java.time.Instant

/** The status shown by iOS UsageCard, derived from the shared pace and remaining-quota rules. */
enum class QuotaStatus { AVAILABLE, ON_PACE, FAST, LOW, CRITICAL, DEPLETED, STALE }

fun quotaStatus(window: UsageWindow, lastUpdated: Instant, now: Instant): QuotaStatus {
    if (window.isOutdated(now) || lastUpdated.isBefore(now.minusSeconds(3600))) return QuotaStatus.STALE
    val pace = UsagePace.from(window, now)
    if (pace?.status == UsagePace.Status.DEPLETED) return QuotaStatus.DEPLETED
    if (pace?.status == UsagePace.Status.FAST) return QuotaStatus.FAST
    if (pace?.status == UsagePace.Status.COMFORTABLE && (pace.projectedUsedAtReset ?: 0.0) >= 1.0) return QuotaStatus.ON_PACE
    return when {
        window.remainingPercent < 10 -> QuotaStatus.CRITICAL
        window.remainingPercent < 20 -> QuotaStatus.LOW
        else -> QuotaStatus.AVAILABLE
    }
}

/** Why an old reading is old, when it can be told: the computer stopped publishing, or the CLI was not used since. */
enum class StaleReason { PUBLISHER_SILENT, NO_RECENT_USE }

fun staleReason(usage: UsageInfo, now: Instant): StaleReason? {
    val hour = now.minusSeconds(3600)
    if (!usage.lastUpdated.isBefore(hour)) return null
    val published = usage.relayPublishedAt ?: return null
    return when {
        published.isBefore(hour) -> StaleReason.PUBLISHER_SILENT
        // Endpoint readings refresh on every publish; these only change when the CLI writes something new.
        usage.source == "statusline" || usage.source == "logs" -> StaleReason.NO_RECENT_USE
        else -> null
    }
}

fun demoCostTokenTotals(now: Instant = Instant.now(), zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Map<String, Long> =
    DemoData.envelope(now, zone).costs.associate { it.providerID to it.total(7, now.atZone(zone).toLocalDate()).tokens.total }

/** How much quota is left, for the bar's health colour. Same thresholds as iOS UsageSeverity. */
enum class UsageHealth {
    NORMAL, WARNING, CRITICAL;

    /** The bar fill: iOS system green, orange and red. */
    fun barColor(dark: Boolean): Rgb = Rgb.hex(when (this) {
        NORMAL -> if (dark) 0x30D158 else 0x34C759
        WARNING -> if (dark) 0xFF9F0A else 0xFF9500
        CRITICAL -> if (dark) 0xFF453A else 0xFF3B30
    })

    /** Status text that reads at 4.5:1 on every brand card (iOS StatusPalette.ink). */
    fun ink(dark: Boolean): Rgb = Rgb.hex(when (this) {
        NORMAL -> if (dark) 0x84D49B else 0x0D662E
        WARNING -> if (dark) 0xFFC58B else 0x874505
        CRITICAL -> if (dark) 0xFFA8AE else 0xA6141F
    })

    /** The status chip's fill over a card: a white base in light mode, then a faint tint (iOS StatusPalette). */
    fun chipBackground(card: Rgb, dark: Boolean): Rgb =
        card.mixed(Rgb.hex(0xFFFFFF), if (dark) 0.0 else 0.8).mixed(ink(dark), if (dark) 0.15 else 0.12)

    companion object {
        fun of(remainingPercent: Double): UsageHealth = when {
            remainingPercent < 10 -> CRITICAL
            remainingPercent < 20 -> WARNING
            else -> NORMAL
        }
    }
}
