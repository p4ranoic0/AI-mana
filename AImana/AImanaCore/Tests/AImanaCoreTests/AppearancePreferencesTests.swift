import Foundation
import Testing
@testable import AImanaCore

@Suite struct AppearancePreferencesTests {
    @Test func defaultsAndPersistence() {
        let defaults = UserDefaults(suiteName: "appearance-test-\(UUID().uuidString)")!
        #expect(AppearancePreferences.theme(defaults: defaults) == .system)
        AppearancePreferences.setTheme(.dark, defaults: defaults)
        #expect(AppearancePreferences.theme(defaults: defaults) == .dark)
    }

    @Test func unknownValuesUseDefaults() {
        let defaults = UserDefaults(suiteName: "appearance-test-\(UUID().uuidString)")!
        defaults.set("unknown", forKey: AppearancePreferences.themeKey)
        #expect(AppearancePreferences.theme(defaults: defaults) == .system)
    }

    /// The accent picker is gone (each AI keeps its brand colour); a value saved by an older version is ignored.
    @Test func legacyAccentValueIsIgnored() {
        let defaults = UserDefaults(suiteName: "appearance-test-\(UUID().uuidString)")!
        defaults.set("purple", forKey: "appearance.accent")
        AppearancePreferences.setTheme(.light, defaults: defaults)
        #expect(AppearancePreferences.theme(defaults: defaults) == .light)
    }
}
