package com.fogtime.tracker

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Цвета из макета «ночной туман». */
object C {
    val Bg = Color(0xFF0B0A09)
    val Text = Color(0xFFEDE6DA)
    val Muted = Color(0xFFA39C90)
    val Faint = Color(0xFF8E877C)
    val Amber = Color(0xFFF2B66B)
    val Warm = Color(0xFFFFF3E0)
    val Label = Color(0xFFE9C99A)
    val Surface = Color(0x0AFFF8EB)
    val Line = Color(0x14FFF0DC)
    val Dialog = Color(0xFF1E1A16)
}

/** 10 цветов для своих занятий. */
val Palette: List<Long> = listOf(
    0xFFE8C9A0, 0xFFF2B66B, 0xFFD97757, 0xFFC98BA0, 0xFF8E8AAE,
    0xFF8DA4C8, 0xFF7FB3B0, 0xFF8FB08A, 0xFFD9C36A, 0xFFB5AEA3,
)

/** Сигнал «приложение снова на экране» — чтобы перепроверить разрешения. */
object UiSignals {
    var resumes by mutableIntStateOf(0)
}

enum class Screen { Now, Day, Stats, Add }

@Composable
fun App() {
    var screen by rememberSaveable { mutableStateOf(Screen.Now) }
    BackHandler(enabled = screen != Screen.Now) { screen = Screen.Now }

    Box(
        Modifier
            .fillMaxSize()
            .background(C.Bg)
            .fog(0.14f, 0.45f)
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (screen) {
                    Screen.Now -> NowScreen(onAdd = { screen = Screen.Add })
                    Screen.Day -> DayScreen()
                    Screen.Stats -> StatsScreen()
                    Screen.Add -> AddScreen(onDone = { screen = Screen.Now })
                }
            }
            if (screen != Screen.Add) BottomNav(screen) { screen = it }
        }
    }
}

@Composable
fun BottomNav(current: Screen, onPick: (Screen) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .drawBehind {
                drawLine(Color(0x0FFFF0DC), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            },
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(Screen.Now to "Сейчас", Screen.Day to "День", Screen.Stats to "Статистика").forEach { (s, label) ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onPick(s) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Txt(label, 13.sp, if (s == current) C.Amber else C.Muted)
            }
        }
    }
}

/** Тёплый туман сверху, как огни на фото. */
fun Modifier.fog(alpha: Float, scaleY: Float = 0.5f): Modifier = drawBehind {
    val r = size.width * 0.8f
    val c = Offset(size.width / 2f, 0f)
    scale(scaleX = 1f, scaleY = scaleY, pivot = c) {
        drawCircle(
            brush = Brush.radialGradient(listOf(C.Amber.copy(alpha = alpha), Color.Transparent), center = c, radius = r),
            radius = r,
            center = c
        )
    }
}

@Composable
fun Txt(
    text: String,
    size: TextUnit = 15.sp,
    color: Color = C.Text,
    weight: FontWeight = FontWeight.Normal,
    serif: Boolean = false,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    style: TextStyle = TextStyle.Default,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size,
        fontWeight = weight,
        fontFamily = if (serif) FontFamily.Serif else FontFamily.Default,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = style,
    )
}

@Composable
fun Dot(color: Color, size: Dp = 10.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** Точка, которая мягко «дышит», пока занятие идёт. */
@Composable
fun PulseDot(color: Color, size: Dp = 10.dp) {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(
        initialValue = 1f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "alpha"
    )
    Box(
        Modifier
            .size(size)
            .graphicsLayer { alpha = a }
            .clip(CircleShape)
            .background(color)
    )
}

/** Текущее время, обновляется раз в секунду. */
@Composable
fun rememberNow(): Long {
    val s = produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000L - System.currentTimeMillis() % 1000L)
        }
    }
    return s.value
}
