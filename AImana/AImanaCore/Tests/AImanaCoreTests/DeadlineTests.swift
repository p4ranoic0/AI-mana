import Foundation
import Testing
@testable import AImanaCore

/// Counts how a piece of work ended, from any task.
private final class Flag: @unchecked Sendable {
    private let lock = NSLock()
    private var finished = false
    private var cancelled = false
    func finish() { lock.withLock { finished = true } }
    func cancel() { lock.withLock { cancelled = true } }
    var didFinish: Bool { lock.withLock { finished } }
    var wasCancelled: Bool { lock.withLock { cancelled } }
}

@Suite struct DeadlineTests {
    @Test func returnsAsSoonAsTheWorkFinishes() async {
        let flag = Flag()
        let start = Date()
        await withDeadline(30) { flag.finish() }
        #expect(flag.didFinish)
        #expect(Date().timeIntervalSince(start) < 5)
    }

    @Test func returnsAtTheDeadlineWithoutCancellingSlowWork() async throws {
        let flag = Flag()
        let start = Date()
        await withDeadline(0.1) {
            do { try await Task.sleep(nanoseconds: 3_000_000_000) } catch { flag.cancel(); return }
            flag.finish()
        }
        // Handed back at the deadline, well before the work ends (wide margins: CI machines can be slow).
        #expect(Date().timeIntervalSince(start) < 2)
        #expect(!flag.didFinish)
        // The work keeps running past the deadline and completes: it was never cancelled.
        for _ in 0..<200 where !flag.didFinish { try await Task.sleep(nanoseconds: 50_000_000) }
        #expect(flag.didFinish)
        #expect(!flag.wasCancelled)
    }

    @Test func resumesExactlyOnceWhenBothFinishTogether() async {
        // A zero deadline races the work; a double resume would trap.
        for _ in 0..<50 { await withDeadline(0) { } }
    }
}
