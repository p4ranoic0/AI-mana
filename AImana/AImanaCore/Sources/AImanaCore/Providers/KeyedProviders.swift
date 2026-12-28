import Foundation

/// Providers the user turns on by saving their own API key or token (official APIs): OpenRouter, GitHub Copilot and
/// the prepaid balances. The app and the widget both build them from here, so a new one cannot reach only one.
/// Each stays hidden (`isEnabled == false`) until its key is saved.
public enum KeyedProviders {
    public static func all(store: any CredentialStore,
                           transport: any HTTPTransport = URLSessionTransport()) -> [any UsageProvider] {
        [OpenRouterProvider(store: store, transport: transport),
         CopilotProvider(store: store, transport: transport)]
            + BalanceDescriptor.all.map { BalanceProvider(descriptor: $0, store: store, transport: transport) }
    }
}
