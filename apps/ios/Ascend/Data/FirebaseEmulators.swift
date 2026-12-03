#if DEBUG
@preconcurrency import FirebaseAuth
@preconcurrency import FirebaseDatabase
@preconcurrency import FirebaseFirestore
@preconcurrency import FirebaseStorage
import Foundation

/// Debug builds only: points the app at the local Firebase emulators when
/// launched with `-useFirebaseEmulators YES` (ports from firebase.json).
/// Fill them with test data: `node tool/seed-emulators.mjs`.
enum FirebaseEmulators {
    static var requested: Bool { UserDefaults.standard.bool(forKey: "useFirebaseEmulators") }

    /// Call right after FirebaseApp.configure(), before anything uses Firebase.
    static func connect() {
        let host = "127.0.0.1" // the simulator shares the Mac's network
        Auth.auth().useEmulator(withHost: host, port: 9099)
        let settings = Firestore.firestore().settings
        settings.host = "\(host):8085"
        settings.isSSLEnabled = false
        settings.cacheSettings = MemoryCacheSettings()
        Firestore.firestore().settings = settings
        Database.database().useEmulator(withHost: host, port: 9000)
        Storage.storage().useEmulator(withHost: host, port: 9199)
    }
}
#endif
