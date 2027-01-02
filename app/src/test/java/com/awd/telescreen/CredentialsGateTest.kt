package com.awd.telescreen

import com.awd.telescreen.data.CredentialsGate
import com.awd.telescreen.data.ParametersSendGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialsGateTest {

    @Test
    fun pastedHashWhitespaceIsRemoved() {
        assertEquals(
            "0123456789abcdef0123456789abcdef",
            CredentialsGate.normalizeApiHash(" 01234567 89abcdef\n0123456789abcdef ")
        )
    }

    @Test
    fun pastedApiIdKeepsDigitsOnly() {
        assertEquals("12345678", CredentialsGate.normalizeApiId("api_id: 1234 5678"))
    }

    @Test
    fun validationNeedsPositiveIdAndLongEnoughHash() {
        assertTrue(CredentialsGate.isValid(12345678, "0123456789abcdef0123456789abcdef"))
        assertFalse(CredentialsGate.isValid(0, "0123456789abcdef0123456789abcdef"))
        assertFalse(CredentialsGate.isValid(12345678, "pendek"))
        assertFalse(CredentialsGate.isValid(12345678, "                "))
    }

    @Test
    fun parametersAreSentOnlyOncePerClientGeneration() {
        val gate = ParametersSendGate()
        // Update WaitTdlibParameters dan GetAuthorizationState sama-sama
        // memicu pengiriman untuk klien yang sama: hanya yang pertama lolos.
        assertTrue(gate.tryAcquire(generation = 1))
        assertFalse(gate.tryAcquire(generation = 1))
        // Klien baru (generasi berikutnya) boleh mengirim lagi.
        assertTrue(gate.tryAcquire(generation = 2))
        assertFalse(gate.tryAcquire(generation = 2))
        gate.reset()
        assertTrue(gate.tryAcquire(generation = 2))
    }
}
