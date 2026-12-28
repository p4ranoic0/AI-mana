import AImanaCore
import Foundation
import Observation

@MainActor
@Observable
final class DashboardViewModel {
    private(set) var states: [ProviderState] = []
    private(set) var isRefreshing = false
    private(set) var hasLoaded = false
    private(set) var successfulRefreshCount = 0
    private(set) var warningTransitionCount = 0
    private let service: UsageService
    private let effects: Effects

    /// What a refresh pushes outside the dashboard. Tests pass their own, so they never touch the system.
    struct Effects {
        let publish: @MainActor ([ProviderState]) async -> Void

        /// Live Activity, Watch, widget status and a widget reload.
        static let live = Effects { states in
            await LiveActivityService.shared.update(with: states)
            WatchSync.shared.send(states)
            WidgetStatusPreferences.update(from: states)
            RefreshService.reloadWidgets()
        }
    }

    init(service: UsageService, effects: Effects = .live) {
        self.service = service
        self.effects = effects
    }

    /// Show the last persisted snapshot immediately, then fetch fresh data.
    func load() async {
        states = await service.cached()
        await refresh()
        hasLoaded = true
    }

    private var lastRefreshAt: Date?

    /// Automatic refreshes (returning to the foreground) skip if the last one was under a minute ago, so switching
    /// apps back and forth does not fire network requests every time. Pull-to-refresh calls `refresh()` directly.
    func refreshIfStale(minimumInterval: TimeInterval = 60) async {
        if let lastRefreshAt, Date().timeIntervalSince(lastRefreshAt) < minimumInterval { return }
        await refresh()
    }

    func refresh() async {
        lastRefreshAt = Date()
        isRefreshing = true
        let previous = states
        let latest = await service.refresh()
        if SeverityTransitions.hasEscalation(previous: previous, current: latest) {
            warningTransitionCount += 1
        }
        states = latest
        if latest.contains(where: { $0.error == nil && $0.usage != nil }) {
            successfulRefreshCount += 1
        }
        isRefreshing = false
        await effects.publish(latest)
    }
}
