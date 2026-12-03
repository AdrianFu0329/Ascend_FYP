@preconcurrency import FirebaseAuth
@preconcurrency import FirebaseFirestore

/// users/{uid} documents, in the shape docs/native-migration.md section 3 fixes.
@MainActor
final class UserProfiles {
    private let db = Firestore.firestore()

    func createProfile(for user: User) async throws {
        try await db.collection("users").document(user.uid).setData(Self.newProfile(user))
    }

    /// Creates users/{uid} if this account has none yet (first Google sign-in, older accounts).
    func ensureProfile(for user: User) async throws {
        let ref = db.collection("users").document(user.uid)
        if try await !ref.getDocument().exists {
            try await ref.setData(Self.newProfile(user))
        }
    }

    private static func newProfile(_ user: User) -> [String: Any] {
        [
            "displayName": user.displayName ?? NSNull(),
            "email": user.email ?? NSNull(),
            "photoURL": user.photoURL?.absoluteString ?? NSNull(),
            "description": "",
            "followers": [String](),
            "following": [String](),
        ]
    }
}
