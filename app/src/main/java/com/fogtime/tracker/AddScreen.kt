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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AddScreen(onDone: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var idx by rememberSaveable { mutableIntStateOf(0) }
    val ok = name.isNotBlank()

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onDone() }
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Txt("‹", 22.sp, C.Muted)
            Spacer(Modifier.width(6.dp))
            Txt("Назад", 14.sp, C.Muted)
        }
        Spacer(Modifier.height(8.dp))
        Txt("Новое занятие", 28.sp, serif = true)

        Spacer(Modifier.height(28.dp))
        Txt("Название", 13.sp, C.Muted)
        Spacer(Modifier.height(8.dp))
        val fieldShape = RoundedCornerShape(16.dp)
        BasicTextField(
            value = name,
            onValueChange = { if (it.length <= 24) name = it },
            singleLine = true,
            textStyle = TextStyle(color = C.Text, fontSize = 16.sp),
            cursorBrush = SolidColor(C.Amber),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(fieldShape)
                .background(C.Surface)
                .border(1.dp, Color(0x1FFFF0DC), fieldShape)
                .padding(horizontal = 16.dp),
            decorationBox = { inner ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) Txt("Например, Чтение", 16.sp, Color(0xFF7D766C))
                    inner()
                }
            }
        )

        Spacer(Modifier.height(24.dp))
        Txt("Цвет", 13.sp, C.Muted)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (col in 0 until 5) {
                        val i = row * 5 + col
                        val c = Color(Palette[i])
                        val shape = RoundedCornerShape(16.dp)
                        Box(
                            Modifier
                                .weight(1f)
                                .height(52.dp)
                                .clip(shape)
                                .background(Color(0x08FFF8EB))
                                .border(1.dp, C.Line, shape)
                                .clickable { idx = i },
                            contentAlignment = Alignment.Center
                        ) {
                            if (i == idx) {
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .border(2.dp, c, CircleShape)
                                        .padding(5.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                )
                            } else {
                                Box(Modifier.size(22.dp).clip(CircleShape).background(c))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        Txt("Так будет на главном", 13.sp, C.Muted)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.width(170.dp)) {
            Tile(
                a = Act("preview", name.ifBlank { "Чтение" }, Palette[idx]),
                active = false,
                sub = "0 м",
                onClick = {},
                onLong = {},
            )
        }

        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (ok) Color(0xFFE9C99A) else Color(0x33E9C99A))
                .clickable(enabled = ok) {
                    Store.addActivity(name.trim(), Palette[idx])
                    onDone()
                },
            contentAlignment = Alignment.Center
        ) {
            Txt("Добавить", 16.sp, if (ok) Color(0xFF1A1511) else Color(0x991A1511), FontWeight.SemiBold)
        }
        Spacer(Modifier.height(20.dp))
    }
}
