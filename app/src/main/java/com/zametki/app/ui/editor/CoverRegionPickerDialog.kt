package com.zametki.app.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zametki.app.data.CoverCropConfig
import com.zametki.app.data.MediaStorageManager
import com.zametki.app.ui.components.NotePhotoAsyncImage
import com.zametki.app.ui.theme.MintAccentDark
import com.zametki.app.ui.theme.OnMintDark
import kotlin.math.max

/**
 * Matches the cover card proportions on the 2-column grid so the region chosen here
 * corresponds 1:1 to what is visible on the note card.
 */
const val COVER_CARD_ASPECT_RATIO = 0.68f

@Composable
fun CoverRegionPickerDialog(
    sourcePath: String,
    initialConfig: CoverCropConfig?,
    noteTitlePreview: String,
    mediaStorage: MediaStorageManager,
    onDismiss: () -> Unit,
    onConfirmRegion: (normLeft: Float, normTop: Float, normRight: Float, normBottom: Float) -> Unit
) {
    var imageSize by remember(sourcePath) { mutableStateOf<Pair<Int, Int>?>(null) }

    LaunchedEffect(sourcePath) {
        imageSize = mediaStorage.readImageDimensions(sourcePath) ?: (1000 to 1000)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0B0E))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Отмена",
                        tint = Color.White
                    )
                }
                Text(
                    text = "Область обложки",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(48.dp))
            }

            Text(
                text = "Перемещайте и масштабируйте фото, чтобы выбрать область, которая будет видна на карточке",
                color = Color(0xFFA7ACB6),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            val loadedDims = imageSize
            if (loadedDims != null) {
                val imgW = loadedDims.first.toFloat().coerceAtLeast(1f)
                val imgH = loadedDims.second.toFloat().coerceAtLeast(1f)

                CoverCropWorkspace(
                    sourcePath = sourcePath,
                    imgW = imgW,
                    imgH = imgH,
                    initialConfig = initialConfig?.takeIf { it.sourcePath == sourcePath },
                    noteTitlePreview = noteTitlePreview,
                    onConfirmRegion = onConfirmRegion,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CoverCropWorkspace(
    sourcePath: String,
    imgW: Float,
    imgH: Float,
    initialConfig: CoverCropConfig?,
    noteTitlePreview: String,
    onConfirmRegion: (Float, Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current

    var userZoom by remember(sourcePath) { mutableFloatStateOf(1f) }
    var panX by remember(sourcePath) { mutableFloatStateOf(0f) }
    var panY by remember(sourcePath) { mutableFloatStateOf(0f) }
    var liveFrameW by remember { mutableFloatStateOf(300f) }
    var liveFrameH by remember { mutableFloatStateOf(300f / COVER_CARD_ASPECT_RATIO) }
    var initializedFromConfig by remember(sourcePath) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            val padPx = with(density) { 26.dp.toPx() }
            val availW = (containerW - padPx * 2f).coerceAtLeast(100f)
            val availH = (containerH - padPx * 2f).coerceAtLeast(140f)

            val frameW: Float
            val frameH: Float
            if (availW / availH > COVER_CARD_ASPECT_RATIO) {
                frameH = availH
                frameW = frameH * COVER_CARD_ASPECT_RATIO
            } else {
                frameW = availW
                frameH = frameW / COVER_CARD_ASPECT_RATIO
            }

            liveFrameW = frameW
            liveFrameH = frameH

            val baseScale = max(frameW / imgW, frameH / imgH)

            LaunchedEffect(frameW, frameH, initialConfig) {
                if (!initializedFromConfig) {
                    initializedFromConfig = true
                    if (initialConfig != null) {
                        val fracW = (initialConfig.normRight - initialConfig.normLeft).coerceIn(0.1f, 1f)
                        val targetDispW = frameW / fracW
                        val restoredZoom = (targetDispW / (imgW * baseScale)).coerceIn(1f, 5f)
                        val dispW = imgW * baseScale * restoredZoom
                        val dispH = imgH * baseScale * restoredZoom
                        val maxPX = max(0f, (dispW - frameW) / 2f)
                        val maxPY = max(0f, (dispH - frameH) / 2f)
                        userZoom = restoredZoom
                        panX = ((dispW - frameW) / 2f - initialConfig.normLeft * dispW)
                            .coerceIn(-maxPX, maxPX)
                        panY = ((dispH - frameH) / 2f - initialConfig.normTop * dispH)
                            .coerceIn(-maxPY, maxPY)
                    }
                }
            }

            val dispW = imgW * baseScale * userZoom
            val dispH = imgH * baseScale * userZoom
            val maxPanX = max(0f, (dispW - frameW) / 2f)
            val maxPanY = max(0f, (dispH - frameH) / 2f)
            val clampedPanX = panX.coerceIn(-maxPanX, maxPanX)
            val clampedPanY = panY.coerceIn(-maxPanY, maxPanY)

            val dispWDp = with(density) { (imgW * baseScale).toDp() }
            val dispHDp = with(density) { (imgH * baseScale).toDp() }
            val frameWDp = with(density) { frameW.toDp() }
            val frameHDp = with(density) { frameH.toDp() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(baseScale, frameW, frameH) {
                        detectTransformGestures { _, pan, zoomChange, _ ->
                            val newZoom = (userZoom * zoomChange).coerceIn(1f, 5f)
                            val newDispW = imgW * baseScale * newZoom
                            val newDispH = imgH * baseScale * newZoom
                            val limX = max(0f, (newDispW - frameW) / 2f)
                            val limY = max(0f, (newDispH - frameH) / 2f)
                            userZoom = newZoom
                            panX = (panX.coerceIn(-limX, limX) + pan.x).coerceIn(-limX, limX)
                            panY = (panY.coerceIn(-limY, limY) + pan.y).coerceIn(-limY, limY)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                NotePhotoAsyncImage(
                    path = sourcePath,
                    contentDescription = "Выбор области обложки",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .size(width = dispWDp, height = dispHDp)
                        .graphicsLayer {
                            scaleX = userZoom
                            scaleY = userZoom
                            translationX = clampedPanX
                            translationY = clampedPanY
                        }
                )

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val left = (size.width - frameW) / 2f
                    val top = (size.height - frameH) / 2f
                    val corner = 20.dp.toPx()
                    val cutoutPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = Rect(left, top, left + frameW, top + frameH),
                                cornerRadius = CornerRadius(corner, corner)
                            )
                        )
                    }

                    clipPath(cutoutPath, clipOp = ClipOp.Difference) {
                        drawRect(color = Color.Black.copy(alpha = 0.72f))
                    }

                    drawRoundRect(
                        color = MintAccentDark,
                        topLeft = Offset(left, top),
                        size = Size(frameW, frameH),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    val gridColor = Color.White.copy(alpha = 0.24f)
                    val thirdW = frameW / 3f
                    val thirdH = frameH / 3f
                    for (i in 1..2) {
                        drawLine(
                            color = gridColor,
                            start = Offset(left + thirdW * i, top + 8f),
                            end = Offset(left + thirdW * i, top + frameH - 8f),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(left + 8f, top + thirdH * i),
                            end = Offset(left + frameW - 8f, top + thirdH * i),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(width = frameWDp, height = frameHDp)
                        .padding(16.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    Text(
                        text = noteTitlePreview.ifBlank { "Заголовок заметки" },
                        color = Color.White.copy(alpha = 0.80f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF13151A))
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Масштаб",
                    color = Color(0xFFB5BAC4),
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Slider(
                    value = userZoom,
                    onValueChange = { newZ ->
                        val bScale = max(liveFrameW / imgW, liveFrameH / imgH)
                        val dW = imgW * bScale * newZ
                        val dH = imgH * bScale * newZ
                        val limX = max(0f, (dW - liveFrameW) / 2f)
                        val limY = max(0f, (dH - liveFrameH) / 2f)
                        userZoom = newZ
                        panX = panX.coerceIn(-limX, limX)
                        panY = panY.coerceIn(-limY, limY)
                    },
                    valueRange = 1f..5f,
                    colors = SliderDefaults.colors(
                        thumbColor = MintAccentDark,
                        activeTrackColor = MintAccentDark
                    ),
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        userZoom = 1f
                        panX = 0f
                        panY = 0f
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Сбросить",
                        tint = Color(0xFFD0D4DC),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Сброс", color = Color(0xFFD0D4DC), fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    val fW = liveFrameW.coerceAtLeast(1f)
                    val fH = liveFrameH.coerceAtLeast(1f)
                    val bScale = max(fW / imgW, fH / imgH)
                    val dW = imgW * bScale * userZoom
                    val dH = imgH * bScale * userZoom
                    val limX = max(0f, (dW - fW) / 2f)
                    val limY = max(0f, (dH - fH) / 2f)
                    val cPanX = panX.coerceIn(-limX, limX)
                    val cPanY = panY.coerceIn(-limY, limY)

                    val normL = (((dW - fW) / 2f - cPanX) / dW).coerceIn(0f, 0.98f)
                    val normT = (((dH - fH) / 2f - cPanY) / dH).coerceIn(0f, 0.98f)
                    val normR = (((dW + fW) / 2f - cPanX) / dW).coerceIn(normL + 0.02f, 1f)
                    val normB = (((dH + fH) / 2f - cPanY) / dH).coerceIn(normT + 0.02f, 1f)

                    onConfirmRegion(normL, normT, normR, normB)
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MintAccentDark,
                    contentColor = OnMintDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Применить обложку",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
