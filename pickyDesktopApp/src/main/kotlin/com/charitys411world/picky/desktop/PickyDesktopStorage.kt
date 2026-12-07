package com.charitys411world.picky.desktop

import com.neuroos.app.EnergyEntry
import com.neuroos.app.NeuroProfile
import com.neuroos.app.NeuroStoragePort
import com.neuroos.app.SharedPickyNotebookStore
import com.neuroos.app.planner.PickyPlannerAccess
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

/**
 * 100% offline local storage for the standalone Windows P.I.C.K.Y. Planner app.
 * Uses [SharedPickyNotebookStore] (`~/.pickyplanner/notebook.properties`) so changes
 * automatically populate between standalone P.I.C.K.Y. Planner and NeuroOS Desktop!
 */
class PickyDesktopStorage : NeuroStoragePort {

    fun loadVoiceEnabled(): Boolean = SharedPickyNotebookStore.loadVoiceEnabled()

    fun saveVoiceEnabled(enabled: Boolean) = SharedPickyNotebookStore.saveVoiceEnabled(enabled)

    override fun loadPickyAccess(): PickyPlannerAccess = SharedPickyNotebookStore.loadAccess()

    override fun savePickyAccess(access: PickyPlannerAccess) = SharedPickyNotebookStore.saveAccess(access)

    override fun loadPickyStateRaw(): String = SharedPickyNotebookStore.loadStateRaw()

    override fun savePickyStateRaw(raw: String) = SharedPickyNotebookStore.saveStateRaw(raw)

    override fun pickyStorageRevision(): Long = SharedPickyNotebookStore.lastModifiedMillis()

    override fun loadSharedSparkTokens(): Int? = SharedPickyNotebookStore.loadSharedSparkTokens()

    override fun saveSharedSparkTokens(tokens: Int) = SharedPickyNotebookStore.saveSharedSparkTokens(tokens)

    fun exportToFileDialog(parent: Frame?, rawState: String): String? {
        val dialog = FileDialog(parent, "Save P.I.C.K.Y. Planner Backup", FileDialog.SAVE).apply {
            file = "my-picky-planner.picky"
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val fileName = dialog.file ?: return null
        val target = File(dir, if (fileName.endsWith(".picky", ignoreCase = true)) fileName else "$fileName.picky")
        return runCatching {
            target.writeText(rawState, Charsets.UTF_8)
            "✓ Saved backup to ${target.name}"
        }.getOrElse {
            "Could not save backup: ${it.message}"
        }
    }

    fun importFromFileDialog(parent: Frame?): String? {
        val dialog = FileDialog(parent, "Open P.I.C.K.Y. Planner Backup (.picky)", FileDialog.LOAD).apply {
            isVisible = true
        }
        val dir = dialog.directory ?: return null
        val fileName = dialog.file ?: return null
        val source = File(dir, fileName)
        return runCatching {
            source.readText(Charsets.UTF_8)
        }.getOrNull()
    }

    // Unused NeuroOS-core methods kept minimal since this app is strictly standalone P.I.C.K.Y. Planner
    override fun loadProfile(): NeuroProfile = NeuroProfile()
    override fun saveProfile(profile: NeuroProfile) {}
    override fun loadTesterCode(): String? = null
    override fun saveTesterCode(code: String?) {}
    override fun loadBillingPremium(): Boolean = false
    override fun saveBillingPremium(premium: Boolean) {}
    override fun loadHiddenApps(): Set<String> = emptySet()
    override fun saveHiddenApps(packages: Set<String>) {}
    override fun loadEnergyLogs(): List<EnergyEntry> = emptyList()
    override fun saveEnergyLogs(logs: List<EnergyEntry>) {}
}
