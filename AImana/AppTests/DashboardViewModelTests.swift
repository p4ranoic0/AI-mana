import AImanaCore
import Foundation
import Testing
@testable import AImana

/// Counts fetches and returns a scripted usage level, so a test can drive warnings up and down.
private final class ScriptedProvider: UsageProvider, @unchecked Sendable {
    let id = "claude"
    let displayName = "Claude Code"
    private let lock = NSLock()
    private var used: Double
    private var failing = false
    private(set) var fetches = 0

    init(used: Double) { self.used = used }

    func set(used: Double? = nil, failing: Bool = false) {
        lock.withLock { if let used { self.used = used }; self.failing = failing }
    }

    func fetchUsage() async throws -> UsageInfo {
        let (used, failing) = lock.withLock { () -> (Double, Bool) in fetches += 1; return (self.used, self.failing) }
        if failing { throw UsageProviderError.network }
        return UsageInfo(providerID: id, providerName: displayName,
                         windows: [UsageWindow(kind: .session, usedPercent: used, windowMinutes: 300, resetsAt: nil)],
                         plan: nil, lastUpdated: Date())
    }
}

/// Records what a refresh hands to the Live Activity, Watch and widgets instead of touching them.
@MainActor private final class RecordedEffects {
    var published: [[ProviderState]] = []
    var effects: DashboardViewModel.Effects { .init { [weak self] in self?.published.append($0) } }
}

@MainActor @Suite struct DashboardViewModelTests {
    private func model(_ provider: ScriptedProvider, _ effects: RecordedEffects) -> DashboardViewModel {
        let store = SnapshotStore(fileURL: FileManager.default.temporaryDirectory
            .appendingPathComponent("aimana-vm-\(UUID().uuidString).json"))
        return DashboardViewModel(service: UsageService(providers: [provider], store: store, saveLock: nil),
                                  effects: effects.effects)
    }

    @Test func loadShowsFreshDataAndPublishesIt() async {
        let provider = ScriptedProvider(used: 20)
        let effects = RecordedEffects()
        let vm = model(provider, effects)
        await vm.load()
        #expect(vm.hasLoaded)
        #expect(vm.states.first?.usage?.windows.first?.usedPercent == 20)
        #expect(vm.successfulRefreshCount == 1)
        #expect(effects.published.count == 1)
    }

    @Test func automaticRefreshSkipsWhenTheLastOneIsRecent() async {
        let provider = ScriptedProvider(used: 20)
        let vm = model(provider, RecordedEffects())
        await vm.refresh()
        await vm.refreshIfStale(minimumInterval: 60)
        #expect(provider.fetches == 1)
        await vm.refreshIfStale(minimumInterval: 0)
        #expect(provider.fetches == 2)
    }

    @Test func crossingIntoWarningCountsOnceAndFailuresAreNotSuccesses() async {
        let provider = ScriptedProvider(used: 20)
        let vm = model(provider, RecordedEffects())
        await vm.refresh()
        provider.set(used: 95)
        await vm.refresh()
        #expect(vm.warningTransitionCount == 1)
        await vm.refresh()   // still high: no new escalation
        #expect(vm.warningTransitionCount == 1)
        provider.set(failing: true)
        await vm.refresh()
        #expect(vm.successfulRefreshCount == 3)
        #expect(vm.states.first?.error == .network)
        #expect(!vm.isRefreshing)
    }
}
