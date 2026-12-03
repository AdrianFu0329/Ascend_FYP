@preconcurrency import FirebaseAuth
@preconcurrency import FirebaseFirestore

/// users/{uid}: the public profile (docs/native-migration.md section 3), and
/// users/{uid}/private/account: email and FCM token, readable only by the owner.
@MainActor
final class UserProfiles {
    private let db = Firestore.firestore()

    nonisolated static func account(_ db: Firestore, uid: String) -> DocumentReference {
        db.collection("users").document(uid).collection("private").document("account")
    }

    func createProfile(for user: User) async throws {
        let batch = db.batch()
        batch.setData(Self.newProfile(user), forDocument: db.collection("users").document(user.uid))
        if let email = user.email {
            batch.setData(["email": email], forDocument: Self.account(db, uid: user.uid), merge: true)
        }
        try await batch.commit()
    }

    /// Creates users/{uid} if this account has none yet (first Google sign-in, older accounts).
    func ensureProfile(for user: User) async throws {
        if try await !db.collection("users").document(user.uid).getDocument().exists {
            try await createProfile(for: user)
        }
    }

    private static func newProfile(_ user: User) -> [String: Any] {
        [
            "displayName": user.displayName ?? NSNull(),
            "photoURL": user.photoURL?.absoluteString ?? NSNull(),
            "description": "",
            "followers": [String](),
            "following": [String](),
        ]
    }
}
