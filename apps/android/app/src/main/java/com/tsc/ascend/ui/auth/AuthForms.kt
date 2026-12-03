package com.tsc.ascend.ui.auth

/** Form rules, kept free of Android so they can be unit tested. */
object AuthForms {
    fun canSignIn(email: String, password: String) = email.isNotBlank() && password.isNotEmpty()

    /** null while both password fields are empty, as in the Flutter app. */
    fun passwordsMatch(password: String, confirm: String): Boolean? =
        if (password.isEmpty() && confirm.isEmpty()) null else password == confirm

    fun canRegister(username: String, email: String, password: String, confirm: String) =
        username.isNotBlank() && email.isNotBlank() && password.isNotEmpty() &&
            passwordsMatch(password, confirm) == true

    fun canSendReset(email: String) = email.isNotBlank()
}
