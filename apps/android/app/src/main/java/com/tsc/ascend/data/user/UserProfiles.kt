package com.tsc.ascend.data.user

import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * users/{uid}: the public profile (docs/native-migration.md section 3), and
 * users/{uid}/private/account: email and FCM token, readable only by the owner.
 */
class UserProfiles(private val db: FirebaseFirestore) {

    suspend fun createProfile(user: FirebaseUser) {
        db.batch()
            .set(profile(user.uid), newProfile(user))
            .apply { user.email?.let { set(account(user.uid), mapOf("email" to it), SetOptions.merge()) } }
            .commit().await()
    }

    /** Creates users/{uid} if this account has none yet (first Google sign-in, older accounts). */
    suspend fun ensureProfile(user: FirebaseUser) {
        if (!profile(user.uid).get().await().exists()) createProfile(user)
    }

    private fun profile(uid: String) = db.collection("users").document(uid)

    private fun newProfile(user: FirebaseUser) = mapOf(
        "displayName" to user.displayName,
        "photoURL" to user.photoUrl?.toString(),
        "description" to "",
        "followers" to emptyList<String>(),
        "following" to emptyList<String>(),
    )

    companion object {
        fun account(db: FirebaseFirestore, uid: String): DocumentReference =
            db.collection("users").document(uid).collection("private").document("account")
    }

    private fun account(uid: String) = account(db, uid)
}
