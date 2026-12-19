package com.fogtime.tracker

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

val RU: Locale = Locale("ru")

const val HOUR = 3_600_000L
const val DAY = 24 * HOUR

fun startOfDay(t: Long, addDays: Int = 0): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = t
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    c.add(Calendar.DAY_OF_YEAR, addDays)
    return c.timeInMillis
}

fun startOfWeek(t: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = startOfDay(t)
    c.firstDayOfWeek = Calendar.MONDAY
    c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
    if (c.timeInMillis > t) c.add(Calendar.DAY_OF_YEAR, -7)
    return c.timeInMillis
}

fun startOfMonth(t: Long, addMonths: Int = 0): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = startOfDay(t)
    c.set(Calendar.DAY_OF_MONTH, 1)
    c.add(Calendar.MONTH, addMonths)
    return c.timeInMillis
}

/** Сколько миллисекунд отрезок лежит внутри [from, to). Идущий отрезок считается до now. */
fun overlap(s: Session, from: Long, to: Long, now: Long): Long =
    max(0L, min(s.end ?: now, to) - max(s.start, from))

/** «50 м», «3 ч», «1 ч 06 м», «38 ч 40 м» */
fun formatDur(ms: Long): String {
    val m = ms / 60_000
    val h = m / 60
    val r = m % 60
    return when {
        h == 0L -> "$r м"
        r == 0L -> "$h ч"
        else -> "$h ч " + (if (r < 10) "0$r" else "$r") + " м"
    }
}

/** «01:24:08» — большой таймер */
fun formatClock(ms: Long): String {
    val t = max(0L, ms / 1000)
    return String.format(Locale.US, "%02d:%02d:%02d", t / 3600, (t % 3600) / 60, t % 60)
}

/** «1:24:07» или «24:07» — плашка у камеры */
fun formatShort(ms: Long): String {
    val t = max(0L, ms / 1000)
    val h = t / 3600
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, (t % 3600) / 60, t % 60)
    else String.format(Locale.US, "%d:%02d", (t % 3600) / 60, t % 60)
}

/** «16:36» */
fun hm(t: Long): String = SimpleDateFormat("H:mm", RU).format(Date(t))

fun formatDate(t: Long, pattern: String): String = SimpleDateFormat(pattern, RU).format(Date(t))
