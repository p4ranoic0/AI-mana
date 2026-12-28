import Foundation
import Testing
@testable import AImanaCore

/// Collects every completion call so a test can see how many arrived and with what result.
private final class Completions: @unchecked Sendable {
    private let lock = NSLock()
    private var values: [Bool] = []
    var all: [Bool] { lock.withLock { values } }
    func add(_ success: Bool) { lock.withLock { values.append(success) } }
}

private func waitUntil(_ condition: () -> Bool) async {
    for _ in 0..<200 where !condition() { try? await Task.sleep(nanoseconds: 10_000_000) }
}

@Suite struct BackgroundRunTests {
    @Test func finishedWorkCompletesOnceWithSuccess() async {
        let calls = Completions()
        _ = BackgroundRun(complete: calls.add) {}
        await waitUntil { !calls.all.isEmpty }
        #expect(calls.all == [true])
    }

    @Test func expiringCompletesAtOnceEvenIfTheWorkIgnoresCancellation() async {
        let calls = Completions()
        let run = BackgroundRun(complete: calls.add) {
            // Like a refresh waiting on a shared, uncancellable request.
            let started = Date()
            while Date().timeIntervalSince(started) < 1 { try? await Task.sleep(nanoseconds: 20_000_000) }
        }
        run.expire()
        #expect(calls.all == [false])
        try? await Task.sleep(nanoseconds: 1_300_000_000)
        #expect(calls.all == [false], "the late finish must not complete the task a second time")
    }

    @Test func expiringAfterFinishingDoesNothing() async {
        let calls = Completions()
        let run = BackgroundRun(complete: calls.add) {}
        await waitUntil { !calls.all.isEmpty }
        run.expire()
        #expect(calls.all == [true])
    }
}
