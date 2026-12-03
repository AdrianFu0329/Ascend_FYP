package com.tsc.ascend.data.profile

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storageMetadata
import com.tsc.ascend.data.auth.AuthMessages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class FirebaseProfileRepository(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val rtdb: FirebaseDatabase,
    private val contentResolver: ContentResolver,
) : ProfileRepository {

    override val myUid: String get() = auth.currentUser?.uid.orEmpty()

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun profile(uid: String): Flow<Profile?> = callbackFlow {
        val registration = userDoc(uid).addSnapshotListener { snap, error ->
            if (error != null) close(error) else trySend(snap?.toProfile())
        }
        awaitClose { registration.remove() }
    }

    override suspend fun profiles(uids: List<String>): List<Profile> {
        if (uids.isEmpty()) return emptyList()
        // whereIn takes at most 30 values.
        val found = uids.distinct().chunked(30).flatMap { chunk ->
            db.collection("users").whereIn(FieldPath.documentId(), chunk).get().await()
                .documents.mapNotNull { it.toProfile() }
        }.associateBy { it.uid }
        return uids.mapNotNull { found[it] }
    }

    override fun posts(uid: String): Flow<List<PostSummary>> = callbackFlow {
        val query = rtdb.getReference("posts").orderByChild("userId").equalTo(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.children.mapNotNull { it.toPostSummary() }.sortedByDescending { it.timestamp })
            }
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override fun myEmail(): String? = auth.currentUser?.email

    override fun hasPassword(): Boolean =
        auth.currentUser?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true

    override suspend fun setFollowing(uid: String, follow: Boolean): ProfileResult = attempt {
        val me = myUid
        require(me.isNotEmpty() && uid != me)
        // Atomic array edits in one batch: concurrent follows never overwrite each other.
        val change = { value: String -> if (follow) FieldValue.arrayUnion(value) else FieldValue.arrayRemove(value) }
        db.batch()
            .update(userDoc(me), "following", change(uid))
            .update(userDoc(uid), "followers", change(me))
            .commit().await()
    }

    override suspend fun updateProfile(displayName: String, description: String): ProfileResult = attempt {
        val user = auth.currentUser ?: error("signed out")
        val name = displayName.trim()
        userDoc(user.uid).update(mapOf("displayName" to name, "description" to description.trim())).await()
        user.updateProfile(userProfileChangeRequest { this.displayName = name }).await()
    }

    override suspend fun changePicture(image: Uri): ProfileResult = attempt {
        val user = auth.currentUser ?: error("signed out")
        val jpeg = withContext(Dispatchers.IO) { readScaledJpeg(image) }
            ?: return ProfileResult.Failure("That picture couldn't be opened. Try another one.")
        // users/<uid>.jpeg, as storage.rules expect. max-age=0 so other phones
        // check for the new picture instead of showing a cached one.
        val ref = storage.reference.child("users/${user.uid}.jpeg")
        ref.putBytes(jpeg, storageMetadata {
            contentType = "image/jpeg"
            cacheControl = "private, max-age=0"
        }).await()
        val url = ref.downloadUrl.await()
        userDoc(user.uid).update("photoURL", url.toString()).await()
        user.updateProfile(userProfileChangeRequest { photoUri = url }).await()
    }

    override suspend fun changePassword(current: String, new: String): ProfileResult {
        val user = auth.currentUser ?: return ProfileResult.Failure(AuthMessages.GENERIC)
        val email = user.email
        if (!hasPassword() || email == null) return ProfileResult.Failure(GOOGLE_ONLY)
        return try {
            // Firebase requires a recent sign-in to change a password.
            user.reauthenticate(EmailAuthProvider.getCredential(email, current)).await()
            user.updatePassword(new).await()
            ProfileResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthException) {
            ProfileResult.Failure(
                when (e.errorCode) {
                    "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD" -> WRONG_CURRENT_PASSWORD
                    else -> AuthMessages.forCode(e.errorCode)
                },
            )
        } catch (e: FirebaseNetworkException) {
            ProfileResult.Failure(AuthMessages.NO_CONNECTION)
        } catch (e: Exception) {
            ProfileResult.Failure(AuthMessages.GENERIC)
        }
    }

    /** Decodes the picked image, scales it to at most MAX_PICTURE_PX, and re-encodes it as JPEG. */
    private fun readScaledJpeg(uri: Uri): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_PICTURE_PX) sample *= 2
        val decoded = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val scale = MAX_PICTURE_PX.toFloat() / maxOf(decoded.width, decoded.height)
        val bitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true)
        } else decoded
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }

    private inline fun attempt(block: () -> Unit): ProfileResult = try {
        block()
        ProfileResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseNetworkException) {
        ProfileResult.Failure(AuthMessages.NO_CONNECTION)
    } catch (e: Exception) {
        ProfileResult.Failure(AuthMessages.GENERIC)
    }

    companion object {
        const val MAX_PICTURE_PX = 1024
        const val GOOGLE_ONLY = "You sign in with Google, so there's no Ascend password to change."
        const val WRONG_CURRENT_PASSWORD = "Your current password is incorrect."
    }
}

private fun DocumentSnapshot.toProfile(): Profile? {
    if (!exists()) return null
    @Suppress("UNCHECKED_CAST")
    fun strings(field: String) = (get(field) as? List<*>)?.filterIsInstance<String>().orEmpty()
    return Profile(
        uid = id,
        displayName = getString("displayName")?.takeIf { it.isNotBlank() } ?: "Unknown",
        photoUrl = getString("photoURL")?.takeIf { it.startsWith("http") },
        description = getString("description").orEmpty(),
        followers = strings("followers"),
        following = strings("following"),
    )
}

private fun DataSnapshot.toPostSummary(): PostSummary? {
    val id = key ?: return null
    val isVideo = child("type").getValue(String::class.java) == "Video"
    val firstImage = child("imageURLs").children.firstOrNull()?.getValue(String::class.java)
    return PostSummary(
        id = id,
        title = child("title").getValue(String::class.java).orEmpty(),
        thumbnailUrl = if (isVideo) null else firstImage,
        isVideo = isVideo,
        timestamp = (child("timestamp").value as? Number)?.toLong() ?: 0L,
    )
}
