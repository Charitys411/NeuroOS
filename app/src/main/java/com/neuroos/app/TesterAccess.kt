package com.neuroos.app

import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDate
import java.util.Base64

/**
 * Free Premium for registered testers, verified fully offline.
 *
 * Codes are created on the developer's computer with `tools/TesterCodes.java` and signed with a
 * private key that never ships in the app. The app only holds the PUBLIC key, so it can check a
 * code is genuine but nobody can forge new ones. Each code carries a tester ID and an expiry date
 * (by default one year from the day it was issued).
 *
 * Code format: NEURO1.<base64url("testerId|yyyy-MM-dd")>.<base64url(ECDSA-P256 signature)>
 */
object TesterAccess {
    /** Public half of the tester signing key (private key lives at ~/.neuroos/, never in git). */
    const val PUBLIC_KEY_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEAtuVNgSfQujDYfoVDK0eq7+10Z72uuV1zQsVt0x0VGdGOk4CtdUKNfzuMlNoITelZw5ykflYOlkDIW9h7iWixQ=="

    private const val PREFIX = "NEURO1"

    data class TesterPass(val testerId: String, val expiresOn: LocalDate, val code: String)

    /**
     * Accepts a bare code or a full `neuroos://redeem?code=...` link (spaces/line breaks from email
     * are ignored). Returns null if the code is malformed or its signature is not genuine.
     */
    fun parse(input: String, publicKeyB64: String = PUBLIC_KEY_B64): TesterPass? {
        val code = input.substringAfter("code=", input).filterNot { it.isWhitespace() }
        val parts = code.split(".")
        if (parts.size != 3 || parts[0] != PREFIX) return null
        return try {
            val decoder = Base64.getUrlDecoder()
            val payloadBytes = decoder.decode(parts[1])
            val signature = decoder.decode(parts[2])

            val publicKey = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyB64)))
            val verifier = Signature.getInstance("SHA256withECDSA").apply {
                initVerify(publicKey)
                update(payloadBytes)
            }
            if (!verifier.verify(signature)) return null

            val payload = String(payloadBytes, Charsets.UTF_8).split("|")
            if (payload.size != 2 || payload[0].isBlank()) return null
            TesterPass(testerId = payload[0], expiresOn = LocalDate.parse(payload[1]), code = code)
        } catch (e: Exception) {
            null
        }
    }

    /** A pass is valid through the end of its expiry day. */
    fun isActive(pass: TesterPass?, today: LocalDate = LocalDate.now()): Boolean =
        pass != null && !today.isAfter(pass.expiresOn)
}
