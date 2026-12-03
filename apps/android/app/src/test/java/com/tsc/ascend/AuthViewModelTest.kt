package com.tsc.ascend

import com.tsc.ascend.data.auth.AuthRepository
import com.tsc.ascend.data.auth.AuthResult
import com.tsc.ascend.data.auth.Session
import com.tsc.ascend.ui.auth.AuthDialog
import com.tsc.ascend.ui.auth.AuthScreen
import com.tsc.ascend.ui.auth.AuthViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeAuth : AuthRepository {
    var signInResult: AuthResult = AuthResult.Success
    var registerResult: AuthResult = AuthResult.Success
    var resendResult: AuthResult = AuthResult.Success
    val calls = mutableListOf<String>()

    override val session: Flow<Session> = emptyFlow()
    override suspend fun signIn(email: String, password: String) = signInResult.also { calls += "signIn:$email" }
    override suspend fun register(username: String, email: String, password: String) =
        registerResult.also { calls += "register:$username:$email" }
    override suspend fun resendVerification() = resendResult.also { calls += "resend" }
    override suspend fun sendPasswordReset(email: String) = AuthResult.Success.also { calls += "reset:$email" }
    override suspend fun signInWithGoogle(idToken: String) = AuthResult.Success.also { calls += "google" }
    override suspend fun signOut() { calls += "signOut" }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val auth = FakeAuth()
    private lateinit var vm: AuthViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = AuthViewModel(auth)
    }

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun unverifiedEmailOffersToResend() {
        auth.signInResult = AuthResult.EmailNotVerified
        vm.update { it.copy(email = "a@b.co", password = "pw") }
        vm.signIn()
        assertEquals(AuthDialog.OfferResend, vm.state.value.dialog)
        assertFalse(vm.state.value.busy)
    }

    @Test
    fun resendingHappensBeforeAnySignOut() {
        // The Flutter app signed out first, so its resend always failed.
        auth.signInResult = AuthResult.EmailNotVerified
        vm.update { it.copy(email = "a@b.co", password = "pw") }
        vm.signIn()
        vm.resendVerification()
        assertEquals(listOf("signIn:a@b.co", "resend"), auth.calls)
        assertTrue(vm.state.value.dialog is AuthDialog.Info)
    }

    @Test
    fun decliningResendSignsOut() {
        auth.signInResult = AuthResult.EmailNotVerified
        vm.signIn()
        vm.declineResend()
        assertEquals("signOut", auth.calls.last())
    }

    @Test
    fun failedSignInShowsTheMessage() {
        auth.signInResult = AuthResult.Failure("Incorrect email or password. Please try again.")
        vm.signIn()
        assertEquals("Incorrect email or password. Please try again.", vm.state.value.message)
    }

    @Test
    fun registeringReturnsToSignInWithTheEmailFilledIn() {
        vm.show(AuthScreen.Register)
        vm.update { it.copy(username = "ana", registerEmail = " a@b.co ", registerPassword = "abc123", confirmPassword = "abc123") }
        vm.register()
        val s = vm.state.value
        assertEquals(AuthScreen.Welcome, s.screen)
        assertEquals("a@b.co", s.email)
        assertEquals("", s.registerPassword)
        assertTrue(s.dialog is AuthDialog.Info)
    }

    @Test
    fun failedRegistrationStaysOnTheForm() {
        auth.registerResult = AuthResult.Failure("An account already uses this email. Sign in instead.")
        vm.show(AuthScreen.Register)
        vm.register()
        assertEquals(AuthScreen.Register, vm.state.value.screen)
        assertEquals("An account already uses this email. Sign in instead.", vm.state.value.message)
    }
}
