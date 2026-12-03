package com.tsc.ascend.data.push

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.tsc.ascend.data.user.UserProfiles
import kotlinx.coroutines.tasks.await

/**
 * Keeps users/{uid}/private/account.fcmToken pointing at this device, which
 * is where the Cloud Functions (functions/src/index.ts) send pushes.
 */
class PushTokens(
    private val db: FirebaseFirestore,
    private val messaging: FirebaseMessaging,
) {
    suspend fun sync(uid: String) {
        save(uid, messaging.token.await())
    }

    suspend fun save(uid: String, token: String) {
        UserProfiles.account(db, uid).set(mapOf("fcmToken" to token), SetOptions.merge()).await()
    }

    suspend fun clear(uid: String) {
        UserProfiles.account(db, uid)
            .set(mapOf("fcmToken" to FieldValue.delete()), SetOptions.merge()).await()
    }
}
