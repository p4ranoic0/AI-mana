import Foundation
#if canImport(FoundationNetworking)
import FoundationNetworking
#endif
import Testing
@testable import AImanaCore

/// Same rules as the Kotlin `UpdateCheck`: once a day, anonymous, silent on failure, link built from the version.
private final class ReleaseTransport: HTTPTransport, @unchecked Sendable {
    private let lock = NSLock()
    private var replies: [Result<(Int, String), Error>]
    private(set) var urls: [String] = []
    init(_ replies: [Result<(Int, String), Error>]) { self.replies = replies }

    func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let reply = try lock.withLock { () -> Result<(Int, String), Error> in
            urls.append(request.url?.absoluteString ?? "")
            guard !replies.isEmpty else { throw UsageProviderError.network }
            return replies.removeFirst()
        }
        let (status, body) = try reply.get()
        return (Data(body.utf8), HTTPURLResponse(url: request.url!, statusCode: status, httpVersion: nil, headerFields: nil)!)
    }
}

private func release(_ tag: String) -> Result<(Int, String), Error> {
    .success((200, #"{"tag_name":"\#(tag)","html_url":"https://example.com/elsewhere"}"#))
}

private final class Clock: @unchecked Sendable { var now = Date(timeIntervalSince1970: 1_800_000_000) }

@Suite struct UpdateCheckTests {
    let defaults = UserDefaults(suiteName: "aimana-update-\(UUID().uuidString)")!
    private let clock = Clock()

    private func check(_ transport: ReleaseTransport, current: String = "1.2.0") -> UpdateCheck {
        UpdateCheck(transport: transport, currentVersion: current, defaults: defaults) { [clock] in clock.now }
    }

    @Test func aNewerReleaseIsReportedWithALinkBuiltFromItsVersion() async {
        let transport = ReleaseTransport([release("v1.3.0")])
        let update = await check(transport).refresh()
        #expect(update == AppUpdate(version: "1.3.0"))
        #expect(update?.pageURL.absoluteString == "https://github.com/p4ranoic0/AI-mana/releases/tag/v1.3.0")
        #expect(transport.urls == [UpdateCheck.latestURL.absoluteString])
    }

    @Test func theSameOrAnOlderReleaseIsNotAnUpdate() async {
        #expect(await check(ReleaseTransport([release("v1.2.0")])).refresh() == nil)
        clock.now += 2 * 86_400
        #expect(await check(ReleaseTransport([release("v1.1.9")])).refresh() == nil)
    }

    @Test func asksAtMostOnceADayAndRemembersTheAnswer() async {
        let transport = ReleaseTransport([release("v1.3.0"), release("v1.4.0")])
        let first = check(transport)
        _ = await first.refresh()
        clock.now += 3600
        #expect(await first.refresh() == AppUpdate(version: "1.3.0"))
        #expect(transport.urls.count == 1)
        clock.now += 86_400
        #expect(await first.refresh() == AppUpdate(version: "1.4.0"))
    }

    @Test func aFailureKeepsTheLastAnswerAndRetriesWithinTheHour() async {
        _ = await check(ReleaseTransport([release("v1.3.0")])).refresh()
        clock.now += 86_400 + 1
        let failing = ReleaseTransport([.success((500, ""))])
        #expect(await check(failing).refresh() == AppUpdate(version: "1.3.0"))
        clock.now += 3601
        let retry = ReleaseTransport([release("v1.5.0")])
        #expect(await check(retry).refresh() == AppUpdate(version: "1.5.0"))
    }

    @Test func turnedOffItNeitherAsksNorReports() async {
        let transport = ReleaseTransport([release("v1.3.0")])
        let off = check(transport)
        off.isEnabled = false
        #expect(await off.refresh() == nil)
        #expect(transport.urls.isEmpty)
    }

    @Test func versionCodesMatchAndroid() {
        #expect(UpdateCheck.versionCode("v1.2.3") == 10203)
        #expect(UpdateCheck.versionCode("1.3.0") == 10300)
        #expect(UpdateCheck.versionCode("1.3.0-beta") == nil)
        #expect(UpdateCheck.versionCode("1.100.0") == nil)
        #expect(UpdateCheck.versionCode("1.3") == nil)
    }
}
