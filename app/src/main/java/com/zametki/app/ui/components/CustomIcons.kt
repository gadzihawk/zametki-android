package com.zametki.app.ui.components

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LayoutToggleIcon(
    isGrid: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(24.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.082f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val r = CornerRadius(w * 0.09f, w * 0.09f)

        if (isGrid) {
            val padX = w * 0.08f
            val padY = h * 0.14f
            val gap = w * 0.11f
            val topBoxW = (w - padX * 2 - gap) / 2f
            val topBoxH = (h - padY * 2 - gap) * 0.48f
            val botY = padY + topBoxH + gap
            val botH = h - padY - botY

            drawRoundRect(
                color = tint,
                topLeft = Offset(padX, padY),
                size = Size(topBoxW, topBoxH),
                cornerRadius = r,
                style = stroke
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(padX + topBoxW + gap, padY),
                size = Size(topBoxW, topBoxH),
                cornerRadius = r,
                style = stroke
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(padX, botY),
                size = Size(w - padX * 2, botH),
                cornerRadius = r,
                style = stroke
            )
        } else {
            val padX = w * 0.08f
            val barW = w - padX * 2
            val barH = h * 0.21f
            val y1 = h * 0.14f
            val y2 = (h - barH) / 2f
            val y3 = h - h * 0.14f - barH

            drawRoundRect(tint, Offset(padX, y1), Size(barW, barH), r, style = stroke)
            drawRoundRect(tint, Offset(padX, y2), Size(barW, barH), r, style = stroke)
            drawRoundRect(tint, Offset(padX, y3), Size(barW, barH), r, style = stroke)
        }
    }
}

@Composable
fun ThemeToggleIcon(
    isDarkTheme: Boolean,
    tint: Color,
    modifier: Modifier = Modifier.size(25.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val strokeW = w * 0.08f

        if (isDarkTheme) {
            val circleR = w * 0.22f
            drawCircle(
                color = tint,
                radius = circleR,
                center = Offset(cx, cy),
                style = Stroke(width = strokeW)
            )
            val innerRay = w * 0.33f
            val outerRay = w * 0.45f
            for (i in 0 until 8) {
                val angle = Math.toRadians((i * 45).toDouble())
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                drawLine(
                    color = tint,
                    start = Offset(cx + innerRay * cosA, cy + innerRay * sinA),
                    end = Offset(cx + outerRay * cosA, cy + outerRay * sinA),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
        } else {
            val moonPath = Path().apply {
                moveTo(cx + w * 0.06f, cy - h * 0.36f)
                cubicTo(
                    cx - w * 0.28f, cy - h * 0.34f,
                    cx - w * 0.42f, cy + h * 0.12f,
                    cx - w * 0.12f, cy + h * 0.34f
                )
                cubicTo(
                    cx + w * 0.12f, cy + h * 0.46f,
                    cx + w * 0.38f, cy + h * 0.28f,
                    cx + w * 0.38f, cy + h * 0.14f
                )
                cubicTo(
                    cx + w * 0.14f, cy + h * 0.22f,
                    cx - w * 0.10f, cy + h * 0.04f,
                    cx - w * 0.06f, cy - h * 0.20f
                )
                cubicTo(
                    cx - w * 0.04f, cy - h * 0.28f,
                    cx + w * 0.01f, cy - h * 0.33f,
                    cx + w * 0.06f, cy - h * 0.36f
                )
                close()
            }
            drawPath(
                path = moonPath,
                color = tint,
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun UprightPushPinIcon(
    tint: Color,
    filled: Boolean = true,
    sizeDp: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height

        val pinPath = Path().apply {
            moveTo(w * 0.28f, h * 0.10f)
            lineTo(w * 0.72f, h * 0.10f)
            lineTo(w * 0.72f, h * 0.20f)
            lineTo(w * 0.63f, h * 0.24f)
            lineTo(w * 0.66f, h * 0.48f)
            lineTo(w * 0.80f, h * 0.58f)
            lineTo(w * 0.80f, h * 0.65f)
            lineTo(w * 0.20f, h * 0.65f)
            lineTo(w * 0.20f, h * 0.58f)
            lineTo(w * 0.34f, h * 0.48f)
            lineTo(w * 0.37f, h * 0.24f)
            lineTo(w * 0.28f, h * 0.20f)
            close()
        }

        if (filled) {
            drawPath(path = pinPath, color = tint)
        } else {
            drawPath(
                path = pinPath,
                color = tint,
                style = Stroke(width = w * 0.085f, join = StrokeJoin.Round)
            )
        }

        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.65f),
            end = Offset(w * 0.50f, h * 0.93f),
            strokeWidth = w * 0.10f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun OpenBookDecoration(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        val leftPage = Path().apply {
            moveTo(w * 0.52f, h * 0.24f)
            cubicTo(w * 0.38f, h * 0.14f, w * 0.22f, h * 0.16f, w * 0.15f, h * 0.22f)
            lineTo(w * 0.04f, h * 0.80f)
            cubicTo(w * 0.18f, h * 0.74f, w * 0.36f, h * 0.74f, w * 0.49f, h * 0.84f)
            close()
        }

        val rightPage = Path().apply {
            moveTo(w * 0.52f, h * 0.24f)
            cubicTo(w * 0.66f, h * 0.12f, w * 0.82f, h * 0.14f, w * 0.95f, h * 0.20f)
            lineTo(w * 0.88f, h * 0.82f)
            cubicTo(w * 0.74f, h * 0.74f, w * 0.60f, h * 0.74f, w * 0.49f, h * 0.84f)
            close()
        }

        val bottomCover = Path().apply {
            moveTo(w * 0.02f, h * 0.87f)
            cubicTo(w * 0.20f, h * 0.82f, w * 0.35f, h * 0.83f, w * 0.49f, h * 0.90f)
            cubicTo(w * 0.62f, h * 0.83f, w * 0.76f, h * 0.82f, w * 0.91f, h * 0.89f)
        }

        drawPath(leftPage, color = tint, style = stroke)
        drawPath(rightPage, color = tint, style = stroke)
        drawPath(bottomCover, color = tint.copy(alpha = tint.alpha * 0.8f), style = stroke)
    }
}
