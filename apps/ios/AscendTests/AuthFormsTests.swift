import Foundation
import Testing
@testable import Ascend

struct AuthFormsTests {
    @Test func signInNeedsBothFields() {
        #expect(!AuthForms.canSignIn(email: "", password: "x"))
        #expect(!AuthForms.canSignIn(email: "  ", password: "x"))
        #expect(!AuthForms.canSignIn(email: "a@b.c", password: ""))
        #expect(AuthForms.canSignIn(email: "a@b.c", password: "x"))
    }

    @Test func passwordMatchIsUnknownUntilTyped() {
        #expect(AuthForms.passwordsMatch("", "") == nil)
        #expect(AuthForms.passwordsMatch("abc", "") == false)
        #expect(AuthForms.passwordsMatch("abc", "abc") == true)
    }

    @Test func registerNeedsMatchingPasswords() {
        #expect(AuthForms.canRegister(username: "a", email: "a@b.c", password: "secret", confirm: "secret"))
        #expect(!AuthForms.canRegister(username: "a", email: "a@b.c", password: "secret", confirm: "secreT"))
        #expect(!AuthForms.canRegister(username: " ", email: "a@b.c", password: "secret", confirm: "secret"))
    }

    @Test func authMessagesAreMapped() {
        #expect(AuthMessages.forCode(17009) == AuthMessages.incorrect)
        #expect(AuthMessages.forCode(17020) == AuthMessages.noConnection)
        #expect(AuthMessages.forCode(1) == AuthMessages.generic)
    }
}
