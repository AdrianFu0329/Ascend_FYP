package com.tsc.ascend.data.push

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.tsc.ascend.AscendApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives new FCM tokens. Notification messages themselves are shown by the
 * system while the app is in the background; tapping one opens MainActivity
 * with data.type in its extras.
 */
class AscendMessagingService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val tokens = (application as AscendApplication).container.pushTokens
        scope.launch { runCatching { tokens.save(uid, token) } }
    }
}
