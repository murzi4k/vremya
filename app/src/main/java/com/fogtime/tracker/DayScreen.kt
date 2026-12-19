package com.fogtime.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

private val HOUR_DP = 56.dp
private const val GAP_MIN_MS = 5 * 60_000L

@Composable
fun DayScreen() {
    val now = rememberNow()
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val from = startOfDay(now, offset)
    val to = startOfDay(now, offset + 1)
    val isToday = offset == 0

    val list = Store.sessions
        .filter { Store.act(it.actId) != null && overlap(it, from, to, now) > 0 }
        .sortedBy { it.start }

    // промежутки «не отмечено» между отрезками
    val gaps = mutableListOf<Pair<Long, Long>>()
    for (i in 1 until list.size) {
        val prevEnd = min(list[i - 1].end ?: now, to)
        val nextStart = max(list[i].start, from)
        if (nextStart - prevEnd >= GAP_MIN_MS) gaps.add(prevEnd to nextStart)
    }
    val tracked = list.sumOf { overlap(it, from, to, now) }
    val untracked = gaps.sumOf { it.second - it.first }

    // какие часы показывать на шкале
    val firstHour = if (list.isEmpty()) 8 else ((max(list.first().start, from) - from) / HOUR).toInt()
    val lastMoment = when {
        isToday -> now
        list.isEmpty() -> from + 20 * HOUR
        else -> min(list.last().end ?: now, to)
    }
    val lastHour = (((lastMoment - from) + HOUR - 1) / HOUR).toInt().coerceIn(firstHour + 1, 24)
    val base = from + firstHour * HOUR
    fun y(t: Long): Dp = HOUR_DP * ((t - base).toFloat() / HOUR)

    val title = when (offset) {
        0 -> "Сегодня"
        -1 -> "Вчера"
        else -> formatDate(from, "d MMMM")
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Arrow("‹") { offset -= 1 }
                Txt(title, 24.sp, serif = true)
                if (!isToday) Arrow("›") { offset += 1 }
            }
            Txt("${formatDur(tracked)} отмечено", 13.sp, C.Muted)
        }
        Txt(
            if (untracked > 0) "Не отмечено: ${formatDur(untracked)}" else " ",
            13.sp, C.Muted,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
        )
        Spacer(Modifier.height(20.dp))

        if (list.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
                Txt("В этот день ничего не отмечено", 14.sp, C.Muted)
            }
            return@Column
        }

        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(HOUR_DP * (lastHour - firstHour) + 24.dp)) {
                for (h in firstHour..lastHour) {
                    val yy = y(from + h * HOUR)
                    Txt("$h:00", 12.sp, C.Faint, modifier = Modifier.offset(y = yy - 7.dp))
                    Box(
                        Modifier
                            .offset(y = yy)
                            .padding(start = 48.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color(0x0FFFF0DC))
                    )
                }

                for (s in list) {
                    val a = Store.act(s.actId) ?: continue
                    val st = max(s.start, from)
                    val en = min(s.end ?: now, to)
                    val h = (y(en) - y(st) - 2.dp).coerceAtLeast(20.dp)
                    val running = s.end == null
                    val label = if (running) "с ${hm(s.start)} · идёт"
                    else "${hm(st)}–${hm(en)} · ${formatDur(en - st)}"
                    Block(a, y(st) + 1.dp, h, label, running)
                }

                for ((gs, ge) in gaps) {
                    val h = y(ge) - y(gs) - 2.dp
                    if (h >= 14.dp) GapBlock(y(gs) + 1.dp, h, "не отмечено · ${formatDur(ge - gs)}")
                }

                if (isToday) {
                    val yy = y(now)
                    Txt(hm(now), 12.sp, C.Amber, modifier = Modifier.offset(y = yy - 7.dp))
                    Box(
                        Modifier
                            .offset(y = yy)
                            .padding(start = 48.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(C.Amber)
                    )
                }
            }
        }
    }
}

@Composable
private fun Arrow(sign: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Txt(sign, 22.sp, C.Muted)
    }
}

@Composable
private fun Block(a: Act, top: Dp, height: Dp, label: String, running: Boolean) {
    val shape = RoundedCornerShape(10.dp)
    val color = Color(a.color)
    var m = Modifier
        .offset(y = top)
        .padding(start = 56.dp)
        .fillMaxWidth()
        .height(height)
        .clip(shape)
    m = if (running) {
        m.background(Brush.verticalGradient(listOf(C.Amber.copy(alpha = 0.18f), C.Amber.copy(alpha = 0.06f))))
            .border(1.dp, C.Amber.copy(alpha = 0.38f), shape)
    } else {
        m.background(color.copy(alpha = 0.16f))
    }

    if (height >= 60.dp) {
        Row(m.padding(12.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(top = 5.dp)) { Dot(color, 8.dp) }
            Spacer(Modifier.width(8.dp))
            Column {
                Txt(a.name, 13.sp, if (running) C.Warm else C.Text, FontWeight.Medium, maxLines = 1)
                Txt(label, 13.sp, if (running) C.Label else C.Muted, maxLines = 1)
            }
        }
    } else {
        Row(m.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Dot(color, 8.dp)
            Spacer(Modifier.width(8.dp))
            Txt(a.name, if (height < 28.dp) 11.sp else 13.sp, C.Text, FontWeight.Medium, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            Txt(label, if (height < 28.dp) 11.sp else 13.sp, C.Muted, maxLines = 1)
        }
    }
}

@Composable
private fun GapBlock(top: Dp, height: Dp, label: String) {
    Box(
        Modifier
            .offset(y = top)
            .padding(start = 56.dp)
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                drawRoundRect(
                    color = Color(0x38FFF0DC),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                )
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Txt(label, 11.sp, C.Muted, maxLines = 1)
    }
}
