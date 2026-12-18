package com.vault.passmanager

import com.vault.passmanager.autofill.AutofillParser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutofillMatchTest {
    @Test
    fun strictDomainMatchingRejectsLookAlikes() {
        assertTrue(AutofillParser.isStrictMatch("https://github.com/login", "", "github.com", null))
        assertTrue(AutofillParser.isStrictMatch("github.com", "", "app.github.com", null))
        assertFalse(AutofillParser.isStrictMatch("github.com", "", "github.com.evil.org", null))
        assertFalse(AutofillParser.isStrictMatch("github.com", "", "githuub.com", null))
    }
}
