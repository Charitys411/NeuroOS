package com.neuroos.app

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Collections
import java.util.LinkedHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine

/**
 * 100% offline, royalty-free commercial neural voice engine for Windows/macOS/Linux desktop apps.
 *
 * Uses:
 * 1. User's own custom recorded `.wav` clips (when `voiceId == "my_voice"`), seamlessly falling
 *    back to the warm Kristin neural voice for dynamic user-typed tasks/notes.
 * 2. MIT-licensed `rhasspy/piper` (`piper.exe`) with 100% Public Domain LibriVox neural voices:
 *    - `kristin` (`en_US-kristin-medium.onnx`) — Warm, natural US female (default)
 *    - `john` (`en_US-john-medium.onnx`) — Calm, natural US male
 * 3. Graceful fallback to OS built-in voices (`system_female` / `system_male` or when Piper
 *    bundle is unavailable).
 */
class DesktopNeuralTts(
    private val customVoiceDir: File = File(System.getProperty("user.home"), ".pickyplanner/my_voice")
) : NeuroSpeechPort {

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "NeuroOS-Neural-TTS").apply { isDaemon = true }
    }
    private val currentProcess = AtomicReference<Process?>(null)
    private val currentLine = AtomicReference<SourceDataLine?>(null)
    private val stopRequested = AtomicBoolean(false)
    private val osName = System.getProperty("os.name").orEmpty().lowercase()

    @Volatile
    var voiceId: String = "kristin"

    @Volatile
    var speechSpeed: Float = 1.0f

    // In-memory LRU cache of synthesized 22,050 Hz PCM buffers so repeated taps play instantly (0ms)
    private val pcmCache: MutableMap<String, ByteArray> = Collections.synchronizedMap(
        object : LinkedHashMap<String, ByteArray>(48, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean = size > 48
        }
    )

    private val piperBundleDir: File? by lazy { locateVoiceBundleRoot() }

    fun configure(voiceId: String, speed: Float) {
        this.voiceId = voiceId.ifBlank { "kristin" }
        this.speechSpeed = speed.coerceIn(0.7f, 1.4f)
    }

    fun customVoiceFolderPath(): String {
        runCatching { if (!customVoiceDir.exists()) customVoiceDir.mkdirs() }
        return customVoiceDir.absolutePath
    }

    override fun speak(text: String) {
        val naturalText = normalizeForHumanSpeech(text)
        if (naturalText.isEmpty()) return

        stop()
        val chosenVoice = voiceId
        val chosenSpeed = speechSpeed

        executor.execute {
            stopRequested.set(false)
            try {
                // 1. Custom human voice .wav clips (when "my_voice" is selected)
                if (chosenVoice == "my_voice") {
                    val wavFile = findCustomVoiceClip(naturalText)
                    if (wavFile != null && playWavFile(wavFile)) {
                        return@execute
                    }
                }

                // 2. Offline neural Piper voice ("kristin", "john", or fallback for "my_voice")
                if (chosenVoice == "kristin" || chosenVoice == "john" || chosenVoice == "my_voice") {
                    val modelName = if (chosenVoice == "john") "en_US-john-medium" else "en_US-kristin-medium"
                    if (speakWithPiper(naturalText, modelName, chosenSpeed)) {
                        return@execute
                    }
                }

                // 3. Built-in OS voice fallback ("system_female", "system_male", or if Piper missing)
                speakWithOsEngine(naturalText, chosenVoice, chosenSpeed)
            } catch (_: Exception) {
                // Stay silently resilient on systems without audio devices
            }
        }
    }

    override fun stop() {
        stopRequested.set(true)
        currentProcess.getAndSet(null)?.let { proc ->
            runCatching { proc.destroyForcibly() }
        }
        currentLine.getAndSet(null)?.let { line ->
            runCatching {
                line.stop()
                line.flush()
                line.close()
            }
        }
    }

    override fun shutdown() {
        stop()
        executor.shutdownNow()
    }

    private fun normalizeForHumanSpeech(raw: String): String {
        return raw
            .replace("\r", " ")
            .replace("\n", ". ")
            .replace("P.I.C.K.Y.", "Picky", ignoreCase = true)
            .replace("P.I.C.K.Y", "Picky", ignoreCase = true)
            .replace("NeuroOS", "Neuro O S")
            .replace("SensoryShield™", "Sensory Shield")
            .replace("SensoryShield", "Sensory Shield")
            .replace("→", "")
            .replace("✦", "")
            .replace("•", ",")
            .replace(Regex("[\\p{So}\\p{Cn}]"), " ") // strip emojis so speech sounds natural
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun locateVoiceBundleRoot(): File? {
        val candidates = buildList {
            System.getProperty("compose.application.resources.dir")?.let { add(File(it)) }
            System.getProperty("jpackage.app-path")?.let { appExe ->
                val appDir = File(appExe).parentFile
                add(File(appDir, "app/resources"))
                add(File(appDir, "resources"))
            }
            val cwd = File(System.getProperty("user.dir").orEmpty())
            add(File(cwd, "tools/voice_bundle/windows"))
            add(File(cwd.parentFile ?: cwd, "tools/voice_bundle/windows"))
        }
        return candidates.firstOrNull { root ->
            File(root, "piper/piper.exe").exists() &&
                File(root, "models/en_US-kristin-medium.onnx").exists()
        }
    }

    private fun findCustomVoiceClip(naturalText: String): File? {
        val slug = naturalText.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        if (slug.isEmpty()) return null

        val searchDirs = buildList {
            add(customVoiceDir)
            piperBundleDir?.let { add(File(it, "my_voice")) }
        }
        for (dir in searchDirs) {
            if (!dir.isDirectory) continue
            val exact = File(dir, "$slug.wav")
            if (exact.isFile) return exact
            // Also match first 2-3 words for friendly short filenames (e.g. welcome_back.wav)
            val shortSlug = slug.split("_").take(2).joinToString("_")
            if (shortSlug.length >= 4) {
                val shortFile = File(dir, "$shortSlug.wav")
                if (shortFile.isFile) return shortFile
            }
        }
        return null
    }

    private fun playWavFile(wavFile: File): Boolean {
        return try {
            AudioSystem.getAudioInputStream(wavFile).use { audioIn ->
                val baseFormat = audioIn.format
                val pcmFormat = AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    baseFormat.sampleRate,
                    16,
                    baseFormat.channels,
                    baseFormat.channels * 2,
                    baseFormat.sampleRate,
                    false
                )
                AudioSystem.getAudioInputStream(pcmFormat, audioIn).use { decodedIn ->
                    val info = DataLine.Info(SourceDataLine::class.java, pcmFormat)
                    val line = AudioSystem.getLine(info) as SourceDataLine
                    currentLine.set(line)
                    line.open(pcmFormat)
                    line.start()
                    val buf = ByteArray(4096)
                    while (!stopRequested.get()) {
                        val read = decodedIn.read(buf, 0, buf.size)
                        if (read <= 0) break
                        line.write(buf, 0, read)
                    }
                    if (!stopRequested.get()) line.drain()
                    line.stop()
                    line.close()
                    currentLine.compareAndSet(line, null)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun speakWithPiper(text: String, modelName: String, speed: Float): Boolean {
        val root = piperBundleDir ?: return false
        val piperExe = File(root, "piper/piper.exe")
        val modelFile = File(root, "models/$modelName.onnx")
        if (!piperExe.isFile || !modelFile.isFile) return false

        val cacheKey = "$modelName|${(speed * 100).toInt()}|$text"
        val cachedPcm = pcmCache[cacheKey]
        if (cachedPcm != null) {
            return playRawPcm22k(cachedPcm)
        }

        // Piper's --length_scale is inverse of speaking speed (higher = slower/gentler)
        val lengthScale = (1.0f / speed.coerceIn(0.7f, 1.4f))
        val lengthScaleStr = ((lengthScale * 100).toInt() / 100.0).toString()

        val cmd = listOf(
            piperExe.absolutePath,
            "--model", modelFile.absolutePath,
            "--length_scale", lengthScaleStr,
            "--sentence_silence", "0.25",
            "--output_raw"
        )
        val proc = ProcessBuilder(cmd)
            .directory(piperExe.parentFile)
            .start()
        currentProcess.set(proc)

        return try {
            proc.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(text)
                writer.newLine()
                writer.flush()
            }

            // Drain stderr asynchronously so Piper logs never block stdout
            val stderrDrainer = Thread {
                runCatching { proc.errorStream.readBytes() }
            }.apply { isDaemon = true; start() }

            val audioFormat = AudioFormat(22050f, 16, 1, true, false)
            val info = DataLine.Info(SourceDataLine::class.java, audioFormat)
            val line = AudioSystem.getLine(info) as SourceDataLine
            currentLine.set(line)
            line.open(audioFormat)
            line.start()

            val recorded = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            proc.inputStream.use { pcmStream ->
                while (!stopRequested.get()) {
                    val read = pcmStream.read(buf)
                    if (read <= 0) break
                    line.write(buf, 0, read)
                    if (recorded.size() < 1_200_000) {
                        recorded.write(buf, 0, read)
                    }
                }
            }

            if (!stopRequested.get()) {
                line.drain()
                val bytes = recorded.toByteArray()
                if (bytes.isNotEmpty() && bytes.size < 1_200_000) {
                    pcmCache[cacheKey] = bytes
                }
            }
            line.stop()
            line.close()
            currentLine.compareAndSet(line, null)
            stderrDrainer.join(500)
            proc.waitFor()
            currentProcess.compareAndSet(proc, null)
            recorded.size() > 0
        } catch (_: Exception) {
            runCatching { proc.destroyForcibly() }
            currentProcess.compareAndSet(proc, null)
            false
        }
    }

    private fun playRawPcm22k(pcm: ByteArray): Boolean {
        return try {
            val audioFormat = AudioFormat(22050f, 16, 1, true, false)
            val info = DataLine.Info(SourceDataLine::class.java, audioFormat)
            val line = AudioSystem.getLine(info) as SourceDataLine
            currentLine.set(line)
            line.open(audioFormat)
            line.start()
            var offset = 0
            val chunk = 4096
            while (offset < pcm.size && !stopRequested.get()) {
                val len = minOf(chunk, pcm.size - offset)
                line.write(pcm, offset, len)
                offset += len
            }
            if (!stopRequested.get()) line.drain()
            line.stop()
            line.close()
            currentLine.compareAndSet(line, null)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun speakWithOsEngine(text: String, chosenVoice: String, speed: Float) {
        val safe = text.replace("'", "").replace("\"", "").trim()
        if (safe.isEmpty()) return
        val sapiRate = when {
            speed < 0.92f -> -2
            speed > 1.08f -> 2
            else -> 0
        }
        val preferHint = if (chosenVoice == "system_male") "David" else "Zira"
        val cmd = when {
            osName.contains("win") -> listOf(
                "powershell",
                "-NoProfile",
                "-WindowStyle", "Hidden",
                "-Command",
                "Add-Type -AssemblyName System.Speech; " +
                    "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                    "\$v = \$s.GetInstalledVoices() | Where-Object { \$_.VoiceInfo.Name -like '*$preferHint*' } | Select-Object -First 1; " +
                    "if (\$v) { \$s.SelectVoice(\$v.VoiceInfo.Name) }; " +
                    "\$s.Rate = $sapiRate; \$s.Speak('$safe')"
            )
            osName.contains("mac") -> listOf("say", safe)
            else -> listOf("spd-say", safe)
        }
        val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
        currentProcess.set(proc)
        proc.waitFor()
        currentProcess.compareAndSet(proc, null)
    }
}
