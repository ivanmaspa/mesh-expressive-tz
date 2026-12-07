package ru.ivanmaspa.myschool.core.auth

/**
 * Boundary for the official ФГИС «Моя школа» sign-in implementation.
 *
 * The concrete protocol is intentionally not wired until the supported
 * authorization contract and callback registration have been verified.
 */
interface AuthGateway {
    suspend fun currentState(): AuthState
    suspend fun beginSignIn(): AuthState
    suspend fun handleRedirect(uri: String): AuthState
    suspend fun signOut()
}
