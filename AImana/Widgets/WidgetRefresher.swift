import AImanaCore
import AImanaSignIn
import Foundation

/// Lets the widgets fetch providers with on-phone credentials while the app is closed. The relay file is
/// opened through the app's security-scoped bookmark, so relay-only providers use the app's saved snapshot.
///
/// The fetch writes the same snapshot and history the app does, keeps the snapshot's relay-only fields (costs,
/// history, plan), and runs the notification planner so alerts do not wait for the app. All widgets share one fetch:
/// the first reload past the interval does it, the others find a fresh snapshot.
enum WidgetRefresher {
    /// Short timeouts keep a fetch (token renewal plus one usage request per provider, in parallel) well inside the
    /// time iOS gives a widget reload.
    private static let requestTimeout: TimeInterval = 10
    private static let resourceTimeout: TimeInterval = 12
    private static let lockTimeout: TimeInterval = 10
    /// The timeline is handed back by then even if a request is still running; the fetch itself is never cut short,
    /// so a renewed refresh token is still saved.
    private static let deadline: TimeInterval = 25

    static func refreshIfNeeded() async {
        guard AppGroup.sharedContainerAvailable else { return }
        await withDeadline(deadline) {
            await refresh { snapshot, providerIDs, lastAttempt, now in
                RefreshSchedule.isDue(snapshot: snapshot, providerIDs: providerIDs,
                                      interval: RefreshPreferences.interval(), lastAttempt: lastAttempt, now: now)
            }
        }
    }

    /// Someone asked (the widgets' refresh button, Siri, Shortcuts): fetch when the snapshot is older than `maxAge`,
    /// whatever the chosen interval. Same fetch, lock and side effects as `refreshIfNeeded`.
    static func refreshOnDemand(maxAge: TimeInterval, deadline: TimeInterval) async {
        guard AppGroup.sharedContainerAvailable else { return }
        await withDeadline(min(deadline, Self.deadline)) {
            await refresh { snapshot, providerIDs, lastAttempt, now in
                RefreshSchedule.isDueOnDemand(snapshot: snapshot, providerIDs: providerIDs, maxAge: maxAge,
                                              lastAttempt: lastAttempt, now: now)
            }
        }
    }

    private typealias DueCheck = @Sendable (_ snapshot: [UsageInfo], _ providerIDs: [String], _ lastAttempt: Date?,
                                            _ now: Date) -> Bool

    private static func refresh(isDue due: DueCheck) async {
        let transport = URLSessionTransport(requestTimeout: requestTimeout, resourceTimeout: resourceTimeout)
        let codex = AppGroup.codexTokens(transport: transport, lockTimeout: lockTimeout)
        let claude = AppGroup.claudeTokens(transport: transport, lockTimeout: lockTimeout)
        let consent = DirectAccessConsent()
        let store = AppGroup.snapshotStore()
        // Balances (DeepSeek, Moonshot, xAI) have no lanes: the widgets skip them, the snapshot keeps them current.
        let keyed = KeyedProviders.all(store: AppGroup.keychain(), transport: transport)

        // Reads the Keychain, which also answers "no" before the first unlock after a restart.
        func isDue() -> Bool {
            // Sessions without the user's consent are never used, so they never make a fetch due.
            var signedIn = PhoneDirectAccess.activeProviders(consent: consent, claudeSignedIn: claude.isSignedIn,
                                                             codexSignedIn: codex.isSignedIn).map(\.rawValue).sorted()
            signedIn += keyed.filter(\.isEnabled).map(\.id)
            return due(store.load(), signedIn, RefreshPreferences.lastAttempt(), .now)
        }
        guard isDue() else { return }

        try? await AppGroup.lock("widget-refresh", timeout: lockTimeout).withLock {
            guard isDue() else { return }   // another widget fetched while this one waited
            RefreshPreferences.setLastAttempt(.now)
            let saved = store.load()
            let claudeProvider = PhoneDirectAccess.claude(
                tokens: claude, relay: SnapshotProvider(id: "claude", displayName: "Claude Code", items: saved),
                consent: consent, transport: transport)
            let codexProvider = PhoneDirectAccess.codex(
                tokens: codex, relay: SnapshotProvider(id: "codex", displayName: "OpenAI Codex", items: saved),
                consent: consent, transport: transport)
            let delivery = PhoneDirectAccess.notificationDelivery(claude: claude, codex: codex, consent: consent)
            let service = UsageService(providers: [claudeProvider, codexProvider] + keyed,
                                       store: store, history: AppGroup.historyStore())
            let states = await service.refresh()
            WidgetStatusPreferences.update(from: states)
            await delivery.didRefresh(states)
        }
    }
}

/// WidgetKit's completion handlers are not `Sendable`; WidgetKit accepts the call from any thread.
struct SendableCompletion<Value>: @unchecked Sendable {
    let handler: (Value) -> Void
    func callAsFunction(_ value: Value) { handler(value) }
}
