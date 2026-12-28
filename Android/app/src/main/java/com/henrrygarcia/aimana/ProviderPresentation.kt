package com.henrrygarcia.aimana

object ProviderPresentation {
    fun errorText(error: String?): Int = when (error) {
        "unauthenticated" -> R.string.signin_again
        "relayUnavailable" -> R.string.relay_missing
        "rateLimited" -> R.string.rate_limited
        "decoding" -> R.string.decoding_error
        "network" -> R.string.network_error
        "server" -> R.string.server_error
        else -> R.string.no_reading
    }
    fun sourceText(id: String): Int = if (id == "claude") R.string.source_claude else R.string.source_codex

    /** The one button an error card offers: fix what failed, not always "choose file". */
    fun errorAction(id: String, error: String?): ErrorAction = when (error) {
        "unauthenticated" -> if (id == "claude" || id == "codex") ErrorAction.SIGN_IN else ErrorAction.REPLACE_KEY
        "relayUnavailable" -> ErrorAction.CHOOSE_RELAY
        else -> ErrorAction.RETRY
    }
    fun actionText(action: ErrorAction): Int = when (action) {
        ErrorAction.SIGN_IN -> R.string.error_action_sign_in
        ErrorAction.REPLACE_KEY -> R.string.error_action_replace_key
        ErrorAction.CHOOSE_RELAY -> R.string.choose_file
        ErrorAction.RETRY -> R.string.error_action_retry
    }
}

enum class ErrorAction { SIGN_IN, REPLACE_KEY, CHOOSE_RELAY, RETRY }
