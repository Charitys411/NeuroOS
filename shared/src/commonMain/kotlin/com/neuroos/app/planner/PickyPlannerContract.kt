package com.neuroos.app.planner

import com.neuroos.app.currentTimeMillis

/**
 * Product IDs reserved strictly for the standalone P.I.C.K.Y. Planner add-on.
 * Kept completely separate from NeuroOS core Premium (NeuroProducts).
 */
object PickyPlannerProducts {
    const val MONTHLY = "picky_planner_monthly"
    const val LIFETIME = "picky_planner_lifetime"
    const val PILOT_UNLOCK_CODE = "PICKY-PILOT-2026"
}

/**
 * Offline-first trial & entitlement boundary for the P.I.C.K.Y. Planner add-on (Phase 4).
 * Strictly independent of NeuroOS core Premium entitlements so it runs its own
 * 14-day free trial and standalone unlock flow.
 */
data class PickyPlannerAccess(
    val trialStartedAtMillis: Long? = null,
    val trialDurationDays: Int = 14,
    val isUnlocked: Boolean = false,
    val unlockCode: String? = null
) {
    fun hasStartedTrial(): Boolean = trialStartedAtMillis != null

    fun remainingTrialDays(nowMillis: Long = currentTimeMillis()): Int {
        if (isUnlocked) return Int.MAX_VALUE
        val started = trialStartedAtMillis ?: return trialDurationDays
        val millisPerDay = 86_400_000L
        val elapsedDays = ((nowMillis - started).coerceAtLeast(0L) / millisPerDay).toInt()
        return (trialDurationDays - elapsedDays).coerceAtLeast(0)
    }

    fun isActive(nowMillis: Long = currentTimeMillis()): Boolean =
        isUnlocked || (trialStartedAtMillis != null && remainingTrialDays(nowMillis) > 0)

    fun isTrialExpired(nowMillis: Long = currentTimeMillis()): Boolean =
        !isUnlocked && trialStartedAtMillis != null && remainingTrialDays(nowMillis) <= 0
}

object PickyUnlockCodes {
    /**
     * Validates an offline P.I.C.K.Y. Planner add-on unlock pass (separate from NEURO1. codes).
     * Accepts the pilot pass (`PICKY-PILOT-2026`) or `PICKY1.<TOKEN>` passes (length >= 10).
     */
    fun isValid(rawInput: String): Boolean {
        val code = rawInput.trim().uppercase()
        if (code == PickyPlannerProducts.PILOT_UNLOCK_CODE) return true
        return code.startsWith("PICKY1.") && code.length >= 12 && !code.any { it.isWhitespace() }
    }
}

interface PickyPlannerPort {
    val isAvailable: Boolean get() = true
    fun loadAccess(): PickyPlannerAccess = PickyPlannerAccess()
    fun saveAccess(access: PickyPlannerAccess) {}
}

// =========================================================================
// P.I.C.K.Y. Planner — "Personalize It. Change It. Keep it You." Models
// =========================================================================

data class PickyAccentColor(
    val id: String,
    val name: String,
    val mainHex: Long,
    val lightHex: Long,
    val midHex: Long
)

data class PickyMoodCover(
    val id: String,
    val name: String,
    val theme: String,
    val icon: String,
    val quote: String,
    val startHex: Long,
    val endHex: Long,
    val drawableKey: String? = null,
    val isPro: Boolean = false,
    val credit: String = "Charity's 411 World",
    val paletteHexes: List<Long> = listOf(startHex, endHex),
    val artStyle: String = "minimal",
    val isCharacterPortrait: Boolean = false
)

data class PickyCoverIconOption(
    val id: String,
    val icon: String,
    val label: String,
    val accentHex: Long,
    val startHex: Long,
    val endHex: Long,
    val paletteHexes: List<Long>
)

data class PickyDeskTheme(
    val id: String,
    val name: String,
    val emoji: String,
    val subtitle: String,
    val previewStartHex: Long,
    val previewEndHex: Long,
    val isPro: Boolean = false
)

data class PickyVectorStickerDef(
    val id: String,
    val name: String,
    val category: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val accentHex: Long
)

data class PickyMonthTab(
    val index: Int,
    val shortName: String,
    val fullName: String,
    val bgHex: Long,
    val textHex: Long
)

object PickyCalendar2026 {
    private val monthDays = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
    private val monthStartWeekday = listOf(4, 0, 0, 3, 5, 1, 3, 6, 2, 4, 0, 2) // 0=Sun..6=Sat
    private val weekdayShorts = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    private val weekdayFulls = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    fun daysInMonth(monthIndex: Int): Int = monthDays.getOrElse(monthIndex.coerceIn(0, 11)) { 30 }

    /** 0 = Sun .. 6 = Sat */
    fun startWeekday(monthIndex: Int): Int = monthStartWeekday.getOrElse(monthIndex.coerceIn(0, 11)) { 0 }

    /** 0 = Sun .. 6 = Sat */
    fun weekdayIndex(monthIndex: Int, dayOfMonth: Int): Int {
        val clampedDay = dayOfMonth.coerceIn(1, daysInMonth(monthIndex))
        return (startWeekday(monthIndex) + clampedDay - 1) % 7
    }

    fun weekdayShort(monthIndex: Int, dayOfMonth: Int): String =
        weekdayShorts[weekdayIndex(monthIndex, dayOfMonth)]

    fun weekdayFull(monthIndex: Int, dayOfMonth: Int): String =
        weekdayFulls[weekdayIndex(monthIndex, dayOfMonth)]

    fun dateKey(monthIndex: Int, dayOfMonth: Int): String {
        val m = (monthIndex.coerceIn(0, 11) + 1).toString().padStart(2, '0')
        val d = dayOfMonth.coerceIn(1, daysInMonth(monthIndex)).toString().padStart(2, '0')
        return "2026-$m-$d"
    }

    fun weekKey(monthIndex: Int, weekIndex: Int): String =
        "2026-M${monthIndex.coerceIn(0, 11)}-W${weekIndex.coerceIn(0, 4)}"

    fun weekCountInMonth(monthIndex: Int): Int = (daysInMonth(monthIndex) + 6) / 7

    fun weekDateRange(monthIndex: Int, weekIndex: Int): IntRange {
        val maxDay = daysInMonth(monthIndex)
        val start = (weekIndex.coerceIn(0, 4) * 7 + 1).coerceAtMost(maxDay)
        val end = (start + 6).coerceAtMost(maxDay)
        return start..end
    }

    /** Returns the (monthIndex, dayOfMonth) stepped by deltaDays within 2026. */
    fun stepDay(monthIndex: Int, dayOfMonth: Int, deltaDays: Int): Pair<Int, Int> {
        var m = monthIndex.coerceIn(0, 11)
        var d = dayOfMonth + deltaDays
        while (d < 1) {
            if (m == 0) return 0 to 1
            m -= 1
            d += daysInMonth(m)
        }
        while (d > daysInMonth(m)) {
            if (m == 11) return 11 to daysInMonth(11)
            d -= daysInMonth(m)
            m += 1
        }
        return m to d
    }
}

data class PickyTask(
    val id: String,
    val title: String,
    val dayKey: String = "Mon", // Mon..Sun
    val priority: String = "Medium", // Low, Medium, High
    val timeSlot: String = "",
    val energyCost: Int = 2,
    val done: Boolean = false,
    val dateKey: String? = null, // Optional exact date e.g. "2026-01-06"
    val linkUrl: String = "" // Optional clickable portal / meeting / doc link
)

data class PickyCheckItem(
    val id: String,
    val text: String,
    val done: Boolean = false
)

data class PickyDailySheet(
    val dateKey: String,
    val topPriorities: List<PickyCheckItem> = emptyList(),
    val timeBlocks: Map<String, String> = emptyMap(),
    val waterCups: Int = 0,
    val breakfast: String = "",
    val lunch: String = "",
    val dinner: String = "",
    val snack: String = "",
    val gratitude: String = "",
    val brainDump: String = ""
)

data class PickyWeeklySheet(
    val weekKey: String,
    val focus: String = "",
    val wins: String = "",
    val notes: String = "",
    val waterByDay: Map<String, Int> = emptyMap(),
    val mealByDay: Map<String, String> = emptyMap()
)

data class PickyGoal(
    val id: String,
    val title: String,
    val category: String = "Personal",
    val progress: Int = 0, // 0..100
    val milestones: List<PickyCheckItem> = emptyList()
)

data class PickySelfCareItem(
    val id: String,
    val text: String,
    val done: Boolean = false
)

data class PickyBookItem(
    val id: String,
    val title: String,
    val author: String,
    val progress: Int = 0, // 0..100
    val emoji: String = "📗"
)

data class PickyBudgetEntry(
    val id: String,
    val title: String,
    val amount: Double,
    val isIncome: Boolean,
    val dueDate: String = "",
    val paid: Boolean = false,
    val payUrl: String = ""
)

data class PickyHabitItem(
    val id: String,
    val name: String,
    val days: List<Boolean> = List(7) { false } // Mon..Sun
)

data class PickyNote(
    val id: String,
    val title: String,
    val body: String,
    val colorId: String = "sage", // sage, butter, blush, sky, lavender
    val category: String = "Personal",
    val pinned: Boolean = false
)

data class PickyStickerDef(
    val emoji: String,
    val label: String
)

data class PickyPlacedSticker(
    val id: String,
    val emoji: String,
    val label: String,
    val colorId: String
)

data class PickyArtStickerDef(
    val id: String,
    val name: String,
    val world: String,
    val tagline: String,
    val drawableKey: String,
    val credit: String = "Charity's 411 World — Original Art",
    val coverId: String = "char-caret",
    val accentHex: Long = 0xFF2FA89B,
    val startHex: Long = 0xFF7FD4C8,
    val endHex: Long = 0xFF2FA89B,
    val paletteHexes: List<Long> = listOf(0xFF2FA89B, 0xFFF2B6A0, 0xFFD9A7C7, 0xFFF7E7DC)
)

data class PickyWashiDef(
    val id: String,
    val name: String,
    val pattern: String, // "stripes", "dots", "grid", "stars", "waves", "solid"
    val primaryHex: Long,
    val secondaryHex: Long
)

data class PickyPageSticker(
    val id: String,
    val pageKey: String,
    val kind: String, // "emoji", "bundled", "file", "washi"
    val value: String,
    val label: String,
    val xFrac: Float = 0.72f,
    val yFrac: Float = 0.16f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f
)

data class PickyInkStroke(
    val id: String,
    val pageKey: String,
    val colorHex: Long,
    val strokeWidth: Float = 4f,
    val isHighlighter: Boolean = false,
    val points: List<Pair<Float, Float>> = emptyList()
)

data class PickyMoodSuggestion(
    val emoji: String,
    val label: String,
    val message: String,
    val actionLabel: String,
    val targetSection: String // "Todos", "Notes", "Daily", "Trackers"
)

data class PickyVoiceOption(
    val id: String,
    val emoji: String,
    val name: String,
    val subtitle: String
)

data class PickyContactLink(
    val id: String,
    val name: String,
    val organization: String = "",
    val phone: String = "",
    val email: String = "",
    val url: String = "",
    val referenceNumber: String = "",
    val category: String = "General", // General, Benefits, School, Health, Work, Family
    val notes: String = ""
)

data class PickyDocSummaryRecord(
    val id: String,
    val title: String,
    val sourceName: String,
    val importedAtMillis: Long = 0L,
    val referenceNumbers: List<String> = emptyList(),
    val summaryPoints: List<String> = emptyList(),
    val links: List<Pair<String, String>> = emptyList()
)

data class PickyPlannerState(
    val accentColorId: String = "sage",
    val darkMode: Boolean = false,
    val calmMode: Boolean = false,
    val activeCoverId: String? = "morning-meadow",
    val selectedMonthIndex: Int = 0,
    val tasks: List<PickyTask> = PickyDefaults.tasks,
    val goals: List<PickyGoal> = PickyDefaults.goals,
    val selfCare: List<PickySelfCareItem> = PickyDefaults.selfCare,
    val moodsByDay: Map<String, String> = mapOf("Mon" to "😊", "Tue" to "🌿"),
    val readingLog: List<PickyBookItem> = PickyDefaults.readingLog,
    val budget: List<PickyBudgetEntry> = PickyDefaults.budget,
    val habits: List<PickyHabitItem> = PickyDefaults.habits,
    val notes: List<PickyNote> = PickyDefaults.notes,
    val placedStickers: List<PickyPlacedSticker> = PickyDefaults.placedStickers,
    val weeklyLayout: String = "blocks", // "blocks", "columns", "hourly"
    val weeklyBlocks: Set<String> = PickyDefaults.defaultWeeklyBlocks,
    val dailySheets: Map<String, PickyDailySheet> = emptyMap(),
    val weeklySheets: Map<String, PickyWeeklySheet> = emptyMap(),
    val moodsByDate: Map<String, String> = emptyMap(),
    val monthFocusByMonth: Map<Int, String> = emptyMap(),
    val voiceId: String = "kristin", // "kristin", "john", "my_voice", "system_female", "system_male"
    val voiceSpeed: Float = 1.0f,
    val ownerName: String = "",
    val coverTitle: String = "P.I.C.K.Y.",
    val coverSubtitle: String = "Personalize It. Change It. Keep it You.",
    val tabOrder: List<String> = PickyDefaults.defaultTabOrder,
    val hiddenTabs: Set<String> = emptySet(),
    val paperStyle: String = "dot", // "dot", "lined", "grid", "blank"
    val deskThemeId: String = "studio-dot", // "studio-dot", "warm-oak", "pastel-terrazzo", "sage-botanical", "starry-cosmos", "cozy-kraft"
    val customCoverImagePath: String? = null,
    val customCoverIcon: String? = null, // Emoji or "vec:<vectorId>" swapped & saved by the user
    val customAccentHex: Long? = null,
    val customPaletteHexes: List<Long> = emptyList(),
    val harmonyPages: Boolean = true,
    val harmonyWidgets: Boolean = true,
    val harmonyStickers: Boolean = true,
    val harmonyDesk: Boolean = true,
    val monthThemesByMonth: Map<Int, String> = emptyMap(),
    val pageStickers: List<PickyPageSticker> = emptyList(),
    val inkStrokes: List<PickyInkStroke> = emptyList(),
    // Drop 4: Opt-In Smart Document Intake + Contacts & Links Vault + Unified Spark Tokens
    val smartDocIntakeEnabled: Boolean = false,
    val smartDocInboxFolder: String = "",
    val processedInboxDocs: Set<String> = emptySet(),
    val contacts: List<PickyContactLink> = emptyList(),
    val docReports: List<PickyDocSummaryRecord> = emptyList(),
    val sparkTokensEarned: Int = 0
)

object PickyDefaults {
    val daysOfWeek = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val defaultWeeklyBlocks = setOf("focus", "water", "habits", "meals", "notes", "energy")
    val dailyTimeSlots = listOf(
        "7:00 AM", "8:00 AM", "9:00 AM", "10:00 AM", "11:00 AM", "12:00 PM",
        "1:00 PM", "2:00 PM", "3:00 PM", "4:00 PM", "5:00 PM", "6:00 PM",
        "7:00 PM", "8:00 PM", "9:00 PM"
    )

    val accentColors = listOf(
        PickyAccentColor("sage", "Sage Green", 0xFF7A9E7E, 0xFFE8F0E9, 0xFFB5D1B8),
        PickyAccentColor("blue", "Calm Blue", 0xFF7A9EB8, 0xFFE3EEF5, 0xFFA8C8DD),
        PickyAccentColor("lavender", "Lavender", 0xFF9E8EB8, 0xFFEEE8F5, 0xFFC5B8D8),
        PickyAccentColor("rose", "Soft Rose", 0xFFC4898A, 0xFFF5E3E3, 0xFFDDB5B6),
        PickyAccentColor("amber", "Warm Amber", 0xFFC4A55A, 0xFFF5EFE3, 0xFFDDD0A8),
        PickyAccentColor("teal", "Ocean Teal", 0xFF6A9E9E, 0xFFE0F0F0, 0xFFA8D1D1)
    )

    val moodCovers = listOf(
        PickyMoodCover(
            id = "morning-meadow", name = "Morning Meadow", theme = "Calm", icon = "🌿",
            quote = "Breathe in the calm, exhale the chaos.", startHex = 0xFFA8D5BA, endHex = 0xFF5BB88A,
            isPro = false, paletteHexes = listOf(0xFF5BB88A, 0xFFA8D5BA, 0xFFE8F0E9, 0xFF2F5E45),
            artStyle = "botanical"
        ),
        PickyMoodCover(
            id = "charity-411-world", name = "Charity's 411 World Cast", theme = "Charity's 411", icon = "🌟",
            quote = "Four worlds, nine thinkers, endless ways to shine.", startHex = 0xFF5D9B9B, endHex = 0xFFC87D55,
            drawableKey = "picky_cover_411_world", isPro = false,
            credit = "Charity's 411 World — All-in-One Cast Edition",
            paletteHexes = listOf(0xFF5D9B9B, 0xFFC87D55, 0xFFE8C89B, 0xFF2D4B54)
        ),
        PickyMoodCover(
            id = "edition-after-school-kaiju", name = "After-School Kaiju Edition", theme = "Charity's 411", icon = "🦖",
            quote = "Mistakes are Magic • Every Small Win Counts.", startHex = 0xFFE5A93C, endHex = 0xFFC55A45,
            drawableKey = "picky_cover_after_school_kaiju", isPro = false,
            credit = "Charity's 411 World — After-School Kaiju",
            paletteHexes = listOf(0xFFC55A45, 0xFFE5A93C, 0xFFF5EFE1, 0xFF2B4C7E)
        ),
        PickyMoodCover(
            id = "edition-lost-signal", name = "Lost Signal Club Edition", theme = "Charity's 411", icon = "📻",
            quote = "Listen Closely • Find Your Own Signal • Stay Curious.", startHex = 0xFF286F7A, endHex = 0xFFE0A93B,
            drawableKey = "picky_cover_lost_signal", isPro = false,
            credit = "Charity's 411 World — Lost Signal Club",
            paletteHexes = listOf(0xFF286F7A, 0xFFE0A93B, 0xFFBA4B36, 0xFF556B42)
        ),
        PickyMoodCover(
            id = "edition-last-token", name = "Last Token League Edition", theme = "Charity's 411", icon = "🕹️",
            quote = "Level Up Your Day • Focus & Follow Through.", startHex = 0xFF2B4C7E, endHex = 0xFFB82A2B,
            drawableKey = "picky_cover_last_token", isPro = false,
            credit = "Charity's 411 World — Last Token League",
            paletteHexes = listOf(0xFF2B4C7E, 0xFFE5A93C, 0xFFC65A45, 0xFFB82A2B)
        ),
        PickyMoodCover(
            id = "edition-botanical-expedition", name = "Botanical Expedition Edition", theme = "Charity's 411", icon = "🪴",
            quote = "Nurture Your Growth • Plant the Seeds • Bloom Day by Day.", startHex = 0xFF5D8A5E, endHex = 0xFFD27B3B,
            drawableKey = "picky_cover_botanical_expedition", isPro = false,
            credit = "Charity's 411 World — Botanical Expedition",
            paletteHexes = listOf(0xFF5D8A5E, 0xFFD27B3B, 0xFFE8C87A, 0xFF2D4A35)
        ),
        PickyMoodCover(
            id = "cozy-lofi-desk", name = "Cozy Lo-Fi Study", theme = "Cozy", icon = "☕",
            quote = "Quiet window light, warm tea, one gentle step.", startHex = 0xFF5B4D7A, endHex = 0xFFB87B65,
            isPro = false, paletteHexes = listOf(0xFF6C5A8E, 0xFFB87B65, 0xFFF5E6D8, 0xFF2B2440),
            artStyle = "lofi"
        ),
        PickyMoodCover(
            id = "honeycomb-sun", name = "Golden Honeycomb", theme = "Warm", icon = "🍯",
            quote = "Sweet steady momentum builds a golden life.", startHex = 0xFFF3C669, endHex = 0xFFD48A3B,
            isPro = false, paletteHexes = listOf(0xFFD48A3B, 0xFFF3C669, 0xFFFFF6DE, 0xFF7A4B16),
            artStyle = "honeycomb"
        ),
        PickyMoodCover(
            id = "ocean-breath", name = "Ocean Breath", theme = "Calm", icon = "🌊",
            quote = "Let the waves wash your worries away.", startHex = 0xFF7AB8D4, endHex = 0xFF4088B4,
            isPro = false, paletteHexes = listOf(0xFF4088B4, 0xFF7AB8D4, 0xFFE3EEF5, 0xFF244E6B),
            artStyle = "ocean"
        ),
        PickyMoodCover(
            id = "blossom-day", name = "Blossom Day", theme = "Cute", icon = "🌸",
            quote = "You are blooming beautifully.", startHex = 0xFFF4B8C8, endHex = 0xFFDC7898,
            isPro = false, paletteHexes = listOf(0xFFDC7898, 0xFFF4B8C8, 0xFFFCE4EC, 0xFF7D3B53),
            artStyle = "blossom"
        ),
        PickyMoodCover(
            id = "strawberry-milk", name = "Strawberry Milk", theme = "Cute", icon = "🍓",
            quote = "Sweet things take time.", startHex = 0xFFF8C4C4, endHex = 0xFFE88888,
            isPro = false, paletteHexes = listOf(0xFFE88888, 0xFFF8C4C4, 0xFFFDF0F0, 0xFF8C4242),
            artStyle = "blossom"
        ),
        PickyMoodCover(
            id = "clean-slate", name = "Clean Slate", theme = "Minimal", icon = "✨",
            quote = "Start fresh. Start now.", startHex = 0xFFE8E8E8, endHex = 0xFFB8B8B8,
            isPro = false, paletteHexes = listOf(0xFF7A8B99, 0xFFB8B8B8, 0xFFF2F2F2, 0xFF3E464F),
            artStyle = "minimal"
        ),
        PickyMoodCover(
            id = "soft-paper", name = "Soft Paper", theme = "Minimal", icon = "📄",
            quote = "Simplicity is the ultimate sophistication.", startHex = 0xFFF0EBE0, endHex = 0xFFD0C8B0,
            isPro = false, paletteHexes = listOf(0xFFA69578, 0xFFD0C8B0, 0xFFF6F2EA, 0xFF5A4E3C),
            artStyle = "minimal"
        ),
        PickyMoodCover(
            id = "y2k-dream", name = "Retro Y2K Sparkle", theme = "Playful", icon = "🪩",
            quote = "Dream in pastel neon & main-character energy.", startHex = 0xFFA28EE8, endHex = 0xFFF29BC8,
            isPro = true, paletteHexes = listOf(0xFF8E76DB, 0xFFF29BC8, 0xFFF4ECFF, 0xFF45307A),
            artStyle = "y2k"
        ),
        PickyMoodCover(
            id = "autumn-library", name = "Autumn Bookshop", theme = "Seasonal", icon = "🍂",
            quote = "Every season deserves a cozy chapter.", startHex = 0xFFD98759, endHex = 0xFF8A4B38,
            isPro = true, paletteHexes = listOf(0xFFBD6742, 0xFFE8B07D, 0xFFFAF0E4, 0xFF5C2F22),
            artStyle = "autumn"
        ),
        PickyMoodCover(
            id = "electric-sunrise", name = "Electric Sunrise", theme = "Bold", icon = "⚡",
            quote = "Energy flows where intention goes.", startHex = 0xFFF8C848, endHex = 0xFFE88020,
            isPro = true, paletteHexes = listOf(0xFFE88020, 0xFFF8C848, 0xFFFFF4D6, 0xFF8C460E),
            artStyle = "sunrise"
        ),
        PickyMoodCover(
            id = "midnight-galaxy", name = "Midnight Galaxy", theme = "Bold", icon = "🌌",
            quote = "You are made of stardust.", startHex = 0xFF4A3080, endHex = 0xFF201048,
            isPro = true, paletteHexes = listOf(0xFF6B4BB3, 0xFF4A3080, 0xFFEDE7F6, 0xFF201048),
            artStyle = "celestial"
        ),
        // Single-Character Covers (1 character per image, full-height framing, own extracted palette!)
        PickyMoodCover(
            id = "char-caret", name = "Caret • Kaiju Helper", theme = "Charity's 411", icon = "🦖",
            quote = "Small gentle edits turn messy drafts into magic.", startHex = 0xFF66D1C2, endHex = 0xFFE3A694,
            drawableKey = "picky_char_caret", isPro = false,
            credit = "Charity's 411 World — Original Art",
            paletteHexes = listOf(0xFF2FA89B, 0xFFF0B49E, 0xFFD8A8C0, 0xFFF7EAE2),
            isCharacterPortrait = true
        ),
        PickyMoodCover(
            id = "char-luz", name = "Luz Ramos • Arcade Spark", theme = "Charity's 411", icon = "🕹️",
            quote = "Play to your rhythm — every level counts.", startHex = 0xFFF08D60, endHex = 0xFF6E3B42,
            drawableKey = "picky_char_luz_ramos", isPro = false,
            credit = "Charity's 411 World — Original Art",
            paletteHexes = listOf(0xFFE06D3E, 0xFFF0C0C0, 0xFF5A3739, 0xFFFBE9E3),
            isCharacterPortrait = true
        ),
        PickyMoodCover(
            id = "char-leela", name = "Leela Das • Supper Club", theme = "Charity's 411", icon = "🍲",
            quote = "Warm stories & gentle routines nourish the day.", startHex = 0xFFF0B87A, endHex = 0xFF9A522C,
            drawableKey = "picky_char_leela_das", isPro = false,
            credit = "Charity's 411 World — Original Art",
            paletteHexes = listOf(0xFFD9723B, 0xFFF0C090, 0xFF6B3D24, 0xFFFAF0E4),
            isCharacterPortrait = true
        ),
        PickyMoodCover(
            id = "char-ivo", name = "Ivo Vale • Trail Cartographer", theme = "Charity's 411", icon = "🧭",
            quote = "Map the world at your own pace and angle.", startHex = 0xFF4AC9B8, endHex = 0xFFD98744,
            drawableKey = "picky_char_ivo_vale", isPro = false,
            credit = "Charity's 411 World — Original Art",
            paletteHexes = listOf(0xFF28A498, 0xFFF09852, 0xFF593D26, 0xFFF6EFE2),
            isCharacterPortrait = true
        ),
        PickyMoodCover(
            id = "char-micah", name = "Micah Bell • Signal Club", theme = "Charity's 411", icon = "📼",
            quote = "Listen closely — calm clues are everywhere.", startHex = 0xFF9C4B68, endHex = 0xFF5C2236,
            drawableKey = "picky_char_micah_bell", isPro = true,
            credit = "Charity's 411 World — Original Art",
            paletteHexes = listOf(0xFF7D2E46, 0xFFD8A890, 0xFFA65870, 0xFFF4E6EB),
            isCharacterPortrait = true
        ),
        PickyMoodCover(
            id = "char-kit", name = "Kit Doyle • Mapmaker", theme = "Charity's 411", icon = "🗺️",
            quote = "Draw your own path when the old one doesn't fit.", startHex = 0xFFA8485C, endHex = 0xFF2B4D4D,
            drawableKey = "picky_char_kit_doyle", isPro = true,
            credit = "Charity's 411 World — Original Art",
            paletteHexes = listOf(0xFF8C2D42, 0xFF2F5454, 0xFFE8BEAA, 0xFFF5ECE8),
            isCharacterPortrait = true
        ),
        PickyMoodCover(
            id = "char-nico", name = "Nico Reyes • Strategist", theme = "Charity's 411", icon = "📓",
            quote = "One thoughtful move beats ten rushed ones.", startHex = 0xFFE88652, endHex = 0xFF5A3735,
            drawableKey = "picky_char_nico_reyes", isPro = true,
            credit = "Charity's 411 World — Original Art",
            paletteHexes = listOf(0xFFC86434, 0xFFA85226, 0xFF4F3432, 0xFFF7E6DC),
            isCharacterPortrait = true
        ),
        PickyMoodCover(
            id = "char-ren", name = "Ren Park • Margin Doodler", theme = "Charity's 411", icon = "✏️",
            quote = "Doodles in the margins are where big ideas start.", startHex = 0xFF5AC7BA, endHex = 0xFFC594B8,
            drawableKey = "picky_char_ren_park", isPro = true,
            credit = "Charity's 411 World — Original Art",
            paletteHexes = listOf(0xFF339E94, 0xFFD8A8C0, 0xFF3D4957, 0xFFE8F5F3),
            isCharacterPortrait = true
        ),
        PickyMoodCover(
            id = "char-mina", name = "Mina Park • Story Editor", theme = "Charity's 411", icon = "🖋️",
            quote = "Clarity and kindness belong on every page.", startHex = 0xFF4AC2B5, endHex = 0xFF9C846B,
            drawableKey = "picky_char_mina_park", isPro = true,
            credit = "Charity's 411 World — Original Art",
            paletteHexes = listOf(0xFF2B9C92, 0xFFB89E82, 0xFF3B4046, 0xFFF4EFE6),
            isCharacterPortrait = true
        )
    )

    val coverIconOptions = listOf(
        PickyCoverIconOption("ico_strawberry", "🍓", "Strawberry", 0xFFD96B78, 0xFFF8C4C4, 0xFFE88888, listOf(0xFFD96B78, 0xFFF8C4C4, 0xFFFDF0F0, 0xFF8C4242)),
        PickyCoverIconOption("ico_blossom", "🌸", "Blossom", 0xFFCC6C90, 0xFFF4B8C8, 0xFFDC7898, listOf(0xFFCC6C90, 0xFFF4B8C8, 0xFFFCE4EC, 0xFF7D3B53)),
        PickyCoverIconOption("ico_leaf", "🌿", "Sage Leaf", 0xFF5D9E6C, 0xFFA8D5BA, 0xFF5BB88A, listOf(0xFF5D9E6C, 0xFFA8D5BA, 0xFFE8F0E9, 0xFF2F5E45)),
        PickyCoverIconOption("ico_butterfly", "🦋", "Butterfly", 0xFF8B72C8, 0xFFC5B4E3, 0xFF8B72C8, listOf(0xFF8B72C8, 0xFFC5B4E3, 0xFFF1ECFA, 0xFF4B3878)),
        PickyCoverIconOption("ico_coffee", "☕", "Cozy Café", 0xFF9E6B4B, 0xFFD9B89C, 0xFF8C5B3C, listOf(0xFF9E6B4B, 0xFFD9B89C, 0xFFF7EFE6, 0xFF543522)),
        PickyCoverIconOption("ico_moon", "🌙", "Moonlight", 0xFF6353A6, 0xFF8A7AC4, 0xFF3E3073, listOf(0xFF6353A6, 0xFFB8ACE0, 0xFFEDE8FA, 0xFF2A2054)),
        PickyCoverIconOption("ico_wave", "🌊", "Ocean Calm", 0xFF4088B4, 0xFF7AB8D4, 0xFF4088B4, listOf(0xFF4088B4, 0xFF7AB8D4, 0xFFE3EEF5, 0xFF244E6B)),
        PickyCoverIconOption("ico_sunflower", "🌻", "Sunflower", 0xFFD4962A, 0xFFF5D47A, 0xFFC88420, listOf(0xFFD4962A, 0xFFF5D47A, 0xFFFFF6DE, 0xFF7A4E10)),
        PickyCoverIconOption("ico_book", "📚", "Bookshop", 0xFF6482A8, 0xFFA6C0DC, 0xFF4E6B8E, listOf(0xFF6482A8, 0xFFA6C0DC, 0xFFEBF2F9, 0xFF304560)),
        PickyCoverIconOption("ico_headphones", "🎧", "Lo-Fi Focus", 0xFF6C5A8E, 0xFFA896C8, 0xFF5B4D7A, listOf(0xFF6C5A8E, 0xFFB87B65, 0xFFF4ECFA, 0xFF2B2440)),
        PickyCoverIconOption("ico_peach", "🍑", "Soft Peach", 0xFFD98062, 0xFFF6C2A8, 0xFFD98062, listOf(0xFFD98062, 0xFFF6C2A8, 0xFFFDF0E8, 0xFF82432E)),
        PickyCoverIconOption("ico_clover", "🍀", "Lucky Clover", 0xFF459660, 0xFF9AD9AE, 0xFF3F8A58, listOf(0xFF459660, 0xFF9AD9AE, 0xFFE5F6EA, 0xFF255936)),
        PickyCoverIconOption("ico_maple", "🍂", "Autumn", 0xFFBD643E, 0xFFE6A672, 0xFF8A4B38, listOf(0xFFBD643E, 0xFFE6A672, 0xFFFAF0E4, 0xFF5C2F22)),
        PickyCoverIconOption("ico_sparkles", "✨", "Stardust", 0xFFC99B3B, 0xFFF2D98D, 0xFFB3842B, listOf(0xFFC99B3B, 0xFFF2D98D, 0xFFFCF7E3, 0xFF6E5015)),
        PickyCoverIconOption("ico_rainbow", "🌈", "Calm Joy", 0xFF5D9B9B, 0xFFA6D8D8, 0xFFDB8DA6, listOf(0xFF5D9B9B, 0xFFDB8DA6, 0xFFF2F9F9, 0xFF355C5C)),
        PickyCoverIconOption("ico_paw", "🐾", "Cozy Paws", 0xFF9C7A65, 0xFFD9C2B0, 0xFF856552, listOf(0xFF9C7A65, 0xFFD9C2B0, 0xFFF6EFEA, 0xFF543F32))
    )

    val deskThemes = listOf(
        PickyDeskTheme("studio-dot", "Signature Studio", "✨", "Color-matched soft desk mat", 0xFFF3EEE6, 0xFFE3D8C8, isPro = false),
        PickyDeskTheme("warm-oak", "Warm Oak Desk", "🪵", "Sunlit honey-oak wooden planks", 0xFFDAB68C, 0xFFB58657, isPro = false),
        PickyDeskTheme("pastel-terrazzo", "Blush Terrazzo", "🎨", "Cream stone with pastel speckles", 0xFFF9F3EC, 0xFFE7A9B3, isPro = false),
        PickyDeskTheme("sage-botanical", "Sage Linen", "🌿", "Woven linen with eucalyptus sprigs", 0xFFE7EFE6, 0xFFBFD4BE, isPro = false),
        PickyDeskTheme("cozy-kraft", "Cozy Kraft", "🧵", "Warm craft table gingham weave", 0xFFE6D5BD, 0xFFCDB38F, isPro = false),
        PickyDeskTheme("starry-cosmos", "Starry Cosmos", "🌌", "Midnight nebula & golden stars", 0xFF1C1742, 0xFF3E266B, isPro = true)
    )

    fun findDeskTheme(id: String?): PickyDeskTheme =
        deskThemes.find { it.id == id } ?: deskThemes.first()

    val vectorStickers = listOf(
        // Essentials
        PickyVectorStickerDef("vec_ribbon_priority", "Priority Ribbon", "Essentials", 0xFFE07A7A, 0xFFFFF2C2, 0xFF9E4444),
        PickyVectorStickerDef("vec_sticky_tab", "Index Flag", "Essentials", 0xFF7A9E7E, 0xFFEBF4EC, 0xFF4C6E50),
        PickyVectorStickerDef("vec_binder_clip", "Rose Gold Clip", "Essentials", 0xFFD4928B, 0xFFFCE8E6, 0xFF8C5A54),
        PickyVectorStickerDef("vec_check_burst", "Done! Seal", "Essentials", 0xFF5BB88A, 0xFFD1F2E1, 0xFF2E7D54),
        PickyVectorStickerDef("vec_pin_tack", "Enamel Pin", "Essentials", 0xFF9E8EB8, 0xFFDDD4EE, 0xFF5C4F78),
        PickyVectorStickerDef("vec_sparkle_cluster", "Magic Sparkles", "Essentials", 0xFFF2C14E, 0xFFE88CB4, 0xFF7AA7D9),
        // Cozy & Café
        PickyVectorStickerDef("vec_matcha_cup", "Cozy Mug", "Cozy & Café", 0xFF8BB896, 0xFFE6F5E9, 0xFF4B7556),
        PickyVectorStickerDef("vec_potted_plant", "Desk Plant", "Cozy & Café", 0xFF5D9E6C, 0xFFD48863, 0xFFA85E3B),
        PickyVectorStickerDef("vec_open_book", "Storybook", "Cozy & Café", 0xFF6B8EB8, 0xFFFAF6EE, 0xFFE07A7A),
        PickyVectorStickerDef("vec_candle_glow", "Warm Candle", "Cozy & Café", 0xFFC98B6B, 0xFFFFE599, 0xFFF29F3D),
        PickyVectorStickerDef("vec_headphones", "Focus Audio", "Cozy & Café", 0xFF8B7DB8, 0xFFCBBEEB, 0xFF5C4E8A),
        PickyVectorStickerDef("vec_cloud_rainbow", "Calm Rainbow", "Cozy & Café", 0xFFF29B9B, 0xFFF5D88C, 0xFF8CC4DE),
        // Self-Care & Pacing
        PickyVectorStickerDef("vec_battery_recharge", "Recharge Mode", "Self-Care", 0xFF4F8A6B, 0xFFA5DFBF, 0xFFF2C14E),
        PickyVectorStickerDef("vec_brain_bloom", "Mind Bloom", "Self-Care", 0xFF5D9E6C, 0xFFFFF0B8, 0xFF9E7F47),
        PickyVectorStickerDef("vec_water_drop", "Hydrate Buddy", "Self-Care", 0xFF4A98C4, 0xFFA3DBF5, 0xFF1F5D82),
        PickyVectorStickerDef("vec_sun_gentle", "Gentle Sun", "Self-Care", 0xFFF5C85B, 0xFFFCE29D, 0xFF9C6919),
        PickyVectorStickerDef("vec_moon_rest", "Restful Moon", "Self-Care", 0xFF6B5BA6, 0xFFF5D87A, 0xFFDF99C6),
        PickyVectorStickerDef("vec_heart_shield", "Sensory Safe", "Self-Care", 0xFF8C7AB8, 0xFFEDE7F6, 0xFFE07A94),
        // Seasonal & Nature
        PickyVectorStickerDef("vec_daisy_flower", "Meadow Daisy", "Seasonal", 0xFF7A9E7E, 0xFFFAF8F2, 0xFFF2C14E),
        PickyVectorStickerDef("vec_lucky_clover", "Lucky Clover", "Seasonal", 0xFF52A869, 0xFFB8E8C4, 0xFF2D6B3E),
        PickyVectorStickerDef("vec_butterfly", "Pastel Wing", "Seasonal", 0xFFB48CE0, 0xFFF2B6D2, 0xFF5D467A),
        PickyVectorStickerDef("vec_maple_leaf", "Autumn Leaf", "Seasonal", 0xFFC8643C, 0xFFF0B269, 0xFF7A381D),
        PickyVectorStickerDef("vec_snowflake", "Winter Crystal", "Seasonal", 0xFF6BA8D4, 0xFFB8DCF5, 0xFF3E7299),
        PickyVectorStickerDef("vec_shooting_star", "Wish Comet", "Seasonal", 0xFFF2C14E, 0xFFC5B4E3, 0xFFE88CB4)
    )

    fun findVectorSticker(id: String): PickyVectorStickerDef =
        vectorStickers.find { it.id == id } ?: vectorStickers.first()

    val monthTabs = listOf(
        PickyMonthTab(0, "Jan", "January", 0xFFB8D4E8, 0xFF2B5278),
        PickyMonthTab(1, "Feb", "February", 0xFFC8D8F0, 0xFF364B7A),
        PickyMonthTab(2, "Mar", "March", 0xFFD4E8C8, 0xFF2F5E36),
        PickyMonthTab(3, "Apr", "April", 0xFFE8D4C8, 0xFF6E4736),
        PickyMonthTab(4, "May", "May", 0xFFF0E8C0, 0xFF6B5C24),
        PickyMonthTab(5, "Jun", "June", 0xFFF0D8A8, 0xFF6E4F1D),
        PickyMonthTab(6, "Jul", "July", 0xFFF0C8A0, 0xFF73421B),
        PickyMonthTab(7, "Aug", "August", 0xFFE8C8A8, 0xFF6B4323),
        PickyMonthTab(8, "Sep", "September", 0xFFD8C8A0, 0xFF5C4B24),
        PickyMonthTab(9, "Oct", "October", 0xFFC8D4B0, 0xFF415429),
        PickyMonthTab(10, "Nov", "November", 0xFFB8C8D0, 0xFF2F4854),
        PickyMonthTab(11, "Dec", "December", 0xFFC0C8E0, 0xFF334066)
    )

    val moodOptions = listOf(
        "😊" to "Happy",
        "🌿" to "Calm",
        "🤩" to "Energized",
        "😴" to "Low Battery",
        "😰" to "Overwhelmed",
        "🤗" to "Grateful"
    )

    val noteColors = listOf(
        "sage" to 0xFFE8F0E9L,
        "butter" to 0xFFFFF6D6L,
        "blush" to 0xFFFCE4ECL,
        "sky" to 0xFFE3F2FDL,
        "lavender" to 0xFFEDE7F6L
    )

    val stickerCatalog: Map<String, List<PickyStickerDef>> = mapOf(
        "School" to listOf(
            PickyStickerDef("📚", "Study"), PickyStickerDef("✏️", "Write"),
            PickyStickerDef("🎓", "Graduate"), PickyStickerDef("📝", "Notes"),
            PickyStickerDef("🧪", "Science"), PickyStickerDef("📐", "Math"),
            PickyStickerDef("🎨", "Art"), PickyStickerDef("💡", "Idea")
        ),
        "Work" to listOf(
            PickyStickerDef("💼", "Work"), PickyStickerDef("📊", "Report"),
            PickyStickerDef("📧", "Email"), PickyStickerDef("🤝", "Meeting"),
            PickyStickerDef("⏰", "Deadline"), PickyStickerDef("🎯", "Target"),
            PickyStickerDef("📌", "Priority"), PickyStickerDef("✅", "Done")
        ),
        "Wellness" to listOf(
            PickyStickerDef("🧘", "Meditate"), PickyStickerDef("💧", "Hydrate"),
            PickyStickerDef("😴", "Sleep"), PickyStickerDef("🍎", "Nutrition"),
            PickyStickerDef("🏃", "Exercise"), PickyStickerDef("💆", "Self-Care"),
            PickyStickerDef("🌿", "Nature"), PickyStickerDef("💪", "Strength")
        ),
        "Routines" to listOf(
            PickyStickerDef("🌅", "Morning"), PickyStickerDef("🌙", "Night"),
            PickyStickerDef("🪥", "Hygiene"), PickyStickerDef("🧹", "Clean"),
            PickyStickerDef("🍳", "Cook"), PickyStickerDef("📱", "Screen Break"),
            PickyStickerDef("🛁", "Unwind"), PickyStickerDef("📖", "Read")
        ),
        "Household" to listOf(
            PickyStickerDef("🏠", "Home"), PickyStickerDef("🧺", "Laundry"),
            PickyStickerDef("🍽️", "Dishes"), PickyStickerDef("🛒", "Grocery"),
            PickyStickerDef("🌱", "Plants"), PickyStickerDef("📦", "Organize")
        ),
        "Mood" to listOf(
            PickyStickerDef("😊", "Happy"), PickyStickerDef("😢", "Sad"),
            PickyStickerDef("😤", "Frustrated"), PickyStickerDef("🥰", "Loved"),
            PickyStickerDef("😰", "Anxious"), PickyStickerDef("🤗", "Grateful"),
            PickyStickerDef("😴", "Tired"), PickyStickerDef("🤩", "Excited")
        ),
        "Custom" to listOf(
            PickyStickerDef("⭐", "Star"), PickyStickerDef("❤️", "Heart"),
            PickyStickerDef("🔥", "Streak"), PickyStickerDef("🌈", "Joy"),
            PickyStickerDef("🎵", "Music"), PickyStickerDef("🐾", "Pets")
        )
    )

    val tasks = listOf(
        PickyTask("pt1", "Pick 1 calm priority for today", "Mon", "High", "9:00 AM", 2, false),
        PickyTask("pt2", "15-minute sensory reset walk", "Mon", "Medium", "1:30 PM", 1, false),
        PickyTask("pt3", "Prep tomorrow's bag & clothes", "Tue", "Low", "7:00 PM", 1, false)
    )

    val goals = listOf(
        PickyGoal(
            id = "pg1",
            title = "Build a gentle morning routine",
            category = "Wellness",
            progress = 67,
            milestones = listOf(
                PickyCheckItem("pg1_m1", "Drink water before checking phone", true),
                PickyCheckItem("pg1_m2", "5-minute stretch or quiet breath", true),
                PickyCheckItem("pg1_m3", "Pick 1 calm priority for the day", false)
            )
        ),
        PickyGoal(
            id = "pg2",
            title = "Finish 1 book this month",
            category = "Personal",
            progress = 33,
            milestones = listOf(
                PickyCheckItem("pg2_m1", "Choose a cozy book to read", true),
                PickyCheckItem("pg2_m2", "Read 15 minutes 3 evenings", false),
                PickyCheckItem("pg2_m3", "Jot down favorite quote in Notes", false)
            )
        )
    )

    val selfCare = listOf(
        PickySelfCareItem("s1", "Drink 8 glasses of water", false),
        PickySelfCareItem("s2", "Skincare routine", false),
        PickySelfCareItem("s3", "Take vitamins / meds", false),
        PickySelfCareItem("s4", "10 min quiet breathing", false),
        PickySelfCareItem("s5", "Go for a short walk", false),
        PickySelfCareItem("s6", "Read for 20 min", false)
    )

    val readingLog = listOf(
        PickyBookItem("r1", "Atomic Habits", "James Clear", 65, "📗"),
        PickyBookItem("r2", "The Midnight Library", "Matt Haig", 30, "📕")
    )

    val budget = listOf(
        PickyBudgetEntry("b1", "Weekly Allowance / Income", 120.0, isIncome = true),
        PickyBudgetEntry("b2", "Sensory Fidgets & Supplies", 24.5, isIncome = false)
    )

    val habits = listOf(
        PickyHabitItem("h1", "Movement / Stretch", listOf(true, true, false, false, false, false, false)),
        PickyHabitItem("h2", "Journal / Brain Dump", listOf(true, false, false, false, false, false, false)),
        PickyHabitItem("h3", "No screens before bed", listOf(false, true, false, false, false, false, false)),
        PickyHabitItem("h4", "Healthy meal prep", listOf(true, false, false, false, false, false, false))
    )

    val notes = listOf(
        PickyNote(
            "pn1",
            "Welcome to P.I.C.K.Y.",
            "Personalize It. Change It. Keep it You. Tap Style & Covers anytime to make this notebook feel calm and yours.",
            "sage",
            "Personal"
        )
    )

    val placedStickers = listOf(
        PickyPlacedSticker("ps1", "🌿", "Nature", "sage"),
        PickyPlacedSticker("ps2", "⭐", "Star", "amber")
    )

    val voiceOptions = listOf(
        PickyVoiceOption("kristin", "✨", "Kristin (Warm Natural)", "Default • 100% offline public-domain neural voice"),
        PickyVoiceOption("john", "🎙️", "John (Calm Natural)", "100% offline public-domain neural voice"),
        PickyVoiceOption("my_voice", "💛", "My Recorded Voice", "Plays your custom .wav clips (Kristin fallback)"),
        PickyVoiceOption("system_female", "🪟", "Device Voice (Female)", "Built-in OS speech voice"),
        PickyVoiceOption("system_male", "🪟", "Device Voice (Male)", "Built-in OS speech voice")
    )

    val voiceSpeeds = listOf(
        0.85f to "🐢 Gentle",
        1.0f to "🌿 Natural",
        1.15f to "⚡ Brisk"
    )

    val defaultTabOrder = listOf(
        "Home", "Monthly", "Weekly", "Daily", "Todos", "Goals", "Trackers", "Notes", "Stickers", "Style"
    )

    val pinnedTabs = setOf("Home", "Style")

    fun normalizedTabOrder(order: List<String>): List<String> {
        val valid = order.filter { it in defaultTabOrder }.distinct()
        return valid + defaultTabOrder.filterNot { it in valid }
    }

    fun visibleTabNames(order: List<String>, hidden: Set<String>): List<String> {
        val safeHidden = hidden - pinnedTabs
        return normalizedTabOrder(order).filterNot { it in safeHidden }
    }

    val noteCategories = listOf("Personal", "Ideas", "Bills", "Family", "Work")

    val paperStyles = listOf(
        "dot" to "• Dot Grid",
        "lined" to "≡ Lined",
        "grid" to "# Grid",
        "blank" to "□ Blank"
    )

    val inkColors = listOf(
        0xFF222831L to "Charcoal",
        0xFF3E6B48L to "Sage Ink",
        0xFF2B5B84L to "Ocean Ink",
        0xFF7B4B94L to "Plum Ink",
        0xFFC85A53L to "Coral Ink",
        0xFFD49A2AL to "Sunburst"
    )

    val moodSuggestions = listOf(
        PickyMoodSuggestion("😊", "Happy", "Lovely steady energy! Anchor one meaningful win while you're feeling bright.", "Check Top 3 →", "Daily"),
        PickyMoodSuggestion("🌿", "Calm", "Beautiful grounded headspace. Great for creative planning or gentle reading.", "Open Daily Sheet →", "Daily"),
        PickyMoodSuggestion("🤩", "Energized", "High spark! Ride the wave to tackle your #1 priority or a goal milestone.", "Tackle a Goal →", "Goals"),
        PickyMoodSuggestion("😴", "Low Battery", "Honor your energy — pick just 1 low-effort task and drink a cup of water.", "Self-Care Checklist →", "Trackers"),
        PickyMoodSuggestion("😰", "Overwhelmed", "Pause & drop the pressure. Dump spinning thoughts onto a sticky note first.", "Brain Dump Note →", "Notes"),
        PickyMoodSuggestion("🤗", "Grateful", "Capture what made today sweet in your gratitude journal so future-you can read it!", "Write Gratitude →", "Daily")
    )

    fun moodSuggestionFor(emoji: String?): PickyMoodSuggestion? =
        if (emoji == null) null else moodSuggestions.find { it.emoji == emoji }

    val washiTapes = listOf(
        PickyWashiDef("washi_sage", "Sage Botanical", "stripes", 0xFF9AC09E, 0xFFD9EAD9),
        PickyWashiDef("washi_blush", "Blush Polka", "dots", 0xFFF2B6C6, 0xFFFFE5EC),
        PickyWashiDef("washi_butter", "Honey Stars", "stars", 0xFFF5D88C, 0xFFFFF5D6),
        PickyWashiDef("washi_lavender", "Lavender Grid", "grid", 0xFFC5B4E3, 0xFFEDE7F6),
        PickyWashiDef("washi_ocean", "Ocean Waves", "waves", 0xFF8CC4DE, 0xFFDDF0FA),
        PickyWashiDef("washi_terracotta", "Warm Terracotta", "stripes", 0xFFE09F7D, 0xFFF8E0D2),
        PickyWashiDef("washi_midnight", "Starlight Tape", "stars", 0xFF5A488C, 0xFFB8A6E8),
        PickyWashiDef("washi_mint", "Soft Mint Check", "grid", 0xFF8ED4C0, 0xFFDBF5ED)
    )

    fun findWashi(id: String): PickyWashiDef =
        washiTapes.find { it.id == id } ?: washiTapes.first()

    val charity411Stickers = listOf(
        PickyArtStickerDef(
            "c411_caret", "Caret", "After-School Kaiju", "Helpful proofreading kaiju with eraser feet", "picky_char_caret",
            coverId = "char-caret", accentHex = 0xFF2FA89B, startHex = 0xFF66D1C2, endHex = 0xFFE3A694,
            paletteHexes = listOf(0xFF2FA89B, 0xFFF0B49E, 0xFFD8A8C0, 0xFFF7EAE2)
        ),
        PickyArtStickerDef(
            "c411_ren", "Ren Park", "After-School Kaiju", "Margin-doodler & friend of Caret", "picky_char_ren_park",
            coverId = "char-ren", accentHex = 0xFF339E94, startHex = 0xFF5AC7BA, endHex = 0xFFC594B8,
            paletteHexes = listOf(0xFF339E94, 0xFFD8A8C0, 0xFF3D4957, 0xFFE8F5F3)
        ),
        PickyArtStickerDef(
            "c411_mina", "Mina Park", "After-School Kaiju", "School paper editor with the red pen", "picky_char_mina_park",
            coverId = "char-mina", accentHex = 0xFF2B9C92, startHex = 0xFF4AC2B5, endHex = 0xFF9C846B,
            paletteHexes = listOf(0xFF2B9C92, 0xFFB89E82, 0xFF3B4046, 0xFFF4EFE6)
        ),
        PickyArtStickerDef(
            "c411_luz", "Luz Ramos", "Last Token League", "Arcade wizard & doubles champion", "picky_char_luz_ramos",
            coverId = "char-luz", accentHex = 0xFFE06D3E, startHex = 0xFFF08D60, endHex = 0xFF6E3B42,
            paletteHexes = listOf(0xFFE06D3E, 0xFFF0C0C0, 0xFF5A3739, 0xFFFBE9E3)
        ),
        PickyArtStickerDef(
            "c411_nico", "Nico Reyes", "Last Token League", "Notebook strategist tracking every move", "picky_char_nico_reyes",
            coverId = "char-nico", accentHex = 0xFFC86434, startHex = 0xFFE88652, endHex = 0xFF5A3735,
            paletteHexes = listOf(0xFFC86434, 0xFFA85226, 0xFF4F3432, 0xFFF7E6DC)
        ),
        PickyArtStickerDef(
            "c411_micah", "Micah Bell", "Lost Signal Club", "Cassette-taping sound detective", "picky_char_micah_bell",
            coverId = "char-micah", accentHex = 0xFF7D2E46, startHex = 0xFF9C4B68, endHex = 0xFF5C2236,
            paletteHexes = listOf(0xFF7D2E46, 0xFFD8A890, 0xFFA65870, 0xFFF4E6EB)
        ),
        PickyArtStickerDef(
            "c411_kit", "Kit Doyle", "Lost Signal Club", "Hand-drawn neighborhood mapmaker", "picky_char_kit_doyle",
            coverId = "char-kit", accentHex = 0xFF8C2D42, startHex = 0xFFA8485C, endHex = 0xFF2B4D4D,
            paletteHexes = listOf(0xFF8C2D42, 0xFF2F5454, 0xFFE8BEAA, 0xFFF5ECE8)
        ),
        PickyArtStickerDef(
            "c411_leela", "Leela Das", "The Sidequest Supper Club", "Spice-tin chef collecting stories", "picky_char_leela_das",
            coverId = "char-leela", accentHex = 0xFFD9723B, startHex = 0xFFF0B87A, endHex = 0xFF9A522C,
            paletteHexes = listOf(0xFFD9723B, 0xFFF0C090, 0xFF6B3D24, 0xFFFAF0E4)
        ),
        PickyArtStickerDef(
            "c411_ivo", "Ivo Vale", "The Sidequest Supper Club", "Wheel-height cartographer & explorer", "picky_char_ivo_vale",
            coverId = "char-ivo", accentHex = 0xFF28A498, startHex = 0xFF4AC9B8, endHex = 0xFFD98744,
            paletteHexes = listOf(0xFF28A498, 0xFFF09852, 0xFF593D26, 0xFFF6EFE2)
        )
    )

    fun findAccent(id: String): PickyAccentColor =
        accentColors.find { it.id == id } ?: accentColors.first()

    fun findCover(id: String?): PickyMoodCover? {
        val resolvedId = if (id == "keepers-411") "char-caret" else id
        return if (resolvedId == null) null else moodCovers.find { it.id == resolvedId }
    }

    /**
     * Resolves the effective cover theme for the given month, preferring any per-month theme
     * picked in [PickyPlannerState.monthThemesByMonth] and falling back to [PickyPlannerState.activeCoverId].
     */
    fun effectiveCoverForMonth(
        state: PickyPlannerState,
        monthIndex: Int = state.selectedMonthIndex
    ): PickyMoodCover? {
        val monthCover = findCover(state.monthThemesByMonth[monthIndex])
        return monthCover ?: findCover(state.activeCoverId)
    }

    /**
     * Resolves the effective primary accent hex for the active view.
     * When [includeMonthOverride] is true and the selected month has its own theme assigned,
     * its extracted palette color drives the planner's accent, paper, cards, desk, and stickers.
     */
    fun effectiveAccentHexForMonth(
        state: PickyPlannerState,
        monthIndex: Int = state.selectedMonthIndex,
        includeMonthOverride: Boolean = true
    ): Long {
        if (includeMonthOverride) {
            val monthCover = findCover(state.monthThemesByMonth[monthIndex])
            if (monthCover != null) {
                return monthCover.paletteHexes.firstOrNull() ?: monthCover.startHex
            }
        }
        return state.customAccentHex ?: findAccent(state.accentColorId).mainHex
    }
}

/**
 * Pure-Kotlin portable serializer for P.I.C.K.Y. Planner access & notebook state.
 * Works identically across Android SharedPreferences, Desktop properties, and Web localStorage.
 */
object PickyPlannerCodec {
    private fun esc(s: String): String =
        s.replace("%", "%25")
            .replace("|", "%7C")
            .replace(";", "%3B")
            .replace("\n", "%0A")
            .replace("=", "%3D")
            .replace("~", "%7E")
            .replace("^", "%5E")

    private fun unesc(s: String): String =
        s.replace("%5E", "^")
            .replace("%7E", "~")
            .replace("%3D", "=")
            .replace("%0A", "\n")
            .replace("%3B", ";")
            .replace("%7C", "|")
            .replace("%25", "%")

    fun encodeAccess(a: PickyPlannerAccess): String =
        listOf(
            a.trialStartedAtMillis?.toString() ?: "",
            a.trialDurationDays.toString(),
            a.isUnlocked.toString(),
            esc(a.unlockCode ?: "")
        ).joinToString("|")

    fun decodeAccess(raw: String?): PickyPlannerAccess {
        if (raw.isNullOrBlank()) return PickyPlannerAccess()
        val p = raw.split("|")
        return PickyPlannerAccess(
            trialStartedAtMillis = p.getOrNull(0)?.toLongOrNull(),
            trialDurationDays = p.getOrNull(1)?.toIntOrNull() ?: 14,
            isUnlocked = p.getOrNull(2)?.toBooleanStrictOrNull() ?: false,
            unlockCode = p.getOrNull(3)?.let(::unesc)?.takeIf { it.isNotBlank() }
        )
    }

    fun encodeState(st: PickyPlannerState): String {
        val map = linkedMapOf<String, String>()
        map["accent"] = st.accentColorId
        map["dark"] = st.darkMode.toString()
        map["calm"] = st.calmMode.toString()
        map["cover"] = st.activeCoverId ?: ""
        map["month"] = st.selectedMonthIndex.toString()
        map["weeklyLayout"] = st.weeklyLayout
        map["weeklyBlocks"] = st.weeklyBlocks.joinToString(",")
        map["voiceId"] = st.voiceId
        map["voiceSpeed"] = st.voiceSpeed.toString()
        map["ownerName"] = esc(st.ownerName)
        map["coverTitle"] = esc(st.coverTitle)
        map["coverSubtitle"] = esc(st.coverSubtitle)
        map["tabOrder"] = st.tabOrder.joinToString(",")
        map["hiddenTabs"] = st.hiddenTabs.joinToString(",")
        map["paperStyle"] = st.paperStyle
        map["deskTheme"] = st.deskThemeId
        map["customCoverImagePath"] = esc(st.customCoverImagePath ?: "")
        map["customCoverIcon"] = esc(st.customCoverIcon ?: "")
        map["customAccentHex"] = st.customAccentHex?.toString() ?: ""
        map["customPaletteHexes"] = st.customPaletteHexes.joinToString(",")
        map["harmonyPages"] = st.harmonyPages.toString()
        map["harmonyWidgets"] = st.harmonyWidgets.toString()
        map["harmonyStickers"] = st.harmonyStickers.toString()
        map["harmonyDesk"] = st.harmonyDesk.toString()
        map["monthThemes"] = st.monthThemesByMonth.entries.joinToString(";") { "${it.key}|${esc(it.value)}" }
        map["pageStickers"] = st.pageStickers.joinToString(";") { ps ->
            listOf(
                esc(ps.id), esc(ps.pageKey), esc(ps.kind), esc(ps.value), esc(ps.label),
                ps.xFrac.toString(), ps.yFrac.toString(), ps.scale.toString(), ps.rotationDeg.toString()
            ).joinToString("|")
        }
        map["inkStrokes"] = st.inkStrokes.joinToString(";") { stroke ->
            val pts = stroke.points.joinToString("~") { (px, py) -> "${px}^${py}" }
            listOf(
                esc(stroke.id), esc(stroke.pageKey), stroke.colorHex.toString(),
                stroke.strokeWidth.toString(), stroke.isHighlighter.toString(), pts
            ).joinToString("|")
        }
        map["tasks"] = st.tasks.joinToString(";") {
            listOf(
                esc(it.id), esc(it.title), esc(it.dayKey), esc(it.priority),
                esc(it.timeSlot), it.energyCost.toString(), it.done.toString(),
                esc(it.dateKey ?: ""), esc(it.linkUrl)
            ).joinToString("|")
        }
        map["smartDocIntakeEnabled"] = st.smartDocIntakeEnabled.toString()
        map["smartDocInboxFolder"] = esc(st.smartDocInboxFolder)
        map["processedInboxDocs"] = st.processedInboxDocs.joinToString(";") { esc(it) }
        map["sparkTokensEarned"] = st.sparkTokensEarned.toString()
        map["contacts"] = st.contacts.joinToString(";") { c ->
            listOf(
                esc(c.id), esc(c.name), esc(c.organization), esc(c.phone),
                esc(c.email), esc(c.url), esc(c.referenceNumber), esc(c.category), esc(c.notes)
            ).joinToString("|")
        }
        map["docReports"] = st.docReports.joinToString(";") { r ->
            val refs = r.referenceNumbers.joinToString("~") { esc(it) }
            val pts = r.summaryPoints.joinToString("~") { esc(it) }
            val lks = r.links.joinToString("~") { (lbl, url) -> "${esc(lbl)}^${esc(url)}" }
            listOf(esc(r.id), esc(r.title), esc(r.sourceName), r.importedAtMillis.toString(), refs, pts, lks).joinToString("|")
        }
        map["goals"] = st.goals.joinToString(";") { g ->
            val ms = g.milestones.joinToString("~") { "${esc(it.id)}^${esc(it.text)}^${it.done}" }
            listOf(esc(g.id), esc(g.title), esc(g.category), g.progress.toString(), ms).joinToString("|")
        }
        map["selfCare"] = st.selfCare.joinToString(";") {
            listOf(esc(it.id), esc(it.text), it.done.toString()).joinToString("|")
        }
        map["moods"] = st.moodsByDay.entries.joinToString(";") { "${esc(it.key)}|${esc(it.value)}" }
        map["moodsByDate"] = st.moodsByDate.entries.joinToString(";") { "${esc(it.key)}|${esc(it.value)}" }
        map["monthFocus"] = st.monthFocusByMonth.entries.joinToString(";") { "${it.key}|${esc(it.value)}" }
        map["reading"] = st.readingLog.joinToString(";") {
            listOf(esc(it.id), esc(it.title), esc(it.author), it.progress.toString(), esc(it.emoji)).joinToString("|")
        }
        map["budget"] = st.budget.joinToString(";") {
            listOf(
                esc(it.id), esc(it.title), it.amount.toString(), it.isIncome.toString(),
                esc(it.dueDate), it.paid.toString(), esc(it.payUrl)
            ).joinToString("|")
        }
        map["habits"] = st.habits.joinToString(";") { h ->
            val bits = h.days.joinToString("") { if (it) "1" else "0" }
            listOf(esc(h.id), esc(h.name), bits).joinToString("|")
        }
        map["notes"] = st.notes.joinToString(";") {
            listOf(esc(it.id), esc(it.title), esc(it.body), esc(it.colorId), esc(it.category), it.pinned.toString()).joinToString("|")
        }
        map["stickers"] = st.placedStickers.joinToString(";") {
            listOf(esc(it.id), esc(it.emoji), esc(it.label), esc(it.colorId)).joinToString("|")
        }
        map["dailySheets"] = st.dailySheets.values.joinToString(";") { ds ->
            val prios = ds.topPriorities.joinToString("~") { "${esc(it.id)}^${esc(it.text)}^${it.done}" }
            val blocks = ds.timeBlocks.entries.joinToString("~") { "${esc(it.key)}^${esc(it.value)}" }
            listOf(
                esc(ds.dateKey), prios, blocks, ds.waterCups.toString(),
                esc(ds.breakfast), esc(ds.lunch), esc(ds.dinner), esc(ds.snack),
                esc(ds.gratitude), esc(ds.brainDump)
            ).joinToString("|")
        }
        map["weeklySheets"] = st.weeklySheets.values.joinToString(";") { ws ->
            val water = ws.waterByDay.entries.joinToString("~") { "${esc(it.key)}^${it.value}" }
            val meals = ws.mealByDay.entries.joinToString("~") { "${esc(it.key)}^${esc(it.value)}" }
            listOf(
                esc(ws.weekKey), esc(ws.focus), esc(ws.wins), esc(ws.notes), water, meals
            ).joinToString("|")
        }
        return map.entries.joinToString("\n") { "${it.key}=${it.value}" }
    }

    fun decodeState(raw: String?): PickyPlannerState {
        if (raw.isNullOrBlank()) return PickyPlannerState()
        val map = mutableMapOf<String, String>()
        raw.lines().forEach { line ->
            val eq = line.indexOf('=')
            if (eq > 0) map[line.substring(0, eq)] = line.substring(eq + 1)
        }
        if (map.isEmpty()) return PickyPlannerState()

        fun splitList(key: String): List<String> =
            map[key]?.takeIf { it.isNotEmpty() }?.split(";") ?: emptyList()

        val tasks = if ("tasks" in map) splitList("tasks").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 7) PickyTask(
                id = unesc(p[0]), title = unesc(p[1]), dayKey = unesc(p[2]),
                priority = unesc(p[3]), timeSlot = unesc(p[4]),
                energyCost = p[5].toIntOrNull() ?: 2, done = p[6].toBooleanStrictOrNull() ?: false,
                dateKey = p.getOrNull(7)?.let(::unesc)?.takeIf { it.isNotBlank() },
                linkUrl = p.getOrNull(8)?.let(::unesc) ?: ""
            ) else null
        } else PickyDefaults.tasks

        val goals = if ("goals" in map) splitList("goals").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 4) {
                val ms = p.getOrNull(4)?.takeIf { it.isNotEmpty() }?.split("~")?.mapNotNull { item ->
                    val q = item.split("^")
                    if (q.size >= 3) PickyCheckItem(unesc(q[0]), unesc(q[1]), q[2].toBooleanStrictOrNull() ?: false) else null
                } ?: emptyList()
                PickyGoal(unesc(p[0]), unesc(p[1]), unesc(p[2]), (p[3].toIntOrNull() ?: 0).coerceIn(0, 100), ms)
            } else null
        } else PickyDefaults.goals

        val selfCare = if ("selfCare" in map) splitList("selfCare").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 3) PickySelfCareItem(unesc(p[0]), unesc(p[1]), p[2].toBooleanStrictOrNull() ?: false) else null
        } else PickyDefaults.selfCare

        val moods = if ("moods" in map) splitList("moods").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 2) unesc(p[0]) to unesc(p[1]) else null
        }.toMap() else mapOf("Mon" to "😊", "Tue" to "🌿")

        val moodsByDate = if ("moodsByDate" in map) splitList("moodsByDate").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 2) unesc(p[0]) to unesc(p[1]) else null
        }.toMap() else emptyMap()

        val monthFocus = if ("monthFocus" in map) splitList("monthFocus").mapNotNull { row ->
            val p = row.split("|")
            val idx = p.getOrNull(0)?.toIntOrNull()
            if (idx != null && p.size >= 2) idx to unesc(p[1]) else null
        }.toMap() else emptyMap()

        val reading = if ("reading" in map) splitList("reading").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 5) PickyBookItem(unesc(p[0]), unesc(p[1]), unesc(p[2]), (p[3].toIntOrNull() ?: 0).coerceIn(0, 100), unesc(p[4])) else null
        } else PickyDefaults.readingLog

        val budget = if ("budget" in map) splitList("budget").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 4) PickyBudgetEntry(
                id = unesc(p[0]),
                title = unesc(p[1]),
                amount = p[2].toDoubleOrNull() ?: 0.0,
                isIncome = p[3].toBooleanStrictOrNull() ?: false,
                dueDate = p.getOrNull(4)?.let(::unesc) ?: "",
                paid = p.getOrNull(5)?.toBooleanStrictOrNull() ?: false,
                payUrl = p.getOrNull(6)?.let(::unesc) ?: ""
            ) else null
        } else PickyDefaults.budget

        val habits = if ("habits" in map) splitList("habits").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 3) {
                val bits = p[2].padEnd(7, '0').take(7).map { it == '1' }
                PickyHabitItem(unesc(p[0]), unesc(p[1]), bits)
            } else null
        } else PickyDefaults.habits

        val notes = if ("notes" in map) splitList("notes").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 5) PickyNote(
                unesc(p[0]), unesc(p[1]), unesc(p[2]), unesc(p[3]), unesc(p[4]),
                pinned = p.getOrNull(5)?.toBooleanStrictOrNull() ?: false
            ) else null
        } else PickyDefaults.notes

        val stickers = if ("stickers" in map) splitList("stickers").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 4) PickyPlacedSticker(unesc(p[0]), unesc(p[1]), unesc(p[2]), unesc(p[3])) else null
        } else PickyDefaults.placedStickers

        val dailySheets = if ("dailySheets" in map) splitList("dailySheets").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 10) {
                val dk = unesc(p[0])
                val prios = p[1].takeIf { it.isNotEmpty() }?.split("~")?.mapNotNull { item ->
                    val q = item.split("^")
                    if (q.size >= 3) PickyCheckItem(unesc(q[0]), unesc(q[1]), q[2].toBooleanStrictOrNull() ?: false) else null
                } ?: emptyList()
                val blocks = p[2].takeIf { it.isNotEmpty() }?.split("~")?.mapNotNull { item ->
                    val q = item.split("^")
                    if (q.size >= 2) unesc(q[0]) to unesc(q[1]) else null
                }?.toMap() ?: emptyMap()
                dk to PickyDailySheet(
                    dateKey = dk,
                    topPriorities = prios,
                    timeBlocks = blocks,
                    waterCups = (p[3].toIntOrNull() ?: 0).coerceIn(0, 8),
                    breakfast = unesc(p[4]),
                    lunch = unesc(p[5]),
                    dinner = unesc(p[6]),
                    snack = unesc(p[7]),
                    gratitude = unesc(p[8]),
                    brainDump = unesc(p[9])
                )
            } else null
        }.toMap() else emptyMap()

        val weeklySheets = if ("weeklySheets" in map) splitList("weeklySheets").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 6) {
                val wk = unesc(p[0])
                val water = p[4].takeIf { it.isNotEmpty() }?.split("~")?.mapNotNull { item ->
                    val q = item.split("^")
                    val c = q.getOrNull(1)?.toIntOrNull()
                    if (q.size >= 2 && c != null) unesc(q[0]) to c.coerceIn(0, 8) else null
                }?.toMap() ?: emptyMap()
                val meals = p[5].takeIf { it.isNotEmpty() }?.split("~")?.mapNotNull { item ->
                    val q = item.split("^")
                    if (q.size >= 2) unesc(q[0]) to unesc(q[1]) else null
                }?.toMap() ?: emptyMap()
                wk to PickyWeeklySheet(
                    weekKey = wk,
                    focus = unesc(p[1]),
                    wins = unesc(p[2]),
                    notes = unesc(p[3]),
                    waterByDay = water,
                    mealByDay = meals
                )
            } else null
        }.toMap() else emptyMap()

        val weeklyBlocks = map["weeklyBlocks"]?.let { rawBlocks ->
            if (rawBlocks.isBlank()) emptySet() else rawBlocks.split(",").filter { it.isNotBlank() }.toSet()
        } ?: PickyDefaults.defaultWeeklyBlocks

        val decodedOrder = map["tabOrder"]?.split(",")?.filter { it.isNotBlank() }?.distinct().orEmpty()
        val tabOrder = if (decodedOrder.isEmpty()) {
            PickyDefaults.defaultTabOrder
        } else {
            (decodedOrder + PickyDefaults.defaultTabOrder.filterNot { it in decodedOrder })
        }
        val hiddenTabs = map["hiddenTabs"]?.split(",")
            ?.filter { it.isNotBlank() && it != "Home" && it != "Style" }
            ?.toSet()
            ?: emptySet()

        val monthThemes = if ("monthThemes" in map) splitList("monthThemes").mapNotNull { row ->
            val p = row.split("|")
            val idx = p.getOrNull(0)?.toIntOrNull()
            val rawId = p.getOrNull(1)?.let(::unesc)?.takeIf { it.isNotBlank() }
            val resolvedId = if (rawId == "keepers-411") "char-caret" else rawId
            if (idx != null && resolvedId != null) idx to resolvedId else null
        }.toMap() else emptyMap()

        val pageStickers = if ("pageStickers" in map) splitList("pageStickers").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 9) PickyPageSticker(
                id = unesc(p[0]),
                pageKey = unesc(p[1]),
                kind = unesc(p[2]),
                value = unesc(p[3]),
                label = unesc(p[4]),
                xFrac = (p[5].toFloatOrNull() ?: 0.72f).coerceIn(0.02f, 0.94f),
                yFrac = (p[6].toFloatOrNull() ?: 0.16f).coerceIn(0.02f, 0.94f),
                scale = (p[7].toFloatOrNull() ?: 1.0f).coerceIn(0.5f, 2.4f),
                rotationDeg = (p[8].toFloatOrNull() ?: 0f).coerceIn(-180f, 180f)
            ) else null
        } else emptyList()

        val inkStrokes = if ("inkStrokes" in map) splitList("inkStrokes").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 6) {
                val pts = p[5].takeIf { it.isNotEmpty() }?.split("~")?.mapNotNull { pt ->
                    val q = pt.split("^")
                    val x = q.getOrNull(0)?.toFloatOrNull()
                    val y = q.getOrNull(1)?.toFloatOrNull()
                    if (x != null && y != null) x to y else null
                } ?: emptyList()
                if (pts.isNotEmpty()) PickyInkStroke(
                    id = unesc(p[0]),
                    pageKey = unesc(p[1]),
                    colorHex = p[2].toLongOrNull() ?: 0xFF222831L,
                    strokeWidth = (p[3].toFloatOrNull() ?: 4f).coerceIn(1.5f, 28f),
                    isHighlighter = p[4].toBooleanStrictOrNull() ?: false,
                    points = pts
                ) else null
            } else null
        } else emptyList()

        val customPaletteHexes = map["customPaletteHexes"]
            ?.split(",")
            ?.mapNotNull { it.trim().toLongOrNull() }
            ?: emptyList()

        val contacts = if ("contacts" in map) splitList("contacts").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 2) PickyContactLink(
                id = unesc(p[0]),
                name = unesc(p[1]),
                organization = p.getOrNull(2)?.let(::unesc) ?: "",
                phone = p.getOrNull(3)?.let(::unesc) ?: "",
                email = p.getOrNull(4)?.let(::unesc) ?: "",
                url = p.getOrNull(5)?.let(::unesc) ?: "",
                referenceNumber = p.getOrNull(6)?.let(::unesc) ?: "",
                category = p.getOrNull(7)?.let(::unesc)?.ifBlank { "General" } ?: "General",
                notes = p.getOrNull(8)?.let(::unesc) ?: ""
            ) else null
        } else emptyList()

        val docReports = if ("docReports" in map) splitList("docReports").mapNotNull { row ->
            val p = row.split("|")
            if (p.size >= 4) {
                val refs = p.getOrNull(4)?.takeIf { it.isNotEmpty() }?.split("~")?.map(::unesc)?.filter { it.isNotBlank() } ?: emptyList()
                val pts = p.getOrNull(5)?.takeIf { it.isNotEmpty() }?.split("~")?.map(::unesc)?.filter { it.isNotBlank() } ?: emptyList()
                val lks = p.getOrNull(6)?.takeIf { it.isNotEmpty() }?.split("~")?.mapNotNull { item ->
                    val q = item.split("^")
                    if (q.size >= 2) unesc(q[0]) to unesc(q[1]) else null
                } ?: emptyList()
                PickyDocSummaryRecord(
                    id = unesc(p[0]),
                    title = unesc(p[1]),
                    sourceName = unesc(p[2]),
                    importedAtMillis = p[3].toLongOrNull() ?: 0L,
                    referenceNumbers = refs,
                    summaryPoints = pts,
                    links = lks
                )
            } else null
        } else emptyList()

        val processedInboxDocs = splitList("processedInboxDocs").map(::unesc).filter { it.isNotBlank() }.toSet()

        return PickyPlannerState(
            accentColorId = map["accent"] ?: "sage",
            darkMode = map["dark"]?.toBooleanStrictOrNull() ?: false,
            calmMode = map["calm"]?.toBooleanStrictOrNull() ?: false,
            activeCoverId = map["cover"]?.takeIf { it.isNotBlank() }?.let { if (it == "keepers-411") "char-caret" else it },
            selectedMonthIndex = (map["month"]?.toIntOrNull() ?: 0).coerceIn(0, 11),
            tasks = tasks,
            goals = goals,
            selfCare = selfCare,
            moodsByDay = moods,
            readingLog = reading,
            budget = budget,
            habits = habits,
            notes = notes,
            placedStickers = stickers,
            weeklyLayout = map["weeklyLayout"]?.takeIf { it.isNotBlank() } ?: "blocks",
            weeklyBlocks = weeklyBlocks,
            dailySheets = dailySheets,
            weeklySheets = weeklySheets,
            moodsByDate = moodsByDate,
            monthFocusByMonth = monthFocus,
            voiceId = map["voiceId"]?.takeIf { it.isNotBlank() } ?: "kristin",
            voiceSpeed = (map["voiceSpeed"]?.toFloatOrNull() ?: 1.0f).coerceIn(0.7f, 1.4f),
            ownerName = map["ownerName"]?.let(::unesc) ?: "",
            coverTitle = map["coverTitle"]?.let(::unesc)?.takeIf { it.isNotBlank() } ?: "P.I.C.K.Y.",
            coverSubtitle = map["coverSubtitle"]?.let(::unesc)?.takeIf { it.isNotBlank() } ?: "Personalize It. Change It. Keep it You.",
            tabOrder = tabOrder,
            hiddenTabs = hiddenTabs,
            paperStyle = map["paperStyle"]?.takeIf { it in setOf("dot", "lined", "grid", "blank") } ?: "dot",
            deskThemeId = map["deskTheme"]?.takeIf { id -> PickyDefaults.deskThemes.any { it.id == id } } ?: "studio-dot",
            customCoverImagePath = map["customCoverImagePath"]?.let(::unesc)?.takeIf { it.isNotBlank() },
            customCoverIcon = map["customCoverIcon"]?.let(::unesc)?.takeIf { it.isNotBlank() },
            customAccentHex = map["customAccentHex"]?.toLongOrNull(),
            customPaletteHexes = customPaletteHexes,
            harmonyPages = map["harmonyPages"]?.toBooleanStrictOrNull() ?: true,
            harmonyWidgets = map["harmonyWidgets"]?.toBooleanStrictOrNull() ?: true,
            harmonyStickers = map["harmonyStickers"]?.toBooleanStrictOrNull() ?: true,
            harmonyDesk = map["harmonyDesk"]?.toBooleanStrictOrNull() ?: true,
            monthThemesByMonth = monthThemes,
            pageStickers = pageStickers,
            inkStrokes = inkStrokes,
            smartDocIntakeEnabled = map["smartDocIntakeEnabled"]?.toBooleanStrictOrNull() ?: false,
            smartDocInboxFolder = map["smartDocInboxFolder"]?.let(::unesc) ?: "",
            processedInboxDocs = processedInboxDocs,
            contacts = contacts,
            docReports = docReports,
            sparkTokensEarned = (map["sparkTokensEarned"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
        )
    }
}
