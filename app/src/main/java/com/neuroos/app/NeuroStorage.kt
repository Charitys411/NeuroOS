package com.neuroos.app

import android.content.Context
import java.io.StringReader
import java.io.StringWriter
import java.util.Properties

class NeuroStorage(context: Context) : NeuroStoragePort {
    private val prefs = context.getSharedPreferences("neuroos_settings", Context.MODE_PRIVATE)

    override fun loadProfile(): NeuroProfile {
        val visualProfile = VisualProfiles.find(prefs.getString("visualProfileId", VisualProfiles.calm.id) ?: VisualProfiles.calm.id)
        val needs = prefs.getStringSet("focusNeeds", setOf("task-initiation", "time-awareness"))
            ?: setOf("task-initiation", "time-awareness")
        val timeSupport = prefs.getString("timeSupportLevel", "guided") ?: "guided"
        val filterApps = prefs.getBoolean("filterAppsInFocus", true)
        val themeModeStr = prefs.getString("themeMode", AppThemeMode.Default.name) ?: AppThemeMode.Default.name
        val themeMode = try { AppThemeMode.valueOf(themeModeStr) } catch (_: Exception) { AppThemeMode.Default }

        val defaults = NeuroProfile()
        return NeuroProfile(
            studentSegment = prefs.getString("studentSegment", defaults.studentSegment) ?: defaults.studentSegment,
            readingSupport = prefs.getString("readingSupport", defaults.readingSupport) ?: defaults.readingSupport,
            calmAiEnabled = prefs.getBoolean("calmAiEnabled", defaults.calmAiEnabled),
            literacySupportActive = prefs.getBoolean("literacySupportActive", defaults.literacySupportActive),
            audioSupportId = prefs.getString("audioSupportId", defaults.audioSupportId) ?: defaults.audioSupportId,
            focusNeeds = needs,
            sensoryProfile = visualProfile,
            timeSupportLevel = timeSupport,
            filterAppsInFocus = filterApps,
            tokens = prefs.getInt("tokens", defaults.tokens),
            robuxBalance = prefs.getInt("robuxBalance", defaults.robuxBalance),
            stickers = prefs.getStringSet("stickers", defaults.stickers) ?: defaults.stickers,
            themeMode = themeMode,
            isPremium = prefs.getBoolean("isPremium", false),
            usageLogs = NeuroCodec.decodeUsageLogs(prefs.getString("usageLogs", "") ?: ""),
            memoryNeeds = NeuroCodec.decodeMemoryNeeds(prefs.getString("memoryNeeds", "") ?: ""),
            launcherThemeId = prefs.getString("launcherThemeId", FirstEditionThemes.campus.id)
                ?: FirstEditionThemes.campus.id,
            purchasedThemeIds = prefs.getStringSet("purchasedThemeIds", FirstEditionThemes.all.filter { it.priceTokens == 0 }.map { it.id }.toSet())
                ?: setOf("cyber", "kids", "sprout", "orbit", "momentum", "campus", "evergreen"),
            ageGuidanceId = prefs.getString("ageGuidanceId", "not-set") ?: "not-set",
            launcherIconScale = prefs.getString("launcherIconScale", "standard") ?: "standard",
            launcherReducedMotion = prefs.getBoolean("launcherReducedMotion", true),
            speechEnabled = prefs.getBoolean("speechEnabled", true)
        )
    }

    override fun saveProfile(profile: NeuroProfile) {
        prefs.edit()
            .putString("studentSegment", profile.studentSegment)
            .putString("readingSupport", profile.readingSupport)
            .putBoolean("calmAiEnabled", profile.calmAiEnabled)
            .putBoolean("literacySupportActive", profile.literacySupportActive)
            .putString("audioSupportId", profile.audioSupportId)
            .putString("visualProfileId", profile.sensoryProfile.id)
            .putStringSet("focusNeeds", profile.focusNeeds)
            .putString("timeSupportLevel", profile.timeSupportLevel)
            .putBoolean("filterAppsInFocus", profile.filterAppsInFocus)
            .putInt("tokens", profile.tokens)
            .putInt("robuxBalance", profile.robuxBalance)
            .putStringSet("stickers", profile.stickers)
            .putString("themeMode", profile.themeMode.name)
            .putBoolean("isPremium", profile.isPremium)
            .putString("launcherThemeId", profile.launcherThemeId)
            .putStringSet("purchasedThemeIds", profile.purchasedThemeIds)
            .putString("ageGuidanceId", profile.ageGuidanceId)
            .putString("launcherIconScale", profile.launcherIconScale)
            .putBoolean("launcherReducedMotion", profile.launcherReducedMotion)
            .putBoolean("speechEnabled", profile.speechEnabled)
            .putString("usageLogs", NeuroCodec.encodeUsageLogs(profile.usageLogs))
            .putString("memoryNeeds", NeuroCodec.encodeMemoryNeeds(profile.memoryNeeds))
            .apply()
    }

    /** Signed tester code (see TesterAccess). Re-verified on every launch, never trusted blindly. */
    override fun loadTesterCode(): String? = prefs.getString("testerCode", null)

    override fun saveTesterCode(code: String?) {
        prefs.edit().putString("testerCode", code).apply()
    }

    /** Last purchase status confirmed by Google Play; used while Play is unreachable. */
    override fun loadBillingPremium(): Boolean = prefs.getBoolean("billingPremium", false)

    override fun saveBillingPremium(premium: Boolean) {
        prefs.edit().putBoolean("billingPremium", premium).apply()
    }

    /** Package names hidden from the launcher by a parent/teacher via "Add/Remove Apps". */
    override fun loadHiddenApps(): Set<String> =
        prefs.getStringSet("hiddenApps", emptySet())?.toSet() ?: emptySet()

    override fun saveHiddenApps(packages: Set<String>) {
        prefs.edit().putStringSet("hiddenApps", packages.toSet()).apply()
    }

    override fun loadEnergyLogs(): List<EnergyEntry> =
        NeuroCodec.decodeEnergyLogs(prefs.getString("energyLogs", "") ?: "")

    override fun saveEnergyLogs(logs: List<EnergyEntry>) {
        prefs.edit().putString("energyLogs", NeuroCodec.encodeEnergyLogs(logs)).apply()
    }

    override fun loadFocusShortcuts(): List<FocusShortcut> =
        NeuroCodec.decodeShortcuts(prefs.getString("focusShortcuts", "") ?: "")

    override fun saveFocusShortcuts(shortcuts: List<FocusShortcut>) {
        prefs.edit().putString("focusShortcuts", NeuroCodec.encodeShortcuts(shortcuts)).apply()
    }

    override fun loadKidsLinkRequests(): List<KidsLinkRequest> =
        NeuroCodec.decodeKidsLinkRequests(prefs.getString("kidsLinkRequests", "") ?: "")

    override fun saveKidsLinkRequests(requests: List<KidsLinkRequest>) {
        prefs.edit().putString("kidsLinkRequests", NeuroCodec.encodeKidsLinkRequests(requests)).apply()
    }

    override fun loadRewardTickets(): List<RewardFulfillmentTicket> =
        NeuroCodec.decodeRewardTickets(prefs.getString("rewardTickets", "") ?: "")

    override fun saveRewardTickets(tickets: List<RewardFulfillmentTicket>) {
        prefs.edit().putString("rewardTickets", NeuroCodec.encodeRewardTickets(tickets)).apply()
    }

    override fun loadSharedSparkTokens(): Int? =
        if (prefs.contains("sharedSparkTokens")) prefs.getInt("sharedSparkTokens", 450) else null

    override fun saveSharedSparkTokens(tokens: Int) {
        prefs.edit().putInt("sharedSparkTokens", tokens.coerceAtLeast(0)).apply()
    }

    override fun loadPickyAccess(): com.neuroos.app.planner.PickyPlannerAccess =
        com.neuroos.app.planner.PickyPlannerCodec.decodeAccess(prefs.getString("pickyAccess", null))

    override fun savePickyAccess(access: com.neuroos.app.planner.PickyPlannerAccess) {
        prefs.edit().putString("pickyAccess", com.neuroos.app.planner.PickyPlannerCodec.encodeAccess(access)).apply()
    }

    override fun loadPickyStateRaw(): String = prefs.getString("pickyState", "") ?: ""

    override fun savePickyStateRaw(raw: String) {
        prefs.edit().putString("pickyState", raw).apply()
    }

    override fun exportBackupText(): String {
        val profile = loadProfile()
        val props = Properties().apply {
            setProperty("studentSegment", profile.studentSegment)
            setProperty("visualProfileId", profile.sensoryProfile.id)
            setProperty("themeMode", profile.themeMode.name)
            setProperty("tokens", profile.tokens.toString())
            setProperty("stickers", profile.stickers.joinToString(","))
            setProperty("launcherThemeId", profile.launcherThemeId)
            setProperty("purchasedThemeIds", profile.purchasedThemeIds.joinToString(","))
            setProperty("energyLogs", NeuroCodec.encodeEnergyLogs(loadEnergyLogs()))
            setProperty("memoryNeeds", NeuroCodec.encodeMemoryNeeds(profile.memoryNeeds))
            setProperty("pickyAccess", com.neuroos.app.planner.PickyPlannerCodec.encodeAccess(loadPickyAccess()))
            setProperty("pickyState", loadPickyStateRaw())
        }
        return StringWriter().also { props.store(it, "NeuroOS Portable Backup") }.toString()
    }

    override fun importBackupText(raw: String): Boolean {
        return try {
            val props = Properties()
            props.load(StringReader(raw))
            if (props.isEmpty) return false
            val current = loadProfile()
            val next = current.copy(
                studentSegment = props.getProperty("studentSegment", current.studentSegment),
                sensoryProfile = VisualProfiles.find(props.getProperty("visualProfileId", current.sensoryProfile.id)),
                themeMode = runCatching { AppThemeMode.valueOf(props.getProperty("themeMode", current.themeMode.name)) }.getOrDefault(current.themeMode),
                tokens = props.getProperty("tokens")?.toIntOrNull() ?: current.tokens,
                stickers = props.getProperty("stickers")?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: current.stickers,
                launcherThemeId = props.getProperty("launcherThemeId", current.launcherThemeId),
                purchasedThemeIds = props.getProperty("purchasedThemeIds")?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: current.purchasedThemeIds,
                memoryNeeds = props.getProperty("memoryNeeds")?.let { NeuroCodec.decodeMemoryNeeds(it) } ?: current.memoryNeeds
            )
            saveProfile(next)
            props.getProperty("energyLogs")?.let { saveEnergyLogs(NeuroCodec.decodeEnergyLogs(it)) }
            props.getProperty("pickyAccess")?.let { savePickyAccess(com.neuroos.app.planner.PickyPlannerCodec.decodeAccess(it)) }
            props.getProperty("pickyState")?.let { savePickyStateRaw(it) }
            true
        } catch (_: Exception) {
            false
        }
    }
}
