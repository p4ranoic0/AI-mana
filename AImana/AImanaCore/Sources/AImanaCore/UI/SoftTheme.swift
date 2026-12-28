#if canImport(SwiftUI)
import SwiftUI

public enum SoftTheme {
    public static let cream = Color(red: 251 / 255, green: 246 / 255, blue: 238 / 255)
    public static let ink = Color(red: 14 / 255, green: 15 / 255, blue: 19 / 255)
    /// AI·mana's own neutral for general chrome (settings rows, tab bar, hero): never an AI's brand colour.
    public static let chrome = Color(light: RGB(hex: 0xB9B4AC), dark: RGB(hex: 0x8E8A84))
    /// Controls and links: ink on light, cream on dark.
    public static let neutralAccent = Color(light: BrandPalette.ink, dark: BrandPalette.cream)
    public static let cardRadius: CGFloat = 22
    public static let innerRadius: CGFloat = 12
    public static let cardPadding: CGFloat = 20

    /// Text contrast stays readable on cream while progress fills keep their vivid severity tint.
    public static func statusTextColor(_ severity: UsageSeverity, scheme: ColorScheme) -> Color {
        let c = StatusPalette.ink(severity, dark: scheme == .dark)
        return Color(red: c.r, green: c.g, blue: c.b)
    }

    /// The one background for grouped rows (Settings, chips that need a neutral base).
    public static func rowFill(_ scheme: ColorScheme) -> Color {
        chrome.opacity(scheme == .dark ? 0.12 : 0.18)
    }

    public enum Space {
        public static let xs: CGFloat = 4
        public static let sm: CGFloat = 8
        public static let md: CGFloat = 12
        public static let lg: CGFloat = 16
        public static let xl: CGFloat = 24
        public static let xxl: CGFloat = 32
    }

    public enum TextStyle {
        case hero, metric, title, headline, body, callout, caption

        fileprivate var size: CGFloat {
            switch self {
            case .hero: 56
            case .metric: 32
            case .title: 28
            case .headline: 20
            case .body: 16
            case .callout: 14
            case .caption: 13
            }
        }

        fileprivate var weight: Font.Weight {
            switch self {
            case .hero, .metric, .title: .bold
            case .headline, .callout: .semibold
            case .body, .caption: .regular
            }
        }
    }

    public static func canvas(_ scheme: ColorScheme) -> Color { scheme == .dark ? ink : cream }

    private static func extraProviderIndex(_ id: String) -> Int? {
        let ids = (Bundle.main.object(forInfoDictionaryKey: "AImanaExtraProviderIDs") as? String ?? "")
            .split(separator: ",").map(String.init)
        return ids.firstIndex(of: id)
    }

    public static func laneTint(providerID: String, kind: UsageWindow.Kind) -> Color {
        brand(providerID, shade: BrandShade.for(kind))
    }

    /// The AI's brand colour: the same in every surface, adapted to light and dark appearance.
    public static func providerTint(_ providerID: String) -> Color { brand(providerID, shade: .full) }

    /// A filled lane capsule in the brand tone, adjusted so `laneCapsuleText` reads on it at 4.5:1.
    public static func laneCapsule(providerID: String, kind: UsageWindow.Kind) -> Color {
        let index = extraProviderIndex(providerID), shade = BrandShade.for(kind)
        return Color(light: BrandPalette.capsuleFill(providerID, extraIndex: index, shade: shade, dark: false),
                     dark: BrandPalette.capsuleFill(providerID, extraIndex: index, shade: shade, dark: true))
    }

    /// Ink or cream, whichever reads on `laneCapsule`.
    public static func laneCapsuleText(providerID: String, kind: UsageWindow.Kind) -> Color {
        let index = extraProviderIndex(providerID), shade = BrandShade.for(kind)
        return Color(
            light: BrandPalette.onColor(BrandPalette.capsuleFill(providerID, extraIndex: index, shade: shade, dark: false)),
            dark: BrandPalette.onColor(BrandPalette.capsuleFill(providerID, extraIndex: index, shade: shade, dark: true)))
    }

    /// Brand-coloured text that reads at 4.5:1 on the provider's card.
    public static func brandText(_ providerID: String) -> Color {
        let index = extraProviderIndex(providerID)
        return Color(light: BrandPalette.text(providerID, extraIndex: index, dark: false),
                     dark: BrandPalette.text(providerID, extraIndex: index, dark: true))
    }

    private static func brand(_ providerID: String, shade: BrandShade) -> Color {
        let index = extraProviderIndex(providerID)
        return Color(light: BrandPalette.color(providerID, extraIndex: index, shade: shade, dark: false),
                     dark: BrandPalette.color(providerID, extraIndex: index, shade: shade, dark: true))
    }

    public static func providerSymbol(_ providerID: String) -> String {
        if let index = extraProviderIndex(providerID) { return index == 0 ? "bolt" : "arrow.up.circle" }
        return switch providerID {
        case "claude": "sparkle"
        case "codex": "chevron.left.forwardslash.chevron.right"
        case "openrouter": "arrow.triangle.branch"
        case "deepseek": "fish"
        case "moonshot": "moon.stars"
        case "xai": "x.squareroot"
        case "copilot": "airplane"
        default: "cpu"
        }
    }

    public static func windowSymbol(_ kind: UsageWindow.Kind) -> String {
        switch kind {
        case .session: "timer"
        case .weekly, .monthly: "calendar"
        case .model, .modelSession: "cpu"
        case .spendLimit: "dollarsign.circle"
        case .freeRequests: "gift"
        }
    }
}

public extension Color {
    /// A colour that follows the system appearance. watchOS is always dark.
    init(light: RGB, dark: RGB) {
        #if os(watchOS)
        self.init(red: dark.r, green: dark.g, blue: dark.b)
        #elseif canImport(UIKit)
        self.init(uiColor: UIColor { traits in
            let c = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(red: c.r, green: c.g, blue: c.b, alpha: 1)
        })
        #elseif canImport(AppKit)
        self.init(nsColor: NSColor(name: nil) { appearance in
            let c = appearance.bestMatch(from: [.darkAqua, .aqua]) == .darkAqua ? dark : light
            return NSColor(srgbRed: c.r, green: c.g, blue: c.b, alpha: 1)
        })
        #else
        self.init(red: light.r, green: light.g, blue: light.b)
        #endif
    }
}

public extension View {
    func softSurface(tint: Color = .clear, radius: CGFloat = SoftTheme.cardRadius) -> some View {
        modifier(SoftSurfaceModifier(tint: tint, radius: radius))
    }

    func softText(_ style: SoftTheme.TextStyle) -> some View {
        modifier(SoftTextModifier(style: style))
    }
}

private struct SoftTextModifier: ViewModifier {
    @ScaledMetric(relativeTo: .body) private var scale: CGFloat = 1
    let style: SoftTheme.TextStyle

    func body(content: Content) -> some View {
        content.font(.system(size: style.size * scale, weight: style.weight, design: .rounded))
    }
}

public struct SoftIconBadge: View {
    @Environment(\.colorScheme) private var scheme
    public let symbol: String
    public let tint: Color
    public let size: CGFloat

    public init(_ symbol: String, tint: Color, size: CGFloat = 32) {
        self.symbol = symbol
        self.tint = tint
        self.size = size
    }

    public var body: some View {
        Image(systemName: symbol)
            .font(.system(size: size * 0.46, weight: .medium))
            .symbolRenderingMode(.hierarchical)
            .foregroundStyle(scheme == .dark ? SoftTheme.cream : SoftTheme.ink)
            .frame(width: size, height: size)
            .background(tint.opacity(0.30), in: Circle())
            .accessibilityHidden(true)
    }
}

private struct SoftSurfaceModifier: ViewModifier {
    @Environment(\.colorScheme) private var scheme
    let tint: Color
    let radius: CGFloat

    @ViewBuilder func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: radius, style: .continuous)
        if #available(iOS 26.0, macOS 26.0, watchOS 26.0, *) {
            GlassEffectContainer {
                content
                    .background(tint.opacity(scheme == .dark ? 0.18 : 0.22), in: shape)
                    .glassEffect(.regular, in: shape)
                    .overlay(shape.strokeBorder(.primary.opacity(0.07), lineWidth: 0.5))
            }
        } else {
            content
                .background(.ultraThinMaterial, in: shape)
                .background(tint.opacity(scheme == .dark ? 0.18 : 0.22), in: shape)
                .overlay(shape.strokeBorder(.primary.opacity(0.08), lineWidth: 0.5))
        }
    }
}

/// The app's name with "AI" in the icon's coral. In SF the capital I and a lowercase l are the same stroke, so a
/// plain "AImana" reads as "Almana"; the colour split keeps "AI" visibly its own word.
public struct BrandWordmark: View {
    public static let coral = Color(red: 240 / 255, green: 126 / 255, blue: 103 / 255)
    private let font: Font

    public init(font: Font = .system(.headline, design: .rounded, weight: .bold)) {
        self.font = font
    }

    public var body: some View {
        (Text(verbatim: "AI").foregroundStyle(Self.coral) + Text(verbatim: "mana"))
            .font(font)
            .accessibilityLabel(Text(verbatim: "AImana"))
    }
}
#endif
