package com.neuroos.app

import androidx.compose.ui.graphics.Color

expect fun currentTimeMillis(): Long

/** Returns (dayOfWeek 1..7, hourOfDay 0..23) in local device time. */
expect fun currentDayOfWeekAndHour(): Pair<Int, Int>

/** Pure Kotlin hex color parser supporting #RGB, #RRGGBB, and #AARRGGBB. */
fun colorFromHex(hex: String): Color {
    val clean = hex.trim().removePrefix("#")
    val expanded = when (clean.length) {
        3 -> "FF${clean[0]}${clean[0]}${clean[1]}${clean[1]}${clean[2]}${clean[2]}"
        6 -> "FF$clean"
        8 -> clean
        else -> return Color(0xFF00E5FF)
    }
    val argb = expanded.toLongOrNull(16) ?: return Color(0xFF00E5FF)
    return Color(argb)
}
