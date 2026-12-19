package com.fogtime.tracker

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process

/** Сколько телефон был в руках: сумма времени, когда какое-то приложение было на экране. */
object PhoneUsage {

    fun hasAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun foregroundTime(ctx: Context, from: Long, to: Long): Long {
        if (to <= from) return 0L
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = usm.queryEvents(from, to) ?: return 0L
        val e = UsageEvents.Event()
        var curPkg: String? = null
        var curStart = 0L
        var total = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                1 -> { // приложение вышло на экран
                    if (curPkg != null) total += e.timeStamp - curStart
                    curPkg = e.packageName
                    curStart = e.timeStamp
                }
                2 -> { // приложение ушло с экрана
                    if (curPkg == e.packageName) {
                        total += e.timeStamp - curStart
                        curPkg = null
                    }
                }
                16 -> { // экран погас
                    if (curPkg != null) {
                        total += e.timeStamp - curStart
                        curPkg = null
                    }
                }
            }
        }
        if (curPkg != null) total += to - curStart
        return total
    }
}
