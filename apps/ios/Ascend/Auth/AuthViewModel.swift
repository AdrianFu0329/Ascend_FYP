import Observation
import SwiftUI

enum AuthRoute: Hashable { case register, forgotPassword }

enum AuthAlert: Equatable, Identifiable {
    /// Signed in with an unverified email: offer to resend the link.
    case offerResend
    case info(title: String, text: String)
    case error(String)

    var id: String {
        switch self {
        case .offerResend: "resend"
        case .info(let title, _): "info:\(title)"
        case .error(let text): "error:\(text)"
        }
    }
}

/// The signed-out flow: sign in, register, reset password. Mirrors Android's AuthViewModel.
@MainActor
@Observable
final class AuthViewModel {
    var path: [AuthRoute] = []
    var email = ""
    var password = ""
    var username = ""
    var registerEmail = ""
    var registerPassword = ""
    var confirmPassword = ""
    var resetEmail = ""
    private(set) var busy = false
    var alert: AuthAlert?

    private let auth: AuthService

    init(auth: AuthService) {
        self.auth = auth
    }

    var canSignIn: Bool { AuthForms.canSignIn(email: email, password: password) && !busy }
    var passwordsMatch: Bool? { AuthForms.passwordsMatch(registerPassword, confirmPassword) }
    var canRegister: Bool {
        AuthForms.canRegister(username: username, email: registerEmail,
                              password: registerPassword, confirm: confirmPassword) && !busy
    }
    var canSendReset: Bool { AuthForms.canSendReset(email: resetEmail) && !busy }

    func signIn() async {
        await whileBusy {
            switch await auth.signIn(email: email, password: password) {
            case .success, .cancelled: break // the session switches to the app
            case .emailNotVerified: alert = .offerResend
            case .failure(let message): alert = .error(message)
            }
        }
    }

    func resendVerification() async {
        alert = nil
        await whileBusy {
            let result = await auth.resendVerification()
            alert = if case .failure(let message) = result {
                .info(title: "Couldn't send the email", text: message)
            } else {
                .info(title: "Verification email sent",
                      text: "Check \(trim(email)) for the link, then sign in again.")
            }
        }
    }

    /// The user declined to resend: leave the unverified account signed out.
    func declineResend() async {
        alert = nil
        await auth.signOut()
    }

    func register() async {
        await whileBusy {
            switch await auth.register(username: username, email: registerEmail, password: registerPassword) {
            case .success:
                email = trim(registerEmail)
                password = ""
                registerPassword = ""
                confirmPassword = ""
                path = []
                alert = .info(title: "Check your email",
                              text: "We sent a verification link to \(trim(registerEmail)). Open it, then sign in.")
            case .failure(let message): alert = .error(message)
            case .emailNotVerified, .cancelled: break
            }
        }
    }

    func sendPasswordReset() async {
        await whileBusy {
            switch await auth.sendPasswordReset(email: resetEmail) {
            case .success:
                path = []
                alert = .info(title: "Reset email sent",
                              text: "If \(trim(resetEmail)) has an Ascend account, it will get a link to choose a new password.")
            case .failure(let message): alert = .error(message)
            case .emailNotVerified, .cancelled: break
            }
        }
    }

    func signInWithGoogle() async {
        await whileBusy {
            if case .failure(let message) = await auth.signInWithGoogle() { alert = .error(message) }
        }
    }

    func openForgotPassword() {
        resetEmail = email
        path.append(.forgotPassword)
    }

    /// Runs `body` with `busy` set, ignoring taps while one is in flight.
    private func whileBusy(_ body: () async -> Void) async {
        guard !busy else { return }
        busy = true
        defer { busy = false }
        await body()
    }

    private func trim(_ s: String) -> String { s.trimmingCharacters(in: .whitespacesAndNewlines) }
}
