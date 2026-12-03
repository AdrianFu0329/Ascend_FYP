import Foundation

/// Form rules, kept free of UI so they can be unit tested. Same rules as Android.
enum AuthForms {
    static func canSignIn(email: String, password: String) -> Bool {
        !email.trimmingCharacters(in: .whitespaces).isEmpty && !password.isEmpty
    }

    /// nil while both password fields are empty, as in the Flutter app.
    static func passwordsMatch(_ password: String, _ confirm: String) -> Bool? {
        password.isEmpty && confirm.isEmpty ? nil : password == confirm
    }

    static func canRegister(username: String, email: String, password: String, confirm: String) -> Bool {
        !username.trimmingCharacters(in: .whitespaces).isEmpty
            && !email.trimmingCharacters(in: .whitespaces).isEmpty
            && !password.isEmpty
            && passwordsMatch(password, confirm) == true
    }

    static func canSendReset(email: String) -> Bool {
        !email.trimmingCharacters(in: .whitespaces).isEmpty
    }
}
