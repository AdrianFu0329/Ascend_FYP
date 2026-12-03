package com.tsc.ascend.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.tsc.ascend.data.profile.PostSummary
import com.tsc.ascend.ui.components.Avatar
import com.tsc.ascend.ui.theme.AccentRed
import com.tsc.ascend.ui.theme.Background
import com.tsc.ascend.ui.theme.Card
import com.tsc.ascend.ui.theme.Cream
import com.tsc.ascend.ui.theme.Muted

/**
 * A profile page. Your own shows a menu button and "Edit profile"; anyone
 * else's shows a back button and Follow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenMenu: (() -> Unit)?,
    onBack: (() -> Unit)?,
    onOpenFollows: (showFollowing: Boolean) -> Unit,
    onEditProfile: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }

    Scaffold(
        containerColor = Background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(state.profile?.displayName ?: "Profile", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    when {
                        onOpenMenu != null -> IconButton(onClick = onOpenMenu) {
                            Icon(Icons.Filled.Menu, contentDescription = "Menu")
                        }
                        onBack != null -> IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background),
            )
        },
    ) { padding ->
        val profile = state.profile
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator(color = Cream)
            }
            profile == null -> Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), Alignment.Center) {
                Text(state.error ?: ProfileViewModel.NOT_FOUND, textAlign = TextAlign.Center, color = Muted)
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ProfileHeader(state, onOpenFollows, onEditProfile, viewModel::toggleFollow)
                }
                if (state.posts.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            if (state.isMe) "Your posts will appear here." else "No posts yet.",
                            color = Muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                        )
                    }
                } else {
                    items(state.posts, key = { it.id }) { PostTile(it) }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            "~ No more posts for now ~",
                            color = Muted,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(
    state: ProfileUiState,
    onOpenFollows: (Boolean) -> Unit,
    onEditProfile: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    val profile = state.profile ?: return
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(profile.photoUrl, 84.dp, contentDescription = "Profile picture of ${profile.displayName}")
            Spacer(Modifier.weight(1f))
            Stat(profile.followers.size, "Followers") { onOpenFollows(false) }
            Spacer(Modifier.width(24.dp))
            Stat(profile.following.size, "Following") { onOpenFollows(true) }
            Spacer(Modifier.width(8.dp))
        }
        Text(profile.displayName, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
        Text(
            ProfileForms.shownDescription(profile.description, state.isMe),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.size(12.dp))
        when {
            state.isMe -> OutlinedButton(onClick = onEditProfile, modifier = Modifier.fillMaxWidth()) {
                Text("Edit profile")
            }
            state.isFollowing -> OutlinedButton(
                onClick = onToggleFollow,
                enabled = !state.followBusy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Following") }
            else -> Button(
                onClick = onToggleFollow,
                enabled = !state.followBusy,
                colors = ButtonDefaults.buttonColors(containerColor = AccentRed, contentColor = Cream),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Follow") }
        }
        HorizontalDivider(Modifier.padding(top = 16.dp), color = Card)
    }
}

@Composable
private fun Stat(count: Int, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Show $label", onClick = onClick).padding(8.dp),
    ) {
        Text(count.toString(), style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

/** A square grid tile: the post's first image, or a play symbol for videos. Opens in M3. */
@Composable
private fun PostTile(post: PostSummary) {
    Box(Modifier.aspectRatio(1f).background(Card), contentAlignment = Alignment.Center) {
        if (post.thumbnailUrl != null) {
            AsyncImage(
                model = post.thumbnailUrl,
                contentDescription = post.title.ifBlank { "Post" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (post.isVideo) {
            Icon(Icons.Filled.PlayCircle, contentDescription = "Video: ${post.title}", tint = Cream, modifier = Modifier.size(36.dp))
        }
    }
}
