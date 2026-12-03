import Foundation

/// Who is using the app. Unverified email accounts count as signed out.
enum Session: Equatable {
    case loading
    case signedOut
    case signedIn(uid: String, displayName: String?)
}

enum AuthResult: Equatable {
    case success
    /// Password sign-in worked but the email is not verified yet.
    case emailNotVerified
    case failure(String)
    /// The user backed out (e.g. closed the Google sheet): nothing to show.
    case cancelled
}

/// Account operations, behind a protocol so view models can be tested with a fake.
@MainActor
protocol AuthService: AnyObject {
    func signIn(email: String, password: String) async -> AuthResult
    /// Creates the account and its users/{uid} profile, sends the verification
    /// email, then signs out: the user signs in once the email is verified.
    func register(username: String, email: String, password: String) async -> AuthResult
    /// Resends verification to the account that just got `.emailNotVerified`, then signs out.
    func resendVerification() async -> AuthResult
    func sendPasswordReset(email: String) async -> AuthResult
    func signInWithGoogle() async -> AuthResult
    func signOut() async
}
