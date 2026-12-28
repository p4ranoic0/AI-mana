import AImanaCore
import Foundation
import RelayKit
import Testing
@testable import AImana

/// Scripted stand-in for `RelayPublisher`: counts calls, can fail, and can hold a publish open until released.
private final class FakePublish: @unchecked Sendable {
    private let lock = NSLock()
    private var calls = 0
    private var error: (any Error)?
    private var gate: CheckedContinuation<Void, Never>?
    private var holding = false
    let finishedAt = Date(timeIntervalSince1970: 1_800_000_000)

    var callCount: Int { lock.withLock { calls } }
    func fail(with error: (any Error)?) { lock.withLock { self.error = error } }
    func hold() { lock.withLock { holding = true } }
    func release() {
        let continuation = lock.withLock { () -> CheckedContinuation<Void, Never>? in
            holding = false
            defer { gate = nil }
            return gate
        }
        continuation?.resume()
    }

    func callAsFunction(_ paths: RelayPaths, _ options: RelayOptions) async throws -> PublishReport {
        let (failure, mustWait) = lock.withLock { () -> ((any Error)?, Bool) in calls += 1; return (error, holding) }
        if mustWait {
            await withCheckedContinuation { (c: CheckedContinuation<Void, Never>) in
                lock.withLock { gate = c }
            }
        }
        if let failure { throw failure }
        let entry = RelayEntry(providerID: "claude", usage: nil, error: .network)
        return PublishReport(envelope: RelayEnvelope(generatedAt: finishedAt, entries: [entry]),
                             output: options.output, finishedAt: finishedAt)
    }
}

private struct Boom: LocalizedError {
    var errorDescription: String? { "disk full" }
}

/// A controller that reads and writes only inside a temporary directory, never starts its loop, watcher or
/// system probes, and publishes through `fake`.
@MainActor private func makeController(_ fake: FakePublish, in dir: URL) -> RelayController {
    let defaults = UserDefaults(suiteName: "AImanaMacTests.\(UUID().uuidString)")!
    defaults.set(dir.appendingPathComponent("usage-relay.json").path, forKey: MacSettings.outputPathKey)
    defaults.set(dir.appendingPathComponent("state").path, forKey: MacSettings.stateDirKey)
    defaults.set(dir.appendingPathComponent("cache").path, forKey: MacSettings.cacheDirKey)
    return RelayController(defaults: defaults, arguments: [], publish: { try await fake($0, $1) },
                           runsBackgroundWork: false)
}

private func makeTempDirectory() throws -> URL {
    let dir = FileManager.default.temporaryDirectory.appendingPathComponent("AImanaMacTests-\(UUID().uuidString)")
    try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
    return dir
}

@MainActor @Suite struct RelayControllerTests {
    @Test func launchArgumentsRedirectEveryPath() throws {
        let dir = try makeTempDirectory()
        defer { try? FileManager.default.removeItem(at: dir) }
        let controller = makeController(FakePublish(), in: dir)
        #expect(controller.isRedirected)
        #expect(controller.output.path == dir.appendingPathComponent("usage-relay.json").path)
        #expect(controller.paths.stateDirectory.path == dir.appendingPathComponent("state").path)
        #expect(controller.paths.caches.path == dir.appendingPathComponent("cache").path)
        #expect(!controller.isDemo)
    }

    @Test func successfulPublishUpdatesEnvelopeAndLastPublish() async throws {
        let dir = try makeTempDirectory()
        defer { try? FileManager.default.removeItem(at: dir) }
        let fake = FakePublish()
        let controller = makeController(fake, in: dir)
        await controller.publishNow()
        #expect(controller.lastError == nil)
        #expect(controller.envelope?.entries.map(\.providerID) == ["claude"])
        #expect(controller.lastPublish == fake.finishedAt)
        #expect(!controller.isPublishing)
        #expect(fake.callCount == 1)
    }

    @Test func aLaterSuccessClearsAnEarlierError() async throws {
        let dir = try makeTempDirectory()
        defer { try? FileManager.default.removeItem(at: dir) }
        let fake = FakePublish()
        fake.fail(with: Boom())
        let controller = makeController(fake, in: dir)
        await controller.publishNow()
        #expect(controller.lastError != nil)
        fake.fail(with: nil)
        await controller.publishNow()
        #expect(controller.lastError == nil)
        #expect(controller.envelope != nil)
    }

    @Test func failureKeepsTheCause() async throws {
        let dir = try makeTempDirectory()
        defer { try? FileManager.default.removeItem(at: dir) }
        let fake = FakePublish()
        fake.fail(with: Boom())
        let controller = makeController(fake, in: dir)
        await controller.publishNow()
        #expect(controller.lastError?.contains("disk full") == true)
        #expect(controller.envelope == nil)
        #expect(controller.lastPublish == nil)
        #expect(!controller.isPublishing)
    }

    @Test func busyHasItsOwnMessage() async throws {
        let dir = try makeTempDirectory()
        defer { try? FileManager.default.removeItem(at: dir) }
        let fake = FakePublish()
        fake.fail(with: RelayPublishError.busy)
        let controller = makeController(fake, in: dir)
        await controller.publishNow()
        #expect(controller.lastError == String(localized: "Another relay is publishing right now."))
        #expect(controller.lastError?.contains("disk full") == false)

        // A different failure does not reuse the busy text.
        fake.fail(with: Boom())
        await controller.publishNow()
        #expect(controller.lastError != String(localized: "Another relay is publishing right now."))
    }

    @Test func doesNotPublishTwiceAtOnce() async throws {
        let dir = try makeTempDirectory()
        defer { try? FileManager.default.removeItem(at: dir) }
        let fake = FakePublish()
        fake.hold()
        let controller = makeController(fake, in: dir)

        let first = Task { await controller.publishNow() }
        while !controller.isPublishing { await Task.yield() }
        while fake.callCount == 0 { await Task.yield() }

        await controller.publishNow()   // returns at once: one is already running
        #expect(fake.callCount == 1)
        #expect(controller.isPublishing)

        fake.release()
        await first.value
        #expect(!controller.isPublishing)
        #expect(fake.callCount == 1)
        #expect(controller.envelope != nil)
    }

    @Test func demoNeverPublishes() async throws {
        let dir = try makeTempDirectory()
        defer { try? FileManager.default.removeItem(at: dir) }
        let fake = FakePublish()
        let defaults = UserDefaults(suiteName: "AImanaMacTests.\(UUID().uuidString)")!
        defaults.set(dir.appendingPathComponent("usage-relay.json").path, forKey: MacSettings.outputPathKey)
        defaults.set(dir.appendingPathComponent("state").path, forKey: MacSettings.stateDirKey)
        let controller = RelayController(defaults: defaults, arguments: ["-demo"], publish: { try await fake($0, $1) },
                                         runsBackgroundWork: false)
        #expect(controller.isDemo)
        #expect(controller.envelope != nil)   // demo data
        await controller.publishNow()
        #expect(fake.callCount == 0)
        #expect(controller.lastError == nil)
    }
}
