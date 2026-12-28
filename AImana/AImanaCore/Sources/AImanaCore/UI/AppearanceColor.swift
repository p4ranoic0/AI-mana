#if canImport(SwiftUI)
import SwiftUI

public extension AppearanceTheme {
    var colorScheme: ColorScheme? {
        switch self {
        case .system: nil
        case .light: .light
        case .dark: .dark
        }
    }
}
#endif
