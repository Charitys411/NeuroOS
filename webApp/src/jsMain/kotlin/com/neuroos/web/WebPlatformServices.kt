package com.neuroos.web

import com.neuroos.app.*
import kotlinx.browser.window
import kotlin.js.Date

/**
 * 100% local browser Text-to-Speech using the Web Speech API (window.speechSynthesis).
 * Works across Safari (iOS/macOS), Chrome, Edge, Firefox, and Chromebooks.
 */
class WebSpeechManager : NeuroSpeechPort {
    private var preferredVoiceId: String = "kristin"
    private var preferredSpeed: Float = 0.96f

    override fun configureVoice(voiceId: String, speed: Float) {
        preferredVoiceId = voiceId
        preferredSpeed = speed.coerceIn(0.75f, 1.35f)
    }

    override fun speak(text: String) {
        val cleaned = text
            .replace("P.I.C.K.Y.", "Picky", ignoreCase = true)
            .replace("P.I.C.K.Y", "Picky", ignoreCase = true)
            .replace("→", "")
            .replace("✦", "")
            .trim()
        if (cleaned.isEmpty()) return
        runCatching {
            val synth = window.asDynamic().speechSynthesis ?: return
            synth.cancel()
            val utterance = js("new SpeechSynthesisUtterance(cleaned)")
            utterance.lang = "en-US"
            utterance.rate = preferredSpeed

            val voices = synth.getVoices()
            val count = (voices?.length as? Int) ?: 0
            val wantMale = preferredVoiceId == "john" || preferredVoiceId == "system_male"
            val preferredNames = if (wantMale) {
                listOf("Guy", "Andrew", "Christopher", "Daniel", "Google UK English Male", "Mark", "David")
            } else {
                listOf("Aria", "Jenny", "Ava", "Emma", "Samantha", "Google US English", "Zira")
            }
            var bestVoice: dynamic = null
            var bestRank = Int.MAX_VALUE
            for (i in 0 until count) {
                val v = voices[i]
                val name = (v.name as? String).orEmpty()
                val lang = (v.lang as? String).orEmpty()
                if (!lang.startsWith("en", ignoreCase = true)) continue
                val rank = preferredNames.indexOfFirst { name.contains(it, ignoreCase = true) }
                if (rank in 0 until bestRank) {
                    bestRank = rank
                    bestVoice = v
                } else if (bestVoice == null && name.contains("Natural", ignoreCase = true)) {
                    bestVoice = v
                }
            }
            if (bestVoice != null) {
                utterance.voice = bestVoice
            }
            synth.speak(utterance)
        }
    }

    override fun stop() {
        runCatching {
            window.asDynamic().speechSynthesis?.cancel()
        }
    }

    override fun shutdown() {
        stop()
    }
}

class WebSensoryController(private val storage: WebStorage) : NeuroSensoryPort {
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
 * Parses NEURO1.<base64url(testerId|yyyy-MM-dd)>.<sig> codes in the browser.
 * During pilot testing, NoOpBillingPort.pilotMode unlocks all features for every tester.
 */
object WebTesterAccess : NeuroTesterAccessPort {
    override fun parse(input: String): TesterPassInfo? {
        val code = input.substringAfter("code=", input).filterNot { it.isWhitespace() }
        val parts = code.split(".")
        if (parts.size != 3 || parts[0] != "NEURO1" || parts[2].length < 20) return null
        return try {
            val b64 = parts[1].replace('-', '+').replace('_', '/').let { s ->
                val rem = s.length % 4
                if (rem == 0) s else s + "=".repeat(4 - rem)
            }
            val decoded = window.atob(b64)
            val payload = decoded.split("|")
            if (payload.size != 2 || payload[0].isBlank()) return null
            val expiryStr = payload[1]
            val expiryMs = Date.parse("${expiryStr}T23:59:59Z")
            if (expiryMs.isNaN()) return null
            TesterPassInfo(
                testerId = payload[0],
                expiresOnLabel = expiryStr,
                code = code,
                isActive = Date.now() <= expiryMs
            )
        } catch (_: Exception) {
            null
        }
    }
}

/** Opens an external http(s) shortcut in a new browser tab ONLY when clicked by the user. */
fun openWebExternalUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return false
    return runCatching {
        window.open(trimmed, "_blank", "noopener,noreferrer")
        true
    }.getOrDefault(false)
}
