package com.neuroos.web

import com.neuroos.app.*
import kotlinx.browser.window

/**
 * 100% local browser storage (window.localStorage) for NeuroOS Web / itch.io.
 * Keeps all profile data, tokens, stickers, energy logs, and Focus Web Shortcuts
 * locally inside the user's browser with zero servers or accounts required.
 */
class WebStorage : NeuroStoragePort {
    private val prefix = "neuroos_v1_"

    private fun readRaw(key: String): String? = runCatching {
        window.localStorage.getItem(prefix + key)
    }.getOrNull()

    private fun writeRaw(key: String, value: String?) {
        runCatching {
            if (value == null) window.localStorage.removeItem(prefix + key)
            else window.localStorage.setItem(prefix + key, value)
        }
    }

    private fun getString(key: String, default: String): String = readRaw(key) ?: default
    private fun getBool(key: String, default: Boolean): Boolean = readRaw(key)?.toBooleanStrictOrNull() ?: default
    private fun getInt(key: String, default: Int): Int = readRaw(key)?.toIntOrNull() ?: default
    private fun getSet(key: String, default: Set<String>): Set<String> {
        val raw = readRaw(key) ?: return default
        if (raw.isBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    private fun putSet(key: String, value: Set<String>) {
        writeRaw(key, value.joinToString(","))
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
        writeRaw("studentSegment", profile.studentSegment)
        writeRaw("readingSupport", profile.readingSupport)
        writeRaw("calmAiEnabled", profile.calmAiEnabled.toString())
        writeRaw("literacySupportActive", profile.literacySupportActive.toString())
        writeRaw("audioSupportId", profile.audioSupportId)
        writeRaw("visualProfileId", profile.sensoryProfile.id)
        putSet("focusNeeds", profile.focusNeeds)
        writeRaw("timeSupportLevel", profile.timeSupportLevel)
        writeRaw("filterAppsInFocus", profile.filterAppsInFocus.toString())
        writeRaw("tokens", profile.tokens.toString())
        writeRaw("robuxBalance", profile.robuxBalance.toString())
        putSet("stickers", profile.stickers)
        writeRaw("themeMode", profile.themeMode.name)
        writeRaw("isPremium", profile.isPremium.toString())
        writeRaw("launcherThemeId", profile.launcherThemeId)
        putSet("purchasedThemeIds", profile.purchasedThemeIds)
        writeRaw("ageGuidanceId", profile.ageGuidanceId)
        writeRaw("launcherIconScale", profile.launcherIconScale)
        writeRaw("launcherReducedMotion", profile.launcherReducedMotion.toString())
        writeRaw("speechEnabled", profile.speechEnabled.toString())
        writeRaw("usageLogs", NeuroCodec.encodeUsageLogs(profile.usageLogs))
        writeRaw("memoryNeeds", NeuroCodec.encodeMemoryNeeds(profile.memoryNeeds))
    }

    override fun loadTesterCode(): String? = readRaw("testerCode")?.takeIf { it.isNotBlank() }

    override fun saveTesterCode(code: String?) {
        writeRaw("testerCode", code?.takeIf { it.isNotBlank() })
    }

    override fun loadBillingPremium(): Boolean = getBool("billingPremium", false)

    override fun saveBillingPremium(premium: Boolean) {
        writeRaw("billingPremium", premium.toString())
    }

    override fun loadHiddenApps(): Set<String> = getSet("hiddenApps", emptySet())

    override fun saveHiddenApps(packages: Set<String>) {
        putSet("hiddenApps", packages)
    }

    override fun loadEnergyLogs(): List<EnergyEntry> =
        NeuroCodec.decodeEnergyLogs(getString("energyLogs", ""))

    override fun saveEnergyLogs(logs: List<EnergyEntry>) {
        writeRaw("energyLogs", NeuroCodec.encodeEnergyLogs(logs))
    }

    override fun loadFocusShortcuts(): List<FocusShortcut> =
        NeuroCodec.decodeShortcuts(getString("focusShortcuts", ""))

    override fun saveFocusShortcuts(shortcuts: List<FocusShortcut>) {
        writeRaw("focusShortcuts", NeuroCodec.encodeShortcuts(shortcuts))
    }

    override fun loadKidsLinkRequests(): List<KidsLinkRequest> =
        NeuroCodec.decodeKidsLinkRequests(getString("kidsLinkRequests", ""))

    override fun saveKidsLinkRequests(requests: List<KidsLinkRequest>) {
        writeRaw("kidsLinkRequests", NeuroCodec.encodeKidsLinkRequests(requests))
    }

    override fun loadRewardTickets(): List<RewardFulfillmentTicket> =
        NeuroCodec.decodeRewardTickets(getString("rewardTickets", ""))

    override fun saveRewardTickets(tickets: List<RewardFulfillmentTicket>) {
        writeRaw("rewardTickets", NeuroCodec.encodeRewardTickets(tickets))
    }

    override fun loadSharedSparkTokens(): Int? = readRaw("sharedSparkTokens")?.toIntOrNull()

    override fun saveSharedSparkTokens(tokens: Int) {
        writeRaw("sharedSparkTokens", tokens.coerceAtLeast(0).toString())
    }

    override fun loadPickyAccess(): com.neuroos.app.planner.PickyPlannerAccess =
        com.neuroos.app.planner.PickyPlannerCodec.decodeAccess(readRaw("pickyAccess"))

    override fun savePickyAccess(access: com.neuroos.app.planner.PickyPlannerAccess) {
        writeRaw("pickyAccess", com.neuroos.app.planner.PickyPlannerCodec.encodeAccess(access))
    }

    override fun loadPickyStateRaw(): String = readRaw("pickyState") ?: ""

    override fun savePickyStateRaw(raw: String) {
        writeRaw("pickyState", raw)
    }

    fun loadSensoryFlag(key: String, default: Boolean): Boolean = getBool(key, default)
    fun saveSensoryFlag(key: String, value: Boolean) = writeRaw(key, value.toString())
    fun loadSensoryInt(key: String, default: Int): Int = getInt(key, default)
    fun saveSensoryInt(key: String, value: Int) = writeRaw(key, value.toString())

    override fun exportBackupText(): String {
        val keys = listOf(
            "studentSegment", "visualProfileId", "themeMode", "tokens", "stickers",
            "launcherThemeId", "purchasedThemeIds", "energyLogs", "memoryNeeds", "focusShortcuts",
            "pickyAccess", "pickyState"
        )
        return keys.mapNotNull { k -> readRaw(k)?.let { "$k=${it.replace("\n", "\\n")}" } }
            .joinToString("\n")
    }

    override fun importBackupText(raw: String): Boolean {
        val lines = raw.lines().filter { it.contains("=") && !it.trimStart().startsWith("#") }
        if (lines.isEmpty()) return false
        lines.forEach { line ->
            val idx = line.indexOf('=')
            val key = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).replace("\\n", "\n")
            if (key.isNotEmpty()) writeRaw(key, value)
        }
        return true
    }
}
