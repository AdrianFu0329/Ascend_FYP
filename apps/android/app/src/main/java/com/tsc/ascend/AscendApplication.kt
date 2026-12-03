package com.tsc.ascend

import android.app.Application
import android.content.ContentResolver
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import com.tsc.ascend.data.auth.AuthRepository
import com.tsc.ascend.data.auth.FirebaseAuthRepository
import com.tsc.ascend.data.profile.FirebaseProfileRepository
import com.tsc.ascend.data.profile.ProfileRepository
import com.tsc.ascend.data.push.PushTokens
import com.tsc.ascend.data.user.UserProfiles

/** Builds the app's long-lived objects once; screens get them through this. */
class AppContainer(private val contentResolver: ContentResolver) {
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    val pushTokens by lazy { PushTokens(firestore, FirebaseMessaging.getInstance()) }
    val auth: AuthRepository by lazy {
        FirebaseAuthRepository(FirebaseAuth.getInstance(), UserProfiles(firestore), pushTokens)
    }
    val profiles: ProfileRepository by lazy {
        FirebaseProfileRepository(
            FirebaseAuth.getInstance(),
            firestore,
            FirebaseStorage.getInstance(),
            FirebaseDatabase.getInstance(),
            contentResolver,
        )
    }
}

class AscendApplication : Application() {
    val container by lazy { AppContainer(contentResolver) }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.USE_EMULATORS) useFirebaseEmulators()
    }

    /** Debug builds with -Pascend.emulators=true: the local emulators (ports from firebase.json). */
    private fun useFirebaseEmulators() {
        val host = "10.0.2.2" // the Android emulator's address for the Mac
        FirebaseAuth.getInstance().useEmulator(host, 9099)
        FirebaseFirestore.getInstance().useEmulator(host, 8085)
        FirebaseDatabase.getInstance().useEmulator(host, 9000)
        FirebaseStorage.getInstance().useEmulator(host, 9199)
    }
}
