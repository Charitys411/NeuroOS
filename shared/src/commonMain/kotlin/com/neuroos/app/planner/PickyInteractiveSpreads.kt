package com.neuroos.app.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neuroos.app.currentTimeMillis

// =========================================================================
// Shared Helpers for Drop 1 Interactive Spreads
// =========================================================================

internal fun tasksForDate(state: PickyPlannerState, monthIndex: Int, dayOfMonth: Int): List<PickyTask> {
    val dk = PickyCalendar2026.dateKey(monthIndex, dayOfMonth)
    val wd = PickyCalendar2026.weekdayShort(monthIndex, dayOfMonth)
    return state.tasks.filter { task ->
        if (task.dateKey != null) {
            task.dateKey == dk
        } else {
            // Legacy/starter tasks without an explicit date show on Week 1 of January so new users see examples
            monthIndex == 0 && dayOfMonth in 1..7 && task.dayKey == wd
        }
    }
}

internal fun moodForDate(state: PickyPlannerState, monthIndex: Int, dayOfMonth: Int): String? {
    val dk = PickyCalendar2026.dateKey(monthIndex, dayOfMonth)
    state.moodsByDate[dk]?.let { return it }
    if (monthIndex == 0 && dayOfMonth in 1..7) {
        return state.moodsByDay[PickyCalendar2026.weekdayShort(monthIndex, dayOfMonth)]
    }
    return null
}

private fun updateDailySheet(
    state: PickyPlannerState,
    dateKey: String,
    transform: (PickyDailySheet) -> PickyDailySheet
): PickyPlannerState {
    val existing = state.dailySheets[dateKey] ?: PickyDailySheet(dateKey = dateKey)
    val updated = transform(existing)
    return state.copy(dailySheets = state.dailySheets + (dateKey to updated))
}

private fun updateWeeklySheet(
    state: PickyPlannerState,
    weekKey: String,
    transform: (PickyWeeklySheet) -> PickyWeeklySheet
): PickyPlannerState {
    val existing = state.weeklySheets[weekKey] ?: PickyWeeklySheet(weekKey = weekKey)
    val updated = transform(existing)
    return state.copy(weeklySheets = state.weeklySheets + (weekKey to updated))
}

@Composable
private fun InlineNotebookInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    inkPrimary: Color,
    inkMuted: Color,
    accentMain: Color,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accentMain.copy(alpha = 0.08f))
            .border(1.dp, accentMain.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = inkMuted.copy(alpha = 0.78f),
                fontSize = 12.sp,
                maxLines = if (singleLine) 1 else minLines,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = TextStyle(
                color = inkPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            cursorBrush = SolidColor(accentMain),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// =========================================================================
// 1. FULL INTERACTIVE 2-PAGE WEEKLY SPREAD + CUSTOMIZABLE PLANNING BLOCKS
// =========================================================================

@Composable
internal fun PickyWeeklyCustomizerBar(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    weekIndex: Int,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onChangeWeek: (Int) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit
) {
    val maxWeeks = PickyCalendar2026.weekCountInMonth(monthTab.index)
    val clampedWeek = weekIndex.coerceIn(0, maxWeeks - 1)
    val range = PickyCalendar2026.weekDateRange(monthTab.index, clampedWeek)

    Surface(
        color = cardBg.copy(alpha = 0.94f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Week Navigator
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = accentMain.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable(enabled = clampedWeek > 0) { onChangeWeek(clampedWeek - 1) }
                ) {
                    Text(
                        "◀",
                        color = if (clampedWeek > 0) accentMain else inkMuted.copy(alpha = 0.35f),
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    "Week ${clampedWeek + 1} • ${monthTab.shortName} ${range.first}–${range.last}",
                    color = inkPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp
                )
                Surface(
                    color = accentMain.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable(enabled = clampedWeek < maxWeeks - 1) { onChangeWeek(clampedWeek + 1) }
                ) {
                    Text(
                        "▶",
                        color = if (clampedWeek < maxWeeks - 1) accentMain else inkMuted.copy(alpha = 0.35f),
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Box(Modifier.width(1.dp).height(18.dp).background(accentMain.copy(alpha = 0.25f)))

            // Layout Switcher
            Text("Layout:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkMuted)
            listOf("blocks" to "📦 Blocks", "columns" to "📊 Columns", "hourly" to "⏰ Time-Blocks").forEach { (id, label) ->
                val active = state.weeklyLayout == id
                Surface(
                    color = if (active) accentMain else accentMain.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable { onUpdateState(state.copy(weeklyLayout = id)) }
                ) {
                    Text(
                        label,
                        color = if (active) Color.White else inkPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Box(Modifier.width(1.dp).height(18.dp).background(accentMain.copy(alpha = 0.25f)))

            // Live Sheet Block Toggles
            Text("Blocks:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkMuted)
            listOf(
                "focus" to "🎯 Focus",
                "water" to "💧 Water",
                "habits" to "✅ Habits",
                "meals" to "🍽️ Meals",
                "notes" to "📝 Wins/Notes",
                "energy" to "🔋 Energy"
            ).forEach { (id, label) ->
                val enabled = id in state.weeklyBlocks
                Surface(
                    color = if (enabled) accentMain.copy(alpha = 0.22f) else Color.Transparent,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (enabled) accentMain else accentMain.copy(alpha = 0.25f)),
                    modifier = Modifier.clickable {
                        val next = if (enabled) state.weeklyBlocks - id else state.weeklyBlocks + id
                        onUpdateState(state.copy(weeklyBlocks = next))
                    }
                ) {
                    Text(
                        label,
                        color = if (enabled) accentMain else inkMuted,
                        fontSize = 11.sp,
                        fontWeight = if (enabled) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun PickyWeeklyLeftSpread(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    weekIndex: Int,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onOpenDaily: (Int) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    val maxWeeks = PickyCalendar2026.weekCountInMonth(monthTab.index)
    val clampedWeek = weekIndex.coerceIn(0, maxWeeks - 1)
    val wk = PickyCalendar2026.weekKey(monthTab.index, clampedWeek)
    val sheet = state.weeklySheets[wk] ?: PickyWeeklySheet(weekKey = wk)
    val days = PickyCalendar2026.weekDateRange(monthTab.index, clampedWeek).toList()
    val leftDays = days.take(3)

    // Left Page Header
    val weekMonthCover = PickyDefaults.effectiveCoverForMonth(state, monthTab.index)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text(
                "${monthTab.fullName} • Week ${clampedWeek + 1}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = inkPrimary
            )
            Text(
                weekMonthCover?.let { "${it.icon} ${it.name} • Tap any day for Daily Sheet" }
                    ?: "Click any day title to open its Hourly Daily Sheet",
                fontSize = 11.sp,
                color = inkMuted
            )
        }
        Surface(
            color = if (weekMonthCover != null) accentMain else Color(monthTab.bgHex),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                "${weekMonthCover?.icon ?: "🗓️"} ${monthTab.shortName} ${days.first()}–${days.last()}",
                color = if (weekMonthCover != null) Color.White else Color(monthTab.textHex),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }

    // Customizable Block: Weekly Focus
    if ("focus" in state.weeklyBlocks) {
        Surface(
            color = if (state.darkMode) cardBg else accentLight.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🎯 This Week's Gentle Focus", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
                InlineNotebookInput(
                    value = sheet.focus,
                    onValueChange = { txt ->
                        onUpdateState(updateWeeklySheet(state, wk) { it.copy(focus = txt) })
                    },
                    placeholder = "What matters most this week? (e.g., Protect sensory energy, finish 2 key projects...)",
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    accentMain = accentMain,
                    singleLine = false,
                    minLines = 2
                )
            }
        }
    }

    // Left Days (either side-by-side Columns or Stacked Modular/Time-Block Cards)
    if (state.weeklyLayout == "columns" && leftDays.size >= 2) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            leftDays.forEach { dayNum ->
                Box(Modifier.weight(1f)) {
                    PickyWeeklyDayBlockCard(
                        state = state,
                        sheet = sheet,
                        weekKey = wk,
                        monthTab = monthTab,
                        dayOfMonth = dayNum,
                        compactColumn = true,
                        accentMain = accentMain,
                        cardBg = cardBg,
                        inkPrimary = inkPrimary,
                        inkMuted = inkMuted,
                        onOpenDaily = { onOpenDaily(dayNum) },
                        onUpdateState = onUpdateState,
                        speak = speak
                    )
                }
            }
        }
    } else {
        leftDays.forEach { dayNum ->
            PickyWeeklyDayBlockCard(
                state = state,
                sheet = sheet,
                weekKey = wk,
                monthTab = monthTab,
                dayOfMonth = dayNum,
                compactColumn = false,
                accentMain = accentMain,
                cardBg = cardBg,
                inkPrimary = inkPrimary,
                inkMuted = inkMuted,
                onOpenDaily = { onOpenDaily(dayNum) },
                onUpdateState = onUpdateState,
                speak = speak
            )
        }
    }
}

@Composable
internal fun PickyWeeklyRightSpread(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    weekIndex: Int,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onOpenDaily: (Int) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    val maxWeeks = PickyCalendar2026.weekCountInMonth(monthTab.index)
    val clampedWeek = weekIndex.coerceIn(0, maxWeeks - 1)
    val wk = PickyCalendar2026.weekKey(monthTab.index, clampedWeek)
    val sheet = state.weeklySheets[wk] ?: PickyWeeklySheet(weekKey = wk)
    val days = PickyCalendar2026.weekDateRange(monthTab.index, clampedWeek).toList()
    val rightDays = days.drop(3)

    if (rightDays.isNotEmpty()) {
        if (state.weeklyLayout == "columns" && rightDays.size >= 2) {
            val firstRow = rightDays.take(2)
            val secondRow = rightDays.drop(2)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                firstRow.forEach { dayNum ->
                    Box(Modifier.weight(1f)) {
                        PickyWeeklyDayBlockCard(
                            state = state,
                            sheet = sheet,
                            weekKey = wk,
                            monthTab = monthTab,
                            dayOfMonth = dayNum,
                            compactColumn = true,
                            accentMain = accentMain,
                            cardBg = cardBg,
                            inkPrimary = inkPrimary,
                            inkMuted = inkMuted,
                            onOpenDaily = { onOpenDaily(dayNum) },
                            onUpdateState = onUpdateState,
                            speak = speak
                        )
                    }
                }
            }
            if (secondRow.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    secondRow.forEach { dayNum ->
                        Box(Modifier.weight(1f)) {
                            PickyWeeklyDayBlockCard(
                                state = state,
                                sheet = sheet,
                                weekKey = wk,
                                monthTab = monthTab,
                                dayOfMonth = dayNum,
                                compactColumn = true,
                                accentMain = accentMain,
                                cardBg = cardBg,
                                inkPrimary = inkPrimary,
                                inkMuted = inkMuted,
                                onOpenDaily = { onOpenDaily(dayNum) },
                                onUpdateState = onUpdateState,
                                speak = speak
                            )
                        }
                    }
                }
            }
        } else {
            rightDays.forEach { dayNum ->
                PickyWeeklyDayBlockCard(
                    state = state,
                    sheet = sheet,
                    weekKey = wk,
                    monthTab = monthTab,
                    dayOfMonth = dayNum,
                    compactColumn = false,
                    accentMain = accentMain,
                    cardBg = cardBg,
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    onOpenDaily = { onOpenDaily(dayNum) },
                    onUpdateState = onUpdateState,
                    speak = speak
                )
            }
        }
    }

    // Customizable Block: Weekly Mini Habit Tracker Grid
    if ("habits" in state.weeklyBlocks && state.habits.isNotEmpty()) {
        Surface(
            color = cardBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✅ Weekly Habit Mini-Tracker", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
                state.habits.forEach { habit ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            habit.name,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        PickyDefaults.daysOfWeek.forEachIndexed { idx, wd ->
                            val checked = habit.days.getOrElse(idx) { false }
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (checked) accentMain else accentMain.copy(alpha = 0.10f))
                                    .clickable {
                                        val nextDays = habit.days.mapIndexed { i, v -> if (i == idx) !v else v }
                                        onUpdateState(state.copy(habits = state.habits.map { if (it.id == habit.id) it.copy(days = nextDays) else it }))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    if (checked) "✓" else wd.take(1),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (checked) Color.White else inkMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Customizable Block: Weekly Wins & Notes / Brain Dump
    if ("notes" in state.weeklyBlocks) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                color = cardBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🌟 Wins & Gratitude", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
                    InlineNotebookInput(
                        value = sheet.wins,
                        onValueChange = { txt -> onUpdateState(updateWeeklySheet(state, wk) { it.copy(wins = txt) }) },
                        placeholder = "Celebrate small wins this week...",
                        inkPrimary = inkPrimary,
                        inkMuted = inkMuted,
                        accentMain = accentMain,
                        singleLine = false,
                        minLines = 3
                    )
                }
            }
            Surface(
                color = cardBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("📝 Brain Dump / Next Week", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
                    InlineNotebookInput(
                        value = sheet.notes,
                        onValueChange = { txt -> onUpdateState(updateWeeklySheet(state, wk) { it.copy(notes = txt) }) },
                        placeholder = "Park ideas, errands, reminders...",
                        inkPrimary = inkPrimary,
                        inkMuted = inkMuted,
                        accentMain = accentMain,
                        singleLine = false,
                        minLines = 3
                    )
                }
            }
        }
    }
}

@Composable
internal fun PickyWeeklyCompactSpread(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    weekIndex: Int,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onChangeWeek: (Int) -> Unit,
    onOpenDaily: (Int) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    PickyWeeklyCustomizerBar(
        state = state,
        monthTab = monthTab,
        weekIndex = weekIndex,
        accentMain = accentMain,
        cardBg = cardBg,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        onChangeWeek = onChangeWeek,
        onUpdateState = onUpdateState
    )
    PickyWeeklyLeftSpread(
        state = state,
        monthTab = monthTab,
        weekIndex = weekIndex,
        accentMain = accentMain,
        accentLight = accentLight,
        cardBg = cardBg,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        onOpenDaily = onOpenDaily,
        onUpdateState = onUpdateState,
        speak = speak
    )
    PickyWeeklyRightSpread(
        state = state,
        monthTab = monthTab,
        weekIndex = weekIndex,
        accentMain = accentMain,
        cardBg = cardBg,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        onOpenDaily = onOpenDaily,
        onUpdateState = onUpdateState,
        speak = speak
    )
}

@Composable
private fun PickyWeeklyDayBlockCard(
    state: PickyPlannerState,
    sheet: PickyWeeklySheet,
    weekKey: String,
    monthTab: PickyMonthTab,
    dayOfMonth: Int,
    compactColumn: Boolean,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onOpenDaily: () -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    val dk = PickyCalendar2026.dateKey(monthTab.index, dayOfMonth)
    val wdShort = PickyCalendar2026.weekdayShort(monthTab.index, dayOfMonth)
    val dayTasks = tasksForDate(state, monthTab.index, dayOfMonth)
    val totalEnergy = dayTasks.sumOf { it.energyCost }
    val dayMood = moodForDate(state, monthTab.index, dayOfMonth)
    val waterCount = state.dailySheets[dk]?.waterCups ?: sheet.waterByDay[dk] ?: 0
    val mealText = sheet.mealByDay[dk] ?: ""

    var quickText by remember(dk) { mutableStateOf("") }
    var showMoodPicker by remember(dk) { mutableStateOf(false) }

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Day Header Row
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable(onClick = onOpenDaily)
                ) {
                    Surface(
                        color = accentMain.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "$wdShort ${monthTab.shortName} $dayOfMonth",
                            color = accentMain,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (!compactColumn) {
                        Text("☀️", fontSize = 12.sp, color = inkMuted)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if ("energy" in state.weeklyBlocks) {
                        Text("🔋$totalEnergy", fontSize = 11.sp, color = inkMuted, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        color = accentMain.copy(alpha = 0.12f),
                        shape = CircleShape,
                        modifier = Modifier.clickable { showMoodPicker = !showMoodPicker }
                    ) {
                        Text(
                            dayMood ?: "☺",
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Optional Inline Mood Picker
            if (showMoodPicker) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PickyDefaults.moodOptions.forEach { (emoji, label) ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (dayMood == emoji) accentMain.copy(alpha = 0.25f) else accentMain.copy(alpha = 0.08f))
                                .clickable {
                                    onUpdateState(state.copy(moodsByDate = state.moodsByDate + (dk to emoji)))
                                    showMoodPicker = false
                                    speak("$wdShort mood $label")
                                },
                            contentAlignment = Alignment.Center
                        ) { Text(emoji, fontSize = 15.sp) }
                    }
                }
            }

            // Optional Time-Block Layout Slots (Morning / Afternoon / Evening)
            if (state.weeklyLayout == "hourly") {
                val daily = state.dailySheets[dk] ?: PickyDailySheet(dk)
                listOf("Morning" to "🌅 Morning", "Afternoon" to "☀️ Afternoon", "Evening" to "🌙 Evening").forEach { (slotKey, slotLabel) ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(slotLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accentMain, modifier = Modifier.width(74.dp))
                        InlineNotebookInput(
                            value = daily.timeBlocks[slotKey] ?: "",
                            onValueChange = { txt ->
                                onUpdateState(updateDailySheet(state, dk) { d ->
                                    d.copy(timeBlocks = d.timeBlocks + (slotKey to txt))
                                })
                            },
                            placeholder = "Plan...",
                            inkPrimary = inkPrimary,
                            inkMuted = inkMuted,
                            accentMain = accentMain,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Tasks Checklist Inside This Day Card
            if (dayTasks.isEmpty()) {
                Text(
                    "Open space — add a gentle task below",
                    fontSize = 11.sp,
                    color = inkMuted,
                    fontStyle = FontStyle.Italic
                )
            } else {
                dayTasks.forEach { t ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentMain.copy(alpha = 0.07f))
                            .clickable {
                                onUpdateState(state.copy(tasks = state.tasks.map { if (it.id == t.id) it.copy(done = !it.done) else it }))
                                speak(if (!t.done) "Checked off ${t.title}" else t.title)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(if (t.done) "✅" else "⬜", fontSize = 13.sp)
                        Text(
                            t.title,
                            color = inkPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = if (compactColumn) 2 else 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (t.timeSlot.isNotBlank() && !compactColumn) {
                            Text(t.timeSlot, fontSize = 10.sp, color = inkMuted)
                        }
                        Text(
                            "✕",
                            fontSize = 11.sp,
                            color = inkMuted,
                            modifier = Modifier.clickable {
                                onUpdateState(state.copy(tasks = state.tasks.filterNot { it.id == t.id }))
                            }.padding(horizontal = 2.dp)
                        )
                    }
                }
            }

            // Inline Quick-Add Task right inside this Day Card!
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InlineNotebookInput(
                    value = quickText,
                    onValueChange = { quickText = it },
                    placeholder = "+ Add to $wdShort...",
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    accentMain = accentMain,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = accentMain,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        val clean = quickText.trim()
                        if (clean.isNotEmpty()) {
                            val newTask = PickyTask(
                                id = "t_${currentTimeMillis()}",
                                title = clean,
                                dayKey = wdShort,
                                priority = "Medium",
                                energyCost = 2,
                                done = false,
                                dateKey = dk
                            )
                            onUpdateState(state.copy(tasks = state.tasks + newTask))
                            speak("Added $clean to $wdShort")
                            quickText = ""
                        }
                    }
                ) {
                    Text(
                        "+",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Optional Water & Meal Blocks right on the day card
            if ("water" in state.weeklyBlocks) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (cup in 1..8) {
                            val filled = cup <= waterCount
                            Text(
                                text = if (filled) "💧" else "○",
                                fontSize = if (compactColumn) 11.sp else 12.sp,
                                color = if (filled) accentMain else inkMuted.copy(alpha = 0.5f),
                                modifier = Modifier.clickable {
                                    val nextCups = if (cup == waterCount) cup - 1 else cup
                                    val s1 = updateWeeklySheet(state, weekKey) { it.copy(waterByDay = it.waterByDay + (dk to nextCups)) }
                                    val s2 = updateDailySheet(s1, dk) { it.copy(waterCups = nextCups) }
                                    onUpdateState(s2)
                                }
                            )
                        }
                    }
                    Text("$waterCount/8", fontSize = 10.sp, color = inkMuted, fontWeight = FontWeight.Bold)
                }
            }

            if ("meals" in state.weeklyBlocks) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("🍽️", fontSize = 12.sp)
                    InlineNotebookInput(
                        value = mealText,
                        onValueChange = { txt ->
                            onUpdateState(updateWeeklySheet(state, weekKey) { it.copy(mealByDay = it.mealByDay + (dk to txt)) })
                        },
                        placeholder = "Meal / Dinner plan...",
                        inkPrimary = inkPrimary,
                        inkMuted = inkMuted,
                        accentMain = accentMain,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

// =========================================================================
// 2. FULL INTERACTIVE 2-PAGE MONTHLY CALENDAR SPREAD
// =========================================================================

@Composable
internal fun PickyMonthlyLeftSpread(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    selectedDay: Int,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onSelectDay: (Int) -> Unit,
    onOpenDaily: (Int) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    val daysInMonth = PickyCalendar2026.daysInMonth(monthTab.index)
    val clampedDay = selectedDay.coerceIn(1, daysInMonth)
    val dk = PickyCalendar2026.dateKey(monthTab.index, clampedDay)
    val wdFull = PickyCalendar2026.weekdayFull(monthTab.index, clampedDay)
    val wdShort = PickyCalendar2026.weekdayShort(monthTab.index, clampedDay)
    val dayTasks = tasksForDate(state, monthTab.index, clampedDay)
    val dayMood = moodForDate(state, monthTab.index, clampedDay)
    val monthFocus = state.monthFocusByMonth[monthTab.index] ?: ""

    var quickEvent by remember(dk) { mutableStateOf("") }
    var quickTime by remember(dk) { mutableStateOf("") }
    var showMonthThemePicker by remember(monthTab.index) { mutableStateOf(false) }

    val assignedMonthCoverId = state.monthThemesByMonth[monthTab.index]
    val monthCover = PickyDefaults.effectiveCoverForMonth(state, monthTab.index)

    // Month Title Banner (live per-month theme artwork + quick theme switcher!)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (monthCover != null) {
                    Brush.horizontalGradient(listOf(Color(monthCover.startHex), Color(monthCover.endHex)))
                } else {
                    Brush.horizontalGradient(listOf(Color(monthTab.bgHex), Color(monthTab.bgHex)))
                }
            )
            .border(1.5.dp, accentMain.copy(alpha = 0.40f), RoundedCornerShape(16.dp))
    ) {
        if (monthCover != null) {
            PickyCoverBannerGraphic(
                cover = monthCover,
                showCharacterOffsetRight = true,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Black.copy(alpha = 0.56f), Color.Black.copy(alpha = 0.16f))
                        )
                    )
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "${monthTab.fullName} 2026",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = if (monthCover != null) Color.White else Color(monthTab.textHex)
                )
                Text(
                    monthCover?.quote ?: "Monthly Overview & Date Planner",
                    fontSize = 11.5.sp,
                    fontStyle = if (monthCover != null) FontStyle.Italic else FontStyle.Normal,
                    color = if (monthCover != null) Color.White.copy(alpha = 0.92f) else Color(monthTab.textHex).copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Surface(
                    color = if (monthCover != null) Color.Black.copy(alpha = 0.34f) else accentMain.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (monthCover != null) Color.White.copy(alpha = 0.45f) else accentMain.copy(alpha = 0.35f)),
                    modifier = Modifier.clickable { showMonthThemePicker = !showMonthThemePicker }
                ) {
                    Text(
                        text = if (assignedMonthCoverId != null && monthCover != null) {
                            "${monthCover.icon} ${monthCover.name} • Change ▾"
                        } else {
                            "🎨 Pick ${monthTab.shortName} Theme ▾"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (monthCover != null) Color.White else Color(monthTab.textHex),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            if (monthCover == null) {
                Text("🗓️", fontSize = 28.sp)
            }
        }
    }

    if (showMonthThemePicker) {
        Surface(
            color = cardBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.32f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "🎨 Theme for ${monthTab.fullName} (updates colors, banner & desk whenever ${monthTab.shortName} is clicked)",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentMain
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = assignedMonthCoverId == null,
                        onClick = {
                            onUpdateState(state.copy(monthThemesByMonth = state.monthThemesByMonth - monthTab.index))
                            speak("${monthTab.fullName} set to default theme")
                        },
                        label = { Text("Planner Default", fontSize = 10.sp) }
                    )
                    PickyDefaults.moodCovers.forEach { cov ->
                        FilterChip(
                            selected = assignedMonthCoverId == cov.id,
                            onClick = {
                                onUpdateState(state.copy(monthThemesByMonth = state.monthThemesByMonth + (monthTab.index to cov.id)))
                                speak("${monthTab.fullName} theme set to ${cov.name}")
                            },
                            label = { Text("${cov.icon} ${cov.name.substringBefore(" •")}", fontSize = 10.sp) }
                        )
                    }
                }
            }
        }
    }

    // Month Focus Intention
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🎯 ${monthTab.fullName} Intention & Focus", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
            InlineNotebookInput(
                value = monthFocus,
                onValueChange = { txt ->
                    onUpdateState(state.copy(monthFocusByMonth = state.monthFocusByMonth + (monthTab.index to txt)))
                },
                placeholder = "Set a gentle theme or goal for ${monthTab.fullName}...",
                inkPrimary = inkPrimary,
                inkMuted = inkMuted,
                accentMain = accentMain,
                singleLine = false,
                minLines = 2
            )
        }
    }

    // Selected Date Inspector + Jump to Daily Sheet
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, accentMain.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$wdFull, ${monthTab.shortName} $clampedDay", fontWeight = FontWeight.Black, fontSize = 16.sp, color = inkPrimary)
                    Text("${dayTasks.size} planned • Mood: ${dayMood ?: "Not logged"}", fontSize = 11.sp, color = inkMuted)
                }
                Button(
                    onClick = { onOpenDaily(clampedDay) },
                    colors = ButtonDefaults.buttonColors(containerColor = accentMain, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("☀️ Open Daily Sheet →", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Quick Add Event / Task to Selected Date
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                InlineNotebookInput(
                    value = quickEvent,
                    onValueChange = { quickEvent = it },
                    placeholder = "Add event or task for ${monthTab.shortName} $clampedDay...",
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    accentMain = accentMain,
                    modifier = Modifier.weight(1f)
                )
                InlineNotebookInput(
                    value = quickTime,
                    onValueChange = { quickTime = it },
                    placeholder = "Time",
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    accentMain = accentMain,
                    modifier = Modifier.width(74.dp)
                )
                Surface(
                    color = accentMain,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        val clean = quickEvent.trim()
                        if (clean.isNotEmpty()) {
                            val t = PickyTask(
                                id = "t_${currentTimeMillis()}",
                                title = clean,
                                dayKey = wdShort,
                                priority = "Medium",
                                timeSlot = quickTime.trim(),
                                energyCost = 2,
                                done = false,
                                dateKey = dk
                            )
                            onUpdateState(state.copy(tasks = state.tasks + t))
                            speak("Scheduled $clean on ${monthTab.fullName} $clampedDay")
                            quickEvent = ""
                            quickTime = ""
                        }
                    }
                ) {
                    Text("Add +", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }

            // Tasks for Selected Date
            if (dayTasks.isEmpty()) {
                Text("Nothing scheduled yet for ${monthTab.shortName} $clampedDay.", fontSize = 12.sp, color = inkMuted, fontStyle = FontStyle.Italic)
            } else {
                dayTasks.forEach { t ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (state.darkMode) Color(0xFF1A222E) else accentLight.copy(alpha = 0.45f))
                            .clickable {
                                onUpdateState(state.copy(tasks = state.tasks.map { if (it.id == t.id) it.copy(done = !it.done) else it }))
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(if (t.done) "✅" else "⬜", fontSize = 14.sp)
                        Text(
                            t.title,
                            color = inkPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                        if (t.timeSlot.isNotBlank()) Text(t.timeSlot, fontSize = 11.sp, color = inkMuted)
                    }
                }
            }

            // Quick Mood Check-In for Selected Date
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Log mood:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PickyDefaults.moodOptions.forEach { (emoji, label) ->
                        val chosen = dayMood == emoji
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (chosen) accentMain.copy(alpha = 0.25f) else Color.Transparent)
                                .border(1.dp, if (chosen) accentMain else accentMain.copy(alpha = 0.22f), CircleShape)
                                .clickable {
                                    onUpdateState(state.copy(moodsByDate = state.moodsByDate + (dk to emoji)))
                                    speak("Mood $label on ${monthTab.fullName} $clampedDay")
                                },
                            contentAlignment = Alignment.Center
                        ) { Text(emoji, fontSize = 15.sp) }
                    }
                }
            }
        }
    }

    // Quick Day Picker Strip for Stepping Dates
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        OutlinedButton(onClick = { onSelectDay((clampedDay - 1).coerceAtLeast(1)) }) {
            Text("◀ Prev Day", fontSize = 11.sp)
        }
        OutlinedButton(onClick = { onSelectDay((clampedDay + 1).coerceAtMost(daysInMonth)) }) {
            Text("Next Day ▶", fontSize = 11.sp)
        }
    }
}

@Composable
internal fun PickyMonthlyRightSpread(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    selectedDay: Int,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onSelectDay: (Int) -> Unit,
    onOpenDaily: (Int) -> Unit
) {
    val daysInMonth = PickyCalendar2026.daysInMonth(monthTab.index)
    val startWeekday = PickyCalendar2026.startWeekday(monthTab.index)
    val clampedDay = selectedDay.coerceIn(1, daysInMonth)

    Text(
        "Tap any date to inspect • Tap ☀️ to open its Daily Time-Block Sheet",
        fontSize = 12.sp,
        color = inkMuted
    )

    // Weekday Header Row
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { wd ->
            Surface(
                color = accentMain.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    wd,
                    textAlign = TextAlign.Center,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = accentMain,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }
    }

    // Large Interactive Calendar Boxes (showing real task pills & mood icons inside each day!)
    val totalCells = startWeekday + daysInMonth
    val rows = (totalCells + 6) / 7
    for (r in 0 until rows) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (c in 0 until 7) {
                val dayNum = r * 7 + c - startWeekday + 1
                if (dayNum in 1..daysInMonth) {
                    val isSelected = dayNum == clampedDay
                    val dayTasks = tasksForDate(state, monthTab.index, dayNum)
                    val dayMood = moodForDate(state, monthTab.index, dayNum)

                    Surface(
                        color = if (isSelected) (if (state.darkMode) accentMain.copy(alpha = 0.28f) else accentLight) else cardBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) accentMain else accentMain.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(86.dp)
                            .clickable {
                                if (isSelected) onOpenDaily(dayNum) else onSelectDay(dayNum)
                            }
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "$dayNum",
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                    color = if (isSelected) accentMain else inkPrimary
                                )
                                if (dayMood != null) {
                                    Text(dayMood, fontSize = 12.sp)
                                }
                            }
                            dayTasks.take(2).forEach { t ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(accentMain.copy(alpha = if (t.done) 0.14f else 0.24f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "${if (t.done) "✓ " else ""}${t.title}",
                                        fontSize = 9.sp,
                                        color = inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                }
                            }
                            if (dayTasks.size > 2) {
                                Text("+${dayTasks.size - 2} more", fontSize = 9.sp, color = accentMain, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(86.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentMain.copy(alpha = 0.04f))
                    )
                }
            }
        }
    }
}

@Composable
internal fun PickyMonthlyCompactSpread(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    selectedDay: Int,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onSelectDay: (Int) -> Unit,
    onOpenDaily: (Int) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    PickyMonthlyRightSpread(
        state = state,
        monthTab = monthTab,
        selectedDay = selectedDay,
        accentMain = accentMain,
        accentLight = accentLight,
        cardBg = cardBg,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        onSelectDay = onSelectDay,
        onOpenDaily = onOpenDaily
    )
    PickyMonthlyLeftSpread(
        state = state,
        monthTab = monthTab,
        selectedDay = selectedDay,
        accentMain = accentMain,
        accentLight = accentLight,
        cardBg = cardBg,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        onSelectDay = onSelectDay,
        onOpenDaily = onOpenDaily,
        onUpdateState = onUpdateState,
        speak = speak
    )
}

// =========================================================================
// 3. FULL INTERACTIVE 2-PAGE DAILY TIME-BLOCKING SHEET
// =========================================================================

@Composable
internal fun PickyDailyLeftSpread(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    selectedDay: Int,
    accentMain: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onStepDay: (Int) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit
) {
    val daysInMonth = PickyCalendar2026.daysInMonth(monthTab.index)
    val clampedDay = selectedDay.coerceIn(1, daysInMonth)
    val dk = PickyCalendar2026.dateKey(monthTab.index, clampedDay)
    val wdFull = PickyCalendar2026.weekdayFull(monthTab.index, clampedDay)
    val daily = state.dailySheets[dk] ?: PickyDailySheet(dateKey = dk)

    // Date Navigation Header (reflects clicked month's theme!)
    val dailyMonthCover = PickyDefaults.effectiveCoverForMonth(state, monthTab.index)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (dailyMonthCover != null) {
                    Brush.horizontalGradient(listOf(Color(dailyMonthCover.startHex), Color(dailyMonthCover.endHex)))
                } else {
                    Brush.horizontalGradient(listOf(Color(monthTab.bgHex), Color(monthTab.bgHex)))
                }
            )
    ) {
        if (dailyMonthCover != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.24f))
            )
        }
        val headerTextColor = if (dailyMonthCover != null) Color.White else Color(monthTab.textHex)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = if (dailyMonthCover != null) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.65f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable { onStepDay(-1) }
            ) {
                Text("◀ Prev", color = headerTextColor, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(wdFull, fontWeight = FontWeight.Black, fontSize = 17.sp, color = headerTextColor)
                Text(
                    "${dailyMonthCover?.icon?.let { "$it " } ?: ""}${monthTab.fullName} $clampedDay, 2026",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = headerTextColor.copy(alpha = 0.90f)
                )
            }
            Surface(
                color = if (dailyMonthCover != null) Color.Black.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.65f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable { onStepDay(1) }
            ) {
                Text("Next ▶", color = headerTextColor, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
            }
        }
    }

    // Hourly Time-Block Schedule (7:00 AM - 9:00 PM)
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("⏰ Hourly Time-Block Schedule", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = accentMain)
            PickyDefaults.dailyTimeSlots.forEach { slot ->
                val value = daily.timeBlocks[slot] ?: ""
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        slot,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (value.isNotBlank()) accentMain else inkMuted,
                        modifier = Modifier.width(62.dp)
                    )
                    InlineNotebookInput(
                        value = value,
                        onValueChange = { txt ->
                            onUpdateState(updateDailySheet(state, dk) { d ->
                                val nextMap = if (txt.isEmpty()) d.timeBlocks - slot else d.timeBlocks + (slot to txt)
                                d.copy(timeBlocks = nextMap)
                            })
                        },
                        placeholder = "Tap to schedule...",
                        inkPrimary = inkPrimary,
                        inkMuted = inkMuted,
                        accentMain = accentMain,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun PickyDailyRightSpread(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    selectedDay: Int,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    val daysInMonth = PickyCalendar2026.daysInMonth(monthTab.index)
    val clampedDay = selectedDay.coerceIn(1, daysInMonth)
    val dk = PickyCalendar2026.dateKey(monthTab.index, clampedDay)
    val wdShort = PickyCalendar2026.weekdayShort(monthTab.index, clampedDay)
    val daily = state.dailySheets[dk] ?: PickyDailySheet(dateKey = dk)
    val dayTasks = tasksForDate(state, monthTab.index, clampedDay)
    val dayMood = moodForDate(state, monthTab.index, clampedDay)

    var newPrio by remember(dk) { mutableStateOf("") }
    var newTaskText by remember(dk) { mutableStateOf("") }

    // 1. Top 3 Non-Negotiable Priorities
    Surface(
        color = if (state.darkMode) cardBg else accentLight.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("⭐ Top 3 Priorities (${daily.topPriorities.count { it.done }}/${daily.topPriorities.size.coerceAtLeast(3)})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = accentMain)
            daily.topPriorities.forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(cardBg.copy(alpha = 0.85f))
                        .clickable {
                            onUpdateState(updateDailySheet(state, dk) { d ->
                                d.copy(topPriorities = d.topPriorities.map { if (it.id == item.id) it.copy(done = !it.done) else it })
                            })
                            speak(if (!item.done) "Priority completed: ${item.text}" else item.text)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(if (item.done) "✅" else "⭐", fontSize = 15.sp)
                    Text(
                        item.text,
                        color = inkPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f)
                    )
                    Text("✕", color = inkMuted, fontSize = 12.sp, modifier = Modifier.clickable {
                        onUpdateState(updateDailySheet(state, dk) { d ->
                            d.copy(topPriorities = d.topPriorities.filterNot { it.id == item.id })
                        })
                    })
                }
            }
            if (daily.topPriorities.size < 3) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    InlineNotebookInput(
                        value = newPrio,
                        onValueChange = { newPrio = it },
                        placeholder = "Add priority #${daily.topPriorities.size + 1}...",
                        inkPrimary = inkPrimary,
                        inkMuted = inkMuted,
                        accentMain = accentMain,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = accentMain,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            val c = newPrio.trim()
                            if (c.isNotEmpty()) {
                                onUpdateState(updateDailySheet(state, dk) { d ->
                                    d.copy(topPriorities = d.topPriorities + PickyCheckItem("p_${currentTimeMillis()}", c, false))
                                })
                                newPrio = ""
                            }
                        }
                    ) {
                        Text("Add +", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
        }
    }

    // 2. Hydration + Mood Row
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = cardBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("💧 Water", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
                    Text("${daily.waterCups} / 8 cups", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = inkMuted)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (cup in 1..8) {
                        val filled = cup <= daily.waterCups
                        Text(
                            if (filled) "💧" else "○",
                            fontSize = 15.sp,
                            color = if (filled) accentMain else inkMuted,
                            modifier = Modifier.clickable {
                                val next = if (cup == daily.waterCups) cup - 1 else cup
                                onUpdateState(updateDailySheet(state, dk) { it.copy(waterCups = next) })
                            }
                        )
                    }
                }
            }
        }

        Surface(
            color = cardBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✨ Today's Mood", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PickyDefaults.moodOptions.forEach { (emoji, label) ->
                        val chosen = dayMood == emoji
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (chosen) accentMain.copy(alpha = 0.24f) else Color.Transparent)
                                .border(1.dp, if (chosen) accentMain else accentMain.copy(alpha = 0.2f), CircleShape)
                                .clickable {
                                    onUpdateState(state.copy(moodsByDate = state.moodsByDate + (dk to emoji)))
                                    speak("Feeling $label")
                                },
                            contentAlignment = Alignment.Center
                        ) { Text(emoji, fontSize = 14.sp) }
                    }
                }
            }
        }
    }

    // 3. Today's Tasks Checklist
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("📋 Today's Checklist (${monthTab.shortName} $clampedDay)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
            dayTasks.forEach { t ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentMain.copy(alpha = 0.08f))
                        .clickable {
                            onUpdateState(state.copy(tasks = state.tasks.map { if (it.id == t.id) it.copy(done = !it.done) else it }))
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(if (t.done) "✅" else "⬜", fontSize = 14.sp)
                    Text(
                        t.title,
                        color = inkPrimary,
                        fontSize = 12.sp,
                        textDecoration = if (t.done) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f)
                    )
                    Text("✕", color = inkMuted, fontSize = 11.sp, modifier = Modifier.clickable {
                        onUpdateState(state.copy(tasks = state.tasks.filterNot { it.id == t.id }))
                    })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                InlineNotebookInput(
                    value = newTaskText,
                    onValueChange = { newTaskText = it },
                    placeholder = "+ Add task for ${monthTab.shortName} $clampedDay...",
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    accentMain = accentMain,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = accentMain,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        val c = newTaskText.trim()
                        if (c.isNotEmpty()) {
                            val t = PickyTask("t_${currentTimeMillis()}", c, wdShort, "Medium", "", 2, false, dk)
                            onUpdateState(state.copy(tasks = state.tasks + t))
                            newTaskText = ""
                        }
                    }
                ) {
                    Text("+", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }
        }
    }

    // 4. Meals Block
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🍽️ Meals & Nourishment", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InlineNotebookInput(
                    value = daily.breakfast,
                    onValueChange = { txt -> onUpdateState(updateDailySheet(state, dk) { it.copy(breakfast = txt) }) },
                    placeholder = "🌅 Breakfast",
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    accentMain = accentMain,
                    modifier = Modifier.weight(1f)
                )
                InlineNotebookInput(
                    value = daily.lunch,
                    onValueChange = { txt -> onUpdateState(updateDailySheet(state, dk) { it.copy(lunch = txt) }) },
                    placeholder = "☀️ Lunch",
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    accentMain = accentMain,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InlineNotebookInput(
                    value = daily.dinner,
                    onValueChange = { txt -> onUpdateState(updateDailySheet(state, dk) { it.copy(dinner = txt) }) },
                    placeholder = "🌙 Dinner",
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    accentMain = accentMain,
                    modifier = Modifier.weight(1f)
                )
                InlineNotebookInput(
                    value = daily.snack,
                    onValueChange = { txt -> onUpdateState(updateDailySheet(state, dk) { it.copy(snack = txt) }) },
                    placeholder = "🍓 Snacks",
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    accentMain = accentMain,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // 5. Gratitude & Brain Dump
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentMain.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("💛 Gratitude & Brain Dump", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accentMain)
            InlineNotebookInput(
                value = daily.gratitude,
                onValueChange = { txt -> onUpdateState(updateDailySheet(state, dk) { it.copy(gratitude = txt) }) },
                placeholder = "One thing I appreciate today...",
                inkPrimary = inkPrimary,
                inkMuted = inkMuted,
                accentMain = accentMain,
                singleLine = false,
                minLines = 2
            )
            InlineNotebookInput(
                value = daily.brainDump,
                onValueChange = { txt -> onUpdateState(updateDailySheet(state, dk) { it.copy(brainDump = txt) }) },
                placeholder = "Brain dump — thoughts, sensory notes, reminders...",
                inkPrimary = inkPrimary,
                inkMuted = inkMuted,
                accentMain = accentMain,
                singleLine = false,
                minLines = 3
            )
        }
    }
}

@Composable
internal fun PickyDailyCompactSpread(
    state: PickyPlannerState,
    monthTab: PickyMonthTab,
    selectedDay: Int,
    accentMain: Color,
    accentLight: Color,
    cardBg: Color,
    inkPrimary: Color,
    inkMuted: Color,
    onStepDay: (Int) -> Unit,
    onUpdateState: (PickyPlannerState) -> Unit,
    speak: (String) -> Unit
) {
    PickyDailyLeftSpread(
        state = state,
        monthTab = monthTab,
        selectedDay = selectedDay,
        accentMain = accentMain,
        cardBg = cardBg,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        onStepDay = onStepDay,
        onUpdateState = onUpdateState
    )
    PickyDailyRightSpread(
        state = state,
        monthTab = monthTab,
        selectedDay = selectedDay,
        accentMain = accentMain,
        accentLight = accentLight,
        cardBg = cardBg,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        onUpdateState = onUpdateState,
        speak = speak
    )
}
