import Foundation
import Observation

/// A profile page: the user, their posts, and whether you follow them.
@MainActor
@Observable
final class ProfileViewModel {
    static let loadFailed = "This profile couldn't be loaded. Check your connection."
    static let notFound = "This account no longer exists."

    let uid: String
    let isMe: Bool
    private(set) var loading = true
    private(set) var profile: Profile?
    private(set) var posts: [PostSummary] = []
    private(set) var isFollowing = false
    private(set) var followBusy = false
    private(set) var error: String?
    var message: String?

    private let service: ProfileService

    init(service: ProfileService, uid: String) {
        self.service = service
        self.uid = uid
        isMe = uid == service.myUid
    }

    /// Follows the profile and posts until the view goes away (call from `.task`).
    func observe() async {
        await withTaskGroup(of: Void.self) { group in
            group.addTask { await self.observeProfile() }
            group.addTask { await self.observePosts() }
        }
    }

    private func observeProfile() async {
        do {
            for try await next in service.profile(uid) {
                profile = next
                loading = false
                error = next == nil ? Self.notFound : nil
                if !followBusy { isFollowing = next?.followers.contains(service.myUid) ?? false }
            }
        } catch {
            loading = false
            if profile == nil { self.error = Self.loadFailed }
        }
    }

    /// Posts failing to load leaves the grid empty but still shows the profile.
    private func observePosts() async {
        do {
            for try await next in service.posts(uid) { posts = next }
        } catch {
            posts = []
        }
    }

    func toggleFollow() async {
        guard !isMe, !followBusy, profile != nil else { return }
        let follow = !isFollowing
        // Show the change at once; the live profile confirms it (or a failure reverts it).
        isFollowing = follow
        followBusy = true
        let result = await service.setFollowing(uid, follow: follow)
        followBusy = false
        if case .failure(let text) = result {
            isFollowing = !follow
            message = text
        }
    }
}

/// Followers and following of one user, each loaded once.
@MainActor
@Observable
final class FollowListViewModel {
    private(set) var loading = true
    private(set) var followers: [Profile] = []
    private(set) var following: [Profile] = []
    private(set) var error: String?

    private let service: ProfileService
    private let uid: String

    init(service: ProfileService, uid: String) {
        self.service = service
        self.uid = uid
    }

    func load() async {
        do {
            var stream = service.profile(uid).makeAsyncIterator()
            let profile = try await stream.next() ?? nil
            followers = try await service.profiles(profile?.followers ?? [])
            following = try await service.profiles(profile?.following ?? [])
        } catch {
            self.error = ProfileViewModel.loadFailed
        }
        loading = false
    }
}

/// Edit your own name, bio and picture.
@MainActor
@Observable
final class EditProfileViewModel {
    private(set) var loading = true
    var displayName = ""
    var description = ""
    private(set) var photoURL: URL?
    let email: String?
    let hasPassword: Bool
    private(set) var saving = false
    private(set) var uploadingPicture = false
    private(set) var saved = false
    var message: String?
    private var originalName = ""
    private var originalDescription = ""

    private let service: ProfileService

    init(service: ProfileService) {
        self.service = service
        email = service.myEmail()
        hasPassword = service.hasPassword()
    }

    var nameProblem: String? { ProfileForms.nameProblem(displayName) }
    var descriptionProblem: String? { ProfileForms.descriptionProblem(description) }
    var changed: Bool { trim(displayName) != originalName || trim(description) != originalDescription }
    var canSave: Bool { !loading && !saving && changed && nameProblem == nil && descriptionProblem == nil }

    /// Loads the profile once, then keeps the picture current (call from `.task`).
    func observe() async {
        do {
            for try await profile in service.profile(service.myUid) {
                if loading {
                    displayName = profile?.displayName ?? ""
                    description = profile?.description ?? ""
                    originalName = displayName
                    originalDescription = description
                    loading = false
                }
                photoURL = profile?.photoURL
            }
        } catch {
            loading = false
        }
    }

    func save() async {
        guard canSave else { return }
        saving = true
        let result = await service.updateProfile(displayName: displayName, description: description)
        saving = false
        switch result {
        case .success: saved = true
        case .failure(let text): message = text
        }
    }

    func changePicture(_ data: Data) async {
        guard !uploadingPicture else { return }
        uploadingPicture = true
        let result = await service.changePicture(data)
        uploadingPicture = false
        if case .failure(let text) = result { message = text } else { message = "Profile picture updated" }
    }

    private func trim(_ s: String) -> String { s.trimmingCharacters(in: .whitespacesAndNewlines) }
}

/// Change password, after confirming the current one.
@MainActor
@Observable
final class ChangePasswordViewModel {
    var current = "" { didSet { error = nil } }
    var new = "" { didSet { error = nil } }
    var confirm = "" { didSet { error = nil } }
    private(set) var busy = false
    private(set) var done = false
    private(set) var error: String?

    private let service: ProfileService

    init(service: ProfileService) {
        self.service = service
    }

    var problem: String? { ProfileForms.passwordProblem(current: current, new: new, confirm: confirm) }
    var canSubmit: Bool { !busy && ProfileForms.canChangePassword(current: current, new: new, confirm: confirm) }

    func submit() async {
        guard canSubmit else { return }
        busy = true
        let result = await service.changePassword(current: current, new: new)
        busy = false
        switch result {
        case .success:
            current = ""; new = ""; confirm = ""
            done = true
        case .failure(let text):
            error = text
        }
    }
}
