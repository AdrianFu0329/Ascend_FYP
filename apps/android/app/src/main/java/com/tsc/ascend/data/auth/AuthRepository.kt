package com.tsc.ascend.data.auth

import kotlinx.coroutines.flow.Flow

/** Who is using the app. Unverified email accounts count as signed out. */
sealed interface Session {
    data object Loading : Session
    data object SignedOut : Session
    data class SignedIn(val uid: String, val displayName: String?) : Session
}

sealed interface AuthResult {
    data object Success : AuthResult
    /** Password sign-in worked but the email is not verified yet. */
    data object EmailNotVerified : AuthResult
    data class Failure(val message: String) : AuthResult
}

interface AuthRepository {
    val session: Flow<Session>

    suspend fun signIn(email: String, password: String): AuthResult

    /**
     * Creates the account, its users/{uid} profile and sends the verification
     * email, then signs out: the user signs in once the email is verified.
     */
    suspend fun register(username: String, email: String, password: String): AuthResult

    /** Resends verification to the account that just got [AuthResult.EmailNotVerified], then signs out. */
    suspend fun resendVerification(): AuthResult

    suspend fun sendPasswordReset(email: String): AuthResult

    suspend fun signInWithGoogle(idToken: String): AuthResult

    suspend fun signOut()
}
