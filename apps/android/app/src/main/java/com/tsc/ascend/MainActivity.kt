package com.tsc.ascend

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.tsc.ascend.data.auth.Session
import com.tsc.ascend.ui.root.AscendRoot
import com.tsc.ascend.ui.shell.Tab
import com.tsc.ascend.ui.theme.AscendTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as AscendApplication).container
        val session = container.auth.session
            .stateIn(lifecycleScope, SharingStarted.Eagerly, Session.Loading)
        // Keep the splash up until Firebase says whether someone is signed in.
        splash.setKeepOnScreenCondition { session.value == Session.Loading }

        // A tapped push notification carries data.type in the launch intent.
        val startTab = Tab.forPushType(intent?.getStringExtra("type"))
        setContent {
            AscendTheme { AscendRoot(container, session, startTab) }
        }
    }
}
