import AImanaCore
import SwiftUI

struct CostsView: View {
    @Environment(\.colorScheme) private var scheme
    @Environment(\.horizontalSizeClass) private var sizeClass
    let usages: [UsageInfo]

    var body: some View {
        ScrollViewReader { scroll in
            ScrollView {
                VStack(alignment: .leading, spacing: SoftTheme.Space.xl) {
                    VStack(alignment: .leading, spacing: SoftTheme.Space.xs) {
                        Text("Costs").softText(.title)
                        Text("API-equivalent estimates from logs on your computer")
                            .softText(.body).foregroundStyle(.secondary)
                    }
                    if sizeClass == .regular {
                        // iPad / wide windows: provider cost cards side by side.
                        LazyVGrid(columns: AdaptiveLayout.gridColumns(spacing: SoftTheme.Space.xl), alignment: .leading,
                                  spacing: SoftTheme.Space.xl) {
                            ForEach(usages) { costCard($0) }
                        }
                    } else {
                        ForEach(usages) { costCard($0) }
                    }
                    if usages.isEmpty {
                        ContentUnavailableView {
                            Label(AppStrings.text("No usage data"), systemImage: "chart.bar.xaxis")
                        } description: {
                            Text(AppStrings.text("Costs appear when your computer publishes its logs"))
                        }
                        .frame(maxWidth: .infinity)
                    } else {
                        // Said once for the whole screen instead of at the foot of every card.
                        Text("API-equivalent estimate from logs on your computer; not your subscription bill")
                            .softText(.caption).foregroundStyle(.secondary)
                    }
                }
                .frame(maxWidth: sizeClass == .regular ? AdaptiveLayout.maxContentWidth : .infinity)
                .frame(maxWidth: .infinity)
                .padding(.horizontal, SoftTheme.cardPadding)
                .padding(.top, SoftTheme.Space.xl)
                .padding(.bottom, SoftTheme.Space.xl)
                .id("costs-content")
            }
            .background(SoftTheme.canvas(scheme))
            .fontDesign(.rounded)
            .task {
                let args = ProcessInfo.processInfo.arguments
                guard args.contains("-scroll-bottom") || args.contains("-scroll-codex") else { return }
                await Task.yield()
                if args.contains("-scroll-codex") {
                    scroll.scrollTo("cost-codex", anchor: .top)
                } else {
                    scroll.scrollTo("costs-content", anchor: .bottom)
                }
            }
        }
    }

    private func costCard(_ usage: UsageInfo) -> some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.md) {
            HStack(spacing: SoftTheme.Space.md) {
                SoftIconBadge(SoftTheme.providerSymbol(usage.providerID),
                              tint: SoftTheme.providerTint(usage.providerID), size: 28)
                Text(usage.providerName)
                    .softText(.headline)
                Spacer()
                if let plan = usage.plan {
                    Text(plan.capitalized)
                        .softText(.caption).fontWeight(.semibold)
                        .padding(.horizontal, SoftTheme.Space.sm)
                        .padding(.vertical, SoftTheme.Space.xs)
                        .background(.quaternary, in: Capsule())
                }
            }
            if let cost = usage.cost {
                CostReportView(report: cost, providerID: usage.providerID, embedded: true)
            } else {
                Text("No local cost data yet")
                    .softText(.body).foregroundStyle(.secondary)
            }
        }
        // The provider header sits inside its card, as on the dashboard.
        .padding(SoftTheme.cardPadding)
        .frame(maxWidth: .infinity, alignment: .leading)
        .softSurface()
        .id("cost-\(usage.providerID)")
    }
}
