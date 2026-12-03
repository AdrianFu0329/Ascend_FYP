import Foundation
import UIKit
import Testing
@testable import Ascend

struct ProfileFormsTests {
    @Test func namesMustBeFilledAndShort() {
        #expect(ProfileForms.nameProblem("   ") != nil)
        #expect(ProfileForms.nameProblem("  Ann  ") == nil)
        #expect(ProfileForms.nameProblem(String(repeating: "a", count: 30)) == nil)
        #expect(ProfileForms.nameProblem(String(repeating: "a", count: 31)) != nil)
    }

    @Test func passwordChangeRules() {
        #expect(ProfileForms.passwordProblem(current: "old", new: "", confirm: "") == nil)
        #expect(ProfileForms.passwordProblem(current: "old", new: "abc", confirm: "") == "Passwords need at least 6 characters.")
        #expect(ProfileForms.passwordProblem(current: "old", new: "secret1", confirm: "secret2") == "Passwords do not match")
        #expect(ProfileForms.passwordProblem(current: "secret1", new: "secret1", confirm: "secret1") != nil)
        #expect(ProfileForms.canChangePassword(current: "old123", new: "secret1", confirm: "secret1"))
        #expect(!ProfileForms.canChangePassword(current: "", new: "secret1", confirm: "secret1"))
    }

    @Test func emptyBioPromptsOnlyYou() {
        #expect(ProfileForms.shownDescription(" ", isMe: true) == "Empty~~ Add one today!")
        #expect(ProfileForms.shownDescription("", isMe: false) == "No bio yet.")
    }

    @Test func picturesAreScaledDown() throws {
        let big = UIGraphicsImageRenderer(size: CGSize(width: 3000, height: 1500)).image { _ in }
        let png = try #require(big.pngData())
        let jpeg = try #require(FirebaseProfileService.scaledJPEG(png))
        let decoded = try #require(UIImage(data: jpeg))
        #expect(decoded.size.width * decoded.scale == 1024)
        #expect(FirebaseProfileService.scaledJPEG(Data("not an image".utf8)) == nil)
    }
}

private func person(_ uid: String, followers: [String] = [], following: [String] = []) -> Profile {
    Profile(uid: uid, displayName: uid.capitalized, photoURL: nil, description: "", followers: followers, following: following)
}

@MainActor
final class FakeProfiles: ProfileService {
    let myUid = "me"
    var people = ["me": person("me", following: ["ann"]), "ann": person("ann", followers: ["me"]), "bob": person("bob")]
    var followResult = ProfileResult.success
    var passwordResult = ProfileResult.success
    var calls: [String] = []

    func profile(_ uid: String) -> AsyncThrowingStream<Profile?, Error> {
        AsyncThrowingStream { $0.yield(people[uid]); $0.finish() }
    }
    func profiles(_ uids: [String]) async throws -> [Profile] { uids.compactMap { people[$0] } }
    func posts(_ uid: String) -> AsyncThrowingStream<[PostSummary], Error> {
        AsyncThrowingStream { $0.finish(throwing: URLError(.notConnectedToInternet)) }
    }
    func myEmail() -> String? { "me@ascend.test" }
    func hasPassword() -> Bool { true }
    func setFollowing(_ uid: String, follow: Bool) async -> ProfileResult { calls.append("follow:\(uid):\(follow)"); return followResult }
    func updateProfile(displayName: String, description: String) async -> ProfileResult {
        calls.append("update:\(displayName):\(description)"); return .success
    }
    func changePicture(_ imageData: Data) async -> ProfileResult { .success }
    func changePassword(current: String, new: String) async -> ProfileResult { calls.append("password"); return passwordResult }
}

@MainActor
struct ProfileViewModelTests {
    @Test func ownProfileCannotBeFollowed() async {
        let fake = FakeProfiles()
        let model = ProfileViewModel(service: fake, uid: "me")
        await model.observe()
        #expect(model.isMe)
        await model.toggleFollow()
        #expect(fake.calls.isEmpty)
    }

    @Test func followingShowsAtOnceAndFailureReverts() async {
        let fake = FakeProfiles()
        let model = ProfileViewModel(service: fake, uid: "bob")
        await model.observe()
        #expect(!model.isFollowing)
        await model.toggleFollow()
        #expect(model.isFollowing)
        #expect(fake.calls == ["follow:bob:true"])

        fake.followResult = .failure("offline")
        await model.toggleFollow()
        #expect(model.isFollowing) // unfollow failed: still following
        #expect(model.message == "offline")
    }

    @Test func postsFailingStillShowsTheProfile() async {
        let model = ProfileViewModel(service: FakeProfiles(), uid: "ann")
        await model.observe()
        #expect(model.profile?.displayName == "Ann")
        #expect(model.isFollowing)
        #expect(model.posts.isEmpty)
        #expect(model.error == nil)
    }

    @Test func missingProfileSaysSo() async {
        let model = ProfileViewModel(service: FakeProfiles(), uid: "ghost")
        await model.observe()
        #expect(model.error == ProfileViewModel.notFound)
    }

    @Test func followListsLoadBothSides() async {
        let model = FollowListViewModel(service: FakeProfiles(), uid: "ann")
        await model.load()
        #expect(model.followers.map(\.uid) == ["me"])
        #expect(model.following.isEmpty)
    }

    @Test func editSavesOnlyValidChanges() async {
        let fake = FakeProfiles()
        let model = EditProfileViewModel(service: fake)
        await model.observe()
        #expect(!model.canSave)
        model.displayName = "  "
        #expect(!model.canSave)
        model.displayName = "Me Again"
        model.description = "Futsal on Fridays"
        await model.save()
        #expect(model.saved)
        #expect(fake.calls == ["update:Me Again:Futsal on Fridays"])
    }

    @Test func passwordChangeReportsFailuresAndClearsOnSuccess() async {
        let fake = FakeProfiles()
        fake.passwordResult = .failure(FirebaseProfileService.wrongCurrentPassword)
        let model = ChangePasswordViewModel(service: fake)
        model.current = "old123"; model.new = "secret1"; model.confirm = "secret1"
        await model.submit()
        #expect(model.error == FirebaseProfileService.wrongCurrentPassword)
        fake.passwordResult = .success
        await model.submit()
        #expect(model.done)
        #expect(model.new.isEmpty)
    }
}
