package com.henrrygarcia.aimana

import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderPresentationTest {
    @Test fun signInFailureGivesActionableMessage() { assertEquals(R.string.signin_again, ProviderPresentation.errorText("unauthenticated")) }
    @Test fun missingRelayDoesNotSuggestSignIn() { assertEquals(R.string.relay_missing, ProviderPresentation.errorText("relayUnavailable")) }
    @Test fun sourceCaptionsFollowProvider() {
        assertEquals(R.string.source_claude, ProviderPresentation.sourceText("claude"))
        assertEquals(R.string.source_codex, ProviderPresentation.sourceText("codex"))
    }

    @Test fun errorCardActionFollowsTheCause() {
        assertEquals(ErrorAction.SIGN_IN, ProviderPresentation.errorAction("claude", "unauthenticated"))
        assertEquals(ErrorAction.SIGN_IN, ProviderPresentation.errorAction("codex", "unauthenticated"))
        assertEquals(ErrorAction.REPLACE_KEY, ProviderPresentation.errorAction("deepseek", "unauthenticated"))
        assertEquals(ErrorAction.CHOOSE_RELAY, ProviderPresentation.errorAction("claude", "relayUnavailable"))
        for (error in listOf("network", "server", "rateLimited", "decoding", null))
            assertEquals(ErrorAction.RETRY, ProviderPresentation.errorAction("claude", error))
    }
}
