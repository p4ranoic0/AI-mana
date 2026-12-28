import Foundation

/// Runs the work of a background task whose time the system can cut short. `complete` is called exactly once:
/// with `true` when the work finishes, or with `false` as soon as `expire()` is called, whichever comes first.
///
/// Cancellation alone is not enough: a refresh can be waiting on a request shared with the foreground, which does
/// not stop when the background task is cancelled. Completing late makes iOS shrink the app's refresh budget.
public final class BackgroundRun: @unchecked Sendable {
    private let lock = NSLock()
    private var completion: (@Sendable (Bool) -> Void)?
    private var work: Task<Void, Never>?

    public init(complete: @escaping @Sendable (Bool) -> Void, work: @escaping @Sendable () async -> Void) {
        completion = complete
        let task = Task { [self] in  // Strong: the run lives until its work ends, with or without a caller.
            await work()
            finish(!Task.isCancelled)
        }
        lock.withLock { self.work = task }
    }

    /// The system's time is up: stop the work and report the task as not completed, now.
    public func expire() {
        lock.withLock { work }?.cancel()
        finish(false)
    }

    private func finish(_ success: Bool) {
        let complete = lock.withLock { () -> (@Sendable (Bool) -> Void)? in
            defer { completion = nil }
            return completion
        }
        complete?(success)
    }
}
