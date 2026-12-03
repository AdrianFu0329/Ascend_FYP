package com.tsc.ascend

import android.app.Application
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.tsc.ascend.data.auth.AuthRepository
import com.tsc.ascend.data.auth.FirebaseAuthRepository
import com.tsc.ascend.data.push.PushTokens
import com.tsc.ascend.data.user.UserProfiles

/** Builds the app's long-lived objects once; screens get them through this. */
class AppContainer {
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    val pushTokens by lazy { PushTokens(firestore, FirebaseMessaging.getInstance()) }
    val auth: AuthRepository by lazy {
        FirebaseAuthRepository(FirebaseAuth.getInstance(), UserProfiles(firestore), pushTokens)
    }
}

class AscendApplication : Application() {
    val container = AppContainer()
}
