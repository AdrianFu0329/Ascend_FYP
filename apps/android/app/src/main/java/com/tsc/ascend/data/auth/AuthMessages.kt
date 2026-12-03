package com.tsc.ascend.data.auth

/** Plain-language text for Firebase Auth error codes (FirebaseAuthException.errorCode). */
object AuthMessages {
    const val INCORRECT = "Incorrect email or password. Please try again."
    const val NO_CONNECTION = "No internet connection. Check it and try again."
    const val GENERIC = "Something went wrong. Please try again."

    fun forCode(code: String?): String = when (code) {
        "ERROR_INVALID_EMAIL" -> "That email address doesn't look right."
        "ERROR_WEAK_PASSWORD" -> "Passwords need at least 6 characters."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "An account already uses this email. Sign in instead."
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" -> INCORRECT
        "ERROR_USER_DISABLED" -> "This account has been disabled."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Wait a few minutes and try again."
        "ERROR_NETWORK_REQUEST_FAILED" -> NO_CONNECTION
        else -> GENERIC
    }
}
