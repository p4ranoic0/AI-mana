import AImanaCore
import SwiftUI

enum SoftPage { case dashboard, costs }

struct SoftBottomBar: View {
    @Environment(\.colorScheme) private var scheme
    @Binding var page: SoftPage
    let settingsPresented: Bool
    let settings: () -> Void

    var body: some View {
        HStack(spacing: SoftTheme.Space.sm) {
            tab("Dashboard", symbol: page == .dashboard ? "square.grid.2x2.fill" : "square.grid.2x2",
                tint: SoftTheme.chrome, page: .dashboard)
            Spacer(minLength: 0)
            tab("Costs", symbol: "chart.bar.xaxis", tint: SoftTheme.chrome, page: .costs)
            Spacer(minLength: 0)
            Button(action: settings) {
                VStack(spacing: SoftTheme.Space.xs) {
                    SoftIconBadge(settingsPresented ? "gearshape.fill" : "gearshape", tint: SoftTheme.chrome)
                    Text("Settings").softText(.caption)
                        .foregroundStyle(settingsPresented ? Color.primary : Color.secondary)
                        .lineLimit(1).minimumScaleFactor(0.8)
                }
            }
            .accessibilityLabel("Settings")
        }
        .padding(.horizontal, SoftTheme.Space.lg)
        .padding(.vertical, SoftTheme.Space.sm)
        .frame(maxWidth: .infinity)
        // Opaque: content scrolling behind the bar must never read through it.
        .background(SoftTheme.canvas(scheme), in: Capsule())
        .softSurface(radius: 38)
        .padding(.horizontal, SoftTheme.cardPadding)
        .padding(.top, SoftTheme.Space.sm)
        .padding(.bottom, SoftTheme.Space.sm)
    }

    private func tab(_ title: String, symbol: String, tint: Color, page target: SoftPage) -> some View {
        Button {
            page = target
        } label: {
            VStack(spacing: SoftTheme.Space.xs) {
                SoftIconBadge(symbol, tint: tint)
                Text(AppStrings.text(title))
                    .softText(.caption).fontWeight(page == target ? .semibold : .regular)
                    .foregroundStyle(page == target ? Color.primary : Color.secondary)
                    .lineLimit(1).minimumScaleFactor(0.8)
            }
        }
        .accessibilityAddTraits(page == target ? .isSelected : [])
    }
}
