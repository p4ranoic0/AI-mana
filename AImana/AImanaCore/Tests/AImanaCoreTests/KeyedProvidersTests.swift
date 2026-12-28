import Foundation
import Testing
@testable import AImanaCore

/// The app and the widget build the same API-key providers from one list, so a new one cannot reach only one of them.
@Suite struct KeyedProvidersTests {
    @Test func listsEveryAPIKeyProviderInDisplayOrder() {
        let ids = KeyedProviders.all(store: InMemoryCredentialStore()).map(\.id)
        #expect(ids == [OpenRouterProvider.providerID, CopilotProvider.providerID] + BalanceDescriptor.all.map(\.id))
    }

    @Test func aProviderTurnsOnWhenItsKeyIsSaved() throws {
        let store = InMemoryCredentialStore()
        #expect(KeyedProviders.all(store: store).filter(\.isEnabled).isEmpty)
        try store.write("sk-or-test", for: CredentialKey.openRouterAPIKey)
        #expect(KeyedProviders.all(store: store).filter(\.isEnabled).map(\.id) == [OpenRouterProvider.providerID])
    }
}
