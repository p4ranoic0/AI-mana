import Foundation
import Testing
@testable import AImanaCore

/// Rules the Kotlin side reimplements, checked against the same fixtures its tests read, so the two cannot drift.
private func fixture(_ name: String) throws -> Data {
    try Data(contentsOf: URL(fileURLWithPath: #filePath).deletingLastPathComponent()
        .appendingPathComponent("../../../Fixtures/parity/\(name)").standardizedFileURL)
}

private struct RenewalFixture: Decodable {
    let expirySkewSeconds: Double
    let cooldownSeconds: Double
    let cases: [Case]
    struct Case: Decodable {
        let name: String
        let expiresIn: Double?
        let lastAttemptAgo: Double?
        let attempt: Bool
    }
}

private struct PaletteFixture: Decodable {
    let cases: [Case]
    struct Case: Decodable {
        let id: String
        let extraIndex: Int?
        let dark: Bool
        let shade: String
        let color: String
        let onColor: String
        let capsuleFill: String
        let cardBackground: String?
        let text: String?
    }
}

/// Each 8-bit channel within 1: both sides round from doubles.
private func close(_ color: RGB, _ hex: String) -> Bool {
    guard let value = UInt32(hex, radix: 16) else { return false }
    let expected = RGB(hex: value)
    return [abs(color.r - expected.r), abs(color.g - expected.g), abs(color.b - expected.b)].allSatisfy { $0 * 255 <= 1.0001 }
}

@Suite struct PolicyParityFixtureTests {
    @Test func renewalPolicyMatchesSharedFixture() throws {
        let fixture = try JSONDecoder().decode(RenewalFixture.self, from: fixture("renewal-policy.json"))
        #expect(RenewalPolicy.expirySkew == fixture.expirySkewSeconds)
        #expect(RenewalPolicy.cooldown == fixture.cooldownSeconds)
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        for item in fixture.cases {
            let decision = RenewalPolicy.shouldAttempt(expiresAt: item.expiresIn.map { now.addingTimeInterval($0) },
                                                       lastAttempt: item.lastAttemptAgo.map { now.addingTimeInterval(-$0) },
                                                       now: now)
            #expect(decision == item.attempt, "\(item.name)")
        }
    }

    @Test func brandPaletteMatchesSharedFixture() throws {
        let fixture = try JSONDecoder().decode(PaletteFixture.self, from: fixture("brand-palette.json"))
        #expect(fixture.cases.count >= 40)
        for item in fixture.cases {
            let shade: BrandShade = item.shade == "light" ? .light : .full
            let label = "\(item.id)#\(item.extraIndex.map(String.init) ?? "-") \(item.shade) dark=\(item.dark)"
            let color = BrandPalette.color(item.id, extraIndex: item.extraIndex, shade: shade, dark: item.dark)
            #expect(close(color, item.color), "color \(label)")
            #expect(close(BrandPalette.onColor(color), item.onColor), "onColor \(label)")
            #expect(close(BrandPalette.capsuleFill(item.id, extraIndex: item.extraIndex, shade: shade, dark: item.dark),
                          item.capsuleFill), "capsuleFill \(label)")
            if let card = item.cardBackground {
                #expect(close(BrandPalette.cardBackground(item.id, extraIndex: item.extraIndex, dark: item.dark), card),
                        "cardBackground \(label)")
            }
            if let text = item.text {
                #expect(close(BrandPalette.text(item.id, extraIndex: item.extraIndex, dark: item.dark), text), "text \(label)")
            }
        }
    }
}
