package com.tsc.ascend

import android.net.Uri
import com.tsc.ascend.data.profile.PostSummary
import com.tsc.ascend.data.profile.Profile
import com.tsc.ascend.data.profile.ProfileRepository
import com.tsc.ascend.data.profile.ProfileResult
import com.tsc.ascend.ui.profile.ChangePasswordViewModel
import com.tsc.ascend.ui.profile.EditProfileViewModel
import com.tsc.ascend.ui.profile.FollowListViewModel
import com.tsc.ascend.ui.profile.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private fun person(uid: String, followers: List<String> = emptyList(), following: List<String> = emptyList()) =
    Profile(uid, uid.replaceFirstChar { it.uppercase() }, null, "", followers, following)

private class FakeProfiles(override val myUid: String = "me") : ProfileRepository {
    val people = MutableStateFlow(
        mapOf("me" to person("me", following = listOf("ann")), "ann" to person("ann", followers = listOf("me")), "bob" to person("bob")),
    )
    var postsFail = false
    var followResult: ProfileResult = ProfileResult.Success
    var passwordResult: ProfileResult = ProfileResult.Success
    var hasPasswordValue = true
    val calls = mutableListOf<String>()

    override fun profile(uid: String): Flow<Profile?> = people.map { it[uid] }
    override suspend fun profiles(uids: List<String>) = uids.mapNotNull { people.value[it] }
    override fun posts(uid: String): Flow<List<PostSummary>> = flow {
        if (postsFail) error("permission denied")
        emit(listOf(PostSummary("p1", "Futsal", "https://x/p.jpg", false, 2)))
    }
    override fun myEmail() = "me@ascend.test"
    override fun hasPassword() = hasPasswordValue
    override suspend fun setFollowing(uid: String, follow: Boolean): ProfileResult {
        calls += "follow:$uid:$follow"
        if (followResult == ProfileResult.Success) {
            val p = people.value[uid]!!
            val followers = if (follow) p.followers + myUid else p.followers - myUid
            people.value = people.value + (uid to p.copy(followers = followers))
        }
        return followResult
    }
    override suspend fun updateProfile(displayName: String, description: String) =
        ProfileResult.Success.also { calls += "update:$displayName:$description" }
    override suspend fun changePicture(image: Uri) = ProfileResult.Success
    override suspend fun changePassword(current: String, new: String) =
        passwordResult.also { calls += "password:$current:$new" }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun ownProfileCannotBeFollowed() {
        val repo = FakeProfiles()
        val vm = ProfileViewModel(repo, "me")
        assertTrue(vm.state.value.isMe)
        vm.toggleFollow()
        assertTrue(repo.calls.isEmpty())
    }

    @Test fun followAndUnfollow() {
        val repo = FakeProfiles()
        val vm = ProfileViewModel(repo, "bob")
        assertFalse(vm.state.value.isFollowing)
        vm.toggleFollow()
        assertTrue(vm.state.value.isFollowing)
        assertEquals(1, vm.state.value.profile!!.followers.size)
        vm.toggleFollow()
        assertFalse(vm.state.value.isFollowing)
        assertEquals(listOf("follow:bob:true", "follow:bob:false"), repo.calls)
    }

    @Test fun aFailedFollowIsUndone() {
        val repo = FakeProfiles().apply { followResult = ProfileResult.Failure("offline") }
        val vm = ProfileViewModel(repo, "bob")
        vm.toggleFollow()
        assertFalse(vm.state.value.isFollowing)
        assertEquals("offline", vm.state.value.message)
    }

    @Test fun postsFailingStillShowsTheProfile() {
        val repo = FakeProfiles().apply { postsFail = true }
        val vm = ProfileViewModel(repo, "ann")
        assertEquals("Ann", vm.state.value.profile?.displayName)
        assertTrue(vm.state.value.posts.isEmpty())
        assertNull(vm.state.value.error)
    }

    @Test fun missingProfileSaysSo() {
        val vm = ProfileViewModel(FakeProfiles(), "ghost")
        assertEquals(ProfileViewModel.NOT_FOUND, vm.state.value.error)
    }

    @Test fun followListsLoadBothSides() {
        val vm = FollowListViewModel(FakeProfiles(), "ann")
        assertEquals(listOf("me"), vm.state.value.followers.map { it.uid })
        assertTrue(vm.state.value.following.isEmpty())
    }

    @Test fun editSavesOnlyValidChanges() {
        val repo = FakeProfiles()
        val vm = EditProfileViewModel(repo)
        assertFalse(vm.state.value.canSave) // nothing changed
        vm.setName("  ")
        assertFalse(vm.state.value.canSave)
        vm.setName(" Me Again ")
        vm.setDescription("Futsal on Fridays")
        vm.save()
        assertTrue(vm.state.value.saved)
        assertEquals(listOf("update: Me Again :Futsal on Fridays"), repo.calls)
    }

    @Test fun passwordChangeReportsFailuresAndClearsOnSuccess() {
        val repo = FakeProfiles().apply { passwordResult = ProfileResult.Failure("Your current password is incorrect.") }
        val vm = ChangePasswordViewModel(repo)
        vm.update { it.copy(current = "old123", new = "secret1", confirm = "secret1") }
        vm.submit()
        assertEquals("Your current password is incorrect.", vm.state.value.error)
        repo.passwordResult = ProfileResult.Success
        vm.submit()
        assertTrue(vm.state.value.done)
        assertEquals("", vm.state.value.new)
    }
}
