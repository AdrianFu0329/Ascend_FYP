package com.tsc.ascend.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tsc.ascend.ui.components.PasswordField
import com.tsc.ascend.ui.theme.AccentRed
import com.tsc.ascend.ui.theme.Background
import com.tsc.ascend.ui.theme.Cream
import com.tsc.ascend.ui.theme.Muted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordScreen(viewModel: ChangePasswordViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    if (state.done) {
        AlertDialog(
            onDismissRequest = onBack,
            confirmButton = { TextButton(onClick = onBack) { Text("OK") } },
            title = { Text("Password changed") },
            text = { Text("Use your new password next time you sign in.") },
        )
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("Change password") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background),
            )
        },
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        ) {
            Text("Enter your current password, then choose a new one.", color = Muted)
            PasswordField(
                value = state.current,
                onValueChange = { v -> viewModel.update { it.copy(current = v) } },
                label = "Current password",
                imeAction = ImeAction.Next,
            )
            PasswordField(
                value = state.new,
                onValueChange = { v -> viewModel.update { it.copy(new = v) } },
                label = "New password",
                imeAction = ImeAction.Next,
                supportingText = "At least ${ProfileForms.MIN_PASSWORD} characters",
            )
            PasswordField(
                value = state.confirm,
                onValueChange = { v -> viewModel.update { it.copy(confirm = v) } },
                label = "Confirm new password",
                onDone = viewModel::submit,
                isError = state.problem != null,
                supportingText = state.problem,
            )
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = viewModel::submit,
                enabled = state.canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = AccentRed, contentColor = Cream),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                if (state.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Cream)
                else Text("Change password")
            }
        }
    }
}
