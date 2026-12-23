package com.zametki.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.roundToInt

/**
 * Interactive free-form movable and resizable photo inside the Note Editor workspace.
 * - Drag anywhere on the photo with 1 finger to freely reposition it across the note.
 * - Pinch with 2 fingers OR drag the bottom-right corner handle to resize smoothly.
 * - While selected, displays a quick action bar ("Обложка", "Просмотр", "Удалить").
 */
@Composable
fun FreeformPhotoItem(
    photo: NotePhoto,
    isSelected: Boolean,
    canvasWidthDp: Float,
    accentColor: Color,
    onSelect: () -> Unit,
    onInteractionStateChange: (Boolean) -> Unit,
    onTransformCommit: (xDp: Float, yDp: Float, widthDp: Float, heightDp: Float) -> Unit,
    onSetAsCover: () -> Unit,
    onOpenFullscreen: () -> Unit,
    onDelete: () -> Unit
) {
    val density = LocalDensity.current
    val safeCanvasW = canvasWidthDp.coerceAtLeast(240f)
    val minWidthDp = 84f
    val maxWidthDp = (safeCanvasW - 16f).coerceAtLeast(minWidthDp)
    val aspect = photo.aspectRatio.coerceIn(0.25f, 4.0f)

    // Local live state during continuous touch gestures for zero-lag 120fps dragging & resizing
    var liveX by remember(photo.id) { mutableFloatStateOf(photo.xDp) }
    var liveY by remember(photo.id) { mutableFloatStateOf(photo.yDp) }
    var liveW by remember(photo.id) { mutableFloatStateOf(photo.widthDp) }
    var liveH by remember(photo.id) { mutableFloatStateOf(photo.heightDp) }

    LaunchedEffect(photo.xDp, photo.yDp, photo.widthDp, photo.heightDp) {
        liveX = photo.xDp
        liveY = photo.yDp
        liveW = photo.widthDp
        liveH = photo.heightDp
    }

    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnInteraction by rememberUpdatedState(onInteractionStateChange)
    val currentOnCommit by rememberUpdatedState(onTransformCommit)

    val photoShape = RoundedCornerShape(14.dp)

    // Container box positioned at (liveX, liveY), leaving extra room around for floating toolbar & corner handle
    Box(
        modifier = Modifier
            .zIndex(if (isSelected) 10f else 2f)
            .offset {
                IntOffset(
                    x = with(density) { liveX.dp.toPx() }.roundToInt(),
                    y = with(density) { liveY.dp.toPx() }.roundToInt()
                )
            }
    ) {
        // Main Photo Surface (Drag to move + 2-finger pinch to resize)
        Box(
            modifier = Modifier
                .size(width = liveW.dp, height = liveH.dp)
                .shadow(
                    elevation = if (isSelected) 10.dp else 3.dp,
                    shape = photoShape
                )
                .clip(photoShape)
                .then(
                    if (isSelected) {
                        Modifier.border(2.5.dp, accentColor, photoShape)
                    } else {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), photoShape)
                    }
                )
                .pointerInput(photo.id, maxWidthDp, aspect) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        currentOnSelect()
                        currentOnInteraction(true)
                        var movedOrZoomed = false
                        try {
                            do {
                                val event = awaitPointerEvent()
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()

                                if (zoomChange != 1f || panChange.x != 0f || panChange.y != 0f) {
                                    val newW = (liveW * zoomChange).coerceIn(minWidthDp, maxWidthDp)
                                    val newH = (newW / aspect).coerceAtLeast(56f)
                                    val panXDp = panChange.x / density.density
                                    val panYDp = panChange.y / density.density

                                    val maxX = (safeCanvasW - newW).coerceAtLeast(0f)
                                    liveW = newW
                                    liveH = newH
                                    liveX = (liveX + panXDp).coerceIn(0f, maxX)
                                    liveY = (liveY + panYDp).coerceAtLeast(0f)
                                    movedOrZoomed = true
                                }

                                event.changes.forEach { change ->
                                    if (change.positionChanged()) {
                                        change.consume()
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            currentOnInteraction(false)
                            if (movedOrZoomed) {
                                currentOnCommit(liveX, liveY, liveW, liveH)
                            }
                        }
                    }
                }
        ) {
            NotePhotoAsyncImage(
                path = photo.path,
                contentDescription = "Фото в заметке",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Action controls overlaid cleanly inside top of selected photo
            if (isSelected) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .clickable(onClick = onSetAsCover)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Wallpaper,
                        contentDescription = "Сделать обложкой",
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Обложка",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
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
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .clickable(onClick = onOpenFullscreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fullscreen,
                            contentDescription = "На весь экран",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Удалить фото",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Dedicated 1-finger Bottom-Right Corner Resize Handle
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 8.dp, y = 8.dp)
                    .size(34.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(accentColor)
                    .border(2.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                    .pointerInput(photo.id, maxWidthDp, aspect) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            currentOnInteraction(true)
                            var resized = false
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val pan = event.calculatePan()
                                    if (pan.x != 0f || pan.y != 0f) {
                                        val dxDp = pan.x / density.density
                                        val dyDp = pan.y / density.density
                                        val deltaW = (dxDp + dyDp * aspect) * 0.5f
                                        val maxAllowedW = (safeCanvasW - liveX)
                                            .coerceIn(minWidthDp, maxWidthDp)
                                        val newW = (liveW + deltaW).coerceIn(minWidthDp, maxAllowedW)
                                        val newH = (newW / aspect).coerceAtLeast(56f)
                                        liveW = newW
                                        liveH = newH
                                        resized = true
                                    }
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) {
                                            change.consume()
                                        }
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                currentOnInteraction(false)
                                if (resized) {
                                    currentOnCommit(liveX, liveY, liveW, liveH)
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
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}
