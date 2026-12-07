package com.neuroos.desktop

import com.neuroos.app.*
import java.awt.Desktop
import java.net.URI
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDate
import java.util.Base64

/**
 * 100% offline, human-sounding neural speech synthesis for NeuroOS Desktop.
 * Uses MIT Piper + Public Domain Kristin/John neural voices, optional custom `.wav` clips
 * in `~/.neuroos/my_voice/`, and graceful OS fallback.
 */
class DesktopSpeechManager : NeuroSpeechPort {
    private val engine = DesktopNeuralTts(
        customVoiceDir = java.io.File(System.getProperty("user.home"), ".neuroos/my_voice")
    )

    override fun configureVoice(voiceId: String, speed: Float) = engine.configure(voiceId, speed)

    override fun speak(text: String) = engine.speak(text)

    override fun stop() = engine.stop()

    override fun shutdown() = engine.shutdown()
}

/**
 * In-app SensoryShield™ controller for Desktop.
 * Persists Quiet Mode, Grayscale filter, and Visual Comfort Dimmer locally.
 */
class DesktopSensoryController(private val storage: DesktopStorage) : NeuroSensoryPort {
    override val supportsSystemControls: Boolean = false

    private var dnd = storage.loadSensoryFlag("sensory_dnd", false)
    private var grayscale = storage.loadSensoryFlag("sensory_grayscale", false)
    private var brightness = storage.loadSensoryInt("sensory_brightness", 100).coerceIn(20, 100)

    override fun isDndActive(): Boolean = dnd

    override fun setDoNotDisturb(enabled: Boolean) {
        dnd = enabled
        storage.saveSensoryFlag("sensory_dnd", enabled)
    }

    override fun isGrayscaleEnabled(): Boolean = grayscale

    override fun setGrayscale(enabled: Boolean) {
        grayscale = enabled
        storage.saveSensoryFlag("sensory_grayscale", enabled)
    }

    override fun brightnessLevel(): Int = brightness

    override fun setBrightness(level: Int) {
        brightness = level.coerceIn(20, 100)
        storage.saveSensoryInt("sensory_brightness", brightness)
    }
}

/**
 * Offline ECDSA-P256 tester code verifier matching Android's TesterAccess.
 */
object DesktopTesterAccess : NeuroTesterAccessPort {
    private const val PUBLIC_KEY_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEAtuVNgSfQujDYfoVDK0eq7+10Z72uuV1zQsVt0x0VGdGOk4CtdUKNfzuMlNoITelZw5ykflYOlkDIW9h7iWixQ=="
    private const val PREFIX = "NEURO1"

    override fun parse(input: String): TesterPassInfo? {
        val code = input.substringAfter("code=", input).filterNot { it.isWhitespace() }
        val parts = code.split(".")
        if (parts.size != 3 || parts[0] != PREFIX) return null
        return try {
            val decoder = Base64.getUrlDecoder()
            val payloadBytes = decoder.decode(parts[1])
            val signature = decoder.decode(parts[2])

            val publicKey = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(PUBLIC_KEY_B64)))
            val verifier = Signature.getInstance("SHA256withECDSA").apply {
                initVerify(publicKey)
                update(payloadBytes)
            }
            if (!verifier.verify(signature)) return null

            val payload = String(payloadBytes, Charsets.UTF_8).split("|")
            if (payload.size != 2 || payload[0].isBlank()) return null
            val expiry = LocalDate.parse(payload[1])
            TesterPassInfo(
                testerId = payload[0],
                expiresOnLabel = expiry.toString(),
                code = code,
                isActive = !LocalDate.now().isAfter(expiry)
            )
        } catch (_: Exception) {
            null
        }
    }
}

/** Opens an external http(s) shortcut in the computer's default browser ONLY when user clicks. */
fun openDesktopExternalUrl(url: String): Boolean {
    return try {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return false
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(uri)
            true
        } else {
            false
        }
    } catch (_: Exception) {
        false
    }
}
