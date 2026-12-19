package com.fogtime.tracker

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min

enum class Period(val label: String, val word: String) {
    Day("День", "за сегодня"),
    Week("Неделя", "за неделю"),
    Month("Месяц", "за месяц"),
}

private class Col(val label: String, val value: Long, val today: Boolean, val future: Boolean)

@Composable
fun StatsScreen() {
    val now = rememberNow()
    var period by rememberSaveable { mutableStateOf(Period.Week) }

    val from = when (period) {
        Period.Day -> startOfDay(now)
        Period.Week -> startOfWeek(now)
        Period.Month -> startOfMonth(now)
    }
    val to = when (period) {
        Period.Day -> startOfDay(now, 1)
        Period.Week -> startOfDay(from, 7)
        Period.Month -> startOfMonth(now, 1)
    }

    val total = Store.trackedBetween(from, to, now)
    val per = Store.activities
        .map { it to Store.totalFor(it.id, from, to, now) }
        .filter { it.second >= 60_000L }
        .sortedByDescending { it.second }
    val maxPer = max(per.firstOrNull()?.second ?: 1L, 1L)

    val today = startOfDay(now)
    val cols: List<Col> = when (period) {
        Period.Day -> emptyList()
        Period.Week -> {
            val names = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
            (0 until 7).map { i ->
                val d = startOfDay(from, i)
                Col(names[i], Store.trackedBetween(d, startOfDay(d, 1), now), d == today, d > today)
            }
        }
        Period.Month -> {
            val c = Calendar.getInstance().apply { timeInMillis = from }
            val days = c.getActualMaximum(Calendar.DAY_OF_MONTH)
            (0 until days).map { i ->
                val d = startOfDay(from, i)
                val n = i + 1
                val label = if (n == 1 || n % 5 == 0) "$n" else ""
                Col(label, Store.trackedBetween(d, startOfDay(d, 1), now), d == today, d > today)
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        Txt("Статистика", 24.sp, serif = true)
        Spacer(Modifier.height(16.dp))
        Segmented(period) { period = it }

        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Txt(formatDur(total), 40.sp, C.Warm, serif = true)
            Spacer(Modifier.width(10.dp))
            Txt(period.word, 13.sp, C.Muted, modifier = Modifier.padding(bottom = 9.dp))
        }

        if (cols.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            ColumnsChart(cols, if (period == Period.Week) 10 else 3)
        }

        Spacer(Modifier.height(22.dp))
        if (per.isEmpty()) {
            Txt("Пока ничего не отмечено", 14.sp, C.Muted)
        }
        per.forEach { (a, ms) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Txt(a.name, 14.sp, maxLines = 1)
                Txt(formatDur(ms), 14.sp, C.Muted, style = TextStyle(fontFeatureSettings = "tnum"))
            }
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x0FFFF0DC))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(min(1f, ms.toFloat() / maxPer))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(a.color))
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(12.dp))
        PhoneRow(from, to)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Segmented(current: Period, onPick: (Period) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x0DFFF8EB))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Period.values().forEach { p ->
            val active = p == current
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) C.Amber.copy(alpha = 0.12f) else Color.Transparent)
                    .clickable { onPick(p) },
                contentAlignment = Alignment.Center
            ) {
                Txt(p.label, 13.sp, if (active) C.Warm else C.Muted, if (active) FontWeight.Medium else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun ColumnsChart(cols: List<Col>, gapDp: Int) {
    val maxV = max(cols.maxOf { it.value }, HOUR)
    Row(
        Modifier.fillMaxWidth().height(132.dp),
        horizontalArrangement = Arrangement.spacedBy(gapDp.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        cols.forEach { c ->
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val h = if (c.future || c.value == 0L) 4.dp else (112.dp * (c.value.toFloat() / maxV)).coerceAtLeast(6.dp)
                val color = when {
                    c.future || c.value == 0L -> Color(0x1AFFF0DC)
                    c.today -> Color(0xFFE9B56F)
                    else -> C.Amber.copy(alpha = 0.30f)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(h)
                        .clip(RoundedCornerShape(if (gapDp > 5) 8.dp else 3.dp))
                        .background(color)
                )
                Spacer(Modifier.height(6.dp))
                Txt(
                    c.label, 11.sp, if (c.today) C.Amber else C.Faint,
                    maxLines = 1,
                    style = TextStyle(textAlign = TextAlign.Center)
                )
            }
        }
    }
}

/** «В телефоне» — считается само, если дано разрешение на статистику использования. */
@Composable
private fun PhoneRow(from: Long, to: Long) {
    val ctx = LocalContext.current
    val tick = UiSignals.resumes
    val granted by produceState(false, tick) { value = PhoneUsage.hasAccess(ctx) }
    val ms by produceState(0L, tick, from, to, granted) {
        value = if (granted) {
            withContext(Dispatchers.IO) {
                PhoneUsage.foregroundTime(ctx, from, min(to, System.currentTimeMillis()))
            }
        } else 0L
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(C.Surface)
            .clickable(enabled = !granted) {
                ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Txt("В телефоне", 14.sp)
            Spacer(Modifier.height(3.dp))
            Txt(if (granted) "считается само" else "нажми, чтобы разрешить подсчёт", 12.sp, C.Muted)
        }
        if (granted) Txt(formatDur(ms), 14.sp, C.Muted)
    }
}
