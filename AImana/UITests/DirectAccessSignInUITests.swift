import XCTest

/// The direct-access notice stays up until answered, and accepting it leaves the sign-in page open.
final class DirectAccessSignInUITests: XCTestCase {
    override func setUp() {
        continueAfterFailure = false
    }

    func testClaudeNoticeStaysOpenAndAcceptingOpensTheSignInPage() {
        let app = XCUIApplication()
        app.launchArguments = ["-demo", "-open-settings", "-AppleLanguages", "(en)"]
        app.launch()
        let signIn = app.buttons["Sign in with Claude"]
        XCTAssertTrue(signIn.waitForExistence(timeout: 10))
        for _ in 0..<6 where !signIn.isHittable { app.swipeUp() }
        signIn.tap()
        let accept = app.buttons["Accept and continue"]
        XCTAssertTrue(accept.waitForExistence(timeout: 5))
        // It used to close by itself a fraction of a second after appearing.
        assertStaysOpen(accept, for: 2, "The notice closed before it could be accepted")
        accept.tap()

        // ASWebAuthenticationSession first asks, in a system alert, whether the app may use the site to sign in.
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        let prompt = springboard.alerts.firstMatch
        XCTAssertTrue(prompt.waitForExistence(timeout: 5), "The sign-in page never appeared")
        // The notice's dismissal must not take the prompt with it.
        assertStaysOpen(prompt, for: 2, "The sign-in page closed together with the notice")
        prompt.buttons.firstMatch.tap()   // Cancel; its label follows the simulator's language
    }
}
