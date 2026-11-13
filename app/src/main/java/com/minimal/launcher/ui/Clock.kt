package com.minimal.launcher.ui

import android.app.AlarmManager
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Big clock + date + next alarm. Tap the time for the clock app, the date for the calendar. */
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
    val nextAlarm = remember(now) {
        context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime?.let { millis ->
            val at = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
            val pattern = if (at.toLocalDate() == LocalDate.now()) "HH:mm" else "EEE HH:mm"
            at.format(DateTimeFormatter.ofPattern(pattern, locale))
        }
    }

    Column(Modifier.padding(top = 32.dp, bottom = 8.dp)) {
        Text(
            text = time,
            color = Color.White,
            fontSize = 84.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier.clickable(onClick = onClockClick),
        )
        Row {
            Text(text = date, color = Dim, fontSize = 18.sp, modifier = Modifier.clickable(onClick = onDateClick))
            nextAlarm?.let {
                Text(
                    text = "⏰ $it",
                    color = Dim,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(start = 12.dp).clickable(onClick = onClockClick),
                )
            }
        }
    }
}
