package com.zametki.app.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.CropPortrait
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zametki.app.data.CoverCropConfig
import com.zametki.app.data.MediaStorageManager
import com.zametki.app.ui.components.NotePhotoAsyncImage
import com.zametki.app.ui.theme.MintAccentDark
import com.zametki.app.ui.theme.OnMintDark
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

const val COVER_CARD_ASPECT_RATIO = 0.68f

private enum class CropDragHandle {
    NONE, MOVE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, LEFT, RIGHT, TOP, BOTTOM
}

/**
 * Full-screen in-window Cover Region Selector overlay (rendered inside the Activity window rather
 * than a separate Dialog sub-window so Android 3-button and gesture navigation bars are always respected).
 * Displays the entire photo clearly and lets the user drag & resize a glowing crop frame directly on it.
 */
@Composable
fun CoverRegionPickerOverlay(
    sourcePath: String,
    initialConfig: CoverCropConfig?,
    mediaStorage: MediaStorageManager,
    onDismiss: () -> Unit,
    onConfirmRegion: (normLeft: Float, normTop: Float, normRight: Float, normBottom: Float) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val statusPad = WindowInsets.statusBars.asPaddingValues()
    val navPad = WindowInsets.navigationBars.asPaddingValues()
    // Guarantee at least 16dp bottom breathing room plus real system navigation bar height
    val bottomSafePadding = navPad.calculateBottomPadding() + 16.dp
    val topSafePadding = statusPad.calculateTopPadding() + 6.dp

    var imageSize by remember(sourcePath) { mutableStateOf<Pair<Int, Int>?>(null) }
    var lockCardAspect by remember(sourcePath) { mutableStateOf(true) }

    var normL by remember(sourcePath) { mutableFloatStateOf(0.08f) }
    var normT by remember(sourcePath) { mutableFloatStateOf(0.08f) }
    var normR by remember(sourcePath) { mutableFloatStateOf(0.92f) }
    var normB by remember(sourcePath) { mutableFloatStateOf(0.92f) }
    var initialized by remember(sourcePath) { mutableStateOf(false) }

    LaunchedEffect(sourcePath) {
        val dims = mediaStorage.readImageDimensions(sourcePath) ?: (1000 to 1000)
        imageSize = dims
        if (!initialized) {
            initialized = true
            val match = initialConfig?.takeIf { it.sourcePath == sourcePath }
            if (match != null) {
                normL = match.normLeft.coerceIn(0f, 0.9f)
                normT = match.normTop.coerceIn(0f, 0.9f)
                normR = match.normRight.coerceIn(normL + 0.1f, 1f)
                normB = match.normBottom.coerceIn(normT + 0.1f, 1f)
            } else {
                val (l, t, r, b) = computeCenteredCardBox(
                    imgW = dims.first.toFloat(),
                    imgH = dims.second.toFloat()
                )
                normL = l
                normT = t
                normR = r
                normB = b
            }
        }
    }

    val confirmSelection = {
        onConfirmRegion(
            normL.coerceIn(0f, 0.96f),
            normT.coerceIn(0f, 0.96f),
            normR.coerceIn(normL + 0.04f, 1f),
            normB.coerceIn(normT + 0.04f, 1f)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f)
            .background(Color(0xFF0B0D11))
            .padding(top = topSafePadding, bottom = bottomSafePadding)
    ) {
        // 1. Sleek Top Header with immediate Save pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Отмена",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }

            Text(
                text = "Область обложки",
                color = Color.White,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )

            Surface(
                onClick = confirmSelection,
                shape = RoundedCornerShape(16.dp),
                color = MintAccentDark
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = OnMintDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Готово",
                        color = OnMintDark,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 2. Interactive Direct On-Photo Crop Studio
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            val dims = imageSize
            if (dims != null) {
                val density = LocalDensity.current
                val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val imgW = dims.first.toFloat().coerceAtLeast(1f)
                val imgH = dims.second.toFloat().coerceAtLeast(1f)

                val fitScale = min(containerW / imgW, containerH / imgH)
                val dispW = (imgW * fitScale).coerceAtLeast(40f)
                val dispH = (imgH * fitScale).coerceAtLeast(40f)
                val imgLeft = (containerW - dispW) / 2f
                val imgTop = (containerH - dispH) / 2f

                val dispWDp = with(density) { dispW.toDp() }
                val dispHDp = with(density) { dispH.toDp() }
                val hitRadiusPx = with(density) { 28.dp.toPx() }
                val minBoxPx = with(density) { 56.dp.toPx() }

                // Full visible source photo centered in workspace
                NotePhotoAsyncImage(
                    path = sourcePath,
                    contentDescription = "Фото для обложки",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .size(width = dispWDp, height = dispHDp)
                        .clip(RoundedCornerShape(12.dp))
                )

                // Interactive Crop Frame Canvas overlay
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(dispW, dispH, imgLeft, imgTop, lockCardAspect) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val bL = imgLeft + normL * dispW
                                val bT = imgTop + normT * dispH
                                val bR = imgLeft + normR * dispW
                                val bB = imgTop + normB * dispH

                                val p = down.position
                                val handle = detectHandle(p, bL, bT, bR, bB, hitRadiusPx)
                                if (handle != CropDragHandle.NONE) {
                                    down.consume()
                                    do {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                        if (change != null && change.pressed) {
                                            val delta = change.positionChange()
                                            if (delta != Offset.Zero) {
                                                change.consume()
                                                val dNormX = delta.x / dispW
                                                val dNormY = delta.y / dispH
                                                val minNormW = (minBoxPx / dispW).coerceIn(0.08f, 0.5f)
                                                val minNormH = (minBoxPx / dispH).coerceIn(0.08f, 0.5f)
                                                // Required (normW / normH) when locking to COVER_CARD_ASPECT_RATIO:
                                                // (normW * dispW) / (normH * dispH) == COVER_CARD_ASPECT_RATIO
                                                val normAspect = COVER_CARD_ASPECT_RATIO * (dispH / dispW)

                                                val updated = applyHandleDelta(
                                                    handle = handle,
                                                    l = normL,
                                                    t = normT,
                                                    r = normR,
                                                    b = normB,
                                                    dx = dNormX,
                                                    dy = dNormY,
                                                    minW = minNormW,
                                                    minH = minNormH,
                                                    lockedNormAspect = if (lockCardAspect) normAspect else null
                                                )
                                                normL = updated[0]
                                                normT = updated[1]
                                                normR = updated[2]
                                                normB = updated[3]
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                        }
                ) {
                    val boxL = imgLeft + normL * dispW
                    val boxT = imgTop + normT * dispH
                    val boxR = imgLeft + normR * dispW
                    val boxB = imgTop + normB * dispH
                    val boxW = (boxR - boxL).coerceAtLeast(1f)
                    val boxH = (boxB - boxT).coerceAtLeast(1f)
                    val cornerR = 14.dp.toPx()

                    // Dimmed backdrop outside selected region (clamped to displayed photo area)
                    val photoPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = Rect(imgLeft, imgTop, imgLeft + dispW, imgTop + dispH),
                                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                            )
                        )
                    }
                    val cropCutout = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = Rect(boxL, boxT, boxR, boxB),
                                cornerRadius = CornerRadius(cornerR, cornerR)
                            )
                        )
                    }

                    clipPath(photoPath) {
                        clipPath(cropCutout, clipOp = ClipOp.Difference) {
                            drawRect(color = Color.Black.copy(alpha = 0.64f))
                        }
                    }

                    // Thin crisp frame outline
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset(boxL, boxT),
                        size = Size(boxW, boxH),
                        cornerRadius = CornerRadius(cornerR, cornerR),
                        style = Stroke(width = 1.4.dp.toPx())
                    )

                    // Rule-of-thirds composition lines
                    val gridColor = Color.White.copy(alpha = 0.28f)
                    for (i in 1..2) {
                        val gx = boxL + (boxW / 3f) * i
                        val gy = boxT + (boxH / 3f) * i
                        drawLine(
                            color = gridColor,
                            start = Offset(gx, boxT + 4f),
                            end = Offset(gx, boxB - 4f),
                            strokeWidth = 0.9.dp.toPx()
                        )
                        drawLine(
                            color = gridColor,
                            start = Offset(boxL + 4f, gy),
                            end = Offset(boxR - 4f, gy),
                            strokeWidth = 0.9.dp.toPx()
                        )
                    }

                    // 4 tactile glowing Mint corner brackets
                    val arm = min(20.dp.toPx(), min(boxW, boxH) * 0.28f)
                    val thick = 3.4.dp.toPx()
                    // Top-Left
                    drawLine(MintAccentDark, Offset(boxL, boxT + arm), Offset(boxL, boxT + 4f), thick, StrokeCap.Round)
                    drawLine(MintAccentDark, Offset(boxL + 4f, boxT), Offset(boxL + arm, boxT), thick, StrokeCap.Round)
                    // Top-Right
                    drawLine(MintAccentDark, Offset(boxR - arm, boxT), Offset(boxR - 4f, boxT), thick, StrokeCap.Round)
                    drawLine(MintAccentDark, Offset(boxR, boxT + 4f), Offset(boxR, boxT + arm), thick, StrokeCap.Round)
                    // Bottom-Left
                    drawLine(MintAccentDark, Offset(boxL, boxB - arm), Offset(boxL, boxB - 4f), thick, StrokeCap.Round)
                    drawLine(MintAccentDark, Offset(boxL + 4f, boxB), Offset(boxL + arm, boxB), thick, StrokeCap.Round)
                    // Bottom-Right
                    drawLine(MintAccentDark, Offset(boxR - arm, boxB), Offset(boxR - 4f, boxB), thick, StrokeCap.Round)
                    drawLine(MintAccentDark, Offset(boxR, boxB - 4f), Offset(boxR, boxB - arm), thick, StrokeCap.Round)
                }
            }
        }

        // 3. Compact, clean bottom toolbar safely above Android system navigation buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Aspect mode toggle ("Карточка" vs "Свободно")
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1C1F27))
                    .border(1.dp, Color(0xFF2D323E), RoundedCornerShape(14.dp))
                    .clickable {
                        val nextLocked = !lockCardAspect
                        lockCardAspect = nextLocked
                        if (nextLocked) {
                            imageSize?.let { (w, h) ->
                                val (l, t, r, b) = computeCenteredCardBox(w.toFloat(), h.toFloat())
                                normL = l
                                normT = t
                                normR = r
                                normB = b
                            }
                        }
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (lockCardAspect) Icons.Outlined.CropPortrait else Icons.Outlined.CropFree,
                    contentDescription = null,
                    tint = MintAccentDark,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (lockCardAspect) "Карточка" else "Свободно",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Reset button
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF1C1F27))
                    .border(1.dp, Color(0xFF2D323E), RoundedCornerShape(14.dp))
                    .clickable {
                        imageSize?.let { (w, h) ->
                            val (l, t, r, b) = if (lockCardAspect) {
                                computeCenteredCardBox(w.toFloat(), h.toFloat())
                            } else {
                                floatArrayOf(0.08f, 0.08f, 0.92f, 0.92f)
                            }
                            normL = l
                            normT = t
                            normR = r
                            normB = b
                        }
                    }
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Сбросить",
                    tint = Color(0xFFD0D4DC),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Сброс",
                    color = Color(0xFFD0D4DC),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Primary Save button
            Surface(
                onClick = confirmSelection,
                shape = RoundedCornerShape(14.dp),
                color = MintAccentDark,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = OnMintDark,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Сохранить",
                        color = OnMintDark,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

private fun computeCenteredCardBox(imgW: Float, imgH: Float): FloatArray {
    val safeW = imgW.coerceAtLeast(1f)
    val safeH = imgH.coerceAtLeast(1f)
    val imgAspect = safeW / safeH
    return if (imgAspect > COVER_CARD_ASPECT_RATIO) {
        // Image is wider than card -> use 88% height
        val hFrac = 0.88f
        val wFrac = (hFrac * COVER_CARD_ASPECT_RATIO / imgAspect).coerceIn(0.15f, 0.94f)
        floatArrayOf(
            (1f - wFrac) / 2f,
            (1f - hFrac) / 2f,
            (1f + wFrac) / 2f,
            (1f + hFrac) / 2f
        )
    } else {
        // Image is taller than card -> use 88% width
        val wFrac = 0.88f
        val hFrac = (wFrac * imgAspect / COVER_CARD_ASPECT_RATIO).coerceIn(0.15f, 0.94f)
        floatArrayOf(
            (1f - wFrac) / 2f,
            (1f - hFrac) / 2f,
            (1f + wFrac) / 2f,
            (1f + hFrac) / 2f
        )
    }
}

private fun detectHandle(
    p: Offset,
    l: Float,
    t: Float,
    r: Float,
    b: Float,
    rad: Float
): CropDragHandle {
    if (hypot(p.x - l, p.y - t) <= rad) return CropDragHandle.TOP_LEFT
    if (hypot(p.x - r, p.y - t) <= rad) return CropDragHandle.TOP_RIGHT
    if (hypot(p.x - l, p.y - b) <= rad) return CropDragHandle.BOTTOM_LEFT
    if (hypot(p.x - r, p.y - b) <= rad) return CropDragHandle.BOTTOM_RIGHT

    if (p.y in (t - rad)..(b + rad) && abs(p.x - l) <= rad * 0.75f) return CropDragHandle.LEFT
    if (p.y in (t - rad)..(b + rad) && abs(p.x - r) <= rad * 0.75f) return CropDragHandle.RIGHT
    if (p.x in (l - rad)..(r + rad) && abs(p.y - t) <= rad * 0.75f) return CropDragHandle.TOP
    if (p.x in (l - rad)..(r + rad) && abs(p.y - b) <= rad * 0.75f) return CropDragHandle.BOTTOM

    if (p.x in l..r && p.y in t..b) return CropDragHandle.MOVE
    return CropDragHandle.NONE
}

private fun applyHandleDelta(
    handle: CropDragHandle,
    l: Float,
    t: Float,
    r: Float,
    b: Float,
    dx: Float,
    dy: Float,
    minW: Float,
    minH: Float,
    lockedNormAspect: Float?
): FloatArray {
    if (handle == CropDragHandle.MOVE) {
        val w = r - l
        val h = b - t
        val nl = (l + dx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val nt = (t + dy).coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return floatArrayOf(nl, nt, nl + w, nt + h)
    }

    if (lockedNormAspect == null) {
        var nl = l
        var nt = t
        var nr = r
        var nb = b
        when (handle) {
            CropDragHandle.TOP_LEFT -> {
                nl = (l + dx).coerceIn(0f, r - minW)
                nt = (t + dy).coerceIn(0f, b - minH)
            }
            CropDragHandle.TOP_RIGHT -> {
                nr = (r + dx).coerceIn(l + minW, 1f)
                nt = (t + dy).coerceIn(0f, b - minH)
            }
            CropDragHandle.BOTTOM_LEFT -> {
                nl = (l + dx).coerceIn(0f, r - minW)
                nb = (b + dy).coerceIn(t + minH, 1f)
            }
            CropDragHandle.BOTTOM_RIGHT -> {
                nr = (r + dx).coerceIn(l + minW, 1f)
                nb = (b + dy).coerceIn(t + minH, 1f)
            }
            CropDragHandle.LEFT -> nl = (l + dx).coerceIn(0f, r - minW)
            CropDragHandle.RIGHT -> nr = (r + dx).coerceIn(l + minW, 1f)
            CropDragHandle.TOP -> nt = (t + dy).coerceIn(0f, b - minH)
            CropDragHandle.BOTTOM -> nb = (b + dy).coerceIn(t + minH, 1f)
            else -> {}
        }
        return floatArrayOf(nl, nt, nr, nb)
    }

    // Aspect-locked resize: (width / height) == lockedNormAspect
    val aspect = lockedNormAspect.coerceAtLeast(0.05f)
    when (handle) {
        CropDragHandle.BOTTOM_RIGHT, CropDragHandle.RIGHT, CropDragHandle.BOTTOM -> {
            val maxW = min(1f - l, (1f - t) * aspect)
            val proposedW = if (handle == CropDragHandle.BOTTOM) (b + dy - t) * aspect else (r + dx - l)
            val w = proposedW.coerceIn(minW, maxW.coerceAtLeast(minW))
            val h = w / aspect
            return floatArrayOf(l, t, (l + w).coerceAtMost(1f), (t + h).coerceAtMost(1f))
        }
        CropDragHandle.TOP_LEFT, CropDragHandle.LEFT, CropDragHandle.TOP -> {
            val maxW = min(r, b * aspect)
            val proposedW = if (handle == CropDragHandle.TOP) (b - (t + dy)) * aspect else (r - (l + dx))
            val w = proposedW.coerceIn(minW, maxW.coerceAtLeast(minW))
            val h = w / aspect
            return floatArrayOf((r - w).coerceAtLeast(0f), (b - h).coerceAtLeast(0f), r, b)
        }
        CropDragHandle.TOP_RIGHT -> {
            val maxW = min(1f - l, b * aspect)
            val w = (r + dx - l).coerceIn(minW, maxW.coerceAtLeast(minW))
            val h = w / aspect
            return floatArrayOf(l, (b - h).coerceAtLeast(0f), (l + w).coerceAtMost(1f), b)
        }
        CropDragHandle.BOTTOM_LEFT -> {
            val maxW = min(r, (1f - t) * aspect)
            val w = (r - (l + dx)).coerceIn(minW, maxW.coerceAtLeast(minW))
            val h = w / aspect
            return floatArrayOf((r - w).coerceAtLeast(0f), t, r, (t + h).coerceAtMost(1f))
        }
        else -> return floatArrayOf(l, t, r, b)
    }
}
