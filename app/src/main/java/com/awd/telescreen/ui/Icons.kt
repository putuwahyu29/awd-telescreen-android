package com.awd.telescreen.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

enum class IconKind {
    HOME, SEARCH, SETTINGS, STAR, BOOKMARK, HISTORY, DOWNLOAD, PLAY, PAUSE,
    NEXT, PREV, BACK, CLOSE, CHECK, LOCK, UNLOCK, HEART, EYE_OFF, SHARE,
    LINK, EXTERNAL, TRASH, REFRESH, LIST, MOON, PIP, CC, SPEED, ASPECT,
    MORE, PHOTO, AUDIO, USER, GLOBE, STORAGE, LOGOUT, PLUS, FULLSCREEN,
    QUEUE, SHIELD, SORT, FILTER, SEND, CLOCK, TV, PHONE, CHANNEL, GROUP,
    SAVED, VIDEO, PROXY, STATS, QR, INFO, SUN
}

/** Ikon vektor sederhana yang digambar sendiri (tanpa dependensi ikon besar). */
@Composable
fun AppIcon(
    kind: IconKind,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        val stroke = Stroke(width = 1.9f * s, cap = StrokeCap.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, p(x1, y1), p(x2, y2), strokeWidth = 1.9f * s, cap = StrokeCap.Round)
        fun circle(cx: Float, cy: Float, r: Float, fill: Boolean = false) {
            if (fill) drawCircle(tint, r * s, p(cx, cy))
            else drawCircle(tint, r * s, p(cx, cy), style = stroke)
        }
        fun path(fill: Boolean = false, block: Path.() -> Unit) {
            val path = Path().apply(block)
            if (fill) drawPath(path, tint) else drawPath(path, tint, style = stroke)
        }
        fun poly(vararg points: Pair<Float, Float>, fill: Boolean = true) {
            path(fill) {
                moveTo(points[0].first * s, points[0].second * s)
                for (i in 1 until points.size) lineTo(points[i].first * s, points[i].second * s)
                close()
            }
        }
        fun rect(x: Float, y: Float, w: Float, h: Float, fill: Boolean = false, r: Float = 2f) {
            if (fill) drawRoundRect(tint, p(x, y), Size(w * s, h * s), CornerRadius(r * s, r * s))
            else drawRoundRect(
                tint, p(x, y), Size(w * s, h * s), CornerRadius(r * s, r * s), style = stroke
            )
        }

        when (kind) {
            IconKind.HOME -> {
                poly(12f to 3f, 21f to 11f, 18.5f to 11f, 18.5f to 21f, 14.5f to 21f,
                    14.5f to 15f, 9.5f to 15f, 9.5f to 21f, 5.5f to 21f, 5.5f to 11f, 3f to 11f)
            }
            IconKind.SEARCH -> {
                circle(10.5f, 10.5f, 6.5f)
                line(15.5f, 15.5f, 21f, 21f)
            }
            IconKind.SETTINGS -> {
                circle(12f, 12f, 3.2f)
                for (i in 0 until 8) {
                    val a = i * Math.PI / 4
                    line(
                        12f + (cos(a) * 6.2).toFloat(), 12f + (sin(a) * 6.2).toFloat(),
                        12f + (cos(a) * 9).toFloat(), 12f + (sin(a) * 9).toFloat()
                    )
                }
            }
            IconKind.STAR -> poly(
                12f to 3f, 14.7f to 9.2f, 21.5f to 9.8f, 16.4f to 14.2f, 18f to 20.8f,
                12f to 17.2f, 6f to 20.8f, 7.6f to 14.2f, 2.5f to 9.8f, 9.3f to 9.2f
            )
            IconKind.BOOKMARK -> poly(6f to 3f, 18f to 3f, 18f to 21f, 12f to 16f, 6f to 21f)
            IconKind.HISTORY, IconKind.CLOCK -> {
                circle(12f, 12f, 9f)
                line(12f, 7f, 12f, 12f); line(12f, 12f, 16f, 14f)
            }
            IconKind.DOWNLOAD -> {
                line(12f, 3f, 12f, 15f); poly(6.5f to 10.5f, 17.5f to 10.5f, 12f to 17f)
                line(4f, 20f, 20f, 20f)
            }
            IconKind.PLAY -> poly(7f to 4.5f, 20f to 12f, 7f to 19.5f)
            IconKind.PAUSE -> { rect(6f, 4.5f, 4f, 15f, fill = true, r = 1f)
                rect(14f, 4.5f, 4f, 15f, fill = true, r = 1f) }
            IconKind.NEXT -> {
                poly(5f to 5f, 15f to 12f, 5f to 19f); rect(16.5f, 5f, 3f, 14f, fill = true, r = 1f)
            }
            IconKind.PREV -> {
                poly(19f to 5f, 9f to 12f, 19f to 19f); rect(4.5f, 5f, 3f, 14f, fill = true, r = 1f)
            }
            IconKind.BACK -> { line(20f, 12f, 5f, 12f); poly(11f to 5f, 4f to 12f, 11f to 19f) }
            IconKind.CLOSE -> { line(5f, 5f, 19f, 19f); line(19f, 5f, 5f, 19f) }
            IconKind.CHECK -> { line(4f, 12.5f, 9.5f, 18f); line(9.5f, 18f, 20f, 6f) }
            IconKind.LOCK, IconKind.UNLOCK -> {
                rect(5f, 10.5f, 14f, 10f, fill = true, r = 2f)
                if (kind == IconKind.LOCK) {
                    path { moveTo(8f * s, 10.5f * s); lineTo(8f * s, 7.5f * s)
                        arcTo(androidx.compose.ui.geometry.Rect(8f * s, 3.5f * s, 16f * s, 11.5f * s),
                            180f, 180f, false); lineTo(16f * s, 10.5f * s) }
                } else {
                    path { moveTo(8f * s, 10.5f * s); lineTo(8f * s, 7.5f * s)
                        arcTo(androidx.compose.ui.geometry.Rect(8f * s, 3.5f * s, 16f * s, 11.5f * s),
                            180f, 140f, false) }
                }
                circle(12f, 15.5f, 1.6f, fill = true)
            }
            IconKind.HEART -> path(fill = true) {
                moveTo(12f * s, 20.5f * s)
                cubicTo(4f * s, 15f * s, 2.5f * s, 10f * s, 5.5f * s, 6.5f * s)
                cubicTo(8f * s, 3.8f * s, 11.5f * s, 5f * s, 12f * s, 7.5f * s)
                cubicTo(12.5f * s, 5f * s, 16f * s, 3.8f * s, 18.5f * s, 6.5f * s)
                cubicTo(21.5f * s, 10f * s, 20f * s, 15f * s, 12f * s, 20.5f * s)
                close()
            }
            IconKind.EYE_OFF -> {
                path { moveTo(3f * s, 12f * s)
                    cubicTo(6f * s, 6f * s, 18f * s, 6f * s, 21f * s, 12f * s)
                    cubicTo(18f * s, 18f * s, 6f * s, 18f * s, 3f * s, 12f * s); close() }
                circle(12f, 12f, 3f)
                line(4f, 20f, 20f, 4f)
            }
            IconKind.SHARE -> {
                circle(6f, 12f, 2.6f, fill = true); circle(17.5f, 5.5f, 2.6f, fill = true)
                circle(17.5f, 18.5f, 2.6f, fill = true)
                line(8.3f, 10.8f, 15.2f, 6.7f); line(8.3f, 13.2f, 15.2f, 17.3f)
            }
            IconKind.LINK -> {
                path { moveTo(10f * s, 14f * s); lineTo(14f * s, 10f * s) }
                path { moveTo(11f * s, 6f * s); lineTo(13.5f * s, 3.5f * s)
                    arcTo(androidx.compose.ui.geometry.Rect(11f * s, 3f * s, 21f * s, 13f * s),
                        -135f, 180f, false); lineTo(18f * s, 13f * s) }
                path { moveTo(13f * s, 18f * s); lineTo(10.5f * s, 20.5f * s)
                    arcTo(androidx.compose.ui.geometry.Rect(3f * s, 11f * s, 13f * s, 21f * s),
                        45f, 180f, false); lineTo(6f * s, 11f * s) }
            }
            IconKind.EXTERNAL -> {
                rect(4f, 6f, 13f, 14f)
                line(13f, 4f, 20f, 4f); line(20f, 4f, 20f, 11f); line(20f, 4f, 11f, 13f)
            }
            IconKind.TRASH -> {
                line(4f, 6f, 20f, 6f); line(9f, 6f, 9.5f, 3.5f); line(15f, 6f, 14.5f, 3.5f)
                path { moveTo(6f * s, 6f * s); lineTo(7f * s, 20f * s); lineTo(17f * s, 20f * s)
                    lineTo(18f * s, 6f * s) }
                line(10f, 10f, 10.3f, 16f); line(14f, 10f, 13.7f, 16f)
            }
            IconKind.REFRESH -> {
                path { arcTo(androidx.compose.ui.geometry.Rect(4f * s, 4f * s, 20f * s, 20f * s),
                    -60f, 300f, false) }
                poly(19.5f to 2.5f, 20.5f to 8.5f, 14.8f to 6.8f)
            }
            IconKind.LIST, IconKind.QUEUE -> {
                line(8.5f, 6f, 20f, 6f); line(8.5f, 12f, 20f, 12f); line(8.5f, 18f, 20f, 18f)
                circle(4.5f, 6f, 1.4f, fill = true); circle(4.5f, 12f, 1.4f, fill = true)
                circle(4.5f, 18f, 1.4f, fill = true)
            }
            IconKind.MOON -> path(fill = true) {
                moveTo(20f * s, 15.5f * s)
                arcTo(androidx.compose.ui.geometry.Rect(3f * s, 3f * s, 21f * s, 21f * s),
                    55f, 250f, false)
                arcTo(androidx.compose.ui.geometry.Rect(8f * s, 2f * s, 24f * s, 18f * s),
                    105f, -215f, false)
                close()
            }
            IconKind.PIP -> {
                rect(3f, 5f, 18f, 14f)
                rect(12f, 12f, 7f, 5.5f, fill = true, r = 1f)
            }
            IconKind.CC -> {
                rect(3f, 5.5f, 18f, 13f)
                line(7f, 15f, 10.5f, 15f); line(13f, 15f, 17f, 15f)
                line(7f, 11f, 10.5f, 11f)
            }
            IconKind.SPEED -> {
                path { arcTo(androidx.compose.ui.geometry.Rect(3.5f * s, 5f * s, 20.5f * s, 22f * s),
                    180f, 180f, false) }
                line(12f, 15f, 16.5f, 9.5f); circle(12f, 15f, 1.7f, fill = true)
            }
            IconKind.ASPECT, IconKind.FULLSCREEN -> {
                line(4f, 9f, 4f, 4f); line(4f, 4f, 9f, 4f)
                line(15f, 4f, 20f, 4f); line(20f, 4f, 20f, 9f)
                line(20f, 15f, 20f, 20f); line(20f, 20f, 15f, 20f)
                line(9f, 20f, 4f, 20f); line(4f, 20f, 4f, 15f)
            }
            IconKind.MORE -> {
                circle(12f, 5f, 1.8f, fill = true); circle(12f, 12f, 1.8f, fill = true)
                circle(12f, 19f, 1.8f, fill = true)
            }
            IconKind.PHOTO -> {
                rect(3f, 5f, 18f, 14f)
                circle(8.5f, 10f, 1.8f, fill = true)
                poly(5f to 17.5f, 10f to 12f, 13.5f to 15.5f, 16f to 13f, 19.5f to 17.5f)
            }
            IconKind.AUDIO -> {
                line(9f, 18f, 9f, 5f); line(19f, 16f, 19f, 3.5f); line(9f, 5f, 19f, 3.5f)
                circle(6.5f, 18f, 2.7f, fill = true); circle(16.5f, 16f, 2.7f, fill = true)
            }
            IconKind.USER -> {
                circle(12f, 8f, 4f)
                path { moveTo(4.5f * s, 20.5f * s)
                    cubicTo(6f * s, 15.5f * s, 18f * s, 15.5f * s, 19.5f * s, 20.5f * s) }
            }
            IconKind.GLOBE, IconKind.PROXY -> {
                circle(12f, 12f, 9f)
                line(3f, 12f, 21f, 12f)
                path { moveTo(12f * s, 3f * s)
                    cubicTo(7f * s, 7f * s, 7f * s, 17f * s, 12f * s, 21f * s)
                    cubicTo(17f * s, 17f * s, 17f * s, 7f * s, 12f * s, 3f * s) }
            }
            IconKind.STORAGE -> {
                rect(4f, 4f, 16f, 7f); rect(4f, 13f, 16f, 7f)
                circle(7.5f, 7.5f, 1.2f, fill = true); circle(7.5f, 16.5f, 1.2f, fill = true)
            }
            IconKind.LOGOUT -> {
                path { moveTo(14f * s, 4f * s); lineTo(6f * s, 4f * s); lineTo(6f * s, 20f * s)
                    lineTo(14f * s, 20f * s) }
                line(10f, 12f, 20f, 12f); poly(16f to 7.5f, 21f to 12f, 16f to 16.5f)
            }
            IconKind.PLUS -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
            IconKind.SHIELD -> {
                path { moveTo(12f * s, 3f * s); lineTo(19f * s, 5.5f * s)
                    lineTo(19f * s, 11f * s)
                    cubicTo(19f * s, 16.5f * s, 15.5f * s, 19.5f * s, 12f * s, 21f * s)
                    cubicTo(8.5f * s, 19.5f * s, 5f * s, 16.5f * s, 5f * s, 11f * s)
                    lineTo(5f * s, 5.5f * s); close() }
                line(9f, 11.5f, 11.2f, 13.8f); line(11.2f, 13.8f, 15.5f, 8.8f)
            }
            IconKind.SORT -> {
                line(6f, 4f, 6f, 19f); poly(3f to 15f, 9f to 15f, 6f to 20.5f)
                line(12f, 7f, 20f, 7f); line(12f, 12f, 18f, 12f); line(12f, 17f, 15.5f, 17f)
            }
            IconKind.FILTER -> poly(4f to 5f, 20f to 5f, 14.5f to 12.5f, 14.5f to 19f,
                9.5f to 21f, 9.5f to 12.5f)
            IconKind.SEND, IconKind.SAVED -> poly(
                21.5f to 2.5f, 11f to 13.5f, 21.5f to 2.5f, 14.5f to 21.5f,
                11f to 13.5f, 2.5f to 10f
            )
            IconKind.TV -> {
                rect(3f, 5f, 18f, 12f)
                line(9f, 21f, 15f, 21f); line(12f, 17f, 12f, 21f)
                poly(10.5f to 8f, 15.5f to 11f, 10.5f to 14f)
            }
            IconKind.PHONE -> {
                rect(7f, 2.5f, 10f, 19f)
                line(10.5f, 18.5f, 13.5f, 18.5f)
            }
            IconKind.CHANNEL -> {
                poly(3f to 10f, 18f to 4.5f, 18f to 19.5f, 3f to 14f)
                line(7f, 14.5f, 8f, 20f)
            }
            IconKind.GROUP -> {
                circle(9f, 9f, 3.4f); circle(17f, 10f, 2.7f)
                path { moveTo(3f * s, 20f * s)
                    cubicTo(4f * s, 15.5f * s, 14f * s, 15.5f * s, 15f * s, 20f * s) }
                path { moveTo(16f * s, 15.8f * s)
                    cubicTo(18.5f * s, 15.8f * s, 20.5f * s, 17.2f * s, 21f * s, 20f * s) }
            }
            IconKind.VIDEO -> {
                rect(3f, 6f, 13f, 12f)
                poly(16f to 10.5f, 21f to 7f, 21f to 17f, 16f to 13.5f)
            }
            IconKind.QR -> {
                rect(4f, 4f, 7f, 7f); rect(13f, 4f, 7f, 7f); rect(4f, 13f, 7f, 7f)
                rect(6.5f, 6.5f, 2f, 2f, fill = true, r = 0.5f)
                rect(15.5f, 6.5f, 2f, 2f, fill = true, r = 0.5f)
                rect(6.5f, 15.5f, 2f, 2f, fill = true, r = 0.5f)
                line(13f, 13f, 16f, 13f); line(16f, 13f, 16f, 16f)
                line(20f, 16f, 20f, 20f); line(13f, 20f, 16.5f, 20f)
            }
            IconKind.INFO -> {
                circle(12f, 12f, 9f)
                circle(12f, 8f, 1.4f, fill = true)
                line(12f, 11.5f, 12f, 16.5f)
            }
            IconKind.SUN -> {
                circle(12f, 12f, 4f)
                for (i in 0 until 8) {
                    val a = i * Math.PI / 4
                    line(
                        12f + (cos(a) * 6.8).toFloat(), 12f + (sin(a) * 6.8).toFloat(),
                        12f + (cos(a) * 9.2).toFloat(), 12f + (sin(a) * 9.2).toFloat()
                    )
                }
            }
            IconKind.STATS -> {
                line(4f, 20f, 20f, 20f)
                rect(6f, 12f, 3.2f, 8f, fill = true, r = 0.8f)
                rect(11f, 8f, 3.2f, 12f, fill = true, r = 0.8f)
                rect(16f, 4.5f, 3.2f, 15.5f, fill = true, r = 0.8f)
            }
        }
    }
}
