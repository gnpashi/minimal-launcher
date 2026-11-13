package com.minimal.launcher.ui

import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Big light clock + date. Tap: clock / calendar. Long press the time: Minimal settings. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Clock(resumeTick: Int, onClockClick: () -> Unit, onDateClick: () -> Unit, onLongPress: () -> Unit) {
    val palette = LocalPalette.current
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

    Column(Modifier.padding(top = 40.dp, bottom = 8.dp)) {
        Text(
            text = time,
            color = palette.fg,
            style = TextStyle(
                fontFamily = LocalAppFont.current,
                fontWeight = FontWeight.Light,
                fontSize = 88.sp,
                lineHeight = 92.sp,
                letterSpacing = (-2).sp,
                // Fixed-width digits so the clock doesn't shift when a minute changes.
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier.combinedClickable(onClick = onClockClick, onLongClick = onLongPress),
        )
        Text(
            text = date,
            color = palette.secondary,
            fontSize = 16.sp,
            modifier = Modifier
                .padding(start = 4.dp)
                .clickable(onClick = onDateClick),
        )
    }
}
