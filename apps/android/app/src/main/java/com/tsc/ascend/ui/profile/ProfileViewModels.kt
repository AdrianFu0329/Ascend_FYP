package com.tsc.ascend.ui.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tsc.ascend.data.profile.PostSummary
import com.tsc.ascend.data.profile.Profile
import com.tsc.ascend.data.profile.ProfileRepository
import com.tsc.ascend.data.profile.ProfileResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A profile page: the user, their posts, and whether you follow them. */
data class ProfileUiState(
    val loading: Boolean = true,
    val profile: Profile? = null,
    val posts: List<PostSummary> = emptyList(),
    val isMe: Boolean = false,
    val isFollowing: Boolean = false,
    val followBusy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

class ProfileViewModel(private val repo: ProfileRepository, private val uid: String) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState(isMe = uid == repo.myUid))
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(repo.profile(uid), repo.posts(uid).onStart { emit(emptyList()) }.catch { emit(emptyList()) }) { profile, posts ->
                profile to posts
            }
                .catch { _state.update { it.copy(loading = false, error = LOAD_FAILED) } }
                .collect { (profile, posts) ->
                    _state.update {
                        it.copy(
                            loading = false,
                            profile = profile,
                            posts = posts,
                            isFollowing = profile?.followers?.contains(repo.myUid) == true,
                            error = if (profile == null) NOT_FOUND else null,
                        )
                    }
                }
        }
    }

    fun toggleFollow() {
        val s = _state.value
        if (s.isMe || s.followBusy || s.profile == null) return
        val follow = !s.isFollowing
        // Show the change at once; the live profile confirms it (or a failure reverts it).
        _state.update { it.copy(followBusy = true, isFollowing = follow) }
        viewModelScope.launch {
            val result = repo.setFollowing(uid, follow)
            _state.update {
                if (result is ProfileResult.Failure) {
                    it.copy(followBusy = false, isFollowing = !follow, message = result.message)
                } else it.copy(followBusy = false)
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }

    companion object {
        const val LOAD_FAILED = "This profile couldn't be loaded. Check your connection."
        const val NOT_FOUND = "This account no longer exists."
    }
}

/** Followers and following of one user, each loaded once. */
data class FollowListUiState(
    val loading: Boolean = true,
    val followers: List<Profile> = emptyList(),
    val following: List<Profile> = emptyList(),
    val error: String? = null,
)

class FollowListViewModel(private val repo: ProfileRepository, private val uid: String) : ViewModel() {
    private val _state = MutableStateFlow(FollowListUiState())
    val state: StateFlow<FollowListUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.value = try {
                val profile = repo.profile(uid).first()
                FollowListUiState(
                    loading = false,
                    followers = repo.profiles(profile?.followers.orEmpty()),
                    following = repo.profiles(profile?.following.orEmpty()),
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                FollowListUiState(loading = false, error = ProfileViewModel.LOAD_FAILED)
            }
        }
    }
}

/** Edit your own name, bio and picture. */
data class EditProfileUiState(
    val loading: Boolean = true,
    val displayName: String = "",
    val description: String = "",
    val photoUrl: String? = null,
    val email: String? = null,
    val hasPassword: Boolean = false,
    val saving: Boolean = false,
    val uploadingPicture: Boolean = false,
    val saved: Boolean = false,
    val message: String? = null,
    private val originalName: String = "",
    private val originalDescription: String = "",
) {
    val nameProblem get() = ProfileForms.nameProblem(displayName)
    val descriptionProblem get() = ProfileForms.descriptionProblem(description)
    val changed get() = displayName.trim() != originalName || description.trim() != originalDescription
    val canSave get() = !loading && !saving && changed && nameProblem == null && descriptionProblem == null

    fun loaded(profile: Profile?) = copy(
        loading = false,
        displayName = profile?.displayName.orEmpty(),
        description = profile?.description.orEmpty(),
        photoUrl = profile?.photoUrl,
        originalName = profile?.displayName.orEmpty(),
        originalDescription = profile?.description.orEmpty(),
    )
}

class EditProfileViewModel(private val repo: ProfileRepository) : ViewModel() {
    private val _state = MutableStateFlow(EditProfileUiState(email = repo.myEmail(), hasPassword = repo.hasPassword()))
    val state: StateFlow<EditProfileUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = runCatching { repo.profile(repo.myUid).first() }.getOrNull()
            _state.update { it.loaded(profile) }
            // Keep the picture current after an upload.
            runCatching { repo.profile(repo.myUid).collect { p -> _state.update { it.copy(photoUrl = p?.photoUrl) } } }
        }
    }

    fun setName(value: String) = _state.update { it.copy(displayName = value) }
    fun setDescription(value: String) = _state.update { it.copy(description = value) }
    fun messageShown() = _state.update { it.copy(message = null) }

    fun save() {
        val s = _state.value
        if (!s.canSave) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            when (val r = repo.updateProfile(s.displayName, s.description)) {
                ProfileResult.Success -> _state.update { it.copy(saving = false, saved = true) }
                is ProfileResult.Failure -> _state.update { it.copy(saving = false, message = r.message) }
            }
        }
    }

    fun changePicture(image: Uri) {
        if (_state.value.uploadingPicture) return
        _state.update { it.copy(uploadingPicture = true) }
        viewModelScope.launch {
            val r = repo.changePicture(image)
            _state.update {
                it.copy(
                    uploadingPicture = false,
                    message = if (r is ProfileResult.Failure) r.message else "Profile picture updated",
                )
            }
        }
    }
}

/** Change password, after confirming the current one. */
data class ChangePasswordUiState(
    val current: String = "",
    val new: String = "",
    val confirm: String = "",
    val busy: Boolean = false,
    val done: Boolean = false,
    val error: String? = null,
) {
    val problem get() = ProfileForms.passwordProblem(current, new, confirm)
    val canSubmit get() = !busy && ProfileForms.canChangePassword(current, new, confirm)
}

class ChangePasswordViewModel(private val repo: ProfileRepository) : ViewModel() {
    private val _state = MutableStateFlow(ChangePasswordUiState())
    val state: StateFlow<ChangePasswordUiState> = _state.asStateFlow()

    fun update(transform: (ChangePasswordUiState) -> ChangePasswordUiState) =
        _state.update { transform(it).copy(error = null) }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val r = repo.changePassword(s.current, s.new)) {
                ProfileResult.Success -> _state.value = ChangePasswordUiState(done = true)
                is ProfileResult.Failure -> _state.update { it.copy(busy = false, error = r.message) }
            }
        }
    }
}
