package com.neuroos.app

import com.neuroos.app.planner.PickyBookItem
import com.neuroos.app.planner.PickyBudgetEntry
import com.neuroos.app.planner.PickyCalendar2026
import com.neuroos.app.planner.PickyCheckItem
import com.neuroos.app.planner.PickyContactLink
import com.neuroos.app.planner.PickyDailySheet
import com.neuroos.app.planner.PickyDefaults
import com.neuroos.app.planner.PickyDocSummaryRecord
import com.neuroos.app.planner.PickyGoal
import com.neuroos.app.planner.PickyHabitItem
import com.neuroos.app.planner.PickyInkStroke
import com.neuroos.app.planner.PickyNote
import com.neuroos.app.planner.PickyPageSticker
import com.neuroos.app.planner.PickyPlacedSticker
import com.neuroos.app.planner.PickyPlannerAccess
import com.neuroos.app.planner.PickyPlannerCodec
import com.neuroos.app.planner.PickyPlannerProducts
import com.neuroos.app.planner.PickyPlannerState
import com.neuroos.app.planner.PickySelfCareItem
import com.neuroos.app.planner.PickySmartDocEngine
import com.neuroos.app.planner.PickyTask
import com.neuroos.app.planner.PickyUnlockCodes
import com.neuroos.app.planner.PickyWeeklySheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickyPlannerTest {

    private val dayMs = 86_400_000L

    @Test
    fun accessBeforeTrialStartsIsInactiveWithFull14DaysAvailable() {
        val access = PickyPlannerAccess()
        val now = 1_700_000_000_000L

        assertFalse(access.hasStartedTrial())
        assertFalse(access.isActive(now))
        assertFalse(access.isTrialExpired(now))
        assertEquals(14, access.remainingTrialDays(now))
    }

    @Test
    fun accessDuring14DayTrialCountsDownAccurately() {
        val start = 1_700_000_000_000L
        val access = PickyPlannerAccess(trialStartedAtMillis = start)

        assertTrue(access.hasStartedTrial())
        assertTrue(access.isActive(start))
        assertEquals(14, access.remainingTrialDays(start))

        val day5 = start + 5 * dayMs
        assertTrue(access.isActive(day5))
        assertFalse(access.isTrialExpired(day5))
        assertEquals(9, access.remainingTrialDays(day5))

        val day13 = start + 13 * dayMs
        assertTrue(access.isActive(day13))
        assertEquals(1, access.remainingTrialDays(day13))
    }

    @Test
    fun accessExpiresAfter14DaysUnlessUnlocked() {
        val start = 1_700_000_000_000L
        val expired = PickyPlannerAccess(trialStartedAtMillis = start)
        val day14 = start + 14 * dayMs

        assertFalse(expired.isActive(day14))
        assertTrue(expired.isTrialExpired(day14))
        assertEquals(0, expired.remainingTrialDays(day14))

        val unlocked = expired.copy(isUnlocked = true, unlockCode = PickyPlannerProducts.PILOT_UNLOCK_CODE)
        val day60 = start + 60 * dayMs
        assertTrue(unlocked.isActive(day60))
        assertFalse(unlocked.isTrialExpired(day60))
        assertEquals(Int.MAX_VALUE, unlocked.remainingTrialDays(day60))
    }

    @Test
    fun unlockCodesAcceptPickyPassesAndRejectNeuroCoreCodes() {
        assertTrue(PickyUnlockCodes.isValid("PICKY-PILOT-2026"))
        assertTrue(PickyUnlockCodes.isValid("  picky-pilot-2026  "))
        assertTrue(PickyUnlockCodes.isValid("PICKY1.VIPTESTER2026"))
        assertTrue(PickyUnlockCodes.isValid("picky1.family001"))

        // Strictly separate from NeuroOS core tester codes
        assertFalse(PickyUnlockCodes.isValid("NEURO1.dG9vbC1jb21wYXQtY2hlY2t8MjAyNi0xMi0wMQ.SIG"))
        assertFalse(PickyUnlockCodes.isValid("PICKY1.ABC"))
        assertFalse(PickyUnlockCodes.isValid("PICKY1.HAS SPACE"))
        assertFalse(PickyUnlockCodes.isValid(""))
        assertFalse(PickyUnlockCodes.isValid("FREE-PLANNER"))
    }

    @Test
    fun accessCodecRoundTripsAllFieldsAndNulls() {
        val original = PickyPlannerAccess(
            trialStartedAtMillis = 1_750_000_123_456L,
            trialDurationDays = 14,
            isUnlocked = true,
            unlockCode = "PICKY1.VIP|TEST=OK"
        )
        val decoded = PickyPlannerCodec.decodeAccess(PickyPlannerCodec.encodeAccess(original))
        assertEquals(original, decoded)

        val emptyDecoded = PickyPlannerCodec.decodeAccess(PickyPlannerCodec.encodeAccess(PickyPlannerAccess()))
        assertNull(emptyDecoded.trialStartedAtMillis)
        assertEquals(14, emptyDecoded.trialDurationDays)
        assertFalse(emptyDecoded.isUnlocked)
        assertNull(emptyDecoded.unlockCode)
    }

    @Test
    fun calendar2026ComputesExactWeekdaysAndBoundaries() {
        // Jan 1, 2026 is Thursday; Jan 6, 2026 is Tuesday (was erroneously "Sat" before Drop 1)
        assertEquals("Thu", PickyCalendar2026.weekdayShort(0, 1))
        assertEquals("Tue", PickyCalendar2026.weekdayShort(0, 6))
        assertEquals("Tuesday", PickyCalendar2026.weekdayFull(0, 6))

        // Dec 6, 2026 is Sunday
        assertEquals("Sun", PickyCalendar2026.weekdayShort(11, 6))
        assertEquals("Sunday", PickyCalendar2026.weekdayFull(11, 6))

        // 2026 is non-leap year
        assertEquals(28, PickyCalendar2026.daysInMonth(1))
        assertEquals("2026-01-06", PickyCalendar2026.dateKey(0, 6))
        assertEquals("2026-12-06", PickyCalendar2026.dateKey(11, 6))

        // Step across month & year boundaries
        assertEquals(0 to 31, PickyCalendar2026.stepDay(1, 1, -1))
        assertEquals(2 to 1, PickyCalendar2026.stepDay(1, 28, 1))
        assertEquals(0 to 1, PickyCalendar2026.stepDay(0, 1, -1))
        assertEquals(11 to 31, PickyCalendar2026.stepDay(11, 31, 1))

        // Week date ranges cover the entire month cleanly
        assertEquals(5, PickyCalendar2026.weekCountInMonth(0))
        assertEquals(1..7, PickyCalendar2026.weekDateRange(0, 0))
        assertEquals(29..31, PickyCalendar2026.weekDateRange(0, 4))
    }

    @Test
    fun stateCodecRoundTripsComplexNotebookStateWithSpecialCharacters() {
        val original = PickyPlannerState(
            accentColorId = "lavender",
            darkMode = true,
            calmMode = true,
            activeCoverId = "midnight-galaxy",
            selectedMonthIndex = 11,
            tasks = listOf(
                PickyTask("t1", "Math | Science; notes=ok", "Wed", "High", "10:30 AM", 3, true, dateKey = "2026-12-09"),
                PickyTask("t2", "Quiet walk\noutside", "Fri", "Low", "", 1, false, dateKey = null)
            ),
            goals = listOf(
                PickyGoal(
                    id = "g1",
                    title = "Finish Q4 | 100%",
                    category = "Work",
                    progress = 50,
                    milestones = listOf(
                        PickyCheckItem("m1", "Draft plan ~ step 1", true),
                        PickyCheckItem("m2", "Review ^ ship; celebrate!", false)
                    )
                )
            ),
            selfCare = listOf(
                PickySelfCareItem("sc1", "Hydrate; breathe=calm", true)
            ),
            moodsByDay = mapOf("Mon" to "🌿", "Wed" to "🤩", "Sun" to "🤗"),
            readingLog = listOf(
                PickyBookItem("b1", "Calm; Focus", "A. Author", 72, "📘")
            ),
            budget = listOf(
                PickyBudgetEntry("bg1", "Freelance | Design", 425.5, isIncome = true),
                PickyBudgetEntry("bg2", "Art supplies; pens", 19.99, isIncome = false)
            ),
            habits = listOf(
                PickyHabitItem("h1", "Stretch & Water", listOf(true, false, true, true, false, true, false))
            ),
            notes = listOf(
                PickyNote("n1", "Brain Dump = Day 1", "Line 1\nLine 2 | pipe; semi", "blush", "Ideas", pinned = true),
                PickyNote("n2", "Electric Bill", "Due Friday", "sky", "Bills", pinned = false)
            ),
            placedStickers = listOf(
                PickyPlacedSticker("s1", "🌈", "Joy", "lavender"),
                PickyPlacedSticker("s2", "🎯", "Target", "teal")
            ),
            weeklyLayout = "columns",
            weeklyBlocks = setOf("focus", "water", "meals", "notes"),
            dailySheets = mapOf(
                "2026-12-06" to PickyDailySheet(
                    dateKey = "2026-12-06",
                    topPriorities = listOf(
                        PickyCheckItem("p1", "Ship Drop 1 | verify ~ ^ ;", true),
                        PickyCheckItem("p2", "Rest & hydrate", false),
                        PickyCheckItem("p3", "", false)
                    ),
                    timeBlocks = mapOf(
                        "9:00 AM" to "Deep Focus | Planning",
                        "2:00 PM" to "Walk; coffee=yes"
                    ),
                    waterCups = 6,
                    breakfast = "Oats & berries",
                    lunch = "Soup | toast",
                    dinner = "Tacos ~ salsa",
                    snack = "Apple ^ peanut butter",
                    gratitude = "Grateful for\nquiet mornings",
                    brainDump = "Idea 1; Idea 2 | Idea 3"
                )
            ),
            weeklySheets = mapOf(
                "2026-M12-W1" to PickyWeeklySheet(
                    weekKey = "2026-M12-W1",
                    focus = "Gentle momentum | no rush",
                    wins = "Finished Drop 1!\nTested everything",
                    notes = "Next: Drop 3; tabs & cover name",
                    waterByDay = mapOf("2026-12-06" to 5, "2026-12-07" to 8),
                    mealByDay = mapOf("2026-12-06" to "Pasta & salad")
                )
            ),
            moodsByDate = mapOf("2026-12-06" to "🌿", "2026-12-07" to "🤩"),
            monthFocusByMonth = mapOf(0 to "Fresh Start | 2026", 11 to "Cozy December; rest"),
            voiceId = "john",
            voiceSpeed = 0.85f,
            ownerName = "Charity | 411",
            coverTitle = "Charity's Calm Hub",
            coverSubtitle = "Breathe; plan = peace",
            tabOrder = listOf("Home", "Daily", "Weekly", "Monthly", "Notes", "Goals", "Todos", "Trackers", "Stickers", "Style"),
            hiddenTabs = setOf("Stickers", "Trackers"),
            paperStyle = "grid",
            deskThemeId = "warm-oak",
            customCoverImagePath = "C:\\Users\\demo\\.pickyplanner\\covers\\cover_1.png",
            customCoverIcon = "vec:vec_potted_plant",
            customAccentHex = 0xFF6B5B8EL,
            customPaletteHexes = listOf(0xFF6B5B8EL, 0xFFE3A66BL, 0xFFF5E9D6L),
            harmonyPages = true,
            harmonyWidgets = false,
            harmonyStickers = true,
            harmonyDesk = false,
            monthThemesByMonth = mapOf(0 to "ocean-breath", 9 to "char-caret", 11 to "midnight-galaxy"),
            pageStickers = listOf(
                PickyPageSticker("ps1", "monthly_2026_9", "bundled", "picky_char_caret", "Caret | 411", 0.72f, 0.20f, 1.15f, -15f),
                PickyPageSticker("ps2", "daily_2026-12-06", "washi", "washi_sage", "Sage Botanical", 0.35f, 0.12f, 1.0f, 5f),
                PickyPageSticker("ps3", "weekly_2026-M11-W0", "vector", "vec_potted_plant", "Desk Plant", 0.55f, 0.30f, 1.2f, -10f)
            ),
            inkStrokes = listOf(
                PickyInkStroke("ink1", "daily_2026-12-06", 0xFF3E6B48L, 16f, true, listOf(0.1f to 0.2f, 0.45f to 0.22f, 0.8f to 0.25f))
            )
        )

        val encoded = PickyPlannerCodec.encodeState(original)
        val decoded = PickyPlannerCodec.decodeState(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun drop3PinnedTabsCannotBeHiddenAndLegacyStateDecodesSafely() {
        // Attempting to hide Home or Style is safely ignored
        val poisoned = "accent=rose\nhiddenTabs=Home,Style,Stickers\ntabOrder=Notes,Daily\n"
        val decoded = PickyPlannerCodec.decodeState(poisoned)

        assertEquals("rose", decoded.accentColorId)
        assertFalse("Home" in decoded.hiddenTabs)
        assertFalse("Style" in decoded.hiddenTabs)
        assertTrue("Stickers" in decoded.hiddenTabs)
        // Missing tabs are appended automatically so no section is ever lost
        assertEquals("Notes", decoded.tabOrder[0])
        assertEquals("Daily", decoded.tabOrder[1])
        assertTrue("Home" in decoded.tabOrder)
        assertTrue("Style" in decoded.tabOrder)

        // Legacy goal without milestones, legacy note without pinned, and legacy budget without due/url decode cleanly
        val legacy = "goals=g1|Walk daily|Wellness|40\nnotes=n1|Hello|World|sage|Personal\nbudget=b1|Power Bill|120.5|false\n"
        val legacyDecoded = PickyPlannerCodec.decodeState(legacy)
        assertEquals(1, legacyDecoded.goals.size)
        assertTrue(legacyDecoded.goals.first().milestones.isEmpty())
        assertEquals(40, legacyDecoded.goals.first().progress)
        assertEquals(1, legacyDecoded.notes.size)
        assertFalse(legacyDecoded.notes.first().pinned)
        assertEquals(1, legacyDecoded.budget.size)
        assertEquals("", legacyDecoded.budget.first().dueDate)
        assertFalse(legacyDecoded.budget.first().paid)
        assertEquals("", legacyDecoded.budget.first().payUrl)
        assertEquals("P.I.C.K.Y.", legacyDecoded.coverTitle)
        assertEquals("", legacyDecoded.ownerName)
        assertEquals("dot", legacyDecoded.paperStyle)
        assertEquals("studio-dot", legacyDecoded.deskThemeId)
        assertNull(legacyDecoded.customCoverIcon)
        assertTrue(legacyDecoded.harmonyPages)
        assertTrue(legacyDecoded.harmonyWidgets)
        assertTrue(legacyDecoded.harmonyStickers)
        assertTrue(legacyDecoded.harmonyDesk)
    }

    @Test
    fun drop2Charity411CatalogAndBillsFieldsRoundTripCleanly() {
        assertEquals(9, PickyDefaults.charity411Stickers.size)
        assertEquals(9, PickyDefaults.moodCovers.count { it.isCharacterPortrait })
        assertTrue(PickyDefaults.coverIconOptions.size >= 16)
        assertEquals(6, PickyDefaults.deskThemes.size)
        assertEquals(24, PickyDefaults.vectorStickers.size)
        assertEquals(4, PickyDefaults.vectorStickers.map { it.category }.distinct().size)
        assertFalse(PickyDefaults.moodCovers.any { it.id == "keepers-411" })
        assertEquals("char-caret", PickyDefaults.findCover("keepers-411")?.id)
        assertTrue(PickyDefaults.moodCovers.any { it.id == "charity-411-world" && !it.isPro })
        listOf(
            "edition-after-school-kaiju",
            "edition-lost-signal",
            "edition-last-token",
            "edition-botanical-expedition"
        ).forEach { editionId ->
            assertTrue("Missing Collector Edition $editionId", PickyDefaults.moodCovers.any { it.id == editionId && !it.isPro })
        }
        assertTrue(PickyDefaults.moodCovers.any { it.id == "char-caret" && it.isCharacterPortrait })
        assertTrue(PickyDefaults.moodCovers.any { it.id == "cozy-lofi-desk" && it.artStyle == "lofi" })
        assertTrue(PickyDefaults.moodCovers.any { it.id == "y2k-dream" && it.artStyle == "y2k" && it.isPro })
        PickyDefaults.moodOptions.forEach { (emoji, _) ->
            assertTrue("Missing suggestion for $emoji", PickyDefaults.moodSuggestionFor(emoji) != null)
        }

        val stateWithBills = PickyPlannerState(
            budget = listOf(
                PickyBudgetEntry(
                    id = "bill_1",
                    title = "Electric | City Power",
                    amount = 148.75,
                    isIncome = false,
                    dueDate = "Dec 15",
                    paid = true,
                    payUrl = "https://billing.example.com/pay?acct=411"
                )
            )
        )
        val decoded = PickyPlannerCodec.decodeState(PickyPlannerCodec.encodeState(stateWithBills))
        assertEquals(stateWithBills.budget, decoded.budget)
    }

    @Test
    fun clickingMonthResolvesPickedMonthThemeCoverAndAccent() {
        val st = PickyPlannerState(
            accentColorId = "sage",
            activeCoverId = "morning-meadow",
            selectedMonthIndex = 0,
            monthThemesByMonth = mapOf(
                0 to "ocean-breath",
                9 to "autumn-library",
                11 to "char-caret"
            )
        )

        // Jan -> Ocean Breath theme & blue palette accent
        assertEquals("ocean-breath", PickyDefaults.effectiveCoverForMonth(st, 0)?.id)
        assertEquals(0xFF4088B4, PickyDefaults.effectiveAccentHexForMonth(st, 0, includeMonthOverride = true))

        // Feb (no override) -> falls back to planner's default cover & sage accent
        assertEquals("morning-meadow", PickyDefaults.effectiveCoverForMonth(st, 1)?.id)
        assertEquals(PickyDefaults.findAccent("sage").mainHex, PickyDefaults.effectiveAccentHexForMonth(st, 1, includeMonthOverride = true))

        // Oct -> Autumn Bookshop theme & autumn accent
        assertEquals("autumn-library", PickyDefaults.effectiveCoverForMonth(st, 9)?.id)
        assertEquals(0xFFBD6742, PickyDefaults.effectiveAccentHexForMonth(st, 9, includeMonthOverride = true))

        // Dec -> Caret single-character theme & teal accent
        assertEquals("char-caret", PickyDefaults.effectiveCoverForMonth(st, 11)?.id)
        assertEquals(0xFF2FA89B, PickyDefaults.effectiveAccentHexForMonth(st, 11, includeMonthOverride = true))
    }

    @Test
    fun smartDocEngineExtractsInteractiveReportAndDeduplicatesUpdatesInPlace() {
        val sample = PickySmartDocEngine.sampleConfirmationDocument()
        val report = PickySmartDocEngine.analyze(sample)

        assertTrue("Should extract confirmation/case number", report.referenceNumbers.isNotEmpty())
        assertTrue("Should extract actionable tasks", report.suggestedTasks.isNotEmpty())
        assertTrue("Should extract at least one 2026 dated task", report.suggestedTasks.any { it.dateKey?.startsWith("2026-") == true })
        assertTrue("Should extract clickable links", report.links.isNotEmpty())
        assertTrue("Should extract contacts", report.suggestedContacts.isNotEmpty())
        assertTrue("Should extract helpful tips", report.helpfulTips.isNotEmpty())
        assertTrue("Should separate optional leads from main tasks", report.optionalLeads.isNotEmpty())
        assertTrue(report.optionalLeads.all { it.isOptionalLead })

        val baseState = PickyPlannerState(tasks = emptyList(), contacts = emptyList(), notes = emptyList(), docReports = emptyList())
        val (appliedOnce, summary1) = PickySmartDocEngine.applyReportToState(
            state = baseState,
            report = report,
            selectedTaskIds = report.suggestedTasks.map { it.id }.toSet(),
            selectedBillIds = report.suggestedBills.map { it.id }.toSet(),
            selectedContactIds = report.suggestedContacts.map { it.id }.toSet(),
            saveSummaryNote = true
        )
        assertEquals(report.suggestedTasks.size, appliedOnce.tasks.size)
        assertEquals(report.suggestedContacts.size, appliedOnce.contacts.size)
        assertEquals(1, appliedOnce.notes.size)
        assertTrue(appliedOnce.notes.first().pinned)
        assertEquals(1, appliedOnce.docReports.size)
        assertTrue(summary1.tasksAdded > 0)

        // Applying the same document a second time should update in place with 0 duplicates!
        val (appliedTwice, summary2) = PickySmartDocEngine.applyReportToState(
            state = appliedOnce,
            report = report,
            selectedTaskIds = report.suggestedTasks.map { it.id }.toSet(),
            selectedBillIds = report.suggestedBills.map { it.id }.toSet(),
            selectedContactIds = report.suggestedContacts.map { it.id }.toSet(),
            saveSummaryNote = true
        )
        assertEquals(appliedOnce.tasks.size, appliedTwice.tasks.size)
        assertEquals(appliedOnce.contacts.size, appliedTwice.contacts.size)
        assertEquals(appliedOnce.notes.size, appliedTwice.notes.size)
        assertEquals(appliedOnce.docReports.size, appliedTwice.docReports.size)
        assertEquals(0, summary2.tasksAdded)
        assertEquals(0, summary2.tasksUpdated)
        assertTrue(summary2.contactsUpdated > 0)

        // Updating an existing task's timeSlot in a revised document updates in place with 0 duplicates!
        val firstCand = report.suggestedTasks.first()
        val revisedReport = report.copy(
            suggestedTasks = listOf(firstCand.copy(timeSlot = "2:15 PM")) + report.suggestedTasks.drop(1)
        )
        val (appliedRevised, summary3) = PickySmartDocEngine.applyReportToState(
            state = appliedTwice,
            report = revisedReport,
            selectedTaskIds = revisedReport.suggestedTasks.map { it.id }.toSet(),
            selectedBillIds = emptySet(),
            selectedContactIds = emptySet(),
            saveSummaryNote = false
        )
        assertEquals(appliedTwice.tasks.size, appliedRevised.tasks.size)
        assertEquals(0, summary3.tasksAdded)
        assertEquals(1, summary3.tasksUpdated)
        assertEquals("2:15 PM", appliedRevised.tasks.first().timeSlot)
    }

    @Test
    fun drop4SmartDocAndContactsStateRoundTripsCleanly() {
        val original = PickyPlannerState(
            smartDocIntakeEnabled = true,
            smartDocInboxFolder = "C:\\Users\\Charity\\Documents\\PlannerInbox",
            processedInboxDocs = setOf("C:\\Users\\Charity\\Documents\\PlannerInbox\\confirm.pdf"),
            sparkTokensEarned = 145,
            tasks = listOf(
                PickyTask(
                    id = "t_doc_1",
                    title = "Complete benefits interview",
                    dayKey = "Thu",
                    priority = "High",
                    done = false,
                    timeSlot = "10:30 AM",
                    energyCost = 2,
                    dateKey = "2026-12-18",
                    linkUrl = "https://www.washingtonconnection.org"
                )
            ),
            contacts = listOf(
                PickyContactLink(
                    id = "ct_1",
                    name = "DSHS Support",
                    organization = "Washington Connection",
                    phone = "877-501-2233",
                    email = "help@example.org",
                    url = "https://www.washingtonconnection.org",
                    referenceNumber = "Case #WA-99421",
                    category = "Benefits",
                    notes = "Call before 3 PM"
                )
            ),
            docReports = listOf(
                PickyDocSummaryRecord(
                    id = "doc_1",
                    title = "Benefits Confirmation",
                    sourceName = "confirmation.pdf",
                    importedAtMillis = 1765000000000L,
                    referenceNumbers = listOf("WA-99421"),
                    summaryPoints = listOf("Interview Dec 18 at 10:30 AM", "Have ID ready"),
                    links = listOf("MyWABenefits" to "https://www.washingtonconnection.org")
                )
            )
        )
        val decoded = PickyPlannerCodec.decodeState(PickyPlannerCodec.encodeState(original))
        assertEquals(original, decoded)
    }

    @Test
    fun drop4KidsLinkRequestsAndRewardTicketsRoundTripCleanly() {
        val requests = listOf(
            KidsLinkRequest("klr_1", "PBS Kids", "https://pbskids.org", "🎨", "pending", 1765000000001L),
            KidsLinkRequest("klr_2", "NASA Kids", "https://www.nasa.gov/kidsclub", "🚀", "approved", 1765000000002L)
        )
        val decodedReqs = NeuroCodec.decodeKidsLinkRequests(NeuroCodec.encodeKidsLinkRequests(requests))
        assertEquals(requests, decodedReqs)

        val tickets = listOf(
            RewardFulfillmentTicket("rt_1", "🪙 10 Robux / Roblox Pass", 100, "pending", 1765000001000L, null, ""),
            RewardFulfillmentTicket("rt_2", "🦖 Dinosaur Sticker Pack", 50, "fulfilled", 1765000002000L, 1765000009000L, "Given after homework!")
        )
        val decodedTickets = NeuroCodec.decodeRewardTickets(NeuroCodec.encodeRewardTickets(tickets))
        assertEquals(tickets, decodedTickets)
    }
}
