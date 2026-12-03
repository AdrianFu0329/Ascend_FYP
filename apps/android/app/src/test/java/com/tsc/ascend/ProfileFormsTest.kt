package com.tsc.ascend

import com.tsc.ascend.ui.profile.ProfileForms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileFormsTest {
    @Test fun namesMustBeFilledAndShort() {
        assertNotNull(ProfileForms.nameProblem("   "))
        assertNull(ProfileForms.nameProblem("  Ann  "))
        assertNull(ProfileForms.nameProblem("a".repeat(30)))
        assertNotNull(ProfileForms.nameProblem("a".repeat(31)))
    }

    @Test fun biosHaveALimit() {
        assertNull(ProfileForms.descriptionProblem(""))
        assertNotNull(ProfileForms.descriptionProblem("a".repeat(151)))
    }

    @Test fun passwordChangeRules() {
        assertNull(ProfileForms.passwordProblem("old", "", ""))
        assertEquals("Passwords need at least 6 characters.", ProfileForms.passwordProblem("old", "abc", ""))
        assertEquals("Passwords do not match", ProfileForms.passwordProblem("old", "secret1", "secret2"))
        assertNotNull(ProfileForms.passwordProblem("secret1", "secret1", "secret1"))
        assertTrue(ProfileForms.canChangePassword("old123", "secret1", "secret1"))
        assertFalse(ProfileForms.canChangePassword("", "secret1", "secret1"))
        assertFalse(ProfileForms.canChangePassword("old123", "secret1", ""))
    }

    @Test fun emptyBioPromptsOnlyYou() {
        assertEquals("Empty~~ Add one today!", ProfileForms.shownDescription(" ", isMe = true))
        assertEquals("No bio yet.", ProfileForms.shownDescription("", isMe = false))
        assertEquals("Hi", ProfileForms.shownDescription("Hi", isMe = false))
    }
}
