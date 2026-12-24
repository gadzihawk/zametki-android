package com.zametki.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zametki.app.data.NoteTextBlock
import kotlin.math.roundToInt

/**
 * Free-form editable text block positioned at (block.xDp, block.yDp) on the note canvas.
 * Allows writing anywhere: above, below, to the left, or to the right of photos,
 * and can also be dragged by its subtle top handle when focused.
 */
@Composable
fun FreeformTextBlockItem(
    block: NoteTextBlock,
    shouldRequestFocus: Boolean,
    showPlaceholderIfEmpty: Boolean,
    canvasWidthDp: Float,
    dynamicMaxWidthDp: Float,
    accentColor: Color,
    textColor: Color,
    mutedColor: Color,
    onFocusConsumed: () -> Unit,
    onFocused: () -> Unit,
    onUnfocused: () -> Unit,
    onTextChange: (String) -> Unit,
    onPositionCommit: (newXDp: Float, newYDp: Float) -> Unit,
    onHeightMeasured: (heightDp: Float) -> Unit,
    onDeleteBlock: () -> Unit,
    onDraggingStateChange: (Boolean) -> Unit
) {
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }

    var liveX by remember(block.id) { mutableFloatStateOf(block.xDp) }
    var liveY by remember(block.id) { mutableFloatStateOf(block.yDp) }

    LaunchedEffect(block.xDp, block.yDp) {
        liveX = block.xDp
        liveY = block.yDp
    }

    var tfValue by remember(block.id) {
        mutableStateOf(
            TextFieldValue(
                text = block.text,
                selection = TextRange(block.text.length)
            )
        )
    }
    if (tfValue.text != block.text) {
        tfValue = tfValue.copy(text = block.text)
    }

    LaunchedEffect(shouldRequestFocus) {
        if (shouldRequestFocus) {
            runCatching {
                focusRequester.requestFocus()
                keyboard?.show()
            }
            onFocusConsumed()
        }
    }

    val safeCanvasW = canvasWidthDp.coerceAtLeast(240f)
    val effectiveMaxWidthDp = dynamicMaxWidthDp.coerceIn(64f, (safeCanvasW - liveX - 12f).coerceAtLeast(64f))

    val currentOnCommitPos by rememberUpdatedState(onPositionCommit)
    val currentOnDragState by rememberUpdatedState(onDraggingStateChange)

    Column(
        modifier = Modifier
            .zIndex(if (isFocused) 8f else 3f)
            .offset {
                IntOffset(
                    x = with(density) { liveX.dp.toPx() }.roundToInt(),
                    y = with(density) { liveY.dp.toPx() }.roundToInt()
                )
            }
            .widthIn(min = 64.dp, max = effectiveMaxWidthDp.dp)
            .onSizeChanged { sz ->
                onHeightMeasured(sz.height / density.density)
            }
    ) {
        // Subtle drag handle bar shown above non-default focused blocks so users can slide text blocks freely too
        if (isFocused && (liveY > 24f || liveX > 32f || block.text.isNotBlank())) {
            Row(
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .pointerInput(block.id, safeCanvasW) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            currentOnDragState(true)
                            var moved = false
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    val pan = event.calculatePan()
                                    if (pan != Offset.Zero) {
                                        liveX = (liveX + pan.x / density.density)
                                            .coerceIn(8f, (safeCanvasW - 72f).coerceAtLeast(8f))
                                        liveY = (liveY + pan.y / density.density).coerceAtLeast(2f)
                                        moved = true
                                    }
                                    event.changes.forEach { ch ->
                                        if (ch.positionChanged()) ch.consume()
                                    }
                                } while (event.changes.any { it.pressed })
                            } finally {
                                currentOnDragState(false)
                                if (moved) {
                                    currentOnCommitPos(liveX, liveY)
                                }
                            }
                        }
                    }
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.DragIndicator,
                    contentDescription = "Переместить текст",
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
                if (block.text.isNotBlank()) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Удалить блок текста",
                        tint = mutedColor,
                        modifier = Modifier
                            .size(13.dp)
                            .pointerInput(block.id) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    down.consume()
                                    val up = awaitPointerEvent()
                                    if (up.changes.none { it.pressed }) {
                                        onDeleteBlock()
                                    }
                                }
                            }
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            if (tfValue.text.isEmpty() && (isFocused || showPlaceholderIfEmpty)) {
                Text(
                    text = if (showPlaceholderIfEmpty && !isFocused) {
                        "Текст заметки..."
                    } else {
                        "Введите текст..."
                    },
                    style = TextStyle(
                        fontSize = 14.8.sp,
                        lineHeight = 21.sp
                    ),
                    color = mutedColor.copy(alpha = 0.6f)
                )
            }

            BasicTextField(
                value = tfValue,
                onValueChange = { newVal ->
                    tfValue = newVal
                    onTextChange(newVal.text)
                },
                textStyle = TextStyle(
                    color = textColor,
                    fontSize = 14.8.sp,
                    lineHeight = 21.sp
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                ),
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { fs ->
                        val nowFocused = fs.isFocused
                        if (isFocused != nowFocused) {
                            isFocused = nowFocused
                            if (nowFocused) onFocused() else onUnfocused()
                        }
                    }
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}
