package com.minimal.launcher.ui

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Big clock + date. Tap the time for the clock app, the date for the calendar. */
@Composable
fun Clock(resumeTick: Int, onClockClick: () -> Unit, onDateClick: () -> Unit) {
    val context = LocalContext.current
    val now by produceState(LocalDateTime.now(), resumeTick) {
        while (true) {
            value = LocalDateTime.now()
            delay(60_000 - System.currentTimeMillis() % 60_000)
        }
    }
    val locale = Locale.getDefault()
    val time = now.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", locale))
    val date = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))

    Column(Modifier.padding(top = 32.dp, bottom = 8.dp)) {
        Text(
            text = time,
            color = Color.White,
            fontSize = 84.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier.clickable(onClick = onClockClick),
        )
        Text(text = date, color = Dim, fontSize = 18.sp, modifier = Modifier.clickable(onClick = onDateClick))
    }
}
