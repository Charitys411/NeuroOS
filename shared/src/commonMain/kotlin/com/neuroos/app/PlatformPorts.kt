package com.neuroos.app

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Focus Web Shortcuts used on Desktop & Web (where there is no Android PackageManager).
 * 100% offline-stored; external links open ONLY when explicitly clicked by the user,
 * and are parent-locked in Kids Mode.
 */
data class FocusShortcut(
    val id: String,
    val title: String,
    val url: String,
    val emoji: String,
    val category: String, // "study", "calm", "creative", "social", "entertainment"
    val isDistracting: Boolean = false
)

object DefaultFocusShortcuts {
    val starter = listOf(
        FocusShortcut("sc_khan", "Khan Academy", "https://www.khanacademy.org", "📚", "study", isDistracting = false),
        FocusShortcut("sc_docs", "Google Docs", "https://docs.google.com", "📝", "study", isDistracting = false),
        FocusShortcut("sc_desmos", "Desmos Calculator", "https://www.desmos.com/calculator", "🧮", "study", isDistracting = false),
        FocusShortcut("sc_wiki", "Wikipedia", "https://www.wikipedia.org", "🌐", "study", isDistracting = false),
        FocusShortcut("sc_pbs", "PBS Kids", "https://pbskids.org", "🎨", "calm", isDistracting = false),
        FocusShortcut("sc_scratch", "Scratch Coding", "https://scratch.mit.edu", "🐱", "creative", isDistracting = false),
        FocusShortcut("sc_youtube", "YouTube", "https://www.youtube.com", "▶️", "entertainment", isDistracting = true),
        FocusShortcut("sc_roblox", "Roblox", "https://www.roblox.com", "🎮", "entertainment", isDistracting = true)
    )
}

/**
 * Kids website request awaiting Parent approval before it appears as a safe Kids link.
 */
data class KidsLinkRequest(
    val id: String,
    val title: String,
    val url: String,
    val emoji: String = "🌐",
    val status: String = "pending", // "pending", "approved", "declined"
    val requestedAtMillis: Long = 0L
)

/**
 * Persisted reward redemption ticket linking Kids/User token claims to Parent fulfillment.
 */
data class RewardFulfillmentTicket(
    val id: String,
    val rewardTitle: String,
    val tokenCost: Int,
    val status: String = "pending", // "pending", "fulfilled"
    val redeemedAtMillis: Long = 0L,
    val fulfilledAtMillis: Long? = null,
    val parentNote: String = ""
)

interface NeuroStoragePort {
    fun loadProfile(): NeuroProfile
    fun saveProfile(profile: NeuroProfile)
    fun loadTesterCode(): String?
    fun saveTesterCode(code: String?)
    fun loadBillingPremium(): Boolean
    fun saveBillingPremium(premium: Boolean)
    fun loadHiddenApps(): Set<String>
    fun saveHiddenApps(packages: Set<String>)
    fun loadEnergyLogs(): List<EnergyEntry>
    fun saveEnergyLogs(logs: List<EnergyEntry>)
    fun loadFocusShortcuts(): List<FocusShortcut> = DefaultFocusShortcuts.starter
    fun saveFocusShortcuts(shortcuts: List<FocusShortcut>) {}
    fun loadKidsLinkRequests(): List<KidsLinkRequest> = emptyList()
    fun saveKidsLinkRequests(requests: List<KidsLinkRequest>) {}
    fun loadRewardTickets(): List<RewardFulfillmentTicket> = emptyList()
    fun saveRewardTickets(tickets: List<RewardFulfillmentTicket>) {}
    fun loadSharedSparkTokens(): Int? = null
    fun saveSharedSparkTokens(tokens: Int) {}
    fun loadPickyAccess(): com.neuroos.app.planner.PickyPlannerAccess = com.neuroos.app.planner.PickyPlannerAccess()
    fun savePickyAccess(access: com.neuroos.app.planner.PickyPlannerAccess) {}
    fun loadPickyStateRaw(): String = ""
    fun savePickyStateRaw(raw: String) {}
    fun pickyStorageRevision(): Long = 0L
    fun exportBackupText(): String = ""
    fun importBackupText(raw: String): Boolean = false
}

interface NeuroSpeechPort {
    fun speak(text: String)
    fun stop()
    fun shutdown()
    fun configureVoice(voiceId: String, speed: Float) {}
}

interface NeuroSensoryPort {
    val supportsSystemControls: Boolean get() = false
    fun isDndActive(): Boolean
    fun setDoNotDisturb(enabled: Boolean)
    fun isGrayscaleEnabled(): Boolean
    fun setGrayscale(enabled: Boolean)
    fun brightnessLevel(): Int = 100
    fun setBrightness(level: Int)
}

interface NeuroBillingPort {
    val isPremium: StateFlow<Boolean?>
    val pilotMode: Boolean
    fun launchMonthlyPurchase()
    fun launchLifetimePurchase()
    fun restorePurchases()
}

data class TesterPassInfo(
    val testerId: String,
    val expiresOnLabel: String,
    val code: String,
    val isActive: Boolean
)

interface NeuroTesterAccessPort {
    fun parse(input: String): TesterPassInfo?
}

class NeuroPlatformUiSlots(
    val appLauncherSlot: @Composable (session: FocusSession, profile: NeuroProfile, onLaunchTracked: (String) -> Unit) -> Unit,
    val guardianCallSlot: @Composable (onClose: () -> Unit) -> Unit,
    val missionBannerSlot: @Composable () -> Unit,
    val showMessage: (String) -> Unit = {},
    val openExternalUrl: (String) -> Boolean = { false },
    val platformLabel: String = "NeuroOS"
)

object NoOpBillingPort : NeuroBillingPort {
    override val isPremium: StateFlow<Boolean?> = MutableStateFlow(null)
    override val pilotMode: Boolean = true
    override fun launchMonthlyPurchase() {}
    override fun launchLifetimePurchase() {}
    override fun restorePurchases() {}
}

/** Shared serializer for NeuroProfile + EnergyLogs + Shortcuts (portable across Desktop, Web, Android). */
object NeuroCodec {
    fun encodeUsageLogs(logs: List<UsageLog>): String =
        logs.joinToString(";") { "${it.packageName},${it.dayOfWeek},${it.hourOfDay},${it.count}" }

    fun decodeUsageLogs(raw: String): List<UsageLog> {
        if (raw.isEmpty()) return emptyList()
        return raw.split(";").mapNotNull {
            val parts = it.split(",")
            val day = parts.getOrNull(1)?.toIntOrNull()
            val hour = parts.getOrNull(2)?.toIntOrNull()
            val count = parts.getOrNull(3)?.toIntOrNull()
            if (parts.size == 4 && day != null && hour != null && count != null) {
                UsageLog(parts[0], day, hour, count)
            } else null
        }
    }

    fun encodeMemoryNeeds(needs: List<MemoryNeed>): String =
        needs.joinToString(";") { "${it.id}|${it.title}|${it.icon}|${it.description}|${it.enabled}" }

    fun decodeMemoryNeeds(raw: String): List<MemoryNeed> {
        if (raw.isEmpty()) return NeuroProfile().memoryNeeds
        return raw.split(";").mapNotNull {
            val parts = it.split("|")
            if (parts.size == 5) {
                MemoryNeed(parts[0], parts[1], parts[2], parts[3], parts[4].toBoolean())
            } else null
        }
    }

    fun encodeEnergyLogs(logs: List<EnergyEntry>): String =
        logs.joinToString(";") { "${it.level},${it.timestamp}" }

    fun decodeEnergyLogs(raw: String): List<EnergyEntry> {
        if (raw.isEmpty()) return emptyList()
        return raw.split(";").mapNotNull {
            val parts = it.split(",")
            val level = parts.getOrNull(0)?.toIntOrNull()
            val timestamp = parts.getOrNull(1)?.toLongOrNull()
            if (parts.size == 2 && level != null && timestamp != null) EnergyEntry(level, timestamp) else null
        }
    }

    fun encodeShortcuts(shortcuts: List<FocusShortcut>): String =
        shortcuts.joinToString("\n") {
            listOf(it.id, it.title, it.url, it.emoji, it.category, it.isDistracting.toString())
                .joinToString("|") { field -> field.replace("|", " ").replace("\n", " ") }
        }

    fun decodeShortcuts(raw: String): List<FocusShortcut> {
        if (raw.isBlank()) return DefaultFocusShortcuts.starter
        val parsed = raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size == 6 && parts[1].isNotBlank() && parts[2].isNotBlank()) {
                FocusShortcut(
                    id = parts[0],
                    title = parts[1],
                    url = parts[2],
                    emoji = parts[3].ifBlank { "🔗" },
                    category = parts[4].ifBlank { "study" },
                    isDistracting = parts[5].toBoolean()
                )
            } else null
        }
        return parsed.ifEmpty { DefaultFocusShortcuts.starter }
    }

    fun encodeKidsLinkRequests(requests: List<KidsLinkRequest>): String =
        requests.joinToString("\n") {
            listOf(it.id, it.title, it.url, it.emoji, it.status, it.requestedAtMillis.toString())
                .joinToString("|") { field -> field.replace("|", " ").replace("\n", " ") }
        }

    fun decodeKidsLinkRequests(raw: String): List<KidsLinkRequest> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val p = line.split("|")
            if (p.size >= 5 && p[1].isNotBlank() && p[2].isNotBlank()) {
                KidsLinkRequest(
                    id = p[0],
                    title = p[1],
                    url = p[2],
                    emoji = p[3].ifBlank { "🌐" },
                    status = p[4].ifBlank { "pending" },
                    requestedAtMillis = p.getOrNull(5)?.toLongOrNull() ?: 0L
                )
            } else null
        }
    }

    fun encodeRewardTickets(tickets: List<RewardFulfillmentTicket>): String =
        tickets.joinToString("\n") {
            listOf(
                it.id,
                it.rewardTitle,
                it.tokenCost.toString(),
                it.status,
                it.redeemedAtMillis.toString(),
                it.fulfilledAtMillis?.toString() ?: "",
                it.parentNote
            ).joinToString("|") { field -> field.replace("|", " ").replace("\n", " ") }
        }

    fun decodeRewardTickets(raw: String): List<RewardFulfillmentTicket> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val p = line.split("|")
            if (p.size >= 5 && p[1].isNotBlank()) {
                RewardFulfillmentTicket(
                    id = p[0],
                    rewardTitle = p[1],
                    tokenCost = p[2].toIntOrNull() ?: 0,
                    status = p[3].ifBlank { "pending" },
                    redeemedAtMillis = p[4].toLongOrNull() ?: 0L,
                    fulfilledAtMillis = p.getOrNull(5)?.toLongOrNull(),
                    parentNote = p.getOrNull(6) ?: ""
                )
            } else null
        }
    }
}
