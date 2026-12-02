package com.neuroos.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.time.LocalDate
import java.util.Base64

class TesterAccessTest {

    /**
     * Issued by `java tools/TesterCodes.java issue tool-compat-check -1` with the real signing key.
     * Already expired on purpose, so committing it grants nothing, but it proves codes from the
     * tool are accepted by the app's embedded public key.
     */
    private val realExpiredCode =
        "NEURO1.dG9vbC1jb21wYXQtY2hlY2t8MjAyNi0xMi0wMQ.MEUCIQC_pHQhnIJzRF2B8Oc-vRH8ESVfNX4kyWDWxGrd5d80aAIgQy-iF_LlqGv9QvO0sXS_C94LnB9LL3EmVjOoLYRMo4k"

    private val keys: KeyPair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()
    private val publicB64 = Base64.getEncoder().encodeToString(keys.public.encoded)

    private fun issue(payload: String, keyPair: KeyPair = keys): String {
        val sig = Signature.getInstance("SHA256withECDSA").apply {
            initSign(keyPair.private)
            update(payload.toByteArray())
        }.sign()
        val b64 = Base64.getUrlEncoder().withoutPadding()
        return "NEURO1.${b64.encodeToString(payload.toByteArray())}.${b64.encodeToString(sig)}"
    }

    @Test
    fun codeFromRealToolVerifiesWithEmbeddedKey() {
        val pass = TesterAccess.parse(realExpiredCode)
        assertNotNull(pass)
        assertEquals("tool-compat-check", pass!!.testerId)
        assertEquals(LocalDate.of(2026, 12, 1), pass.expiresOn)
        assertFalse(TesterAccess.isActive(pass, LocalDate.of(2026, 12, 2)))
    }

    @Test
    fun validCodeIsActiveThroughExpiryDay() {
        val pass = TesterAccess.parse(issue("smith-sped-01|2027-12-02"), publicB64)
        assertNotNull(pass)
        assertTrue(TesterAccess.isActive(pass, LocalDate.of(2027, 12, 2)))
        assertFalse(TesterAccess.isActive(pass, LocalDate.of(2027, 12, 3)))
    }

    @Test
    fun acceptsFullLinkAndStraysWhitespaceFromEmail() {
        val code = issue("aba-center-07|2027-06-30")
        val link = "neuroos://redeem?code=" + code.substring(0, 20) + "\n " + code.substring(20)
        assertEquals("aba-center-07", TesterAccess.parse(link, publicB64)?.testerId)
    }

    @Test
    fun tamperedExpiryIsRejected() {
        val parts = issue("family-01|2027-01-01").split(".")
        val forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString("family-01|2099-01-01".toByteArray())
        assertNull(TesterAccess.parse("${parts[0]}.$forgedPayload.${parts[2]}", publicB64))
    }

    @Test
    fun codeSignedWithAnotherKeyIsRejected() {
        val otherKeys = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
        assertNull(TesterAccess.parse(issue("intruder|2099-01-01", otherKeys), publicB64))
    }

    @Test
    fun garbageAndMissingPassAreNotActive() {
        assertNull(TesterAccess.parse("hello"))
        assertNull(TesterAccess.parse(""))
        assertNull(TesterAccess.parse("NEURO1.abc.def"))
        assertFalse(TesterAccess.isActive(null))
    }
}
