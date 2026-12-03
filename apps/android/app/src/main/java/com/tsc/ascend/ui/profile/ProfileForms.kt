package com.tsc.ascend.ui.profile

/** Profile form rules, free of UI so they can be unit tested. Same rules on iOS. */
object ProfileForms {
    const val MAX_NAME = 30
    const val MAX_DESCRIPTION = 150
    const val MIN_PASSWORD = 6

    /** Why this display name can't be saved, or null if it can. */
    fun nameProblem(name: String): String? = when {
        name.isBlank() -> "Enter a username."
        name.trim().length > MAX_NAME -> "Usernames can be at most $MAX_NAME characters."
        else -> null
    }

    fun descriptionProblem(description: String): String? =
        if (description.trim().length > MAX_DESCRIPTION) "Bios can be at most $MAX_DESCRIPTION characters." else null

    /** Why this password change can't be submitted, or null if it can. Empty fields give no message. */
    fun passwordProblem(current: String, new: String, confirm: String): String? = when {
        new.isEmpty() -> null
        new.length < MIN_PASSWORD -> "Passwords need at least $MIN_PASSWORD characters."
        confirm.isNotEmpty() && confirm != new -> "Passwords do not match"
        current.isNotEmpty() && current == new -> "Choose a password different from your current one."
        else -> null
    }

    fun canChangePassword(current: String, new: String, confirm: String) =
        current.isNotEmpty() && new.isNotEmpty() && confirm == new && passwordProblem(current, new, confirm) == null

    /** The description shown under a name: a prompt on your own empty profile. */
    fun shownDescription(description: String, isMe: Boolean): String = when {
        description.isNotBlank() -> description
        isMe -> "Empty~~ Add one today!"
        else -> "No bio yet."
    }
}
