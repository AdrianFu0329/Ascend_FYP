import Observation
import SwiftUI

/// The app's long-lived objects, built once and passed down.
@MainActor
@Observable
final class AppEnvironment {
    let pushTokens = PushTokens()
    let auth: FirebaseAuthService
    let profiles = FirebaseProfileService()
    private(set) var session: Session = .loading
    /// The tab a tapped push notification asked for (data.type), consumed by AppShell.
    var requestedTab: Tab?

    init() {
        auth = FirebaseAuthService(profiles: UserProfiles(), pushTokens: pushTokens)
    }

    /// Follows Firebase's sign-in state for the life of the app.
    func observeSession() async {
        for await next in auth.sessions() {
            session = next
            if case .signedIn(let uid, _) = next { await pushTokens.sync(uid: uid) }
        }
    }
}
