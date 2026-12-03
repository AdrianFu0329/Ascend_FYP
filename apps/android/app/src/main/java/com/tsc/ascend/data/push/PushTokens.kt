package com.tsc.ascend.data.push

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

/**
 * Keeps users/{uid}.fcmToken pointing at this device, which is where the
 * Cloud Functions (functions/src/index.ts) send pushes.
 */
class PushTokens(
    private val db: FirebaseFirestore,
    private val messaging: FirebaseMessaging,
) {
    suspend fun sync(uid: String) {
        save(uid, messaging.token.await())
    }

    suspend fun save(uid: String, token: String) {
        db.collection("users").document(uid).update("fcmToken", token).await()
    }

    suspend fun clear(uid: String) {
        db.collection("users").document(uid).update("fcmToken", FieldValue.delete()).await()
    }
}
