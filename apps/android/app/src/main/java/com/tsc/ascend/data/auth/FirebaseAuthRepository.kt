package com.tsc.ascend.data.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import com.tsc.ascend.data.push.PushTokens
import com.tsc.ascend.data.user.UserProfiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val profiles: UserProfiles,
    private val pushTokens: PushTokens,
) : AuthRepository {

    override val session: Flow<Session> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { a ->
            val user = a.currentUser
            val usable = user != null && (user.isEmailVerified || user.providerData.any {
                it.providerId == GoogleAuthProvider.PROVIDER_ID
            })
            trySend(if (usable) Session.SignedIn(user!!.uid, user.displayName) else Session.SignedOut)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override suspend fun signIn(email: String, password: String) = attempt {
        val user = auth.signInWithEmailAndPassword(email.trim(), password).await().user
            ?: return@attempt AuthResult.Failure(AuthMessages.GENERIC)
        if (!user.isEmailVerified) return@attempt AuthResult.EmailNotVerified
        profiles.ensureProfile(user)
        AuthResult.Success
    }

    override suspend fun register(username: String, email: String, password: String) = attempt {
        val user = auth.createUserWithEmailAndPassword(email.trim(), password).await().user
            ?: return@attempt AuthResult.Failure(AuthMessages.GENERIC)
        user.updateProfile(userProfileChangeRequest { displayName = username.trim() }).await()
        user.reload().await()
        profiles.createProfile(auth.currentUser ?: user)
        user.sendEmailVerification().await()
        auth.signOut()
        AuthResult.Success
    }

    override suspend fun resendVerification() = attempt {
        val user = auth.currentUser
        if (user == null || user.isEmailVerified) {
            AuthResult.Failure("Sign in again to resend the verification email.")
        } else {
            user.sendEmailVerification().await()
            AuthResult.Success
        }
    }.also { auth.signOut() }

    override suspend fun sendPasswordReset(email: String) = attempt {
        auth.sendPasswordResetEmail(email.trim()).await()
        AuthResult.Success
    }

    override suspend fun signInWithGoogle(idToken: String) = attempt {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val user = auth.signInWithCredential(credential).await().user
            ?: return@attempt AuthResult.Failure(AuthMessages.GENERIC)
        profiles.ensureProfile(user)
        AuthResult.Success
    }

    override suspend fun signOut() {
        // Stop pushes to this device first; the rules need the user signed in.
        auth.currentUser?.uid?.let { runCatching { pushTokens.clear(it) } }
        auth.signOut()
    }

    private inline fun attempt(block: () -> AuthResult): AuthResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthException) {
        AuthResult.Failure(AuthMessages.forCode(e.errorCode))
    } catch (e: FirebaseNetworkException) {
        AuthResult.Failure(AuthMessages.NO_CONNECTION)
    } catch (e: Exception) {
        AuthResult.Failure(AuthMessages.GENERIC)
    }
}
