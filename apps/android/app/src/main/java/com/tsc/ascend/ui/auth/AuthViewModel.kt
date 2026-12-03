package com.tsc.ascend.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tsc.ascend.data.auth.AuthRepository
import com.tsc.ascend.data.auth.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthScreen { Welcome, Register, ForgotPassword }

sealed interface AuthDialog {
    /** Signed in with an unverified email: offer to resend the link. */
    data object OfferResend : AuthDialog
    data class Info(val title: String, val text: String) : AuthDialog
}

data class AuthUiState(
    val screen: AuthScreen = AuthScreen.Welcome,
    val email: String = "",
    val password: String = "",
    val username: String = "",
    val registerEmail: String = "",
    val registerPassword: String = "",
    val confirmPassword: String = "",
    val resetEmail: String = "",
    val busy: Boolean = false,
    val dialog: AuthDialog? = null,
    /** A one-off message for a snackbar. */
    val message: String? = null,
)

/** The signed-out flow: sign in, register, reset password. */
class AuthViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun show(screen: AuthScreen) = _state.update { it.copy(screen = screen, message = null) }
    fun update(transform: (AuthUiState) -> AuthUiState) = _state.update(transform)
    fun messageShown() = _state.update { it.copy(message = null) }
    fun dismissDialog() = _state.update { it.copy(dialog = null) }

    fun signIn() = launchBusy {
        val s = _state.value
        when (val r = auth.signIn(s.email, s.password)) {
            AuthResult.Success -> Unit // the session flow switches to the app
            AuthResult.EmailNotVerified -> _state.update { it.copy(dialog = AuthDialog.OfferResend) }
            is AuthResult.Failure -> _state.update { it.copy(message = r.message) }
        }
    }

    fun resendVerification() = launchBusy {
        _state.update { it.copy(dialog = null) }
        val r = auth.resendVerification()
        _state.update {
            it.copy(
                dialog = AuthDialog.Info(
                    if (r is AuthResult.Success) "Verification email sent" else "Couldn't send the email",
                    if (r is AuthResult.Failure) r.message
                    else "Check ${it.email.trim()} for the link, then sign in again.",
                ),
            )
        }
    }

    /** The user declined to resend: leave the unverified account signed out. */
    fun declineResend() {
        _state.update { it.copy(dialog = null) }
        viewModelScope.launch { auth.signOut() }
    }

    fun register() = launchBusy {
        val s = _state.value
        when (val r = auth.register(s.username, s.registerEmail, s.registerPassword)) {
            AuthResult.Success -> _state.update {
                it.copy(
                    screen = AuthScreen.Welcome,
                    email = s.registerEmail.trim(),
                    password = "",
                    registerPassword = "",
                    confirmPassword = "",
                    dialog = AuthDialog.Info(
                        "Check your email",
                        "We sent a verification link to ${s.registerEmail.trim()}. " +
                            "Open it, then sign in.",
                    ),
                )
            }
            else -> _state.update { it.copy(message = (r as? AuthResult.Failure)?.message) }
        }
    }

    fun sendPasswordReset() = launchBusy {
        val s = _state.value
        when (val r = auth.sendPasswordReset(s.resetEmail)) {
            AuthResult.Success -> _state.update {
                it.copy(
                    screen = AuthScreen.Welcome,
                    dialog = AuthDialog.Info(
                        "Reset email sent",
                        "If ${s.resetEmail.trim()} has an Ascend account, it will get a link to choose a new password.",
                    ),
                )
            }
            else -> _state.update { it.copy(message = (r as? AuthResult.Failure)?.message) }
        }
    }

    fun signInWithGoogle(idToken: String) = launchBusy {
        val r = auth.signInWithGoogle(idToken)
        if (r is AuthResult.Failure) _state.update { it.copy(message = r.message) }
    }

    fun googleFailed(message: String) = _state.update { it.copy(message = message) }

    /** Runs [block] with the busy flag set, ignoring taps while one is in flight. */
    private fun launchBusy(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                block()
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
