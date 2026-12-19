package com.fogtime.tracker

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NowScreen(onAdd: () -> Unit) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val running = Store.running()
    val runningAct = running?.let { Store.act(it.actId) }
    val dayStart = startOfDay(now)
    var toDelete by remember { mutableStateOf<Act?>(null) }
    val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = full) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                val title = formatDate(now, "EEEE, d MMM").replace(".", "").replaceFirstChar { it.uppercase() }
                Txt(title, 24.sp, serif = true)
                Txt("сегодня ${formatDur(Store.trackedBetween(dayStart, dayStart + DAY, now))}", 13.sp, C.Muted)
            }
        }
        item(span = full) { OverlayHint() }
        item(span = full) {
            Box(Modifier.padding(bottom = 18.dp)) {
                if (running != null && runningAct != null) {
                    RunningCard(runningAct, running, now) { Store.stop(ctx) }
                } else {
                    IdleCard()
                }
            }
        }
        items(Store.activities, key = { it.id }) { a ->
            Tile(
                a = a,
                active = running?.actId == a.id,
                sub = formatDur(Store.totalFor(a.id, dayStart, dayStart + DAY, now)),
                onClick = { Store.toggle(ctx, a.id) },
                onLong = { toDelete = a },
            )
        }
        item(span = full) { AddButton(onAdd) }
    }

    toDelete?.let { a ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = C.Dialog,
            title = { Text("Удалить «${a.name}»?", color = C.Text) },
            text = { Text("Вся записанная история этого занятия тоже удалится.", color = C.Muted) },
            confirmButton = {
                TextButton(onClick = { Store.deleteActivity(ctx, a.id); toDelete = null }) {
                    Text("Удалить", color = C.Amber)
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("Отмена", color = C.Muted) }
            },
        )
    }
}

@Composable
private fun RunningCard(a: Act, s: Session, now: Long, onStop: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .height(212.dp)
            .clip(shape)
            .background(Color(0x08FFF8EB))
            .fog(0.18f, 0.8f)
            .border(1.dp, C.Amber.copy(alpha = 0.24f), shape)
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PulseDot(Color(a.color))
            Spacer(Modifier.width(10.dp))
            Txt(a.name, 15.sp)
        }
        Txt(
            formatClock(now - s.start), 56.sp, C.Warm, FontWeight.Light,
            maxLines = 1,
            style = TextStyle(
                shadow = Shadow(C.Amber.copy(alpha = 0.25f), blurRadius = 44f),
                fontFeatureSettings = "tnum",
                letterSpacing = (-1).sp
            )
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Txt("с ${hm(s.start)}", 13.sp, C.Muted)
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0x0FFFF8EB))
                    .border(1.dp, Color(0x29FFF0DC), CircleShape)
                    .clickable(onClickLabel = "Остановить") { onStop() },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(C.Text))
            }
        }
    }
}

@Composable
private fun IdleCard() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(212.dp)
            .drawBehind {
                drawRoundRect(
                    color = Color(0x2EFFF0DC),
                    cornerRadius = CornerRadius(28.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt("Ничего не запущено", 24.sp, serif = true)
            Spacer(Modifier.height(8.dp))
            Txt("Нажми на занятие ниже", 14.sp, C.Muted)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Tile(a: Act, active: Boolean, sub: String, onClick: () -> Unit, onLong: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(shape)
            .background(if (active) C.Amber.copy(alpha = 0.08f) else C.Surface)
            .border(1.dp, if (active) C.Amber.copy(alpha = 0.40f) else C.Line, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (active) PulseDot(Color(a.color)) else Dot(Color(a.color))
        Spacer(Modifier.width(12.dp))
        Column {
            Txt(a.name, 15.sp, if (active) C.Warm else C.Text, FontWeight.Medium, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Txt(if (active) "идёт" else sub, 12.sp, if (active) C.Label else C.Muted, maxLines = 1)
        }
    }
}

@Composable
private fun AddButton(onAdd: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .drawBehind {
                drawRoundRect(
                    color = Color(0x29FFF0DC),
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
                )
            }
            .clickable { onAdd() },
        contentAlignment = Alignment.Center
    ) {
        Txt("+  Добавить занятие", 14.sp, C.Muted)
    }
}

/** Ненавязчивая строка: попросить разрешение на плашку у камеры. Пропадает, когда разрешено. */
@Composable
private fun OverlayHint() {
    val ctx = LocalContext.current
    val tick = UiSignals.resumes
    val allowed = remember(tick) { Settings.canDrawOverlays(ctx) }
    if (allowed) return
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(C.Surface)
            .clickable {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                )
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Txt("Включить плашку у камеры", 13.sp, C.Label)
        Txt("›", 16.sp, C.Label)
    }
}
