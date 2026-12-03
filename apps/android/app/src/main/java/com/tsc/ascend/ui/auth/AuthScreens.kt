package com.tsc.ascend.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tsc.ascend.R
import com.tsc.ascend.ui.components.AscendTextField
import com.tsc.ascend.ui.components.PasswordField
import com.tsc.ascend.ui.theme.Cream
import kotlinx.coroutines.launch

/** The signed-out part of the app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthFlow(viewModel: AuthViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }
    BackHandler(enabled = state.screen != AuthScreen.Welcome) { viewModel.show(AuthScreen.Welcome) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (state.screen != AuthScreen.Welcome) {
                TopAppBar(
                    title = {
                        Text(if (state.screen == AuthScreen.Register) "Create account" else "Reset password")
                    },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.show(AuthScreen.Welcome) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            when (state.screen) {
                AuthScreen.Welcome -> WelcomeContent(state, viewModel)
                AuthScreen.Register -> RegisterContent(state, viewModel)
                AuthScreen.ForgotPassword -> ForgotPasswordContent(state, viewModel)
            }
        }
    }

    when (val dialog = state.dialog) {
        AuthDialog.OfferResend -> AlertDialog(
            onDismissRequest = viewModel::declineResend,
            title = { Text("Verify your email") },
            text = { Text("Your email isn't verified yet. Send another verification link?") },
            confirmButton = { TextButton(onClick = viewModel::resendVerification) { Text("Send link") } },
            dismissButton = { TextButton(onClick = viewModel::declineResend) { Text("Not now") } },
        )
        is AuthDialog.Info -> AlertDialog(
            onDismissRequest = viewModel::dismissDialog,
            title = { Text(dialog.title) },
            text = { Text(dialog.text) },
            confirmButton = { TextButton(onClick = viewModel::dismissDialog) { Text("OK") } },
        )
        null -> Unit
    }
}

@Composable
private fun ColumnScope.WelcomeContent(state: AuthUiState, vm: AuthViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canSignIn = AuthForms.canSignIn(state.email, state.password) && !state.busy

    Spacer(Modifier.height(32.dp))
    Image(
        painterResource(R.drawable.ascend_logo),
        contentDescription = null,
        modifier = Modifier.size(120.dp).align(Alignment.CenterHorizontally),
    )
    Spacer(Modifier.height(16.dp))
    Text(
        "Welcome to Ascend",
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.align(Alignment.CenterHorizontally),
    )
    Text(
        "Sign in to find people to play with.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.align(Alignment.CenterHorizontally),
    )
    Spacer(Modifier.height(32.dp))

    AscendTextField(
        state.email, { v -> vm.update { it.copy(email = v) } }, "Email",
        keyboardType = KeyboardType.Email,
    )
    Spacer(Modifier.height(8.dp))
    PasswordField(
        state.password, { v -> vm.update { it.copy(password = v) } }, "Password",
        onDone = { if (canSignIn) vm.signIn() },
    )
    TextButton(
        onClick = { vm.update { it.copy(screen = AuthScreen.ForgotPassword, resetEmail = it.email) } },
        modifier = Modifier.align(Alignment.End),
    ) { Text("Forgot password?") }

    Button(onClick = vm::signIn, enabled = canSignIn, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        if (state.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Cream)
        else Text("Sign in")
    }

    Row(Modifier.padding(vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f))
        Text("or", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall)
        HorizontalDivider(Modifier.weight(1f))
    }

    OutlinedButton(
        onClick = {
            scope.launch {
                when (val r = requestGoogleIdToken(context)) {
                    is GoogleIdResult.Token -> vm.signInWithGoogle(r.idToken)
                    is GoogleIdResult.Failed -> vm.googleFailed(r.message)
                    GoogleIdResult.Cancelled -> Unit
                }
            }
        },
        enabled = !state.busy,
        modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
        Image(painterResource(R.drawable.google_logo), contentDescription = null, Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text("Continue with Google")
    }

    Row(
        Modifier.fillMaxWidth().padding(top = 24.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("New to Ascend?", style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = { vm.show(AuthScreen.Register) }) { Text("Create an account") }
    }
}

@Composable
private fun ColumnScope.RegisterContent(state: AuthUiState, vm: AuthViewModel) {
    val match = AuthForms.passwordsMatch(state.registerPassword, state.confirmPassword)
    val canRegister = AuthForms.canRegister(
        state.username, state.registerEmail, state.registerPassword, state.confirmPassword,
    ) && !state.busy

    AscendTextField(state.username, { v -> vm.update { it.copy(username = v) } }, "Username")
    Spacer(Modifier.height(8.dp))
    AscendTextField(
        state.registerEmail, { v -> vm.update { it.copy(registerEmail = v) } }, "Email",
        keyboardType = KeyboardType.Email,
    )
    Spacer(Modifier.height(8.dp))
    PasswordField(
        state.registerPassword, { v -> vm.update { it.copy(registerPassword = v) } }, "Password",
        imeAction = ImeAction.Next, supportingText = "At least 6 characters",
    )
    Spacer(Modifier.height(8.dp))
    PasswordField(
        state.confirmPassword, { v -> vm.update { it.copy(confirmPassword = v) } }, "Confirm password",
        onDone = { if (canRegister) vm.register() },
        isError = match == false,
        supportingText = when (match) {
            true -> "Passwords match"
            false -> "Passwords do not match"
            null -> null
        },
    )
    Spacer(Modifier.height(24.dp))
    Button(onClick = vm::register, enabled = canRegister, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        if (state.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Cream)
        else Text("Create account")
    }
    Text(
        "We'll email you a link to verify your address before you can sign in.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp),
    )
}

@Composable
private fun ColumnScope.ForgotPasswordContent(state: AuthUiState, vm: AuthViewModel) {
    val canSend = AuthForms.canSendReset(state.resetEmail) && !state.busy
    Text(
        "Enter your account's email and we'll send you a link to choose a new password.",
        style = MaterialTheme.typography.bodyMedium,
    )
    Spacer(Modifier.height(16.dp))
    AscendTextField(
        state.resetEmail, { v -> vm.update { it.copy(resetEmail = v) } }, "Account email",
        keyboardType = KeyboardType.Email, imeAction = ImeAction.Done,
        onDone = { if (canSend) vm.sendPasswordReset() },
    )
    Spacer(Modifier.height(24.dp))
    Button(onClick = vm::sendPasswordReset, enabled = canSend, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        if (state.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Cream)
        else Text("Send reset email")
    }
}
