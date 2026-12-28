import AImanaCore
import SwiftUI
import UniformTypeIdentifiers

/// First-run card shown while no relay file is connected: how the computer and iPhone fit together.
struct MacSetupCard: View {
    @Environment(\.colorScheme) private var scheme
    let onConnected: () -> Void
    @State private var showPicker = false
    @State private var errorMessage: String?

    private static let steps = [
        "On a Mac, install AImana for Mac. On Windows or Linux, install usage-relay and run usage-relay setup.",
        "Choose the published usage-relay.json below.",
    ]

    private static var description: String {
        "AImana reads Claude Code, Codex and costs from the relay on your computer. Claude and Codex can also sign in on this iPhone, in Settings."
    }

    var body: some View {
        VStack(alignment: .leading, spacing: SoftTheme.Space.lg) {
            VStack(alignment: .leading, spacing: SoftTheme.Space.sm) {
                Text("Connect your computer")
                    .softText(.headline)
                    .fixedSize(horizontal: false, vertical: true)
                Text(AppStrings.text(Self.description))
                    .softText(.body)
                    .foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true)
            }

            VStack(alignment: .leading, spacing: SoftTheme.Space.md) {
                ForEach(Array(Self.steps.enumerated()), id: \.offset) { index, step in
                    HStack(alignment: .top, spacing: SoftTheme.Space.md) {
                        Text(verbatim: "\(index + 1)")
                            .softText(.caption).fontWeight(.semibold)
                            .monospacedDigit()
                            .frame(width: 22, height: 22)
                            .background(SoftTheme.chrome.opacity(scheme == .dark ? 0.30 : 0.55), in: Circle())
                            .accessibilityHidden(true)
                        Text(AppStrings.text(step))
                            .softText(.body)
                            .fixedSize(horizontal: false, vertical: true)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            }

            Button {
                showPicker = true
            } label: {
                Text("Choose relay file…")
                    .softText(.body).fontWeight(.semibold)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, SoftTheme.Space.xs)
            }
            .buttonStyle(.borderedProminent)

            if let errorMessage {
                Text(errorMessage)
                    .softText(.caption)
                    .foregroundStyle(SoftTheme.statusTextColor(.critical, scheme: scheme))
            }
        }
        .padding(SoftTheme.cardPadding)
        .softSurface()
        .frame(maxWidth: .infinity, alignment: .leading)
        .fileImporter(isPresented: $showPicker, allowedContentTypes: [.json]) { result in
            switch result {
            case .success(let url):
                do {
                    try BookmarkRelaySource.connect(to: url)
                    errorMessage = nil
                    onConnected()
                } catch {
                    errorMessage = AppStrings.text("Could not access that file.")
                }
            case .failure:
                errorMessage = AppStrings.text("Could not open the file picker result.")
            }
        }
    }
}
