package com.tsc.ascend.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tsc.ascend.ui.notifications.NotificationPrompt
import com.tsc.ascend.ui.theme.AccentRed
import com.tsc.ascend.ui.theme.AscendTheme
import com.tsc.ascend.ui.theme.Cream
import com.tsc.ascend.ui.theme.Muted

/**
 * The signed-in app: a bottom bar with the five tabs. Each tab is a
 * placeholder until its milestone (docs/native-migration.md, section 4).
 */
@Composable
fun AppShell(
    startTab: Tab = Tab.Home,
    displayName: String? = null,
    onSignOut: () -> Unit = {},
) {
    var selected by rememberSaveable { mutableStateOf(startTab) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selected = tab },
                        icon = {
                            Icon(
                                if (isSelected) tab.selectedIcon else tab.icon,
                                contentDescription = stringResource(tab.label),
                            )
                        },
                        label = { Text(stringResource(tab.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Cream,
                            selectedTextColor = Cream,
                            indicatorColor = AccentRed,
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            NotificationPrompt()
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (selected == Tab.Profile) {
                    // Placeholder until M2 (profile): enough to test sign-in and sign-out.
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(displayName ?: "Signed in", style = MaterialTheme.typography.titleLarge)
                        OutlinedButton(onClick = onSignOut, modifier = Modifier.padding(top = 16.dp)) {
                            Text("Sign out")
                        }
                    }
                } else {
                    Text(stringResource(selected.label), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

@Preview
@Composable
private fun AppShellPreview() {
    AscendTheme { AppShell() }
}
