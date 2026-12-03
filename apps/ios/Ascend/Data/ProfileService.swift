import Foundation

/// A public profile, users/{uid} (docs/native-migration.md section 3).
struct Profile: Equatable, Identifiable, Sendable {
    let uid: String
    var displayName: String
    var photoURL: URL?
    var description: String
    var followers: [String]
    var following: [String]
    var id: String { uid }
}

/// One of a user's posts (Realtime Database posts/{id}), enough for a grid tile.
struct PostSummary: Equatable, Identifiable, Sendable {
    let id: String
    let title: String
    /// First image, or nil for a video post.
    let thumbnailURL: URL?
    let isVideo: Bool
    let timestamp: Double
}

enum ProfileResult: Equatable {
    case success
    case failure(String)
}

/// Profile reads and edits, behind a protocol so view models can be tested with a fake.
@MainActor
protocol ProfileService: AnyObject {
    /// The signed-in user's uid.
    var myUid: String { get }
    /// Live profile; nil when the user has no profile document.
    func profile(_ uid: String) -> AsyncThrowingStream<Profile?, Error>
    /// Profiles for these uids, in the same order; unknown uids are left out.
    func profiles(_ uids: [String]) async throws -> [Profile]
    /// Live list of a user's posts, newest first.
    func posts(_ uid: String) -> AsyncThrowingStream<[PostSummary], Error>
    /// The signed-in user's email (private: never on the public profile).
    func myEmail() -> String?
    /// False for Google-only accounts, which have no Ascend password.
    func hasPassword() -> Bool
    func setFollowing(_ uid: String, follow: Bool) async -> ProfileResult
    func updateProfile(displayName: String, description: String) async -> ProfileResult
    func changePicture(_ imageData: Data) async -> ProfileResult
    func changePassword(current: String, new: String) async -> ProfileResult
}
