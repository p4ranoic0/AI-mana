import AImanaCore
import Foundation
import Testing
@testable import AImana

@MainActor @Suite struct DashboardCardTests {
    private let now = Date(timeIntervalSince1970: 1_800_000_000)

    private func usage(remaining: Double, resetsAt: Date?) -> UsageInfo {
        UsageInfo(providerID: "claude", providerName: "Claude Code",
                  windows: [UsageWindow(kind: .session, usedPercent: 100 - remaining, windowMinutes: 300,
                                        resetsAt: resetsAt)],
                  plan: nil, lastUpdated: now.addingTimeInterval(-3600))
    }

    private func state(_ id: String, usage: UsageInfo? = nil, error: UsageProviderError? = nil) -> ProviderState {
        ProviderState(providerID: id, displayName: id, usage: usage, error: error)
    }

    @Test func signedOutClaudeWithoutReadingStillShowsItsErrorCard() {
        #expect(DashboardView.cardKind(for: state("claude", error: .unauthenticated)) == .error)
        #expect(DashboardView.cardKind(for: state("codex", error: .network)) == .error)
        #expect(DashboardView.cardKind(for: state("claude", usage: usage(remaining: 50, resetsAt: nil))) == .data)
        #expect(DashboardView.cardKind(for: state("claude")) == .hidden)
        // A missing relay file is explained by the screen-level empty state, not one card per provider.
        #expect(DashboardView.cardKind(for: state("claude", error: .relayUnavailable)) == .hidden)
    }

    @Test func screenShowsCardsWhenEveryProviderFails() {
        #expect(DashboardView.showsCards([state("claude", error: .unauthenticated), state("codex", error: .network)]))
        #expect(DashboardView.showsCards([state("claude", error: .network),
                                          state("codex", usage: usage(remaining: 40, resetsAt: nil))]))
        #expect(!DashboardView.showsCards([state("claude", error: .relayUnavailable), state("codex")]))
    }

    @Test func depletedChipClearsOnceTheResetPassesWithoutNewData() {
        let reading = usage(remaining: 0, resetsAt: now.addingTimeInterval(600))
        #expect(UsageCard.isDepleted(reading, now: now))
        // Same reading, clock crossed the reset: the row says "reset passed", so the chip must not say depleted.
        #expect(!UsageCard.isDepleted(reading, now: now.addingTimeInterval(1200)))
        #expect(!UsageCard.isDepleted(usage(remaining: 0, resetsAt: now.addingTimeInterval(-600)), now: now))
        #expect(!UsageCard.isDepleted(usage(remaining: 30, resetsAt: now.addingTimeInterval(600)), now: now))
    }
}
