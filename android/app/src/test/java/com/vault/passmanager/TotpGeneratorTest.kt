package com.vault.passmanager

import com.vault.passmanager.crypto.TotpGenerator
import org.junit.Assert.assertEquals
import org.junit.Test

class TotpGeneratorTest {
    @Test
    fun generatesRfc6238Vectors() {
        val secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        val res1 = TotpGenerator.generate(secret, timestampSeconds = 59L)
        assertEquals("287082", res1.code)
        assertEquals(1, res1.remainingSeconds)

        val res2 = TotpGenerator.generate(secret, timestampSeconds = 1111111109L)
        assertEquals("081804", res2.code)
        assertEquals(21, res2.remainingSeconds)
    }
}
