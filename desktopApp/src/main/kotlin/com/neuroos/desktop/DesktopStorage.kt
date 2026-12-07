package com.neuroos.desktop

import com.neuroos.app.*
import java.io.File
import java.io.StringReader
import java.io.StringWriter
import java.util.Properties

/**
 * 100% offline local persistence for NeuroOS Desktop.
 * Saves all user settings, tokens, stickers, energy logs, and Focus Web Shortcuts to:
 *   <user.home>/.neuroos/profile.properties
 */
class DesktopStorage(
    private val dataFile: File = File(File(System.getProperty("user.home"), ".neuroos"), "profile.properties")
) : NeuroStoragePort {

    private val props = Properties()

    init {
        loadFromDisk()
    }

    private fun loadFromDisk() {
        try {
            if (dataFile.exists()) {
                dataFile.reader(Charsets.UTF_8).use { props.load(it) }
            }
        } catch (_: Exception) {
            // Start cleanly with defaults if file is unreadable
        }
    }

    private fun flushToDisk() {
        try {
            dataFile.parentFile?.mkdirs()
            dataFile.writer(Charsets.UTF_8).use {
                props.store(it, "NeuroOS Desktop Local Profile (Offline-First)")
            }
        } catch (_: Exception) {
            // Best-effort local persistence
        }
    }

    private fun getString(key: String, default: String): String =
        props.getProperty(key) ?: default

    private fun getBool(key: String, default: Boolean): Boolean =
        props.getProperty(key)?.toBooleanStrictOrNull() ?: default

    private fun getInt(key: String, default: Int): Int =
        props.getProperty(key)?.toIntOrNull() ?: default

    private fun getSet(key: String, default: Set<String>): Set<String> {
        val raw = props.getProperty(key) ?: return default
        if (raw.isBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    private fun putSet(key: String, value: Set<String>) {
        props.setProperty(key, value.joinToString(","))
    }

    override fun loadProfile(): NeuroProfile {
        val defaults = NeuroProfile()
        val visualProfile = VisualProfiles.find(getString("visualProfileId", VisualProfiles.calm.id))
        val themeMode = runCatching {
            AppThemeMode.valueOf(getString("themeMode", AppThemeMode.Default.name))
        }.getOrDefault(AppThemeMode.Default)

        return NeuroProfile(
            studentSegment = getString("studentSegment", defaults.studentSegment),
            readingSupport = getString("readingSupport", defaults.readingSupport),
            calmAiEnabled = getBool("calmAiEnabled", defaults.calmAiEnabled),
            literacySupportActive = getBool("literacySupportActive", defaults.literacySupportActive),
            audioSupportId = getString("audioSupportId", defaults.audioSupportId),
            focusNeeds = getSet("focusNeeds", defaults.focusNeeds),
            sensoryProfile = visualProfile,
            timeSupportLevel = getString("timeSupportLevel", defaults.timeSupportLevel),
            filterAppsInFocus = getBool("filterAppsInFocus", defaults.filterAppsInFocus),
            tokens = getInt("tokens", defaults.tokens),
            robuxBalance = getInt("robuxBalance", defaults.robuxBalance),
            stickers = getSet("stickers", defaults.stickers),
            themeMode = themeMode,
            isPremium = getBool("isPremium", true),
            usageLogs = NeuroCodec.decodeUsageLogs(getString("usageLogs", "")),
            memoryNeeds = NeuroCodec.decodeMemoryNeeds(getString("memoryNeeds", "")),
            launcherThemeId = getString("launcherThemeId", FirstEditionThemes.campus.id),
            purchasedThemeIds = getSet(
                "purchasedThemeIds",
                FirstEditionThemes.all.filter { it.priceTokens == 0 }.map { it.id }.toSet()
            ),
            ageGuidanceId = getString("ageGuidanceId", defaults.ageGuidanceId),
            launcherIconScale = getString("launcherIconScale", defaults.launcherIconScale),
            launcherReducedMotion = getBool("launcherReducedMotion", defaults.launcherReducedMotion),
            speechEnabled = getBool("speechEnabled", defaults.speechEnabled)
        )
    }

    override fun saveProfile(profile: NeuroProfile) {
        props.setProperty("studentSegment", profile.studentSegment)
        props.setProperty("readingSupport", profile.readingSupport)
        props.setProperty("calmAiEnabled", profile.calmAiEnabled.toString())
        props.setProperty("literacySupportActive", profile.literacySupportActive.toString())
        props.setProperty("audioSupportId", profile.audioSupportId)
        props.setProperty("visualProfileId", profile.sensoryProfile.id)
        putSet("focusNeeds", profile.focusNeeds)
        props.setProperty("timeSupportLevel", profile.timeSupportLevel)
        props.setProperty("filterAppsInFocus", profile.filterAppsInFocus.toString())
        props.setProperty("tokens", profile.tokens.toString())
        props.setProperty("robuxBalance", profile.robuxBalance.toString())
        putSet("stickers", profile.stickers)
        props.setProperty("themeMode", profile.themeMode.name)
        props.setProperty("isPremium", profile.isPremium.toString())
        props.setProperty("launcherThemeId", profile.launcherThemeId)
        putSet("purchasedThemeIds", profile.purchasedThemeIds)
        props.setProperty("ageGuidanceId", profile.ageGuidanceId)
        props.setProperty("launcherIconScale", profile.launcherIconScale)
        props.setProperty("launcherReducedMotion", profile.launcherReducedMotion.toString())
        props.setProperty("speechEnabled", profile.speechEnabled.toString())
        props.setProperty("usageLogs", NeuroCodec.encodeUsageLogs(profile.usageLogs))
        props.setProperty("memoryNeeds", NeuroCodec.encodeMemoryNeeds(profile.memoryNeeds))
        flushToDisk()
    }

    override fun loadTesterCode(): String? = props.getProperty("testerCode")?.takeIf { it.isNotBlank() }

    override fun saveTesterCode(code: String?) {
        if (code.isNullOrBlank()) props.remove("testerCode") else props.setProperty("testerCode", code)
        flushToDisk()
    }

    override fun loadBillingPremium(): Boolean = getBool("billingPremium", false)

    override fun saveBillingPremium(premium: Boolean) {
        props.setProperty("billingPremium", premium.toString())
        flushToDisk()
    }

    override fun loadHiddenApps(): Set<String> = getSet("hiddenApps", emptySet())

    override fun saveHiddenApps(packages: Set<String>) {
        putSet("hiddenApps", packages)
        flushToDisk()
    }

    override fun loadEnergyLogs(): List<EnergyEntry> =
        NeuroCodec.decodeEnergyLogs(getString("energyLogs", ""))

    override fun saveEnergyLogs(logs: List<EnergyEntry>) {
        props.setProperty("energyLogs", NeuroCodec.encodeEnergyLogs(logs))
        flushToDisk()
    }

    override fun loadFocusShortcuts(): List<FocusShortcut> =
        NeuroCodec.decodeShortcuts(getString("focusShortcuts", ""))

    override fun saveFocusShortcuts(shortcuts: List<FocusShortcut>) {
        props.setProperty("focusShortcuts", NeuroCodec.encodeShortcuts(shortcuts))
        flushToDisk()
    }

    override fun loadKidsLinkRequests(): List<KidsLinkRequest> =
        NeuroCodec.decodeKidsLinkRequests(getString("kidsLinkRequests", ""))

    override fun saveKidsLinkRequests(requests: List<KidsLinkRequest>) {
        props.setProperty("kidsLinkRequests", NeuroCodec.encodeKidsLinkRequests(requests))
        flushToDisk()
    }

    override fun loadRewardTickets(): List<RewardFulfillmentTicket> =
        NeuroCodec.decodeRewardTickets(getString("rewardTickets", ""))

    override fun saveRewardTickets(tickets: List<RewardFulfillmentTicket>) {
        props.setProperty("rewardTickets", NeuroCodec.encodeRewardTickets(tickets))
        flushToDisk()
    }

    override fun loadSharedSparkTokens(): Int? = SharedPickyNotebookStore.loadSharedSparkTokens()

    override fun saveSharedSparkTokens(tokens: Int) {
        SharedPickyNotebookStore.saveSharedSparkTokens(tokens)
    }

    override fun loadPickyAccess(): com.neuroos.app.planner.PickyPlannerAccess =
        SharedPickyNotebookStore.loadAccess(legacyFallbackRaw = props.getProperty("pickyAccess"))

    override fun savePickyAccess(access: com.neuroos.app.planner.PickyPlannerAccess) {
        SharedPickyNotebookStore.saveAccess(access)
    }

    override fun loadPickyStateRaw(): String =
        SharedPickyNotebookStore.loadStateRaw(legacyFallbackRaw = props.getProperty("pickyState"))

    override fun savePickyStateRaw(raw: String) {
        SharedPickyNotebookStore.saveStateRaw(raw)
    }

    override fun pickyStorageRevision(): Long = SharedPickyNotebookStore.lastModifiedMillis()

    fun loadSensoryFlag(key: String, default: Boolean): Boolean = getBool(key, default)
    fun saveSensoryFlag(key: String, value: Boolean) {
        props.setProperty(key, value.toString())
        flushToDisk()
    }

    fun loadSensoryInt(key: String, default: Int): Int = getInt(key, default)
    fun saveSensoryInt(key: String, value: Int) {
        props.setProperty(key, value.toString())
        flushToDisk()
    }

    override fun exportBackupText(): String {
        val writer = StringWriter()
        props.store(writer, "NeuroOS Portable Backup")
        return writer.toString()
    }

    override fun importBackupText(raw: String): Boolean {
        return try {
            val loaded = Properties()
            loaded.load(StringReader(raw))
            if (loaded.isEmpty) return false
            props.clear()
            props.putAll(loaded)
            flushToDisk()
            true
        } catch (_: Exception) {
            false
        }
    }
}
