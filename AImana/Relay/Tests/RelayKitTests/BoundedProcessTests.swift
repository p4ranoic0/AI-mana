#if canImport(Darwin)
import Foundation
import Testing
@testable import RelayKit

@Suite struct BoundedProcessTests {
    private let shell = URL(fileURLWithPath: "/bin/sh")

    @Test func reportsTheExitStatusAndOutput() {
        let result = BoundedProcess.run(shell, ["-c", "printf hola; exit 3"], timeout: 5, captureOutput: true)
        #expect(result.status == 3)
        #expect(String(decoding: result.output, as: UTF8.self) == "hola")
    }

    /// More than a pipe buffer holds: waiting for the exit before reading would block forever.
    @Test func readsOutputLargerThanThePipeBuffer() {
        let result = BoundedProcess.run(shell, ["-c", "head -c 300000 /dev/zero"], timeout: 5, captureOutput: true)
        #expect(result.status == 0)
        #expect(result.output.count == 300_000)
    }

    /// Like `security` waiting on a permission dialog nobody answers.
    @Test func stopsAProcessThatOutlivesItsTimeout() {
        let started = Date()
        let result = BoundedProcess.run(shell, ["-c", "sleep 30"], timeout: 0.5)
        #expect(result.status == nil)
        #expect(Date().timeIntervalSince(started) < 5)
    }

    @Test func aMissingExecutableHasNoStatus() {
        let result = BoundedProcess.run(URL(fileURLWithPath: "/nonexistent/tool"), [], timeout: 1)
        #expect(result.status == nil)
    }
}
#endif
