package com.neuroos.app

import java.util.Calendar

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun currentDayOfWeekAndHour(): Pair<Int, Int> {
    val calendar = Calendar.getInstance()
    return calendar[Calendar.DAY_OF_WEEK] to calendar[Calendar.HOUR_OF_DAY]
}
