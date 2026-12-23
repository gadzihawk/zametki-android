package com.zametki.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zametki.app.data.NotePhoto
import com.zametki.app.ui.components.NotePhotoAsyncImage
import com.zametki.app.ui.theme.OnMintDark
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive free-form movable, resizable, and 360-degree rotatable photo inside the Note Editor.
 * - Drag with 1 finger to freely reposition anywhere on the note.
 * - Pinch & twist with 2 fingers to resize and freely rotate to any angle.
 * - Drag the bottom-right corner handle (⤡) with 1 finger to resize smoothly at any rotation angle.
 * - Drag the bottom-left rotation handle (↻) with 1 finger around the photo to freely rotate to any angle
 *   (or tap it quickly to rotate +90°).
 */
@Composable
fun FreeformPhotoItem(
    photo: NotePhoto,
    isSelected: Boolean,
    canvasWidthDp: Float,
    accentColor: Color,
    onSelect: () -> Unit,
    onInteractionStateChange: (Boolean) -> Unit,
    onTransformCommit: (xDp: Float, yDp: Float, widthDp: Float, heightDp: Float, rotationDeg: Float) -> Unit,
    onSetAsCover: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onDelete: () -> Unit
) {
    val density = LocalDensity.current
    val safeCanvasW = canvasWidthDp.coerceAtLeast(240f)
    val minWidthDp = 84f
    val maxWidthDp = (safeCanvasW - 16f).coerceAtLeast(minWidthDp)
    val aspect = photo.aspectRatio.coerceIn(0.25f, 4.0f)

    var liveX by remember(photo.id) { mutableFloatStateOf(photo.xDp) }
    var liveY by remember(photo.id) { mutableFloatStateOf(photo.yDp) }
    var liveW by remember(photo.id) { mutableFloatStateOf(photo.widthDp) }
    var liveH by remember(photo.id) { mutableFloatStateOf(photo.heightDp) }
    var liveRot by remember(photo.id) { mutableFloatStateOf(photo.rotationDeg) }

    LaunchedEffect(photo.xDp, photo.yDp, photo.widthDp, photo.heightDp, photo.rotationDeg) {
        liveX = photo.xDp
        liveY = photo.yDp
        liveW = photo.widthDp
        liveH = photo.heightDp
        liveRot = photo.rotationDeg
    }

    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnInteraction by rememberUpdatedState(onInteractionStateChange)
    val currentOnCommit by rememberUpdatedState(onTransformCommit)

    val photoShape = RoundedCornerShape(13.dp)
    val handleSizeDp = 32.dp
    val handleRadiusPx = with(density) { (handleSizeDp / 2).toPx() }

    // Outer unrotated container at (liveX, liveY) — prevents pointer coordinate feedback loops during rotation!
    Box(
        modifier = Modifier
            .zIndex(if (isSelected) 10f else 2f)
            .offset {
                IntOffset(
                    x = with(density) { liveX.dp.toPx() }.roundToInt(),
                    y = with(density) { liveY.dp.toPx() }.roundToInt()
                )
            }
            .size(width = liveW.dp, height = liveH.dp)
    ) {
        // 1. Touch gesture surface (unrotated coordinate frame!) + Rotated visual photo surface inside
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(photo.id, maxWidthDp, aspect) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        currentOnSelect()
                        currentOnInteraction(true)
                        var transformed = false
                        try {
                            do {
                                val event = awaitPointerEvent()
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val rotChange = event.calculateRotation()

                                if (zoomChange != 1f || panChange != Offset.Zero || rotChange != 0f) {
                                    val newW = (liveW * zoomChange).coerceIn(minWidthDp, maxWidthDp)
                                    val newH = (newW / aspect).coerceAtLeast(56f)
                                    // Keep center stable while zooming
                                    val dw = newW - liveW
                                    val dh = newH - liveH
                                    val panXDp = panChange.x / density.density - dw * 0.5f
                                    val panYDp = panChange.y / density.density - dh * 0.5f

                                    val maxX = (safeCanvasW - newW * 0.4f).coerceAtLeast(0f)
                                    val minX = (-newW * 0.6f).coerceAtMost(0f)

                                    liveW = newW
                                    liveH = newH
                                    liveX = (liveX + panXDp).coerceIn(minX, maxX)
                                    liveY = (liveY + panYDp).coerceAtLeast(0f)
                                    if (rotChange != 0f) {
                                        liveRot = normalizeAngle(liveRot + rotChange)
                                    }
                                    transformed = true
                                }

                                event.changes.forEach { change ->
                                    if (change.positionChanged()) {
                                        change.consume()
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            currentOnInteraction(false)
                            if (transformed) {
                                currentOnCommit(liveX, liveY, liveW, liveH, liveRot)
                            }
                        }
                    }
                }
        ) {
            // Visual rotated photo card
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = liveRot
                    }
                    .shadow(
                        elevation = if (isSelected) 10.dp else 3.dp,
                        shape = photoShape
                    )
                    .clip(photoShape)
                    .then(
                        if (isSelected) {
                            Modifier.border(2.2.dp, accentColor, photoShape)
                        } else {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.15f), photoShape)
                        }
                    )
            ) {
                NotePhotoAsyncImage(
                    path = photo.path,
                    contentDescription = "Фото в заметке",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Top action controls inside photo when selected
                if (isSelected) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .clickable(onClick = onSetAsCover)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Wallpaper,
                            contentDescription = "Сделать обложкой",
                            tint = accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Обложка",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.72f))
                                .clickable(onClick = onOpenFullscreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Fullscreen,
                                contentDescription = "На весь экран",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.72f))
                                .clickable(onClick = onDelete),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Удалить фото",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    // Quick 0° straighten badge when tilted
                    if (abs(liveRot) >= 1f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .clickable {
                                    liveRot = 0f
                                    currentOnCommit(liveX, liveY, liveW, liveH, 0f)
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${liveRot.roundToInt()}° • Выровнять",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 2. Corner Handles placed in unrotated outer coordinates at the exact rotated corner positions!
        if (isSelected) {
            val wPx = with(density) { liveW.dp.toPx() }
            val hPx = with(density) { liveH.dp.toPx() }
            val cx = wPx * 0.5f
            val cy = hPx * 0.5f
            val rad = Math.toRadians(liveRot.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()

            // Rotated Bottom-Left corner -> 1-finger Free 360° Rotation Handle (↻)
            val rotHandleCenterX = cx + (-cx) * cosA - cy * sinA
            val rotHandleCenterY = cy + (-cx) * sinA + cy * cosA

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (rotHandleCenterX - handleRadiusPx).roundToInt(),
                            y = (rotHandleCenterY - handleRadiusPx).roundToInt()
                        )
                    }
                    .size(handleSizeDp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(accentColor)
                    .border(1.8.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                    .pointerInput(photo.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            currentOnInteraction(true)

                            val centerPxW = with(density) { liveW.dp.toPx() } * 0.5f
                            val centerPxH = with(density) { liveH.dp.toPx() } * 0.5f
                            val startRad = Math.toRadians(liveRot.toDouble())
                            val startCornerX = centerPxW + (-centerPxW) * cos(startRad).toFloat() -
                                centerPxH * sin(startRad).toFloat()
                            val startCornerY = centerPxH + (-centerPxW) * sin(startRad).toFloat() +
                                centerPxH * cos(startRad).toFloat()

                            // Finger position in outer container space
                            var fingerX = (startCornerX - handleRadiusPx) + down.position.x
                            var fingerY = (startCornerY - handleRadiusPx) + down.position.y
                            val initialTouchAngle = Math.toDegrees(
                                atan2(
                                    (fingerY - centerPxH).toDouble(),
                                    (fingerX - centerPxW).toDouble()
                                )
                            ).toFloat()
                            val initialPhotoRot = liveRot
                            var totalMovePx = 0f

                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change != null && change.pressed) {
                                        val delta = change.positionChange()
                                        if (delta != Offset.Zero) {
                                            change.consume()
                                            fingerX += delta.x
                                            fingerY += delta.y
                                            totalMovePx += hypot(delta.x, delta.y)

                                            val curAngle = Math.toDegrees(
                                                atan2(
                                                    (fingerY - centerPxH).toDouble(),
                                                    (fingerX - centerPxW).toDouble()
                                                )
                                            ).toFloat()
                                            var nextRot = normalizeAngle(
                                                initialPhotoRot + (curAngle - initialTouchAngle)
                                            )
                                            // Gentle magnetic snap within ±2° of 0°, ±90°, 180°
                                            nextRot = snapCardinalAngle(nextRot)
                                            liveRot = nextRot
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                currentOnInteraction(false)
                                if (totalMovePx < with(density) { 6.dp.toPx() }) {
                                    // Quick tap on rotation handle rotates +90°
                                    liveRot = normalizeAngle(((liveRot / 90f).roundToInt() + 1) * 90f)
                                }
                                currentOnCommit(liveX, liveY, liveW, liveH, liveRot)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.RotateRight,
                    contentDescription = "Повернуть фото",
                    tint = OnMintDark,
                    modifier = Modifier.size(17.dp)
                )
            }

            // Rotated Bottom-Right corner -> 1-finger Radial Resize Handle (⤡, works at ANY rotation angle!)
            val resizeHandleCenterX = cx + cx * cosA - cy * sinA
            val resizeHandleCenterY = cy + cx * sinA + cy * cosA

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (resizeHandleCenterX - handleRadiusPx).roundToInt(),
                            y = (resizeHandleCenterY - handleRadiusPx).roundToInt()
                        )
                    }
                    .size(handleSizeDp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(accentColor)
                    .border(1.8.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                    .pointerInput(photo.id, maxWidthDp, aspect) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            currentOnInteraction(true)

                            val startW = liveW
                            val startH = liveH
                            val startX = liveX
                            val startY = liveY
                            val centerPxX = with(density) { startW.dp.toPx() } * 0.5f
                            val centerPxY = with(density) { startH.dp.toPx() } * 0.5f
                            val startRad = Math.toRadians(liveRot.toDouble())
                            val startCornerX = centerPxX + centerPxX * cos(startRad).toFloat() -
                                centerPxY * sin(startRad).toFloat()
                            val startCornerY = centerPxY + centerPxX * sin(startRad).toFloat() +
                                centerPxY * cos(startRad).toFloat()

                            var fingerX = (startCornerX - handleRadiusPx) + down.position.x
                            var fingerY = (startCornerY - handleRadiusPx) + down.position.y
                            val startRadius = hypot(fingerX - centerPxX, fingerY - centerPxY)
                                .coerceAtLeast(16f)
                            var resized = false

                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (change != null && change.pressed) {
                                        val delta = change.positionChange()
                                        if (delta != Offset.Zero) {
                                            change.consume()
                                            fingerX += delta.x
                                            fingerY += delta.y
                                            val curRadius = hypot(
                                                fingerX - centerPxX,
                                                fingerY - centerPxY
                                            )
                                            val factor = (curRadius / startRadius).coerceIn(0.25f, 4f)
                                            val newW = (startW * factor).coerceIn(minWidthDp, maxWidthDp)
                                            val newH = (newW / aspect).coerceAtLeast(56f)

                                            // Keep photo center anchored while resizing at any rotation angle
                                            val newX = (startX + (startW - newW) * 0.5f)
                                                .coerceIn(-newW * 0.5f, (safeCanvasW - newW * 0.5f).coerceAtLeast(0f))
                                            val newY = (startY + (startH - newH) * 0.5f).coerceAtLeast(0f)

                                            liveW = newW
                                            liveH = newH
                                            liveX = newX
                                            liveY = newY
                                            resized = true
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                currentOnInteraction(false)
                                if (resized) {
                                    currentOnCommit(liveX, liveY, liveW, liveH, liveRot)
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInFull,
                    contentDescription = "Изменить размер фото",
                    tint = OnMintDark,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun normalizeAngle(deg: Float): Float {
    var a = deg % 360f
    if (a > 180f) a -= 360f
    if (a <= -180f) a += 360f
    return a
}

private fun snapCardinalAngle(deg: Float): Float {
    for (cardinal in floatArrayOf(-180f, -90f, 0f, 90f, 180f)) {
        if (abs(deg - cardinal) <= 2.2f) return if (cardinal == -180f) 180f else cardinal
    }
    return deg
}
