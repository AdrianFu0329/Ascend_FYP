package com.tsc.ascend

import com.tsc.ascend.data.auth.AuthMessages
import com.tsc.ascend.ui.auth.AuthForms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthFormsTest {
    @Test
    fun signInNeedsEmailAndPassword() {
        assertTrue(AuthForms.canSignIn("a@b.co", "x"))
        assertFalse(AuthForms.canSignIn("  ", "x"))
        assertFalse(AuthForms.canSignIn("a@b.co", ""))
    }

    @Test
    fun passwordMatchIsUnknownUntilTyped() {
        assertNull(AuthForms.passwordsMatch("", ""))
        assertEquals(false, AuthForms.passwordsMatch("abc123", "abc12"))
        assertEquals(true, AuthForms.passwordsMatch("abc123", "abc123"))
    }

    @Test
    fun registerNeedsEveryFieldAndMatchingPasswords() {
        assertTrue(AuthForms.canRegister("ana", "a@b.co", "abc123", "abc123"))
        assertFalse(AuthForms.canRegister("", "a@b.co", "abc123", "abc123"))
        assertFalse(AuthForms.canRegister("ana", "a@b.co", "abc123", "abc124"))
        assertFalse(AuthForms.canRegister("ana", "a@b.co", "", ""))
    }

    @Test
    fun wrongDetailsGetOneMessageWhicheverPartIsWrong() {
        // Saying which part was wrong would tell attackers which emails have accounts.
        for (code in listOf("ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND")) {
            assertEquals(AuthMessages.INCORRECT, AuthMessages.forCode(code))
        }
        assertEquals(AuthMessages.GENERIC, AuthMessages.forCode("SOMETHING_NEW"))
        assertEquals(AuthMessages.GENERIC, AuthMessages.forCode(null))
    }
}
