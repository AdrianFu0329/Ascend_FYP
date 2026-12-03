@preconcurrency import FirebaseAuth
@preconcurrency import FirebaseDatabase
@preconcurrency import FirebaseFirestore
@preconcurrency import FirebaseStorage
import UIKit

@MainActor
final class FirebaseProfileService: ProfileService {
    nonisolated static let maxPicturePx: CGFloat = 1024
    static let googleOnly = "You sign in with Google, so there's no Ascend password to change."
    static let wrongCurrentPassword = "Your current password is incorrect."

    private let db = Firestore.firestore()
    private let storage = Storage.storage()
    private let rtdb = Database.database()

    var myUid: String { Auth.auth().currentUser?.uid ?? "" }

    private func userDoc(_ uid: String) -> DocumentReference { db.collection("users").document(uid) }

    func profile(_ uid: String) -> AsyncThrowingStream<Profile?, Error> {
        AsyncThrowingStream { continuation in
            let registration = userDoc(uid).addSnapshotListener { snap, error in
                if let error { continuation.finish(throwing: error) } else { continuation.yield(snap.flatMap(Self.profile(from:))) }
            }
            continuation.onTermination = { _ in Task { @MainActor in registration.remove() } }
        }
    }

    func profiles(_ uids: [String]) async throws -> [Profile] {
        guard !uids.isEmpty else { return [] }
        var found: [String: Profile] = [:]
        // `in` queries take at most 30 values.
        let unique = Array(Set(uids))
        for start in stride(from: 0, to: unique.count, by: 30) {
            let chunk = Array(unique[start..<min(start + 30, unique.count)])
            let snap = try await db.collection("users").whereField(FieldPath.documentID(), in: chunk).getDocuments()
            for doc in snap.documents { if let p = Self.profile(from: doc) { found[p.uid] = p } }
        }
        return uids.compactMap { found[$0] }
    }

    func posts(_ uid: String) -> AsyncThrowingStream<[PostSummary], Error> {
        AsyncThrowingStream { continuation in
            let query = rtdb.reference(withPath: "posts").queryOrdered(byChild: "userId").queryEqual(toValue: uid)
            let handle = query.observe(.value) { snapshot in
                let posts = snapshot.children.compactMap { ($0 as? DataSnapshot).flatMap(Self.post(from:)) }
                continuation.yield(posts.sorted { $0.timestamp > $1.timestamp })
            } withCancel: { error in
                continuation.finish(throwing: error)
            }
            // DatabaseQuery isn't Sendable; it is only touched again on the main actor.
            nonisolated(unsafe) let observed = query
            continuation.onTermination = { _ in Task { @MainActor in observed.removeObserver(withHandle: handle) } }
        }
    }

    func myEmail() -> String? { Auth.auth().currentUser?.email }

    func hasPassword() -> Bool {
        Auth.auth().currentUser?.providerData.contains { $0.providerID == EmailAuthProviderID } ?? false
    }

    func setFollowing(_ uid: String, follow: Bool) async -> ProfileResult {
        let me = myUid
        guard !me.isEmpty, uid != me else { return .failure(AuthMessages.generic) }
        // Atomic array edits in one batch: concurrent follows never overwrite each other.
        let change: (String) -> FieldValue = { follow ? FieldValue.arrayUnion([$0]) : FieldValue.arrayRemove([$0]) }
        let batch = db.batch()
        batch.updateData(["following": change(uid)], forDocument: userDoc(me))
        batch.updateData(["followers": change(me)], forDocument: userDoc(uid))
        return await attempt { try await batch.commit() }
    }

    func updateProfile(displayName: String, description: String) async -> ProfileResult {
        guard let user = Auth.auth().currentUser else { return .failure(AuthMessages.generic) }
        let name = displayName.trimmingCharacters(in: .whitespacesAndNewlines)
        let bio = description.trimmingCharacters(in: .whitespacesAndNewlines)
        return await attempt {
            try await userDoc(user.uid).updateData(["displayName": name, "description": bio])
            let change = user.createProfileChangeRequest()
            change.displayName = name
            try await change.commitChanges()
        }
    }

    func changePicture(_ imageData: Data) async -> ProfileResult {
        guard let user = Auth.auth().currentUser else { return .failure(AuthMessages.generic) }
        guard let jpeg = Self.scaledJPEG(imageData) else {
            return .failure("That picture couldn't be opened. Try another one.")
        }
        return await attempt {
            // users/<uid>.jpeg, as storage.rules expect. max-age=0 so other phones
            // check for the new picture instead of showing a cached one.
            let ref = storage.reference(withPath: "users/\(user.uid).jpeg")
            let metadata = StorageMetadata()
            metadata.contentType = "image/jpeg"
            metadata.cacheControl = "private, max-age=0"
            _ = try await ref.putDataAsync(jpeg, metadata: metadata)
            let url = try await ref.downloadURL()
            try await userDoc(user.uid).updateData(["photoURL": url.absoluteString])
            let change = user.createProfileChangeRequest()
            change.photoURL = url
            try await change.commitChanges()
        }
    }

    func changePassword(current: String, new: String) async -> ProfileResult {
        guard let user = Auth.auth().currentUser else { return .failure(AuthMessages.generic) }
        guard hasPassword(), let email = user.email else { return .failure(Self.googleOnly) }
        do {
            // Firebase requires a recent sign-in to change a password.
            try await user.reauthenticate(with: EmailAuthProvider.credential(withEmail: email, password: current))
            try await user.updatePassword(to: new)
            return .success
        } catch let error as NSError where error.domain == AuthErrorDomain {
            // 17009 wrongPassword, 17004 invalidCredential
            return .failure([17009, 17004].contains(error.code) ? Self.wrongCurrentPassword : AuthMessages.forCode(error.code))
        } catch {
            return .failure(AuthMessages.generic)
        }
    }

    // MARK: - Helpers

    private func attempt(_ body: () async throws -> Void) async -> ProfileResult {
        do {
            try await body()
            return .success
        } catch let error as NSError where error.domain == NSURLErrorDomain
            || (error.domain == FirestoreErrorDomain && error.code == FirestoreErrorCode.unavailable.rawValue) {
            return .failure(AuthMessages.noConnection)
        } catch {
            return .failure(AuthMessages.generic)
        }
    }

    /// Scales an image to at most maxPicturePx on its longer side and encodes it as JPEG.
    nonisolated static func scaledJPEG(_ data: Data) -> Data? {
        guard let image = UIImage(data: data), image.size.width > 0, image.size.height > 0 else { return nil }
        let scale = min(1, maxPicturePx / max(image.size.width, image.size.height))
        let size = CGSize(width: (image.size.width * scale).rounded(), height: (image.size.height * scale).rounded())
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let resized = UIGraphicsImageRenderer(size: size, format: format).image { _ in
            image.draw(in: CGRect(origin: .zero, size: size))
        }
        return resized.jpegData(compressionQuality: 0.85)
    }

    nonisolated static func profile(from snap: DocumentSnapshot) -> Profile? {
        guard snap.exists else { return nil }
        let name = (snap.get("displayName") as? String)?.trimmingCharacters(in: .whitespaces)
        let photo = (snap.get("photoURL") as? String).flatMap { $0.hasPrefix("http") ? URL(string: $0) : nil }
        return Profile(
            uid: snap.documentID,
            displayName: name?.isEmpty == false ? name! : "Unknown",
            photoURL: photo,
            description: snap.get("description") as? String ?? "",
            followers: (snap.get("followers") as? [Any])?.compactMap { $0 as? String } ?? [],
            following: (snap.get("following") as? [Any])?.compactMap { $0 as? String } ?? []
        )
    }

    nonisolated static func post(from snap: DataSnapshot) -> PostSummary? {
        let value = snap.value as? [String: Any] ?? [:]
        let isVideo = value["type"] as? String == "Video"
        let firstImage = (value["imageURLs"] as? [Any])?.first as? String
        return PostSummary(
            id: snap.key,
            title: value["title"] as? String ?? "",
            thumbnailURL: isVideo ? nil : firstImage.flatMap(URL.init(string:)),
            isVideo: isVideo,
            timestamp: (value["timestamp"] as? NSNumber)?.doubleValue ?? 0
        )
    }
}
