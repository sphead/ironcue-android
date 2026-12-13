package com.repwise.app.ui

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** The Train tab's icon (tab bar option A): a lifter with a barbell overhead. Our own drawing. */
val LifterIcon: ImageVector by lazy {
    ImageVector.Builder("Lifter", 24.dp, 24.dp, 24f, 24f).apply {
        val ink = SolidColor(androidx.compose.ui.graphics.Color.Black)
        // bar and plates
        path(stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round) { moveTo(3.5f, 4f); lineTo(20.5f, 4f) }
        path(fill = ink) { moveTo(2f, 1.8f); lineTo(4.2f, 1.8f); lineTo(4.2f, 6.2f); lineTo(2f, 6.2f); close() }
        path(fill = ink) { moveTo(19.8f, 1.8f); lineTo(22f, 1.8f); lineTo(22f, 6.2f); lineTo(19.8f, 6.2f); close() }
        // head
        path(fill = ink) {
            moveTo(12f, 6.6f); arcToRelative(1.9f, 1.9f, 0f, true, true, 0f, 3.8f); arcToRelative(1.9f, 1.9f, 0f, true, true, 0f, -3.8f); close()
        }
        // arms up to the bar, body, legs
        path(stroke = ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(7f, 4.6f); lineTo(9.2f, 11.4f); lineTo(14.8f, 11.4f); lineTo(17f, 4.6f)
            moveTo(12f, 11.4f); lineTo(12f, 16f)
            moveTo(8.8f, 22f); lineTo(10.2f, 16f); lineTo(13.8f, 16f); lineTo(15.2f, 22f)
        }
    }.build()
}
