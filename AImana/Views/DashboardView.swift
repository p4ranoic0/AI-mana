import AImanaCore
import SwiftUI
import UIKit

struct DashboardView: View {
    @Environment(\.colorScheme) private var scheme
    /// Regular width (iPad full screen, wide Split View / Stage Manager windows): cards go into a grid.
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State var model: DashboardViewModel
    @State private var page: SoftPage = .dashboard
    @State private var showSettings = false
    @State private var mode = DisplayPreferences.mode()
    @State private var style = DisplayPreferences.style()
    @State private var theme = AppearancePreferences.theme()
    /// Debug aid: `-open-detail claude` pushes that provider's detail screen at launch.
    @State private var detailID: String?
    /// False until the user picks the file published by their computer; the dashboard then shows the setup card.
    @State private var relayConnected = Self.isRelayConnected
    @State private var settingsDetent: PresentationDetent = .medium

    var body: some View {
        NavigationStack {
            Group {
                if page == .dashboard {
                    dashboard
                } else {
                    CostsView(usages: model.states.compactMap(\.usage))
                        .refreshable { await model.refresh() }
                }
            }
            .background(SoftTheme.canvas(scheme))
            // The inset reserves the full bar height; spacing keeps the final card clear when scrolled to its end.
            .safeAreaInset(edge: .bottom, spacing: SoftTheme.Space.lg) {
                SoftBottomBar(page: $page, settingsPresented: showSettings, settings: { showSettings = true })
                    // On a wide window the floating bar keeps its iPhone proportions instead of spanning the width.
                    .frame(maxWidth: isRegular ? AdaptiveLayout.bottomBarMaxWidth + 2 * SoftTheme.cardPadding
                                               : .infinity)
                    .frame(maxWidth: .infinity)
                    .background { bottomFade }
            }
            .toolbar(.hidden, for: .navigationBar)
            .sheet(isPresented: $showSettings, onDismiss: { relayConnected = Self.isRelayConnected }) {
                SettingsView(mode: $mode, style: $style, theme: $theme) {
                    Task { await model.refresh() }
                }
                .presentationDetents([.medium, .large], selection: $settingsDetent)
                .presentationDragIndicator(.visible)
            }
            .onChange(of: mode) { _, value in
                DisplayPreferences.setMode(value)
                RefreshService.reloadWidgets()
                WatchSync.shared.resendSaved()
            }
            .onChange(of: style) { _, value in
                DisplayPreferences.setStyle(value)
                RefreshService.reloadWidgets()
            }
            .onChange(of: theme) { _, value in AppearancePreferences.setTheme(value) }
            .sensoryFeedback(.selection, trigger: mode)
            .sensoryFeedback(.selection, trigger: style)
            .sensoryFeedback(.success, trigger: model.successfulRefreshCount)
            .sensoryFeedback(.warning, trigger: model.warningTransitionCount)
            .navigationDestination(item: $detailID) { id in
                if let state = model.states.first(where: { $0.providerID == id }), let usage = state.usage {
                    ProviderDetailView(usage: usage, mode: mode)
                } else {
                    ContentUnavailableView {
                        Label(AppStrings.text("No usage data"), systemImage: "chart.bar.xaxis")
                    } description: {
                        Text(model.states.first(where: { $0.providerID == id })?.displayName ?? id)
                    }
                    .background(SoftTheme.canvas(scheme))
                }
            }
            .task {
                await model.load()
                let args = ProcessInfo.processInfo.arguments
                if let i = args.firstIndex(of: "-open-detail"), args.indices.contains(i + 1) {
                    detailID = args[i + 1]
                }
                if args.contains("-open-costs") { page = .costs }
                // Debug aid for screenshots: `-open-settings` shows Settings full height.
                if args.contains("-open-settings") { settingsDetent = .large; showSettings = true }
            }
        }
        .fontDesign(.rounded)
        .tint(SoftTheme.neutralAccent)
        .preferredColorScheme(theme.colorScheme)
    }

    private var dashboard: some View {
        ScrollViewReader { scroll in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: SoftTheme.Space.lg) {
                    header
                    Picker("Headline", selection: $mode) {
                        ForEach(DisplayMode.allCases) { Text($0.title).tag($0) }
                    }
                    .pickerStyle(.segmented)
                    .frame(maxWidth: isRegular ? 420 : .infinity)
                    .accessibilityLabel("Quota display mode")
                    .padding(.vertical, SoftTheme.Space.xs)

                    if ProcessInfo.processInfo.arguments.contains("-show-relay-setup") {
                        MacSetupCard {
                            relayConnected = Self.isRelayConnected
                            Task { await model.refresh() }
                        }
                    } else if model.states.isEmpty && !model.hasLoaded {
                        loadingPlaceholder
                    } else if !Self.showsCards(model.states) {
                        if relayConnected {
                            emptyState
                        } else {
                            MacSetupCard {
                                relayConnected = Self.isRelayConnected
                                Task { await model.refresh() }
                            }
                        }
                    } else {
                        if let summary = OverviewSummary(usages: model.states.compactMap(\.usage), mode: mode) {
                            OverviewHero(summary: summary)
                        }
                        if isRegular {
                            LazyVGrid(columns: AdaptiveLayout.gridColumns(), alignment: .leading,
                                      spacing: SoftTheme.Space.lg) {
                                ForEach(model.states) { providerCard($0) }
                            }
                        } else {
                            ForEach(model.states) { providerCard($0) }
                        }
                    }
                }
                // Compact: maxWidth .infinity is what the stack already gets. Regular: a comfortable centred column.
                .frame(maxWidth: isRegular ? AdaptiveLayout.maxContentWidth : .infinity)
                .frame(maxWidth: .infinity)
                .padding(.horizontal, SoftTheme.cardPadding)
                .padding(.top, SoftTheme.Space.xl)
                .padding(.bottom, SoftTheme.Space.xl)
                .id("dashboard-content")
            }
            .background(SoftTheme.canvas(scheme))
            .refreshable { await model.refresh() }
            .task(id: model.states.count) {
                guard ProcessInfo.processInfo.arguments.contains("-scroll-bottom"), !model.states.isEmpty else { return }
                await Task.yield()
                scroll.scrollTo("dashboard-content", anchor: .bottom)
            }
        }
    }

    private var isRegular: Bool { sizeClass == .regular }

    enum CardKind { case data, error, hidden }

    /// Any provider that failed without data keeps its card with the error, instead of vanishing from the dashboard.
    /// A missing relay file is the exception: the screen-level empty state already explains it once.
    static func cardKind(for state: ProviderState) -> CardKind {
        if state.usage != nil { return .data }
        if let error = state.error, error != .relayUnavailable { return .error }
        return .hidden
    }

    /// False sends the screen to the empty state or the relay setup card.
    static func showsCards(_ states: [ProviderState]) -> Bool { states.contains { cardKind(for: $0) != .hidden } }

    /// Two demo cards greyed out with the real layout, so the first load does not jump.
    private var loadingPlaceholder: some View {
        VStack(spacing: SoftTheme.Space.lg) {
            ForEach(DemoProviders.usage().prefix(2)) { usage in
                UsageCard(state: ProviderState(providerID: usage.providerID, displayName: usage.providerName,
                                               usage: usage, error: nil),
                          mode: mode, style: style, showChevron: false)
            }
        }
        .redacted(reason: .placeholder)
        .allowsHitTesting(false)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(AppStrings.text("Loading usage…"))
    }

    /// Canvas strip behind the floating bar, fading in over 16 pt, so nothing scrolls legibly under it.
    private var bottomFade: some View {
        VStack(spacing: 0) {
            LinearGradient(colors: [SoftTheme.canvas(scheme).opacity(0), SoftTheme.canvas(scheme)],
                           startPoint: .top, endPoint: .bottom)
                .frame(height: SoftTheme.Space.lg)
            SoftTheme.canvas(scheme)
        }
        .padding(.top, -SoftTheme.Space.lg)
        .ignoresSafeArea(edges: .bottom)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    @ViewBuilder
    private func providerCard(_ state: ProviderState) -> some View {
        if Self.cardKind(for: state) == .error {
            // A rejected key, an expired sign-in or a network failure leaves no data; show the card with its error
            // instead of dropping the provider silently.
            UsageCard(state: state, mode: mode, style: style, showChevron: false,
                      openSettings: { showSettings = true },
                      retry: { Task { await model.refresh() } })
        } else if let usage = state.usage {
            NavigationLink {
                ProviderDetailView(usage: usage, mode: mode)
            } label: {
                UsageCard(state: state, mode: mode, style: style, showChevron: true)
            }
            .buttonStyle(.plain)
            .contextMenu {
                Button("Open details") { detailID = usage.providerID }
                Button("Copy summary") {
                    UIPasteboard.general.string = UsageSummary.text(for: usage)
                }
                Button("Refresh") {
                    Task { await model.refresh() }
                }
            } preview: {
                UsageCard(state: state, mode: mode, style: style, showChevron: false)
                    .frame(width: 330)
            }
        }
    }

    private var header: some View {
        HStack(alignment: .top) {
            VStack(alignment: .leading, spacing: SoftTheme.Space.xs) {
                BrandWordmark(font: .system(.largeTitle, design: .rounded, weight: .bold))
                    .minimumScaleFactor(0.7)
                    .lineLimit(1)
                Text("Quota at a glance")
                    .softText(.body)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            HStack(spacing: SoftTheme.Space.sm) {
                Button { Task { await model.refresh() } } label: {
                    Group {
                        if model.isRefreshing { ProgressView() } else { Image(systemName: "arrow.clockwise") }
                    }
                    .headerIcon(scheme)
                }
                .disabled(model.isRefreshing)
                .accessibilityLabel("Refresh usage")
                Menu {
                    Picker("Visual Style", selection: $style) {
                        ForEach(DisplayStyle.allCases) { Text($0.title).tag($0) }
                    }
                } label: {
                    Image(systemName: "slider.horizontal.3").headerIcon(scheme)
                }
                .accessibilityLabel("Quick display options")
            }
            .foregroundStyle(.primary)
        }
        .padding(.bottom, SoftTheme.Space.md)
    }

    private static var isRelayConnected: Bool {
        BookmarkRelaySource.connectedFileName != nil || AppEnvironment.hasRelayOverride
    }

    private var emptyState: some View {
        let relayUnavailable = model.states.contains { $0.error == .relayUnavailable }
        return ContentUnavailableView {
            Text(AppStrings.text(relayUnavailable ? "Relay unavailable" : "No usage data"))
        } description: {
            Text(AppStrings.text(relayUnavailable ? "Connect the relay file in Settings to see your quotas."
                                                  : "Connect the relay file in Settings or refresh to load your quotas."))
        } actions: {
            Button("Open Settings") { showSettings = true }
                .buttonStyle(.borderedProminent)
        }
        .frame(maxWidth: .infinity)
    }
}

private extension View {
    /// 44 pt round header button: the touch target Apple asks for, with a neutral fill so it reads as a control.
    func headerIcon(_ scheme: ColorScheme) -> some View {
        font(.body.weight(.semibold))
            .frame(width: 44, height: 44)
            .background(SoftTheme.rowFill(scheme), in: Circle())
            .contentShape(Circle())
    }
}
