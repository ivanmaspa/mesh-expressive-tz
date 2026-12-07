package ru.ivanmaspa.myschool.core.auth

sealed interface AuthState {
    data object SignedOut : AuthState
    data object Starting : AuthState
    data object AwaitingEsia : AuthState
    data object ExchangingCode : AuthState
    data class SignedIn(val profileId: String) : AuthState
    data class Failed(val reason: AuthFailure) : AuthState
}

enum class AuthFailure {
    NOT_CONFIGURED,
    INVALID_CALLBACK,
    STATE_MISMATCH,
    NETWORK,
    SERVER_REJECTED,
    SESSION_EXPIRED,
    UNKNOWN
}
