import Foundation

/// An sRGB colour with components in 0...1. Pure maths, so the palette is testable without SwiftUI.
public struct RGB: Equatable, Sendable {
    public var r: Double
    public var g: Double
    public var b: Double

    public init(r: Double, g: Double, b: Double) {
        self.r = min(1, max(0, r))
        self.g = min(1, max(0, g))
        self.b = min(1, max(0, b))
    }

    public init(hex: UInt32) {
        self.init(r: Double((hex >> 16) & 0xFF) / 255, g: Double((hex >> 8) & 0xFF) / 255, b: Double(hex & 0xFF) / 255)
    }

    /// Linear-light sRGB components of a CIELAB (D65) colour, unclamped: any outside 0...1 is out of gamut.
    static func linearComponents(_ lab: Lab) -> (r: Double, g: Double, b: Double) {
        let fy = (lab.l + 16) / 116
        let fx = fy + lab.a / 500
        let fz = fy - lab.b / 200
        func finv(_ t: Double) -> Double { t * t * t > 0.008856 ? t * t * t : (t - 16.0 / 116) / 7.787 }
        let x = finv(fx) * 0.95047, y = finv(fy), z = finv(fz) * 1.08883
        return (3.2404542 * x - 1.5371385 * y - 0.4985314 * z,
                -0.9692660 * x + 1.8760108 * y + 0.0415560 * z,
                0.0556434 * x - 0.2040259 * y + 1.0572252 * z)
    }

    static func inGamut(_ lab: Lab) -> Bool {
        let c = linearComponents(lab)
        return [c.r, c.g, c.b].allSatisfy { $0 >= -0.0005 && $0 <= 1.0005 }
    }

    /// Converts from CIELAB (D65), clamping anything outside the sRGB gamut.
    public init(lab: Lab) {
        let (lr, lg, lb) = Self.linearComponents(lab)
        func gamma(_ c: Double) -> Double {
            let c = min(1, max(0, c))
            return c <= 0.0031308 ? 12.92 * c : 1.055 * pow(c, 1 / 2.4) - 0.055
        }
        self.init(r: gamma(lr), g: gamma(lg), b: gamma(lb))
    }

    private static func linear(_ c: Double) -> Double { c <= 0.04045 ? c / 12.92 : pow((c + 0.055) / 1.055, 2.4) }

    /// WCAG relative luminance.
    public var relativeLuminance: Double {
        0.2126 * Self.linear(r) + 0.7152 * Self.linear(g) + 0.0722 * Self.linear(b)
    }

    public var lab: Lab {
        let lr = Self.linear(r), lg = Self.linear(g), lb = Self.linear(b)
        let x = (0.4124564 * lr + 0.3575761 * lg + 0.1804375 * lb) / 0.95047
        let y = 0.2126729 * lr + 0.7151522 * lg + 0.0721750 * lb
        let z = (0.0193339 * lr + 0.1191920 * lg + 0.9503041 * lb) / 1.08883
        func f(_ t: Double) -> Double { t > 0.008856 ? cbrt(t) : 7.787 * t + 16.0 / 116 }
        return Lab(l: 116 * f(y) - 16, a: 500 * (f(x) - f(y)), b: 200 * (f(y) - f(z)))
    }

    /// Linear blend in sRGB: `amount` 0 keeps self, 1 gives `other`.
    public func mixed(with other: RGB, amount: Double) -> RGB {
        RGB(r: r + (other.r - r) * amount, g: g + (other.g - g) * amount, b: b + (other.b - b) * amount)
    }

    public static let white = RGB(r: 1, g: 1, b: 1)
    public static let black = RGB(r: 0, g: 0, b: 0)
}

public struct Lab: Equatable, Sendable {
    public var l: Double
    public var a: Double
    public var b: Double

    public init(l: Double, a: Double, b: Double) {
        self.l = l
        self.a = a
        self.b = b
    }
}

public enum ColorMath {
    /// WCAG contrast ratio, 1...21.
    public static func contrast(_ x: RGB, _ y: RGB) -> Double {
        let a = x.relativeLuminance, b = y.relativeLuminance
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    /// CIEDE2000 colour difference (Sharma, Wu & Dalal 2005).
    public static func deltaE2000(_ p: Lab, _ q: Lab) -> Double {
        let rad = Double.pi / 180
        let c1 = hypot(p.a, p.b), c2 = hypot(q.a, q.b)
        let cMean = (c1 + c2) / 2
        let g = 0.5 * (1 - sqrt(pow(cMean, 7) / (pow(cMean, 7) + pow(25, 7))))
        let a1 = (1 + g) * p.a, a2 = (1 + g) * q.a
        let cp1 = hypot(a1, p.b), cp2 = hypot(a2, q.b)
        func hue(_ b: Double, _ a: Double) -> Double {
            if a == 0 && b == 0 { return 0 }
            let h = atan2(b, a) / rad
            return h >= 0 ? h : h + 360
        }
        let h1 = hue(p.b, a1), h2 = hue(q.b, a2)
        let dL = q.l - p.l
        let dC = cp2 - cp1
        var dh = 0.0
        if cp1 * cp2 != 0 {
            dh = h2 - h1
            if dh > 180 { dh -= 360 } else if dh < -180 { dh += 360 }
        }
        let dH = 2 * sqrt(cp1 * cp2) * sin(dh / 2 * rad)
        let lMean = (p.l + q.l) / 2
        let cpMean = (cp1 + cp2) / 2
        var hMean = h1 + h2
        if cp1 * cp2 != 0 {
            if abs(h1 - h2) <= 180 { hMean /= 2 }
            else if h1 + h2 < 360 { hMean = (h1 + h2 + 360) / 2 }
            else { hMean = (h1 + h2 - 360) / 2 }
        }
        let t = 1 - 0.17 * cos((hMean - 30) * rad) + 0.24 * cos(2 * hMean * rad)
            + 0.32 * cos((3 * hMean + 6) * rad) - 0.20 * cos((4 * hMean - 63) * rad)
        let dTheta = 30 * exp(-pow((hMean - 275) / 25, 2))
        let rc = 2 * sqrt(pow(cpMean, 7) / (pow(cpMean, 7) + pow(25, 7)))
        let sl = 1 + 0.015 * pow(lMean - 50, 2) / sqrt(20 + pow(lMean - 50, 2))
        let sc = 1 + 0.045 * cpMean
        let sh = 1 + 0.015 * cpMean * t
        let rt = -sin(2 * dTheta * rad) * rc
        return sqrt(pow(dL / sl, 2) + pow(dC / sc, 2) + pow(dH / sh, 2) + rt * (dC / sc) * (dH / sh))
    }
}

/// Which tone of a provider's brand colour a usage window uses.
public enum BrandShade: Sendable {
    case full, light

    public static func `for`(_ kind: UsageWindow.Kind) -> BrandShade {
        switch kind {
        case .weekly, .model: .light
        case .session, .modelSession, .spendLimit, .freeRequests, .monthly: .full
        }
    }
}

/// One brand colour per AI, and every tone derived from it, for light and dark appearance.
public enum BrandPalette {
    public static let ink = RGB(hex: 0x0E0F13)
    public static let cream = RGB(hex: 0xFBF6EE)

    private static let brands: [String: UInt32] = [
        "claude": 0xD97757,
        "codex": 0x0D0D0D,
        "deepseek": 0x4D6BFE,
        "openrouter": 0x2D2A7A,
        "copilot": 0x8957E5,
        "moonshot": 0x1C2541,
        "xai": 0x3F342C,
    ]
    /// AI·mana's own neutrals for extra and unknown providers: never another AI's colour.
    private static let neutrals: [UInt32] = [0x7D8796, 0x4F9A8A]

    public static func base(_ providerID: String, extraIndex: Int?) -> RGB {
        if let extraIndex { return RGB(hex: neutrals[min(extraIndex, neutrals.count - 1)]) }
        return RGB(hex: brands[providerID] ?? neutrals[0])
    }

    private static let darkChromaBoost = 3.5

    /// Brands darker than this flip their lightness in dark mode. Copilot's violet (L* ≈ 48) still reads on a dark
    /// card and keeps its own colour.
    private static let darkFlipLightness = 35.0
    /// Tinted near-blacks (Moonshot, xAI) stop at this lightness so their hue still fits in sRGB; neutral Codex goes
    /// on to near white.
    private static let tintedChroma = 8.0
    private static let tintedFlipCap = 78.0
    /// A dark brand with real colour (OpenRouter's indigo) lands mid-tone: lifted to near white it turns the same pale
    /// blue as Moonshot.
    private static let chromaticChroma = 25.0
    private static let chromaticFlipLightness = 62.0

    /// Near-black brands flip their lightness in dark mode (keeping their hue) so they stay visible and apart.
    private static func full(_ providerID: String, extraIndex: Int?, dark: Bool) -> RGB {
        let brand = base(providerID, extraIndex: extraIndex)
        guard dark else { return brand }
        let lab = brand.lab
        guard lab.l < darkFlipLightness else { return brand }
        // Chroma is boosted so a near-black brand's faint hue survives on a dark card, then pulled back until the
        // colour fits sRGB: clamping an out-of-gamut colour shifts its hue (OpenRouter's indigo became sky blue).
        let chroma = hypot(lab.a, lab.b)
        let l = chroma > chromaticChroma ? chromaticFlipLightness
            : chroma > tintedChroma ? min(tintedFlipCap, max(70, 100 - lab.l)) : max(70, 100 - lab.l)
        var scale = darkChromaBoost
        while scale > 0 && !RGB.inGamut(Lab(l: l, a: lab.a * scale, b: lab.b * scale)) { scale -= 0.05 }
        scale = max(0, scale)
        return RGB(lab: Lab(l: l, a: lab.a * scale, b: lab.b * scale))
    }

    public static func color(_ providerID: String, extraIndex: Int?, shade: BrandShade, dark: Bool) -> RGB {
        let tone = full(providerID, extraIndex: extraIndex, dark: dark)
        switch shade {
        case .full: return tone
        case .light: return dark ? tone.mixed(with: ink, amount: 0.4) : tone.mixed(with: .white, amount: 0.45)
        }
    }

    /// Ink or cream, whichever reads better on a filled brand tone (a near-black Codex capsule needs cream).
    public static func onColor(_ fill: RGB) -> RGB {
        ColorMath.contrast(ink, fill) >= ColorMath.contrast(cream, fill) ? ink : cream
    }

    /// A filled capsule in the brand tone, nudged lighter or darker only as far as its ink/cream label needs to
    /// read at 4.5:1. Mid-luminance brands (DeepSeek blue, Claude terracotta) can't host either label as-is.
    public static func capsuleFill(_ providerID: String, extraIndex: Int?, shade: BrandShade, dark: Bool) -> RGB {
        let tone = color(providerID, extraIndex: extraIndex, shade: shade, dark: dark)
        func nudge(toward target: RGB, label: RGB) -> (RGB, Double) {
            var step = 0.0
            var fill = tone
            while ColorMath.contrast(label, fill) < 4.5 && step < 1 {
                step += 0.02
                fill = tone.mixed(with: target, amount: step)
            }
            return (fill, step)
        }
        let lighter = nudge(toward: .white, label: ink)
        let darker = nudge(toward: .black, label: cream)
        return lighter.1 <= darker.1 ? lighter.0 : darker.0
    }

    public static func cardBackground(_ providerID: String, extraIndex: Int?, dark: Bool) -> RGB {
        let tone = full(providerID, extraIndex: extraIndex, dark: dark)
        return dark ? ink.mixed(with: tone, amount: 0.18) : tone.mixed(with: .white, amount: 0.78)
    }

    /// The brand tone, darkened (light mode) or lightened (dark mode) until it reads at 4.5:1 on its card.
    public static func text(_ providerID: String, extraIndex: Int?, dark: Bool) -> RGB {
        let card = cardBackground(providerID, extraIndex: extraIndex, dark: dark)
        let start = full(providerID, extraIndex: extraIndex, dark: dark)
        let target = dark ? RGB.white : RGB.black
        var step = 0.0
        var tone = start
        while ColorMath.contrast(tone, card) < 4.5 && step < 1 {
            step += 0.05
            tone = start.mixed(with: target, amount: step)
        }
        return tone
    }
}

/// Status colours for the pace chip and warning text, kept apart from every brand colour. Same values as Android.
public enum StatusPalette {
    public static func ink(_ severity: UsageSeverity, dark: Bool) -> RGB {
        switch (severity, dark) {
        case (.normal, false): RGB(hex: 0x0D662E)
        case (.warning, false): RGB(hex: 0x874505)
        case (.critical, false): RGB(hex: 0xA6141F)
        // Light tints: the system green/orange/red only reach ~3:1 on the dark brand cards.
        case (.normal, true): RGB(hex: 0x84D49B)
        case (.warning, true): RGB(hex: 0xFFC58B)
        case (.critical, true): RGB(hex: 0xFFA8AE)
        }
    }

    /// In light mode the chip sits on a white base so its word still reads on the greyer cards (Codex, Moonshot).
    public static func chipBaseOpacity(dark: Bool) -> Double { dark ? 0 : 0.8 }
    public static func chipTintOpacity(dark: Bool) -> Double { dark ? 0.15 : 0.12 }

    /// The chip's resulting fill over a card, for contrast checks.
    public static func chipBackground(_ severity: UsageSeverity, on card: RGB, dark: Bool) -> RGB {
        let base = card.mixed(with: .white, amount: chipBaseOpacity(dark: dark))
        return base.mixed(with: ink(severity, dark: dark), amount: chipTintOpacity(dark: dark))
    }
}
