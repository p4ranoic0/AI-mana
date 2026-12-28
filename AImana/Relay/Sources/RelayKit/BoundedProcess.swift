import Foundation

/// Runs a helper tool with a time limit. Output is read while the tool runs, so a tool that writes more than a pipe
/// buffer holds cannot block, and a tool that never exits (a Keychain permission dialog nobody answers) is stopped
/// instead of hanging the relay.
public enum BoundedProcess {
    public struct Result: Sendable {
        /// Nil when the tool could not start or ran past the timeout.
        public let status: Int32?
        /// Standard output, when captured. Empty otherwise.
        public let output: Data
    }

    /// Collects the output from a reader thread.
    private final class Output: @unchecked Sendable {
        private let lock = NSLock()
        private var data = Data()
        var value: Data { lock.withLock { data } }
        func set(_ value: Data) { lock.withLock { data = value } }
    }

    public static func run(_ executable: URL, _ arguments: [String], timeout: TimeInterval,
                           captureOutput: Bool = false, environment: [String: String]? = nil) -> Result {
        let process = Process()
        process.executableURL = executable
        process.arguments = arguments
        if let environment { process.environment = environment }
        process.standardInput = FileHandle.nullDevice
        process.standardError = FileHandle.nullDevice
        let pipe = captureOutput ? Pipe() : nil
        process.standardOutput = pipe ?? FileHandle.nullDevice

        let exited = DispatchSemaphore(value: 0)
        process.terminationHandler = { _ in exited.signal() }
        guard (try? process.run()) != nil else { return Result(status: nil, output: Data()) }

        let output = Output()
        let drained = DispatchSemaphore(value: 0)
        if let pipe {
            Thread.detachNewThread {
                output.set(pipe.fileHandleForReading.readDataToEndOfFile())
                drained.signal()
            }
        } else {
            drained.signal()
        }

        guard exited.wait(timeout: .now() + timeout) == .success else {
            stop(process, exited: exited)
            return Result(status: nil, output: Data())
        }
        // A child the tool left running can keep the pipe open: do not wait for it past a short grace.
        _ = drained.wait(timeout: .now() + 2)
        return Result(status: process.terminationStatus, output: output.value)
    }

    private static func stop(_ process: Process, exited: DispatchSemaphore) {
        process.terminate()
        guard exited.wait(timeout: .now() + 2) != .success else { return }
        #if canImport(Darwin)
        kill(process.processIdentifier, SIGKILL)
        #endif
    }
}
