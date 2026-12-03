package com.tsc.ascend.ui.shell

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.tsc.ascend.R

/** The five top-level destinations, in the Flutter app's order. */
enum class Tab(
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Home(R.string.tab_home, Icons.Outlined.Home, Icons.Filled.Home),
    Messages(R.string.tab_messages, Icons.Outlined.ChatBubbleOutline, Icons.Filled.ChatBubble),
    Create(R.string.tab_create, Icons.Outlined.AddCircleOutline, Icons.Filled.AddCircle),
    Community(R.string.tab_community, Icons.Outlined.Groups, Icons.Filled.Groups),
    Profile(R.string.tab_profile, Icons.Outlined.Person, Icons.Filled.Person);

    companion object {
        /** The tab a push notification's `data.type` opens (see docs/native-migration.md). */
        fun forPushType(type: String?): Tab = when (type) {
            "chat" -> Messages
            "group" -> Community
            else -> Home
        }
    }
}
