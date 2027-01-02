package com.espflashernext.app.ui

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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Hand-drawn line icons so the UI stays lightweight and visually consistent. */
enum class AppIcon {
    BOLT,
    PLAY,
    TERMINAL,
    SLIDERS,
    INFO,
    USB,
    CHIP,
    FOLDER,
    DOCUMENT,
    PLUS,
    REFRESH,
    CLOSE,
    CHECK,
    WARNING,
    CHEVRON_DOWN,
    CHEVRON_UP,
    CHEVRON_RIGHT,
    STOP,
    SEND,
    TRASH,
    COPY,
    SPARKLE,
    CODE,
    CHAT,
}

@Composable
fun Glyph(
    icon: AppIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    strokeWidth: Dp = 1.8.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val unit = this.size.minDimension / 24f
        val stroke = Stroke(
            width = strokeWidth.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        drawIcon(icon, tint, unit, stroke)
    }
}

private fun DrawScope.drawIcon(icon: AppIcon, tint: Color, u: Float, stroke: Stroke) {
    val sw = stroke.width
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
        drawLine(tint, p(x1, y1), p(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
    }
    fun drawPoints(pts: Array<out Pair<Float, Float>>, close: Boolean, fill: Boolean) {
        val path = Path()
        pts.forEachIndexed { index, point ->
            if (index == 0) path.moveTo(point.first * u, point.second * u)
            else path.lineTo(point.first * u, point.second * u)
        }
        if (close) path.close()
        drawPath(path = path, color = tint, style = if (fill) Fill else stroke)
    }
    fun poly(vararg pts: Pair<Float, Float>) = drawPoints(pts, close = false, fill = false)
    fun shape(vararg pts: Pair<Float, Float>) = drawPoints(pts, close = true, fill = false)
    fun filled(vararg pts: Pair<Float, Float>) = drawPoints(pts, close = true, fill = true)
    fun circle(cx: Float, cy: Float, r: Float, fill: Boolean = false) {
        drawCircle(tint, radius = r * u, center = p(cx, cy), style = if (fill) Fill else stroke)
    }
    fun roundRect(l: Float, t: Float, r: Float, b: Float, radius: Float, fill: Boolean = false) {
        drawRoundRect(
            color = tint,
            topLeft = p(l, t),
            size = Size((r - l) * u, (b - t) * u),
            cornerRadius = CornerRadius(radius * u, radius * u),
            style = if (fill) Fill else stroke,
        )
    }

    when (icon) {
        AppIcon.BOLT -> filled(
            13.2f to 2.4f, 4.6f to 13.6f, 11.0f to 13.6f,
            10.4f to 21.6f, 19.4f to 10.4f, 13.0f to 10.4f,
        )

        AppIcon.PLAY -> filled(8f to 5f, 19f to 12f, 8f to 19f)

        AppIcon.TERMINAL -> {
            roundRect(3f, 4.5f, 21f, 19.5f, 4f)
            poly(7.2f to 9.2f, 10.2f to 12.2f, 7.2f to 15.2f)
            line(13f, 15.2f, 17f, 15.2f)
        }

        AppIcon.SLIDERS -> {
            line(3.5f, 6.5f, 20.5f, 6.5f)
            circle(9f, 6.5f, 2.2f, fill = true)
            line(3.5f, 12f, 20.5f, 12f)
            circle(15f, 12f, 2.2f, fill = true)
            line(3.5f, 17.5f, 20.5f, 17.5f)
            circle(8f, 17.5f, 2.2f, fill = true)
        }

        AppIcon.INFO -> {
            circle(12f, 12f, 9f)
            line(12f, 11f, 12f, 17f)
            circle(12f, 7.5f, 1.2f, fill = true)
        }

        AppIcon.USB -> {
            circle(12f, 19.5f, 1.6f, fill = true)
            line(12f, 19.5f, 12f, 5.5f)
            poly(9f to 8.8f, 12f to 5.5f, 15f to 8.8f)
            poly(12f to 15f, 7.2f to 12.2f, 7.2f to 8.6f)
            circle(7.2f, 8.2f, 1.4f, fill = true)
            poly(12f to 12.6f, 16.8f to 10f, 16.8f to 6.8f)
            roundRect(15.4f, 4.2f, 18.2f, 7f, 0.8f, fill = true)
        }

        AppIcon.CHIP -> {
            roundRect(6f, 6f, 18f, 18f, 3f)
            roundRect(9.5f, 9.5f, 14.5f, 14.5f, 1.5f)
            line(9f, 3.5f, 9f, 6f)
            line(12f, 3.5f, 12f, 6f)
            line(15f, 3.5f, 15f, 6f)
            line(9f, 18f, 9f, 20.5f)
            line(12f, 18f, 12f, 20.5f)
            line(15f, 18f, 15f, 20.5f)
            line(3.5f, 9f, 6f, 9f)
            line(3.5f, 12f, 6f, 12f)
            line(3.5f, 15f, 6f, 15f)
            line(18f, 9f, 20.5f, 9f)
            line(18f, 12f, 20.5f, 12f)
            line(18f, 15f, 20.5f, 15f)
        }

        AppIcon.FOLDER -> shape(
            3.5f to 7f, 3.5f to 6.2f, 9f to 6.2f, 11f to 8.2f,
            20.5f to 8.2f, 20.5f to 18.5f, 3.5f to 18.5f,
        )

        AppIcon.DOCUMENT -> {
            roundRect(5f, 3.5f, 19f, 20.5f, 3f)
            line(9f, 9f, 15f, 9f)
            line(9f, 12.5f, 15f, 12.5f)
            line(9f, 16f, 13f, 16f)
        }

        AppIcon.PLUS -> {
            line(12f, 5f, 12f, 19f)
            line(5f, 12f, 19f, 12f)
        }

        AppIcon.REFRESH -> {
            drawArc(
                color = tint,
                startAngle = -35f,
                sweepAngle = 290f,
                useCenter = false,
                topLeft = p(4f, 4f),
                size = Size(16f * u, 16f * u),
                style = stroke,
            )
            val radians = Math.toRadians(-35.0)
            val tipX = 12f + 8f * cos(radians).toFloat()
            val tipY = 12f + 8f * sin(radians).toFloat()
            val dirX = -sin(radians).toFloat()
            val dirY = cos(radians).toFloat()
            val backX = tipX - 4.2f * dirX
            val backY = tipY - 4.2f * dirY
            val normalX = -dirY
            val normalY = dirX
            poly(tipX to tipY, (backX + 2.8f * normalX) to (backY + 2.8f * normalY))
            poly(tipX to tipY, (backX - 2.8f * normalX) to (backY - 2.8f * normalY))
        }

        AppIcon.CLOSE -> {
            line(6.5f, 6.5f, 17.5f, 17.5f)
            line(17.5f, 6.5f, 6.5f, 17.5f)
        }

        AppIcon.CHECK -> poly(5f to 12.5f, 10f to 17.5f, 19f to 7f)

        AppIcon.WARNING -> {
            shape(12f to 4f, 21f to 19.5f, 3f to 19.5f)
            line(12f, 9.5f, 12f, 14.5f)
            circle(12f, 17.2f, 1.1f, fill = true)
        }

        AppIcon.CHEVRON_DOWN -> poly(6.5f to 9.5f, 12f to 15f, 17.5f to 9.5f)

        AppIcon.CHEVRON_UP -> poly(6.5f to 14.5f, 12f to 9f, 17.5f to 14.5f)

        AppIcon.CHEVRON_RIGHT -> poly(9.5f to 6.5f, 15f to 12f, 9.5f to 17.5f)

        AppIcon.STOP -> roundRect(7f, 7f, 17f, 17f, 2.5f, fill = true)

        AppIcon.SEND -> {
            line(12f, 19f, 12f, 5f)
            poly(6.5f to 10.5f, 12f to 5f, 17.5f to 10.5f)
        }

        AppIcon.TRASH -> {
            line(4.5f, 7f, 19.5f, 7f)
            poly(9.2f to 7f, 9.2f to 5.2f, 14.8f to 5.2f, 14.8f to 7f)
            poly(6.5f to 7f, 7.5f to 19.5f, 16.5f to 19.5f, 17.5f to 7f)
            line(10.2f, 11f, 10.5f, 16.2f)
            line(13.8f, 11f, 13.5f, 16.2f)
        }

        AppIcon.COPY -> {
            roundRect(9f, 9f, 20f, 20f, 2.5f)
            roundRect(4f, 4f, 15f, 15f, 2.5f)
        }

        AppIcon.SPARKLE -> filled(
            12f to 2.5f, 14.2f to 9.3f, 21f to 11.5f, 14.2f to 13.7f,
            12f to 20.5f, 9.8f to 13.7f, 3f to 11.5f, 9.8f to 9.3f,
        )

        AppIcon.CODE -> {
            poly(8.5f to 7f, 3.5f to 12f, 8.5f to 17f)
            poly(15.5f to 7f, 20.5f to 12f, 15.5f to 17f)
            line(13.8f, 5.2f, 10.2f, 18.8f)
        }

        AppIcon.CHAT -> {
            roundRect(3.5f, 4.5f, 20.5f, 16.5f, 4f)
            poly(8.5f to 16.5f, 8.5f to 20f, 12.5f to 16.5f)
            line(7.5f, 9.5f, 16.5f, 9.5f)
            line(7.5f, 12.5f, 13.5f, 12.5f)
        }
    }
}
