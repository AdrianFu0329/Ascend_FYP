package com.tsc.ascend.ui.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tsc.ascend.data.profile.Profile
import com.tsc.ascend.ui.components.Avatar
import com.tsc.ascend.ui.theme.AccentRed
import com.tsc.ascend.ui.theme.Background
import com.tsc.ascend.ui.theme.Cream
import com.tsc.ascend.ui.theme.Muted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowListScreen(
    viewModel: FollowListViewModel,
    showFollowing: Boolean,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(if (showFollowing) 1 else 0) }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("Connections") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = Background, contentColor = Cream) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Followers (${state.followers.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Following (${state.following.size})") })
            }
            val people = if (tab == 0) state.followers else state.following
            when {
                state.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Cream) }
                state.error != null -> Message(state.error!!)
                people.isEmpty() -> Message(if (tab == 0) "No followers yet." else "Not following anyone yet.")
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(people, key = { it.uid }) { PersonRow(it, onOpenProfile) }
                }
            }
        }
    }
}

@Composable
private fun PersonRow(person: Profile, onOpenProfile: (String) -> Unit) {
    ListItem(
        headlineContent = { Text(person.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = person.description.takeIf { it.isNotBlank() }?.let {
            { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted) }
        },
        leadingContent = { Avatar(person.photoUrl, 44.dp) },
        colors = ListItemDefaults.colors(containerColor = Background),
        modifier = Modifier.clickable { onOpenProfile(person.uid) },
    )
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) { Text(text, color = Muted) }
}
