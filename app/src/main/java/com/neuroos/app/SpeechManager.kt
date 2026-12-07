package com.neuroos.app

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

class SpeechManager(context: Context) : TextToSpeech.OnInitListener, NeuroSpeechPort {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private val appContext = context.applicationContext
    private var preferredVoiceId: String = "kristin"
    private var preferredSpeed: Float = 1.0f

    init {
        android.util.Log.d("SpeechManager", "Initializing TTS...")
        tts = TextToSpeech(appContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                android.util.Log.e("SpeechManager", "Language US not supported. Result: $result")
            } else {
                isReady = true
                applyBestLocalNaturalVoice()
                android.util.Log.d("SpeechManager", "TTS Initialized and Ready")
            }
        } else {
            android.util.Log.e("SpeechManager", "TTS Initialization failed (Status $status).")
        }
    }

    override fun configureVoice(voiceId: String, speed: Float) {
        preferredVoiceId = voiceId
        preferredSpeed = speed.coerceIn(0.75f, 1.35f)
        if (isReady) {
            applyBestLocalNaturalVoice()
        }
    }

    private fun applyBestLocalNaturalVoice() {
        val engine = tts ?: return
        runCatching {
            engine.setSpeechRate(preferredSpeed)
            engine.setPitch(1.02f)

            val localEnUsVoices = engine.voices
                ?.filter { v ->
                    v.locale.language.equals("en", ignoreCase = true) &&
                        !v.isNetworkConnectionRequired &&
                        v.quality >= Voice.QUALITY_NORMAL
                }
                .orEmpty()

            if (localEnUsVoices.isEmpty()) return

            val wantMale = preferredVoiceId == "john" || preferredVoiceId == "system_male"
            val scored = localEnUsVoices.sortedByDescending { v ->
                var score = v.quality
                val n = v.name.lowercase()
                if (v.locale.country.equals("US", ignoreCase = true)) score += 150
                if (n.contains("local") || n.contains("neural") || n.contains("wavenet")) score += 80
                if (wantMale && (n.contains("iom") || n.contains("iol") || n.contains("male") || n.contains("tpd"))) score += 120
                if (!wantMale && (n.contains("sfg") || n.contains("tpf") || n.contains("iob") || n.contains("female"))) score += 120
                score
            }
            scored.firstOrNull()?.let { best ->
                engine.voice = best
            }
        }
    }

    override fun speak(text: String) {
        if (isReady) {
            val natural = text
                .replace("P.I.C.K.Y.", "Picky", ignoreCase = true)
                .replace("P.I.C.K.Y", "Picky", ignoreCase = true)
                .replace("→", "")
                .replace("✦", "")
                .trim()
            if (natural.isNotEmpty()) {
                tts?.speak(natural, TextToSpeech.QUEUE_FLUSH, null, "NeuroOS_TTS")
            }
        }
    }

    override fun stop() {
        tts?.stop()
    }

    override fun shutdown() {
        tts?.shutdown()
    }
}
