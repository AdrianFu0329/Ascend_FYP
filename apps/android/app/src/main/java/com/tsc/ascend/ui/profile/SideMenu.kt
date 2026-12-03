package com.tsc.ascend.ui.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tsc.ascend.data.profile.Profile
import com.tsc.ascend.ui.components.Avatar
import com.tsc.ascend.ui.theme.Background
import com.tsc.ascend.ui.theme.Card
import com.tsc.ascend.ui.theme.Cream

/** The profile tab's drawer: your events and groups, and signing out. */
@Composable
fun SideMenu(
    profile: Profile?,
    onEvents: () -> Unit,
    onGroups: () -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = NavigationDrawerItemDefaults.colors(
        unselectedContainerColor = Background,
        unselectedTextColor = Cream,
        unselectedIconColor = Cream,
    )
    ModalDrawerSheet(drawerContainerColor = Background) {
        Column(Modifier.fillMaxHeight().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                Avatar(profile?.photoUrl, 44.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    profile?.displayName.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HorizontalDivider(color = Card, modifier = Modifier.padding(vertical = 8.dp))
            NavigationDrawerItem(
                label = { Text("Your events") },
                icon = { Icon(Icons.Filled.Event, contentDescription = null) },
                selected = false,
                onClick = onEvents,
                colors = colors,
            )
            NavigationDrawerItem(
                label = { Text("Your groups") },
                icon = { Icon(Icons.Filled.Groups, contentDescription = null) },
                selected = false,
                onClick = onGroups,
                colors = colors,
            )
            Spacer(Modifier.weight(1f))
            NavigationDrawerItem(
                label = { Text("Sign out") },
                icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                selected = false,
                onClick = onSignOut,
                colors = colors,
            )
        }
    }
}
