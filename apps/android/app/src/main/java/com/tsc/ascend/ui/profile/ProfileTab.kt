package com.tsc.ascend.ui.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.tsc.ascend.data.profile.ProfileRepository
import com.tsc.ascend.ui.theme.Background
import com.tsc.ascend.ui.theme.Muted
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// Profile tab destinations (type-safe Navigation Compose routes).
@Serializable private data object MyProfile
@Serializable data class UserProfileRoute(val uid: String)
@Serializable private data class FollowsRoute(val uid: String, val showFollowing: Boolean)
@Serializable private data object EditProfileRoute
@Serializable private data object ChangePasswordRoute
@Serializable private data class ComingSoonRoute(val title: String, val milestone: String)

/** The Profile tab: your profile with its side menu, and everything reached from it. */
@Composable
fun ProfileTab(repo: ProfileRepository, onSignOut: () -> Unit) {
    val nav = rememberNavController()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val openProfile: (String) -> Unit = { uid ->
        if (uid == repo.myUid) nav.popBackStack(MyProfile, inclusive = false) else nav.navigate(UserProfileRoute(uid))
    }

    NavHost(nav, startDestination = MyProfile) {
        composable<MyProfile> {
            val vm = viewModel { ProfileViewModel(repo, repo.myUid) }
            val state by vm.state.collectAsStateWithLifecycle()
            ModalNavigationDrawer(
                drawerState = drawer,
                drawerContent = {
                    SideMenu(
                        profile = state.profile,
                        onEvents = {
                            scope.launch { drawer.close() }
                            nav.navigate(ComingSoonRoute("Your events", "the Events update"))
                        },
                        onGroups = {
                            scope.launch { drawer.close() }
                            nav.navigate(ComingSoonRoute("Your groups", "the Groups update"))
                        },
                        onSignOut = onSignOut,
                    )
                },
            ) {
                ProfileScreen(
                    viewModel = vm,
                    onOpenMenu = { scope.launch { drawer.open() } },
                    onBack = null,
                    onOpenFollows = { nav.navigate(FollowsRoute(repo.myUid, it)) },
                    onEditProfile = { nav.navigate(EditProfileRoute) },
                )
            }
        }
        composable<UserProfileRoute> { entry ->
            val uid = entry.toRoute<UserProfileRoute>().uid
            ProfileScreen(
                viewModel = viewModel { ProfileViewModel(repo, uid) },
                onOpenMenu = null,
                onBack = { nav.popBackStack() },
                onOpenFollows = { nav.navigate(FollowsRoute(uid, it)) },
                onEditProfile = {},
            )
        }
        composable<FollowsRoute> { entry ->
            val route = entry.toRoute<FollowsRoute>()
            FollowListScreen(
                viewModel = viewModel { FollowListViewModel(repo, route.uid) },
                showFollowing = route.showFollowing,
                onBack = { nav.popBackStack() },
                onOpenProfile = openProfile,
            )
        }
        composable<EditProfileRoute> {
            EditProfileScreen(
                viewModel = viewModel { EditProfileViewModel(repo) },
                onBack = { nav.popBackStack() },
                onChangePassword = { nav.navigate(ChangePasswordRoute) },
            )
        }
        composable<ChangePasswordRoute> {
            ChangePasswordScreen(viewModel { ChangePasswordViewModel(repo) }, onBack = { nav.popBackStack() })
        }
        composable<ComingSoonRoute> { entry ->
            val route = entry.toRoute<ComingSoonRoute>()
            ComingSoon(route.title, "Arrives with ${route.milestone}.") { nav.popBackStack() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComingSoon(title: String, text: String, onBack: () -> Unit) {
    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), Alignment.Center) {
            Text(text, color = Muted, textAlign = TextAlign.Center)
        }
    }
}
