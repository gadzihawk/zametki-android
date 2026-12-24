package com.zametki.app.ui.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zametki.app.data.NoteTextBlock
import com.zametki.app.util.LinkifyHelper
import com.zametki.app.util.UrlHighlightVisualTransformation
import com.zametki.app.util.openUrlOnLinkTap
import kotlin.math.roundToInt

/**
 * Clean, distraction-free editable text block positioned at (block.xDp, block.yDp) on the note canvas.
 * Highlights URLs in color live while typing and opens them when tapped.
 */
@Composable
fun FreeformTextBlockItem(
    block: NoteTextBlock,
    shouldRequestFocus: Boolean,
    showPlaceholderIfEmpty: Boolean,
    canvasWidthDp: Float,
    dynamicMaxWidthDp: Float,
    accentColor: Color,
    linkColor: Color,
    textColor: Color,
    mutedColor: Color,
    onFocusConsumed: () -> Unit,
    onFocused: () -> Unit,
    onUnfocused: () -> Unit,
    onTextChange: (String) -> Unit,
    onHeightMeasured: (heightDp: Float) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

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
    val effectiveMaxWidthDp = dynamicMaxWidthDp.coerceIn(
        64f,
        (safeCanvasW - block.xDp - 12f).coerceAtLeast(64f)
    )
    val urlTransformation = remember(linkColor) {
        UrlHighlightVisualTransformation(linkColor = linkColor)
    }

    Box(
        modifier = Modifier
            .zIndex(if (isFocused) 8f else 3f)
            .offset {
                IntOffset(
                    x = with(density) { block.xDp.dp.toPx() }.roundToInt(),
                    y = with(density) { block.yDp.dp.toPx() }.roundToInt()
                )
            }
            .widthIn(min = 64.dp, max = effectiveMaxWidthDp.dp)
            .onSizeChanged { sz ->
                onHeightMeasured(sz.height / density.density)
            }
    ) {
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
            visualTransformation = urlTransformation,
            onTextLayout = { textLayoutResult = it },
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
                .openUrlOnLinkTap(
                    text = tfValue.text,
                    isFieldFocused = isFocused,
                    getLayout = { textLayoutResult },
                    onOpenUrl = { url -> LinkifyHelper.openUrl(context, url) }
                )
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
}
