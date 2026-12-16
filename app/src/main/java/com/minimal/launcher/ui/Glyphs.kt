package com.minimal.launcher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.minimal.launcher.results.Glyph

/** 24×24 line icons, 1.5 stroke, round caps (Feather-style shapes). Tinted by the caller. */
private fun icon(vararg paths: String): ImageVector =
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        paths.forEach {
            addPath(
                pathData = addPathNodes(it),
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

private val vectors: Map<Glyph, ImageVector> by lazy {
    mapOf(
        Glyph.CALL to icon(
            "M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z"
        ),
        Glyph.CHAT to icon(
            "M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"
        ),
        Glyph.SMS to icon("M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z", "M22 6l-10 7L2 6"),
        Glyph.SEARCH to icon(circle(11f, 11f, 7f), "M16.5 16.5L21 21"),
        Glyph.NAVIGATE to icon("M3 11l19-9-9 19-2-8-8-2z"),
        Glyph.ALARM to icon(circle(12f, 13f, 8f), "M12 9v4l2 2", "M5 3L2 6", "M22 6l-3-3"),
        Glyph.TIMER to icon(circle(12f, 12f, 10f), "M12 6v6l4 2"),
        Glyph.LINK to icon(
            circle(12f, 12f, 10f),
            "M2 12h20",
            "M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z",
        ),
        Glyph.SCREEN to icon("M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z", "M14 2v6h6", "M16 13H8", "M16 17H8"),
        Glyph.BELL to icon("M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9", "M13.73 21a2 2 0 0 1-3.46 0"),
        Glyph.ACCESS to icon(circle(12f, 4.5f, 1.5f), "M5 8l7 1 7-1", "M12 9v5", "M9 21l3-7 3 7"),
        Glyph.CONTACTS to icon("M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2", circle(12f, 7f, 4f)),
        Glyph.CHECK to icon("M20 6L9 17l-5-5"),
        Glyph.ALERT to icon(circle(12f, 12f, 10f), "M12 8v4", "M12 16h.01"),
        Glyph.UP to icon("M12 19V5", "M5 12l7-7 7 7"),
        Glyph.DOWN to icon("M12 5v14", "M19 12l-7 7-7-7"),
        Glyph.CLOSE to icon("M18 6L6 18", "M6 6l12 12"),
        Glyph.PLUS to icon("M12 5v14", "M5 12h14"),
        Glyph.PIN to icon("M9 3h6", "M10 3v6l-3 4v1h10v-1l-3-4V3", "M12 14v7"),
        Glyph.RESTORE to icon("M3 12a9 9 0 1 0 3-6.7", "M3 3v6h6"),
        Glyph.SETTINGS to icon("M4 21v-7", "M4 10V3", "M12 21v-9", "M12 8V3", "M20 21v-5", "M20 12V3", "M1 14h6", "M9 8h6", "M17 16h6"),
    )
}

val Glyph.vector: ImageVector get() = vectors.getValue(this)
