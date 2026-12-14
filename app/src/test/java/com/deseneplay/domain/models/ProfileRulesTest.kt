package com.deseneplay.domain.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRulesTest {

    @Test
    fun `a profile name is trimmed and at most 24 characters`() {
        assertFalse(ProfileRules.isNameValid(""))
        assertFalse(ProfileRules.isNameValid("   "))
        assertTrue(ProfileRules.isNameValid("  Andrei  "))
        assertTrue(ProfileRules.isNameValid("x".repeat(24)))
        assertFalse(ProfileRules.isNameValid("x".repeat(25)))
    }

    @Test
    fun `avatars are the six stored indices`() {
        (0..5).forEach { index -> assertTrue(ProfileRules.isAvatarValid(index)) }
        assertFalse(ProfileRules.isAvatarValid(-1))
        assertFalse(ProfileRules.isAvatarValid(6))
    }

    @Test
    fun `a device holds six profiles`() {
        assertEquals(6, ProfileRules.MaxProfiles)
    }
}
