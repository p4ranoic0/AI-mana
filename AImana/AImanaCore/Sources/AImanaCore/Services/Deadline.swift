import Foundation

/// Returns when `work` finishes or after `seconds`, whichever comes first, without cancelling `work`.
/// Widget reloads use it to hand the timeline back in time while a fetch (and a renewed refresh token's save) goes on.
public func withDeadline(_ seconds: TimeInterval, _ work: @escaping @Sendable () async -> Void) async {
    let once = DeadlineOnce()
    await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
        Task {
            await work()
            if once.claim() { continuation.resume() }
        }
        Task {
            try? await Task.sleep(nanoseconds: UInt64(max(0, seconds) * 1_000_000_000))
            if once.claim() { continuation.resume() }
        }
    }
}

private final class DeadlineOnce: @unchecked Sendable {
    private let lock = NSLock()
    private var claimed = false
    func claim() -> Bool { lock.withLock { defer { claimed = true }; return !claimed } }
}
