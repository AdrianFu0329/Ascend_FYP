import Foundation
import Testing
@testable import Ascend

@MainActor
final class FakeAuth: AuthService {
    var signInResult: AuthResult = .success
    var registerResult: AuthResult = .success
    var resetResult: AuthResult = .success
    var googleResult: AuthResult = .success
    var calls: [String] = []

    func signIn(email: String, password: String) async -> AuthResult { calls.append("signIn"); return signInResult }
    func register(username: String, email: String, password: String) async -> AuthResult {
        calls.append("register"); return registerResult
    }
    func resendVerification() async -> AuthResult { calls.append("resend"); return .success }
    func sendPasswordReset(email: String) async -> AuthResult { calls.append("reset"); return resetResult }
    func signInWithGoogle() async -> AuthResult { calls.append("google"); return googleResult }
    func signOut() async { calls.append("signOut") }
}

@MainActor
struct AuthViewModelTests {
    @Test func unverifiedEmailOffersResendWithoutSigningOut() async {
        let auth = FakeAuth(); auth.signInResult = .emailNotVerified
        let model = AuthViewModel(auth: auth)
        model.email = "a@b.c"; model.password = "x"
        await model.signIn()
        #expect(model.alert == .offerResend)
        #expect(auth.calls == ["signIn"])

        await model.resendVerification()
        #expect(auth.calls == ["signIn", "resend"])
        #expect(model.alert == .info(title: "Verification email sent",
                                     text: "Check a@b.c for the link, then sign in again."))
    }

    @Test func decliningResendSignsOut() async {
        let auth = FakeAuth()
        let model = AuthViewModel(auth: auth)
        model.alert = .offerResend
        await model.declineResend()
        #expect(model.alert == nil)
        #expect(auth.calls == ["signOut"])
    }

    @Test func registeringReturnsToWelcomeWithEmailFilled() async {
        let model = AuthViewModel(auth: FakeAuth())
        model.path = [.register]
        model.username = "Ann"; model.registerEmail = " ann@b.c "
        model.registerPassword = "secret"; model.confirmPassword = "secret"
        await model.register()
        #expect(model.path.isEmpty)
        #expect(model.email == "ann@b.c")
        #expect(model.registerPassword.isEmpty)
        if case .info(let title, _) = model.alert { #expect(title == "Check your email") } else { Issue.record("no info") }
    }

    @Test func failedRegistrationStaysOnPage() async {
        let auth = FakeAuth(); auth.registerResult = .failure("taken")
        let model = AuthViewModel(auth: auth)
        model.path = [.register]
        await model.register()
        #expect(model.path == [.register])
        #expect(model.alert == .error("taken"))
    }

    @Test func resetReturnsToWelcome() async {
        let model = AuthViewModel(auth: FakeAuth())
        model.email = "a@b.c"
        model.openForgotPassword()
        #expect(model.resetEmail == "a@b.c")
        await model.sendPasswordReset()
        #expect(model.path.isEmpty)
        if case .info(let title, _) = model.alert { #expect(title == "Reset email sent") } else { Issue.record("no info") }
    }

    @Test func cancelledGoogleShowsNothing() async {
        let auth = FakeAuth(); auth.googleResult = .cancelled
        let model = AuthViewModel(auth: auth)
        await model.signInWithGoogle()
        #expect(model.alert == nil)
        #expect(!model.busy)
    }
}
