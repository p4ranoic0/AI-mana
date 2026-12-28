import Foundation
import Testing
@testable import AImanaCore

@Suite struct BrandPaletteTests {
    static let brands: [String: UInt32] = [
        "claude": 0xD97757, "codex": 0x0D0D0D, "deepseek": 0x4D6BFE, "openrouter": 0x2D2A7A,
        "copilot": 0x8957E5, "moonshot": 0x1C2541, "xai": 0x3F342C,
    ]
    static let darkBrands = ["codex", "moonshot", "xai"]

    @Test func deltaE2000MatchesSharmaReference() {
        let a = Lab(l: 50, a: 2.6772, b: -79.7751)
        let b = Lab(l: 50, a: 0, b: -82.7485)
        #expect(abs(ColorMath.deltaE2000(a, b) - 2.0425) < 0.001)
    }

    @Test func labRoundTrips() {
        for hex in Self.brands.values {
            let rgb = RGB(hex: hex)
            let back = RGB(lab: rgb.lab)
            #expect(abs(back.r - rgb.r) < 0.002 && abs(back.g - rgb.g) < 0.002 && abs(back.b - rgb.b) < 0.002)
        }
    }

    @Test func eachProviderResolvesToItsBrand() {
        for (id, hex) in Self.brands {
            #expect(BrandPalette.base(id, extraIndex: nil) == RGB(hex: hex), "\(id)")
            #expect(BrandPalette.color(id, extraIndex: nil, shade: .full, dark: false) == RGB(hex: hex), "\(id)")
        }
    }

    @Test(arguments: [false, true])
    func darkBrandsStayApart(dark: Bool) {
        for (i, x) in Self.darkBrands.enumerated() {
            for y in Self.darkBrands.dropFirst(i + 1) {
                let dx = BrandPalette.color(x, extraIndex: nil, shade: .full, dark: dark)
                let dy = BrandPalette.color(y, extraIndex: nil, shade: .full, dark: dark)
                #expect(ColorMath.deltaE2000(dx.lab, dy.lab) >= 12, "\(x) vs \(y) dark=\(dark)")
            }
        }
    }

    /// Every pair of AIs, not just the near-black ones: DeepSeek and OpenRouter once shared the same blue.
    @Test(arguments: [false, true])
    func allBrandsStayApart(dark: Bool) {
        let ids = Self.brands.keys.sorted()
        for (i, x) in ids.enumerated() {
            for y in ids.dropFirst(i + 1) {
                let dx = BrandPalette.color(x, extraIndex: nil, shade: .full, dark: dark)
                let dy = BrandPalette.color(y, extraIndex: nil, shade: .full, dark: dark)
                let delta = ColorMath.deltaE2000(dx.lab, dy.lab)
                #expect(delta >= 10, "\(x) vs \(y) = \(delta) dark=\(dark)")
            }
        }
    }

    /// Lightening a dark brand for dark mode must keep its hue and stay inside sRGB: Copilot once clipped to pure
    /// blue #0000FF and OpenRouter to sky blue, losing their identity.
    @Test func darkModeKeepsEachBrandsHue() {
        func hue(_ lab: Lab) -> Double { let h = atan2(lab.b, lab.a) * 180 / .pi; return h < 0 ? h + 360 : h }
        for (id, hex) in Self.brands {
            let brand = RGB(hex: hex).lab
            guard hypot(brand.a, brand.b) > 15 else { continue }
            let dark = BrandPalette.color(id, extraIndex: nil, shade: .full, dark: true).lab
            var diff = abs(hue(dark) - hue(brand))
            if diff > 180 { diff = 360 - diff }
            #expect(diff <= 12, "\(id) hue moved \(diff) degrees")
        }
    }

    @Test func saturatedMidToneBrandsKeepTheirColourInDarkMode() {
        for id in ["copilot", "deepseek", "claude"] {
            #expect(BrandPalette.color(id, extraIndex: nil, shade: .full, dark: true) == RGB(hex: Self.brands[id]!), "\(id)")
        }
    }

    @Test func darkBrandsLightenInDarkMode() {
        for id in Self.darkBrands {
            #expect(BrandPalette.color(id, extraIndex: nil, shade: .full, dark: true).lab.l >= 70, "\(id)")
        }
    }

    @Test(arguments: [false, true])
    func brandTextIsReadableOnItsCard(dark: Bool) {
        for id in Array(Self.brands.keys) + ["unknown"] {
            let text = BrandPalette.text(id, extraIndex: nil, dark: dark)
            let card = BrandPalette.cardBackground(id, extraIndex: nil, dark: dark)
            #expect(ColorMath.contrast(text, card) >= 4.5, "\(id) dark=\(dark)")
        }
    }

    @Test func lightShadeDiffersFromFull() {
        for dark in [false, true] {
            for id in Self.brands.keys {
                let full = BrandPalette.color(id, extraIndex: nil, shade: .full, dark: dark)
                let light = BrandPalette.color(id, extraIndex: nil, shade: .light, dark: dark)
                #expect(ColorMath.deltaE2000(full.lab, light.lab) >= 8, "\(id) dark=\(dark)")
            }
        }
    }

    /// Text drawn on a filled brand capsule (e.g. Codex near-black) must flip to cream when the fill is dark.
    @Test(arguments: [false, true])
    func textOnFilledBrandToneIsReadable(dark: Bool) {
        for id in Array(Self.brands.keys) + ["unknown"] {
            for shade in [BrandShade.full, .light] {
                let fill = BrandPalette.capsuleFill(id, extraIndex: nil, shade: shade, dark: dark)
                #expect(ColorMath.contrast(BrandPalette.onColor(fill), fill) >= 4.5, "\(id) \(shade) dark=\(dark)")
            }
            let full = BrandPalette.capsuleFill(id, extraIndex: nil, shade: .full, dark: dark)
            let light = BrandPalette.capsuleFill(id, extraIndex: nil, shade: .light, dark: dark)
            #expect(ColorMath.deltaE2000(full.lab, light.lab) >= 5, "\(id) session vs weekly capsule dark=\(dark)")
        }
    }

    /// In dark mode the flipped near-black brands keep a visible hue on their (mostly dark) cards.
    @Test func darkBrandCardsStayApartInDarkMode() {
        for (i, x) in Self.darkBrands.enumerated() {
            for y in Self.darkBrands.dropFirst(i + 1) {
                let cx = BrandPalette.cardBackground(x, extraIndex: nil, dark: true)
                let cy = BrandPalette.cardBackground(y, extraIndex: nil, dark: true)
                #expect(ColorMath.deltaE2000(cx.lab, cy.lab) >= 6, "\(x) vs \(y) = \(ColorMath.deltaE2000(cx.lab, cy.lab))")
            }
        }
    }

    @Test func extrasUseTwoDistinctNeutralsAndUnknownUsesTheFirst() {
        let first = BrandPalette.base("anything", extraIndex: 0)
        let second = BrandPalette.base("anything", extraIndex: 1)
        #expect(ColorMath.deltaE2000(first.lab, second.lab) >= 12)
        #expect(BrandPalette.base("anything", extraIndex: 3) == second)
        #expect(BrandPalette.base("unknown-provider", extraIndex: nil) == first)
        for hex in Self.brands.values { #expect(first != RGB(hex: hex) && second != RGB(hex: hex)) }
    }

    @Test func windowKindsPickTheirShade() {
        #expect(BrandShade.for(.session) == .full)
        #expect(BrandShade.for(.modelSession("Opus")) == .full)
        #expect(BrandShade.for(.spendLimit) == .full)
        #expect(BrandShade.for(.freeRequests) == .full)
        #expect(BrandShade.for(.monthly) == .full)
        #expect(BrandShade.for(.weekly) == .light)
        #expect(BrandShade.for(.model("Opus")) == .light)
    }
}

@Suite struct StatusPaletteTests {
    /// The pace chip's word sits on a faint fill of its own colour over each AI's card: it must read at 4.5:1 on all.
    @Test(arguments: [false, true])
    func statusChipIsReadableOnEveryBrandCard(dark: Bool) {
        for id in ["claude", "codex", "deepseek", "openrouter", "copilot", "moonshot", "xai", "unknown"] {
            let card = BrandPalette.cardBackground(id, extraIndex: nil, dark: dark)
            for severity in [UsageSeverity.normal, .warning, .critical] {
                let ink = StatusPalette.ink(severity, dark: dark)
                let chip = StatusPalette.chipBackground(severity, on: card, dark: dark)
                #expect(ColorMath.contrast(ink, chip) >= 4.5, "\(id) \(severity) dark=\(dark)")
            }
        }
    }
}
