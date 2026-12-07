package com.neuroos.app

import kotlin.js.Date

actual fun currentTimeMillis(): Long = Date.now().toLong()

actual fun currentDayOfWeekAndHour(): Pair<Int, Int> {
    val now = Date()
    return (now.getDay() + 1) to now.getHours()
}
