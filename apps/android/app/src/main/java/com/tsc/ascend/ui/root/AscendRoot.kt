package com.tsc.ascend.ui.root

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tsc.ascend.AppContainer
import com.tsc.ascend.data.auth.Session
import com.tsc.ascend.ui.auth.AuthFlow
import com.tsc.ascend.ui.auth.AuthViewModel
import com.tsc.ascend.ui.profile.ProfileTab
import com.tsc.ascend.ui.shell.AppShell
import com.tsc.ascend.ui.shell.Tab
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Shows the sign-in flow or the app, following the auth session. */
@Composable
fun AscendRoot(container: AppContainer, session: StateFlow<Session>, startTab: Tab) {
    val current by session.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    when (val s = current) {
        Session.Loading -> Unit // the splash screen stays up (MainActivity)
        Session.SignedOut -> AuthFlow(viewModel { AuthViewModel(container.auth) })
        is Session.SignedIn -> {
            LaunchedEffect(s.uid) { runCatching { container.pushTokens.sync(s.uid) } }
            AppShell(
                startTab = startTab,
                profileTab = {
                    // Keyed by uid: a different account gets a fresh profile tab.
                    key(s.uid) { ProfileTab(container.profiles, onSignOut = { scope.launch { container.auth.signOut() } }) }
                },
            )
        }
    }
}
