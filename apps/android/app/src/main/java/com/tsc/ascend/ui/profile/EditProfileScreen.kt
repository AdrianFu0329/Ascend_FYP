package com.tsc.ascend.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.LocalPlatformContext
import coil3.SingletonImageLoader
import com.tsc.ascend.ui.components.AscendTextField
import com.tsc.ascend.ui.components.Avatar
import com.tsc.ascend.ui.theme.AccentRed
import com.tsc.ascend.ui.theme.Background
import com.tsc.ascend.ui.theme.Card
import com.tsc.ascend.ui.theme.Cream
import com.tsc.ascend.ui.theme.Muted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    viewModel: EditProfileViewModel,
    onBack: () -> Unit,
    onChangePassword: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val imageLoader = SingletonImageLoader.get(LocalPlatformContext.current)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.changePicture(uri)
    }
    LaunchedEffect(state.saved) { if (state.saved) onBack() }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }
    // The new picture keeps the same address: drop the cached old one.
    LaunchedEffect(state.photoUrl) { state.photoUrl?.let { imageLoader.memoryCache?.keys?.filter { k -> k.key == it }?.forEach { k -> imageLoader.memoryCache?.remove(k) } } }

    Scaffold(
        containerColor = Background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Edit profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = viewModel::save, enabled = state.canSave) {
                        if (state.saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Cream)
                        else Text("Save")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background),
            )
        },
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator(color = Cream) }
            return@Scaffold
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).clickable(
                    enabled = !state.uploadingPicture,
                    role = Role.Button,
                    onClickLabel = "Change profile picture",
                ) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            ) {
                Avatar(state.photoUrl, 112.dp, contentDescription = "Your profile picture")
                Box(
                    Modifier.align(Alignment.BottomEnd).size(34.dp).background(AccentRed, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Cream, modifier = Modifier.size(18.dp)) }
                if (state.uploadingPicture) {
                    Box(Modifier.matchParentSize().background(Background.copy(alpha = 0.6f), CircleShape), Alignment.Center) {
                        CircularProgressIndicator(color = Cream)
                    }
                }
            }
            AscendTextField(
                value = state.displayName,
                onValueChange = viewModel::setName,
                label = "Username",
                isError = state.nameProblem != null,
                supportingText = state.nameProblem ?: "${state.displayName.trim().length}/${ProfileForms.MAX_NAME}",
            )
            OutlinedTextField(
                value = state.description,
                onValueChange = viewModel::setDescription,
                label = { Text("Bio") },
                minLines = 3,
                isError = state.descriptionProblem != null,
                supportingText = { Text(state.descriptionProblem ?: "${state.description.trim().length}/${ProfileForms.MAX_DESCRIPTION}") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            ListItem(
                headlineContent = { Text(state.email ?: "No email") },
                overlineContent = { Text("Email") },
                supportingContent = { Text("Only you can see this.", color = Muted) },
                leadingContent = { Icon(Icons.Filled.Lock, contentDescription = null, tint = Muted) },
                colors = ListItemDefaults.colors(containerColor = Card),
            )
            if (state.hasPassword) {
                ListItem(
                    headlineContent = { Text("Change password") },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                    colors = ListItemDefaults.colors(containerColor = Card),
                    modifier = Modifier.clickable(onClick = onChangePassword),
                )
            } else {
                Text(
                    "You sign in with Google, so your password is managed by Google.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
    }
}
