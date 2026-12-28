import Foundation
#if canImport(FoundationNetworking)
import FoundationNetworking
#endif

/// A published release newer than the running app. The page is built from the version, never taken from the response.
public struct AppUpdate: Equatable, Sendable {
    public let version: String
    public init(version: String) { self.version = version }
    public var pageURL: URL { UpdateCheck.releasesURL.appendingPathComponent("tag/v\(version)") }
}

/// Asks GitHub for the latest public release at most once a day, so an install that fell behind says so (the Mac has
/// no auto-updater). Anonymous request, no identifiers; failures are silent and keep the last answer. Can be turned
/// off. Same rules and stored meaning as the Kotlin `UpdateCheck`.
public final class UpdateCheck: @unchecked Sendable {
    public static let latestURL = URL(string: "https://api.github.com/repos/p4ranoic0/AI-mana/releases/latest")!
    static let releasesURL = URL(string: "https://github.com/p4ranoic0/AI-mana/releases")!
    static let interval: TimeInterval = 24 * 3600
    private static let retry: TimeInterval = 3600
    private static let offKey = "updates.off"
    private static let latestKey = "updates.latest"
    private static let checkedKey = "updates.checkedAt"

    private let transport: any HTTPTransport
    private let currentVersion: String
    private let defaults: UserDefaults
    private let clock: @Sendable () -> Date

    public init(transport: any HTTPTransport = URLSessionTransport(requestTimeout: 15, resourceTimeout: 30),
                currentVersion: String, defaults: UserDefaults = .standard,
                clock: @escaping @Sendable () -> Date = { Date() }) {
        self.transport = transport
        self.currentVersion = currentVersion
        self.defaults = defaults
        self.clock = clock
    }

    public var isEnabled: Bool {
        get { !defaults.bool(forKey: Self.offKey) }
        set { newValue ? defaults.removeObject(forKey: Self.offKey) : defaults.set(true, forKey: Self.offKey) }
    }

    /// The remembered answer, without asking the network.
    public func available() -> AppUpdate? {
        guard isEnabled, defaults.object(forKey: Self.latestKey) != nil,
              let current = Self.versionCode(currentVersion) else { return nil }
        let latest = defaults.integer(forKey: Self.latestKey)
        return latest > current ? AppUpdate(version: Self.versionName(latest)) : nil
    }

    public func refresh() async -> AppUpdate? {
        guard isEnabled else { return nil }
        let now = clock()
        if let checked = defaults.object(forKey: Self.checkedKey) as? Double {
            let last = Date(timeIntervalSince1970: checked)
            // A check in the future means the clock moved: ask again.
            if last > now.addingTimeInterval(-Self.interval), last <= now { return available() }
        }
        if let latest = await fetchLatest() {
            defaults.set(latest, forKey: Self.latestKey)
            defaults.set(now.timeIntervalSince1970, forKey: Self.checkedKey)
        } else {
            // Try again in an hour rather than tomorrow.
            defaults.set(now.addingTimeInterval(-Self.interval + Self.retry).timeIntervalSince1970, forKey: Self.checkedKey)
        }
        return available()
    }

    private func fetchLatest() async -> Int? {
        var request = URLRequest(url: Self.latestURL)
        request.setValue("application/vnd.github+json", forHTTPHeaderField: "Accept")
        guard let (data, response) = try? await transport.send(request), response.statusCode == 200,
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let tag = json["tag_name"] as? String else { return nil }
        return Self.versionCode(tag)
    }

    /// "v1.2.3" → 10203, like Android's versionCode. Pre-releases and parts over 99 are not comparable: nil.
    public static func versionCode(_ version: String) -> Int? {
        let parts = (version.hasPrefix("v") ? String(version.dropFirst()) : version).split(separator: ".", omittingEmptySubsequences: false)
        guard parts.count == 3 else { return nil }
        var numbers: [Int] = []
        for part in parts {
            guard !part.isEmpty, part.allSatisfy(\.isASCII), part.allSatisfy(\.isNumber),
                  let value = Int(part), (0...99).contains(value) else { return nil }
            numbers.append(value)
        }
        return numbers[0] * 10_000 + numbers[1] * 100 + numbers[2]
    }

    private static func versionName(_ code: Int) -> String { "\(code / 10_000).\(code / 100 % 100).\(code % 100)" }
}
