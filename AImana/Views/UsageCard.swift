import AImanaCore
import SwiftUI

struct UsageCard: View {
    @Environment(\.colorScheme) private var scheme
    let state: ProviderState
    let mode: DisplayMode
    let style: DisplayStyle
    let showChevron: Bool
    /// Error actions; only passed to cards that are not inside a NavigationLink, where a button would fight the link.
    var openSettings: (() -> Void)? = nil
    var retry: (() -> Void)? = nil

    var body: some View {
        // Re-evaluate countdowns every minute without refetching. The header reads the same instant as the rows, so
        // the "Depleted" chip and a "reset passed" row can never disagree.
        TimelineView(.periodic(from: .now, by: 60)) { context in
            VStack(alignment: .leading, spacing: SoftTheme.Space.lg) {
                header(now: DemoProviders.displayNow(context.date))
                if let usage = state.usage {
                    VStack(alignment: .leading, spacing: SoftTheme.Space.lg) {
                        if usage.windows.isEmpty {
                            // Balance-only providers (DeepSeek, Moonshot, xAI): no lane area at all.
                            BalanceContent(details: usage.details)
                        } else {
                            if style == .rings,
                               let session = usage.window(.session),
                               let weekly = usage.window(.weekly) {
                                ConcentricCardContent(usage: usage, session: session, weekly: weekly,
                                                      mode: mode, now: DemoProviders.displayNow(context.date))
                            } else {
                                ForEach(Array(usage.windows.enumerated()), id: \.offset) { index, window in
                                    if index > 0 { Divider() }
                                    WindowRow(window: window, providerID: usage.providerID, mode: mode, style: style,
                                              now: DemoProviders.displayNow(context.date), isHeadline: window == usage.primary,
                                              budget: DailyBudget(window: window, history: usage.history,
                                                                  providerID: usage.providerID, now: DemoProviders.displayNow(context.date),
                                                                  calendar: DemoProviders.displayCalendar))
                                }
                            }
                            if !usage.details.isEmpty {
                                Divider()
                                DetailsList(details: usage.details)
                            }
                        }
                        if let cost = usage.cost {
                            let today = UsageFormatter.localDayString(for: DemoProviders.displayNow(context.date))
                            let todayUSD = UsageFormatter.usdText(cost.total(lastDays: 1, endingOn: today).usd)
                            let monthUSD = UsageFormatter.usdText(cost.total(lastDays: 30, endingOn: today).usd)
                            HStack(alignment: .firstTextBaseline, spacing: SoftTheme.Space.lg) {
                                CostPair(title: "Today", value: todayUSD)
                                CostPair(title: "30 days", value: monthUSD)
                                Spacer(minLength: 0)
                            }
                            .accessibilityElement(children: .ignore)
                            .accessibilityLabel(AppStrings.format("Estimated cost today %@, last 30 days %@", todayUSD, monthUSD))
                        }
                        SnapshotStatus(usage: usage, now: DemoProviders.displayNow(context.date))
                    }
                }
                if let error = state.error {
                    ErrorBanner(error: error, hasData: state.usage != nil, providerID: state.providerID,
                                isFallback: state.isFallback, openSettings: openSettings, retry: retry)
                }
            }
        }
        .padding(SoftTheme.cardPadding)
        .frame(maxWidth: .infinity, alignment: .leading)
        .softSurface()
        .fontDesign(.rounded)
        .accessibilityElement(children: .contain)
    }

    /// A window at 0% whose reset has already passed is not depleted any more: its row says "reset passed".
    static func isDepleted(_ usage: UsageInfo, now: Date) -> Bool {
        usage.windows.contains { $0.remainingPercent == 0 && !$0.isOutdated(now: now) }
            || usage.details.contains(where: \.isExhaustedBalance)
    }

    private func header(now: Date) -> some View {
        HStack(alignment: .center, spacing: SoftTheme.Space.md) {
            SoftIconBadge(SoftTheme.providerSymbol(state.providerID),
                          tint: SoftTheme.providerTint(state.providerID), size: 28)
            Text(state.displayName).softText(.headline)
            Spacer()
            if let usage = state.usage, Self.isDepleted(usage, now: now) {
                Text(AppStrings.text("DEPLETED"))
                    .softText(.caption).fontWeight(.semibold)
                    .foregroundStyle(SoftTheme.statusTextColor(.critical, scheme: scheme))
                    .padding(.horizontal, SoftTheme.Space.sm).padding(.vertical, SoftTheme.Space.xs)
                    .background(SoftTheme.statusTextColor(.critical, scheme: scheme).opacity(0.12), in: Capsule())
                    .accessibilityLabel("Quota depleted")
            }
            if let plan = state.usage?.plan {
                Text(plan.capitalized).softText(.caption).fontWeight(.semibold)
                    .padding(.horizontal, SoftTheme.Space.sm).padding(.vertical, SoftTheme.Space.xs)
                    .background(.quaternary, in: Capsule())
            }
        }
    }
}

/// Compact ring layout: small concentric rings on the left, one block of numbers per window on the right,
/// so both providers fit on one iPhone screen.
private struct ConcentricCardContent: View {
    let usage: UsageInfo
    let session: UsageWindow
    let weekly: UsageWindow
    let mode: DisplayMode
    let now: Date
    @ScaledMetric(relativeTo: .largeTitle) private var ringSize: CGFloat = 112

    var body: some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.lg) {
            HStack(spacing: SoftTheme.Space.lg) {
                VStack(alignment: .leading, spacing: SoftTheme.Space.xs) {
                    Text(session.kind.title).softText(.caption).foregroundStyle(.secondary)
                    HStack(alignment: .firstTextBaseline, spacing: SoftTheme.Space.xs) {
                        Text(UsageFormatter.percentText(mode.percent(for: session)))
                            .softText(.metric).monospacedDigit().lineLimit(1).minimumScaleFactor(0.75)
                        Text(mode.caption).softText(.caption).foregroundStyle(.secondary)
                    }
                }
                .accessibilityElement(children: .combine)
                Spacer(minLength: SoftTheme.Space.xs)
                UsageConcentricRings(session: session, weekly: weekly, mode: mode, size: ringSize,
                                     sessionPace: UsagePace(window: session, now: now), showsCenterValue: false,
                                     providerID: usage.providerID)
            }
            if let pace = UsagePace(window: session, now: now), pace.status != .tooEarly {
                PaceLine(pace: pace, now: now, compact: true, stacked: true)
            }
            if let reset = UsageFormatter.resetText(for: session.resetsAt, now: now) {
                Text(reset).softText(.caption).foregroundStyle(.secondary)
            }
            ForEach(usage.windows.filter { $0.kind != .session }, id: \.kind) { window in
                Divider()
                WindowSummary(window: window, mode: mode, now: now,
                              budget: DailyBudget(window: window, history: usage.history,
                                                  providerID: usage.providerID, now: now,
                                                  calendar: DemoProviders.displayCalendar))
            }
        }
    }
}

private struct WindowSummary: View {
    let window: UsageWindow
    let mode: DisplayMode
    let now: Date
    let budget: DailyBudget?

    private var valueText: String { UsageFormatter.percentText(mode.percent(for: window)) }
    private var pace: UsagePace? { UsagePace(window: window, now: now) }
    var body: some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.xs) {
                HStack(alignment: .firstTextBaseline, spacing: SoftTheme.Space.xs) {
                    Text(window.kind.title).softText(.body).fontWeight(.semibold)
                    Spacer(minLength: 0)
                    Text("\(valueText) \(mode.caption)")
                        .softText(.callout).monospacedDigit()
                        .foregroundStyle(.primary)
                }
                if let pace, pace.status != .tooEarly {
                    PaceLine(pace: pace, now: now, compact: true, stacked: true)
                }
                if let text = UsageFormatter.resetText(for: window.resetsAt, now: now) {
                    Text(text).softText(.caption).foregroundStyle(.secondary)
                }
                BudgetCaption(budget: budget)
        }
        .accessibilityElement(children: .combine)
    }
}

/// "Daily budget 15%/day · today 6%" under multi-day lanes; silent when depleted or outdated
/// (the row already says so).
private struct BudgetCaption: View {
    let budget: DailyBudget?

    var body: some View {
        if let budget, budget.status == .spread || budget.status == .lastDay {
            Text(AppStrings.format("Daily budget %@", budget.compactText()))
                .softText(.caption).monospacedDigit().foregroundStyle(.secondary)
        }
    }
}

/// Balance-only providers: the first balance as the headline, any other currencies below it.
private struct BalanceContent: View {
    @Environment(\.colorScheme) private var scheme
    let details: [UsageDetail]

    private var equivalents: [UsageDetail] { details.dropFirst().filter { $0.kind == details.first?.kind } }
    private var others: [UsageDetail] { details.dropFirst().filter { $0.kind != details.first?.kind } }

    var body: some View {
        if let first = details.first {
            VStack(alignment: .leading, spacing: SoftTheme.Space.md) {
                VStack(alignment: .leading, spacing: SoftTheme.Space.xs) {
                    Text(first.title).softText(.caption).foregroundStyle(.secondary)
                    Text(first.summary())
                        .softText(.metric).monospacedDigit()
                        .lineLimit(1).minimumScaleFactor(0.6)
                    // DeepSeek keeps one wallet per currency (CNY and USD): separate balances, not a conversion.
                    ForEach(equivalents) { detail in
                        Text(detail.summary())
                            .softText(.metric).monospacedDigit()
                            .lineLimit(1).minimumScaleFactor(0.6)
                    }
                    if let caption = first.caption() {
                        Text(caption).softText(.caption).fontWeight(.medium)
                            .foregroundStyle(first.isExhaustedBalance
                                             ? SoftTheme.statusTextColor(.critical, scheme: scheme) : .secondary)
                    }
                }
                .accessibilityElement(children: .combine)
                if !others.isEmpty {
                    Divider()
                    DetailsList(details: others)
                }
            }
        } else {
            Text("No balance reported.").softText(.body).foregroundStyle(.secondary)
        }
    }
}

/// Credits and reset credits reported next to the rate-limit windows.
private struct DetailsList: View {
    let details: [UsageDetail]

    var body: some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.sm) {
            ForEach(details) { detail in
                HStack(alignment: .firstTextBaseline, spacing: SoftTheme.Space.sm) {
                    Text(detail.title).softText(.caption).fontWeight(.semibold)
                    Spacer(minLength: SoftTheme.Space.xs)
                    Text(detail.summary())
                        .softText(.caption).monospacedDigit().foregroundStyle(.secondary)
                        .multilineTextAlignment(.trailing)
                    }
                .accessibilityElement(children: .combine)
            }
        }
    }
}

private struct SnapshotStatus: View {
    @Environment(\.colorScheme) private var scheme
    let usage: UsageInfo
    let now: Date

    private var outdated: Bool {
        now.timeIntervalSince(usage.lastUpdated) > 3600 || usage.windows.contains { $0.isOutdated(now: now) }
    }

    /// Why the reading is old, when it can be told, so an old number is not mistaken for a broken app.
    private var reason: String? {
        switch StaleReason(info: usage, now: now) {
        case .publisherSilent(let since):
            let formatter = RelativeDateTimeFormatter()
            formatter.unitsStyle = .abbreviated
            return AppStrings.format("Your computer last published %@. Check that it's on and AI·mana is running there.",
                                     formatter.localizedString(for: since, relativeTo: now))
        case .noRecentUse: return AppStrings.text("No recent use on your computer: this updates the next time you use it.")
        case nil: return nil
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(spacing: SoftTheme.Space.xs) {
                Text(AppStrings.updated(usage.lastUpdated, relativeTo: now))
                if outdated {
                    Text(AppStrings.text("Outdated")).fontWeight(.semibold)
                        .padding(.horizontal, SoftTheme.Space.sm).padding(.vertical, 2)
                        .background(SoftTheme.rowFill(scheme), in: Capsule())
                }
            }
            if let reason { Text(reason) }
        }
        .softText(.caption)
        .foregroundStyle(.secondary)
        .accessibilityElement(children: .combine)
    }
}

private struct WindowRow: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.colorScheme) private var scheme
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    let window: UsageWindow
    let providerID: String
    let mode: DisplayMode
    let style: DisplayStyle
    let now: Date
    let isHeadline: Bool
    let budget: DailyBudget?

    private var severity: UsageSeverity { UsageSeverity(remainingPercent: window.remainingPercent) }
    private var valueText: String { UsageFormatter.percentText(mode.percent(for: window)) }
    private var pace: UsagePace? { UsagePace(window: window, now: now) }

    var body: some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.md) {
            switch style {
            case .bars: bars
            case .rings: rings
            case .numbers: numbers
            }
            if window.isOutdated(now: now) {
                Text(AppStrings.text("Reset passed, refresh for current value"))
                    .softText(.caption).foregroundStyle(.secondary)
            } else if let text = UsageFormatter.resetText(for: window.resetsAt, now: now) {
                Text(text).softText(.caption).foregroundStyle(.secondary)
            }
            BudgetCaption(budget: budget)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilitySummary)
    }

    private var rowHeader: some View {
        Group {
            if isHeadline {
                // Label left, figure right: one big number per screen lives in the hero, not on every card.
                let layout = dynamicTypeSize.isAccessibilitySize
                    ? AnyLayout(VStackLayout(alignment: .leading, spacing: SoftTheme.Space.xs))
                    : AnyLayout(HStackLayout(alignment: .firstTextBaseline, spacing: SoftTheme.Space.xs))
                layout {
                    Text(window.kind.title).softText(.body).fontWeight(.semibold)
                    if !dynamicTypeSize.isAccessibilitySize { Spacer(minLength: SoftTheme.Space.xs) }
                    HStack(alignment: .firstTextBaseline, spacing: SoftTheme.Space.xs) {
                        Text(valueText).softText(.metric).monospacedDigit()
                            .contentTransition(reduceMotion ? .identity : .numericText())
                            .animation(reduceMotion ? nil : .smooth, value: valueText)
                            .lineLimit(1).minimumScaleFactor(0.75)
                        Text(mode.caption).softText(.caption).foregroundStyle(.secondary)
                    }
                }
            } else {
                if dynamicTypeSize.isAccessibilitySize {
                    VStack(alignment: .leading, spacing: SoftTheme.Space.xs) {
                        Text(window.kind.title).softText(.body).fontWeight(.semibold)
                        Text("\(valueText) \(mode.caption)").softText(.callout).monospacedDigit()
                    }
                } else {
                    HStack(alignment: .firstTextBaseline, spacing: SoftTheme.Space.sm) {
                        Text(window.kind.title).softText(.body).fontWeight(.semibold)
                        Spacer(minLength: SoftTheme.Space.xs)
                        Text("\(valueText) \(mode.caption)")
                            .softText(.callout).monospacedDigit().lineLimit(1).minimumScaleFactor(0.75)
                    }
                }
            }
        }
    }

    private var bars: some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.md) {
            rowHeader
            UsageBar(window: window, mode: mode, pace: pace)
            statusLine
        }
    }

    private var rings: some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.md) {
            rowHeader
            HStack(spacing: SoftTheme.Space.lg) {
                UsageRing(window: window, mode: mode, size: isHeadline ? 72 : 56, providerID: providerID)
                statusLine
                Spacer(minLength: 0)
            }
        }
    }

    private var numbers: some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.md) {
            rowHeader
            if isHeadline {
                HStack(spacing: SoftTheme.Space.lg) {
                    Gauge(value: mode.percent(for: window), in: 0...100) { EmptyView() }
                        .gaugeStyle(.accessoryCircularCapacity)
                        .tint(SoftTheme.laneTint(providerID: providerID, kind: window.kind))
                        .frame(width: 64, height: 64)
                        .accessibilityHidden(true)
                    statusLine
                    Spacer(minLength: 0)
                }
            } else {
                Gauge(value: mode.percent(for: window), in: 0...100) { EmptyView() }
                    .gaugeStyle(.linearCapacity)
                    .tint(severity.tint)
                    .accessibilityHidden(true)
                statusLine
            }
        }
    }

    /// Pace when there is enough signal; otherwise the plain low-quota warning.
    @ViewBuilder private var statusLine: some View {
        if let pace, pace.status != .tooEarly {
            PaceLine(pace: pace, now: now, stacked: true)
        } else {
            warningLabel
        }
    }

    @ViewBuilder private var warningLabel: some View {
        if severity != .normal {
            Label {
                Text(severity.statusText)
            } icon: {
                Image(systemName: severity == .critical ? "exclamationmark.circle.fill" : "exclamationmark.circle")
                    // Pulses twice, then rests: an endless pulse keeps the screen redrawing and costs battery.
                    .symbolEffect(.pulse, options: .repeat(2), isActive: !reduceMotion)
            }
                .softText(.caption).fontWeight(.medium)
                .foregroundStyle(SoftTheme.statusTextColor(severity, scheme: scheme))
        }
    }

    private var accessibilitySummary: String {
        var parts = [window.kind.title, "\(valueText) \(mode.caption)", severity.statusText]
        if window.isOutdated(now: now) {
            parts.append(AppStrings.text("Reset passed, refresh for current value"))
        } else if let reset = UsageFormatter.resetText(for: window.resetsAt, now: now) {
            parts.append(reset)
        }
        if let budget, budget.status == .spread || budget.status == .lastDay {
            parts.append(AppStrings.format("Daily budget %@", budget.compactText()))
        }
        return parts.joined(separator: ", ")
    }
}

private struct ErrorBanner: View {
    @Environment(\.colorScheme) private var scheme
    let error: UsageProviderError
    let hasData: Bool
    let providerID: String
    /// The data shown is the relay's because this phone's direct access failed.
    var isFallback = false
    var openSettings: (() -> Void)?
    var retry: (() -> Void)?

    var body: some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.sm) {
            // Red when nothing can be shown, amber when the last reading is still on screen.
            Label(isFallback ? fallbackMessage : message, systemImage: "exclamationmark.triangle.fill")
                .softText(.caption)
                .foregroundStyle(SoftTheme.statusTextColor(hasData ? .warning : .critical, scheme: scheme))
            if let action {
                Button(action: action.run) {
                    Text(action.title).softText(.callout).frame(minHeight: 44)
                }
                .buttonStyle(.bordered)
                .tint(SoftTheme.neutralAccent)
                .accessibilityLabel(Text(action.title))
            }
        }
    }

    /// The one fix the message asks for: Settings for sign-in, key or relay problems, a retry for transient ones.
    private var action: (title: LocalizedStringKey, run: () -> Void)? {
        switch error {
        case .unauthenticated, .relayUnavailable, .unsupportedCredentialStore:
            openSettings.map { ("Open Settings", $0) }
        case .rateLimited, .decoding, .network, .server:
            retry.map { ("Retry", $0) }
        }
    }

    private var fallbackMessage: String {
        let reason = error == .unauthenticated ? AppStrings.text("Sign in again in Settings.") : message(stale: "")
        return AppStrings.format("Showing relay data. Direct access: %@", reason)
    }

    private var message: String { message(stale: hasData ? " " + AppStrings.text("Showing last known data.") : "") }

    private func message(stale: String) -> String {
        switch error {
        case .unauthenticated:
            if APIKeyProvider.isAPIKeyProvider(providerID) {
                return AppStrings.text("The saved key was not accepted. Replace it in Settings → More providers.")
            }
            return AppStrings.text("Sign in again to Claude Code / Codex on your computer, then refresh.")
        case .relayUnavailable: return AppStrings.text("Relay file not found. Open Settings to connect it.") + stale
        case .unsupportedCredentialStore:
            return AppStrings.text("This CLI keeps its sign-in in the system keyring, which AI·mana can't read yet. Use the relay instead.")
        case .rateLimited(let until):
            if let until { return AppStrings.format("Rate limited until %@.", until.formatted(date: .omitted, time: .shortened)) + stale }
            return AppStrings.text("Rate limited.") + stale
        case .decoding: return AppStrings.text("Unexpected response from the provider.") + stale
        case .network: return AppStrings.text("Network problem.") + stale
        case .server(let status): return AppStrings.format("Provider error (HTTP %d).", status) + stale
        }
    }
}

/// "Today USD 2.35": a caption label and its tabular value, side by side.
private struct CostPair: View {
    let title: String
    let value: String

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: SoftTheme.Space.xs) {
            Text(AppStrings.text(title)).softText(.caption).foregroundStyle(.secondary)
            Text(value).softText(.callout).monospacedDigit()
        }
    }
}
