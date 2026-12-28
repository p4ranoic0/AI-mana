import XCTest

extension XCTestCase {
    /// Fails as soon as `element` disappears within `seconds`, instead of sleeping and checking once at the end.
    func assertStaysOpen(_ element: XCUIElement, for seconds: TimeInterval, _ message: String,
                         file: StaticString = #filePath, line: UInt = #line) {
        let gone = XCTNSPredicateExpectation(predicate: NSPredicate(format: "exists == false"), object: element)
        gone.isInverted = true
        if XCTWaiter().wait(for: [gone], timeout: seconds) != .completed {
            XCTFail(message, file: file, line: line)
        }
    }

    /// Waits until the app's window has the shape of `orientation`, so a screenshot shows the settled layout.
    func waitForOrientation(_ orientation: UIDeviceOrientation, in app: XCUIApplication, timeout: TimeInterval = 10,
                            file: StaticString = #filePath, line: UInt = #line) {
        // Mid-rotation the window reports a shifted, half-turned frame; settled means at the origin, in the new shape.
        let window = app.windows.firstMatch
        let shape = NSPredicate { _, _ in
            let frame = window.frame
            return frame.origin == .zero && (frame.width > frame.height) == orientation.isLandscape
        }
        let settled = XCTNSPredicateExpectation(predicate: shape, object: nil)
        if XCTWaiter().wait(for: [settled], timeout: timeout) != .completed {
            XCTFail("The window never turned \(orientation.isLandscape ? "landscape" : "portrait")", file: file, line: line)
        }
    }
}
