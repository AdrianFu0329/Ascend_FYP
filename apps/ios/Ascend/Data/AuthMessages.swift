import Foundation

/// Plain-language text for Firebase Auth errors. Same wording as Android.
enum AuthMessages {
    static let incorrect = "Incorrect email or password. Please try again."
    static let noConnection = "No internet connection. Check it and try again."
    static let generic = "Something went wrong. Please try again."

    /// `code` is FirebaseAuth's AuthErrorCode raw value (NSError.code in AuthErrorDomain).
    static func forCode(_ code: Int?) -> String {
        switch code {
        case 17008: "That email address doesn't look right."                      // invalidEmail
        case 17026: "Passwords need at least 6 characters."                       // weakPassword
        case 17007: "An account already uses this email. Sign in instead."        // emailAlreadyInUse
        case 17009, 17011, 17004: incorrect                                       // wrongPassword, userNotFound, invalidCredential
        case 17005: "This account has been disabled."                             // userDisabled
        case 17010: "Too many attempts. Wait a few minutes and try again."        // tooManyRequests
        case 17020: noConnection                                                  // networkError
        default: generic
        }
    }
}
