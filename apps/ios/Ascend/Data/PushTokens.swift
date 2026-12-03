@preconcurrency import FirebaseFirestore
@preconcurrency import FirebaseMessaging

/// Keeps users/{uid}.fcmToken pointing at this device, which is where the
/// Cloud Functions (functions/src/index.ts) send pushes.
@MainActor
final class PushTokens {
    private let db = Firestore.firestore()

    /// Saves the current token. Needs an APNs token first, so on the
    /// simulator or before push is set up this quietly does nothing.
    func sync(uid: String) async {
        guard Messaging.messaging().apnsToken != nil,
              let token = try? await Messaging.messaging().token() else { return }
        try? await save(uid: uid, token: token)
    }

    func save(uid: String, token: String) async throws {
        try await db.collection("users").document(uid).updateData(["fcmToken": token])
    }

    func clear(uid: String) async throws {
        try await db.collection("users").document(uid).updateData(["fcmToken": FieldValue.delete()])
    }
}
