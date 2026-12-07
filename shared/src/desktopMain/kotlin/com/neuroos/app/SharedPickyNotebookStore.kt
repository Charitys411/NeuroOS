package com.neuroos.app

import com.neuroos.app.planner.PickyPlannerAccess
import com.neuroos.app.planner.PickyPlannerCodec
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

/**
 * Shared 100% offline local notebook store used by BOTH NeuroOS Desktop and the standalone
 * P.I.C.K.Y. Planner Windows app (`~/.pickyplanner/notebook.properties`).
 *
 * Any change saved in NeuroOS's P.I.C.K.Y. tab immediately populates in standalone P.I.C.K.Y.
 * Planner — and vice versa — with zero cloud account required.
 */
object SharedPickyNotebookStore {
    val dataDir: File
        get() = File(System.getProperty("user.home"), ".pickyplanner").apply { mkdirs() }

    val storeFile: File
        get() = File(dataDir, "notebook.properties")

    private val lock = Any()

    private fun readPropsLocked(): Properties {
        val props = Properties()
        if (storeFile.isFile) {
            runCatching {
                InputStreamReader(storeFile.inputStream(), Charsets.UTF_8).use { props.load(it) }
            }
        }
        return props
    }

    private fun writePropsLocked(props: Properties) {
        runCatching {
            dataDir.mkdirs()
            val tmp = File(dataDir, "notebook.properties.tmp")
            OutputStreamWriter(tmp.outputStream(), Charsets.UTF_8).use {
                props.store(it, "P.I.C.K.Y. Planner Shared Local Notebook (NeuroOS + Standalone)")
            }
            try {
                Files.move(tmp.toPath(), storeFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: Exception) {
                Files.move(tmp.toPath(), storeFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    fun lastModifiedMillis(): Long = if (storeFile.isFile) storeFile.lastModified() else 0L

    fun loadAccess(legacyFallbackRaw: String? = null): PickyPlannerAccess = synchronized(lock) {
        val props = readPropsLocked()
        val raw = props.getProperty("picky_access")
        if (!raw.isNullOrBlank()) {
            PickyPlannerCodec.decodeAccess(raw)
        } else if (!legacyFallbackRaw.isNullOrBlank()) {
            props.setProperty("picky_access", legacyFallbackRaw)
            writePropsLocked(props)
            PickyPlannerCodec.decodeAccess(legacyFallbackRaw)
        } else {
            PickyPlannerAccess()
        }
    }

    fun saveAccess(access: PickyPlannerAccess) = synchronized(lock) {
        val props = readPropsLocked()
        props.setProperty("picky_access", PickyPlannerCodec.encodeAccess(access))
        writePropsLocked(props)
    }

    fun loadStateRaw(legacyFallbackRaw: String? = null): String = synchronized(lock) {
        val props = readPropsLocked()
        val raw = props.getProperty("picky_state")
        if (!raw.isNullOrBlank()) {
            raw
        } else if (!legacyFallbackRaw.isNullOrBlank()) {
            props.setProperty("picky_state", legacyFallbackRaw)
            writePropsLocked(props)
            legacyFallbackRaw
        } else {
            ""
        }
    }

    fun saveStateRaw(raw: String) = synchronized(lock) {
        val props = readPropsLocked()
        props.setProperty("picky_state", raw)
        writePropsLocked(props)
    }

    fun loadVoiceEnabled(): Boolean = synchronized(lock) {
        readPropsLocked().getProperty("voice_enabled", "true").toBoolean()
    }

    fun saveVoiceEnabled(enabled: Boolean) = synchronized(lock) {
        val props = readPropsLocked()
        props.setProperty("voice_enabled", enabled.toString())
        writePropsLocked(props)
    }

    fun loadSharedSparkTokens(): Int? = synchronized(lock) {
        readPropsLocked().getProperty("shared_spark_tokens")?.toIntOrNull()
    }

    fun saveSharedSparkTokens(tokens: Int) = synchronized(lock) {
        val props = readPropsLocked()
        props.setProperty("shared_spark_tokens", tokens.coerceAtLeast(0).toString())
        writePropsLocked(props)
    }
}
