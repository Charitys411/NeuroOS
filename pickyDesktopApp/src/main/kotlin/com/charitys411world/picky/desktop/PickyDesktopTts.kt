package com.charitys411world.picky.desktop

import com.neuroos.app.DesktopNeuralTts
import java.io.File

/**
 * 100% offline, human-sounding neural voice engine for standalone P.I.C.K.Y. Planner Desktop.
 * Defaults to the warm Public Domain Kristin neural voice, with John, custom recorded `.wav`
 * clips (`~/.pickyplanner/my_voice/`), and OS fallback choices.
 */
class PickyDesktopTts {
    private val engine = DesktopNeuralTts(
        customVoiceDir = File(System.getProperty("user.home"), ".pickyplanner/my_voice")
    )

    fun configure(voiceId: String, speed: Float) = engine.configure(voiceId, speed)

    fun customVoiceFolderPath(): String = engine.customVoiceFolderPath()

    fun speak(text: String) = engine.speak(text)

    fun stop() = engine.stop()

    fun shutdown() = engine.shutdown()
}
