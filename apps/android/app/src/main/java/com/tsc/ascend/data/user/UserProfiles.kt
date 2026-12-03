package com.tsc.ascend.data.user

import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/** users/{uid} documents, in the shape docs/native-migration.md section 3 fixes. */
class UserProfiles(private val db: FirebaseFirestore) {

    suspend fun createProfile(user: FirebaseUser) {
        db.collection("users").document(user.uid).set(newProfile(user)).await()
    }

    /** Creates users/{uid} if this account has none yet (first Google sign-in, older accounts). */
    suspend fun ensureProfile(user: FirebaseUser) {
        val ref = db.collection("users").document(user.uid)
        if (!ref.get().await().exists()) ref.set(newProfile(user)).await()
    }

    private fun newProfile(user: FirebaseUser) = mapOf(
        "displayName" to user.displayName,
        "email" to user.email,
        "photoURL" to user.photoUrl?.toString(),
        "description" to "",
        "followers" to emptyList<String>(),
        "following" to emptyList<String>(),
    )
}
