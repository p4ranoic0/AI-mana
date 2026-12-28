#if canImport(SwiftUI)
import SwiftUI

/// Pace summary: a status chip (icon + state word on a tinted capsule) and the rest in secondary text.
/// Never colour-only, and the chip never uses an AI's brand colour.
public struct PaceLine: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.colorScheme) private var scheme
    public let pace: UsagePace
    public let now: Date
    public let compact: Bool
    /// The chip on its own line and the rest under it, without "·". Widgets keep the single line (`false`).
    public let stacked: Bool

    public init(pace: UsagePace, now: Date = Date(), compact: Bool = false, stacked: Bool = false) {
        self.pace = pace
        self.now = now
        self.compact = compact
        self.stacked = stacked
    }

    private var tint: Color {
        let severity: UsageSeverity = switch pace.status {
        case .comfortable, .tooEarly: .normal
        case .fast: .warning
        case .depleted: .critical
        }
        return SoftTheme.statusTextColor(severity, scheme: scheme)
    }

    private var symbol: String {
        switch pace.status {
        case .comfortable, .tooEarly: "checkmark"
        case .fast: "exclamationmark.triangle.fill"
        case .depleted: "minus.circle.fill"
        }
    }

    public var body: some View {
        if let text = UsageFormatter.paceText(pace, now: now, compact: compact) {
            let parts = text.components(separatedBy: " · ")
            let layout = stacked ? AnyLayout(VStackLayout(alignment: .leading, spacing: SoftTheme.Space.xs))
                                 : AnyLayout(HStackLayout(alignment: .firstTextBaseline, spacing: SoftTheme.Space.xs))
            layout {
                HStack(spacing: 3) {
                    Image(systemName: symbol).softText(.caption).fontWeight(.medium)
                        .symbolRenderingMode(.hierarchical)
                        // Pulses twice, then rests: an endless pulse keeps the screen redrawing and costs battery.
                        .symbolEffect(.pulse, options: .repeat(2), isActive: pace.status == .fast && !reduceMotion)
                        .accessibilityHidden(true)
                    Text(parts[0]).softText(.caption).fontWeight(.semibold)
                }
                .foregroundStyle(tint)
                .padding(.horizontal, 7)
                .padding(.vertical, 2)
                .background {
                    let dark = scheme == .dark
                    Capsule().fill(.white.opacity(StatusPalette.chipBaseOpacity(dark: dark)))
                        .overlay(Capsule().fill(tint.opacity(StatusPalette.chipTintOpacity(dark: dark))))
                }
                if parts.count > 1 {
                    let rest = parts.dropFirst()
                    Text(stacked ? rest.joined(separator: ", ") : "· " + rest.joined(separator: " · "))
                        .softText(.caption).monospacedDigit().foregroundStyle(.secondary)
                }
            }
            .fixedSize(horizontal: false, vertical: true)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(text.replacingOccurrences(of: " · ", with: ", "))
        }
    }
}
#endif
