@preconcurrency import FirebaseAuth
@preconcurrency import FirebaseCore
@preconcurrency import FirebaseFirestore
import GoogleSignIn
import UIKit

@MainActor
final class FirebaseAuthService: AuthService {
    private let auth = Auth.auth()
    private let profiles: UserProfiles
    private let pushTokens: PushTokens

    init(profiles: UserProfiles, pushTokens: PushTokens) {
        self.profiles = profiles
        self.pushTokens = pushTokens
    }

    /// Emits the session whenever Firebase's sign-in state changes.
    func sessions() -> AsyncStream<Session> {
        AsyncStream { continuation in
            let handle = auth.addStateDidChangeListener { _, user in
                continuation.yield(Self.session(for: user))
            }
            continuation.onTermination = { _ in
                Task { @MainActor in Auth.auth().removeStateDidChangeListener(handle) }
            }
        }
    }

    nonisolated static func session(for user: User?) -> Session {
        guard let user else { return .signedOut }
        let viaGoogle = user.providerData.contains { $0.providerID == GoogleAuthProviderID }
        return (user.isEmailVerified || viaGoogle)
            ? .signedIn(uid: user.uid, displayName: user.displayName)
            : .signedOut
    }

    func signIn(email: String, password: String) async -> AuthResult {
        await attempt {
            let user = try await auth.signIn(withEmail: trimmed(email), password: password).user
            guard user.isEmailVerified else { return .emailNotVerified }
            try await profiles.ensureProfile(for: user)
            return .success
        }
    }

    func register(username: String, email: String, password: String) async -> AuthResult {
        await attempt {
            let user = try await auth.createUser(withEmail: trimmed(email), password: password).user
            let change = user.createProfileChangeRequest()
            change.displayName = trimmed(username)
            try await change.commitChanges()
            try await user.reload()
            try await profiles.createProfile(for: auth.currentUser ?? user)
            try await user.sendEmailVerification()
            try auth.signOut()
            return .success
        }
    }

    func resendVerification() async -> AuthResult {
        defer { try? auth.signOut() }
        guard let user = auth.currentUser, !user.isEmailVerified else {
            return .failure("Sign in again to resend the verification email.")
        }
        return await attempt {
            try await user.sendEmailVerification()
            return .success
        }
    }

    func sendPasswordReset(email: String) async -> AuthResult {
        await attempt {
            try await auth.sendPasswordReset(withEmail: trimmed(email))
            return .success
        }
    }

    func signInWithGoogle() async -> AuthResult {
        guard let clientID = FirebaseApp.app()?.options.clientID,
              let presenter = Self.topViewController() else {
            return .failure(AuthMessages.generic)
        }
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
        do {
            let result = try await GIDSignIn.sharedInstance.signIn(withPresenting: presenter)
            guard let idToken = result.user.idToken?.tokenString else {
                return .failure("Google sign-in didn't work. Please try again.")
            }
            let credential = GoogleAuthProvider.credential(
                withIDToken: idToken, accessToken: result.user.accessToken.tokenString)
            return await attempt {
                let user = try await auth.signIn(with: credential).user
                try await profiles.ensureProfile(for: user)
                return .success
            }
        } catch let error as NSError where error.domain == kGIDSignInErrorDomain
            && error.code == GIDSignInError.canceled.rawValue {
            return .cancelled
        } catch {
            return .failure("Google sign-in didn't work. Please try again.")
        }
    }

    func signOut() async {
        // Stop pushes to this device first; the rules need the user signed in.
        if let uid = auth.currentUser?.uid { try? await pushTokens.clear(uid: uid) }
        GIDSignIn.sharedInstance.signOut()
        try? auth.signOut()
    }

    private func attempt(_ body: () async throws -> AuthResult) async -> AuthResult {
        do {
            return try await body()
        } catch let error as NSError where error.domain == AuthErrorDomain {
            return .failure(AuthMessages.forCode(error.code))
        } catch {
            return .failure(AuthMessages.generic)
        }
    }

    private func trimmed(_ s: String) -> String { s.trimmingCharacters(in: .whitespacesAndNewlines) }

    private static func topViewController() -> UIViewController? {
        let scene = UIApplication.shared.connectedScenes.first { $0.activationState == .foregroundActive }
        var top = (scene as? UIWindowScene)?.keyWindow?.rootViewController
        while let presented = top?.presentedViewController { top = presented }
        return top
    }
}
