package com.tsc.ascend.data.profile

import android.net.Uri
import kotlinx.coroutines.flow.Flow

/** A public profile, users/{uid} (docs/native-migration.md section 3). */
data class Profile(
    val uid: String,
    val displayName: String,
    val photoUrl: String?,
    val description: String,
    val followers: List<String>,
    val following: List<String>,
)

/** One of a user's posts (Realtime Database posts/{id}), enough for a grid tile. */
data class PostSummary(
    val id: String,
    val title: String,
    /** First image, or null for a video post. */
    val thumbnailUrl: String?,
    val isVideo: Boolean,
    val timestamp: Long,
)

sealed interface ProfileResult {
    data object Success : ProfileResult
    data class Failure(val message: String) : ProfileResult
}

/** Profile reads and edits, behind an interface so view models can be tested with a fake. */
interface ProfileRepository {
    /** The signed-in user's uid. */
    val myUid: String

    /** Live profile; null when the user has no profile document. */
    fun profile(uid: String): Flow<Profile?>

    /** Profiles for these uids, in the same order; unknown uids are left out. */
    suspend fun profiles(uids: List<String>): List<Profile>

    /** Live list of a user's posts, newest first. */
    fun posts(uid: String): Flow<List<PostSummary>>

    /** The signed-in user's email (private: never on the public profile). */
    fun myEmail(): String?

    /** False for Google-only accounts, which have no Ascend password. */
    fun hasPassword(): Boolean

    suspend fun setFollowing(uid: String, follow: Boolean): ProfileResult
    suspend fun updateProfile(displayName: String, description: String): ProfileResult
    suspend fun changePicture(image: Uri): ProfileResult
    suspend fun changePassword(current: String, new: String): ProfileResult
}
