package com.zametki.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zametki.app.data.ChecklistItem
import com.zametki.app.data.NoteChecklistBlock
import com.zametki.app.util.LinkifyHelper
import com.zametki.app.util.UrlHighlightVisualTransformation
import com.zametki.app.util.openUrlOnLinkTap
import kotlin.math.roundToInt

/**
 * Positioned checklist block placed anywhere on the 2D note canvas (above, below, left, or right of photos).
 * Supports toggling checkboxes, adding/removing items, and colored clickable URL links inside items.
 */
@Composable
fun FreeformChecklistBlockItem(
    block: NoteChecklistBlock,
    newlyAddedItemId: String?,
    canvasWidthDp: Float,
    dynamicMaxWidthDp: Float,
    accentColor: Color,
    linkColor: Color,
    textColor: Color,
    mutedColor: Color,
    onFocusConsumed: () -> Unit,
    onItemFocused: (itemId: String) -> Unit,
    onItemUnfocused: (itemId: String) -> Unit,
    onToggleChecked: (itemId: String) -> Unit,
    onItemTextChange: (itemId: String, newText: String) -> Unit,
    onAddNextItem: (afterItemId: String?) -> Unit,
    onRemoveItem: (itemId: String) -> Unit,
    onHeightMeasured: (heightDp: Float) -> Unit
) {
    val density = LocalDensity.current
    val safeCanvasW = canvasWidthDp.coerceAtLeast(240f)
    val effectiveMaxWidthDp = dynamicMaxWidthDp.coerceIn(
        110f,
        (safeCanvasW - block.xDp - 12f).coerceAtLeast(110f)
    )
    var anyItemFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .zIndex(if (anyItemFocused) 9f else 3.5f)
            .offset {
                IntOffset(
                    x = with(density) { block.xDp.dp.toPx() }.roundToInt(),
                    y = with(density) { block.yDp.dp.toPx() }.roundToInt()
                )
            }
            .widthIn(min = 110.dp, max = effectiveMaxWidthDp.dp)
            .onSizeChanged { sz ->
                onHeightMeasured(sz.height / density.density)
            },
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        block.items.forEach { item ->
            key(item.id) {
                CanvasChecklistRow(
                    item = item,
                    shouldRequestFocus = newlyAddedItemId == item.id,
                    onFocusConsumed = onFocusConsumed,
                    accentColor = accentColor,
                    linkColor = linkColor,
                    textColor = textColor,
                    mutedColor = mutedColor,
                    onFocused = {
                        anyItemFocused = true
                        onItemFocused(item.id)
                    },
                    onUnfocused = {
                        anyItemFocused = false
                        onItemUnfocused(item.id)
                    },
                    onToggleChecked = { onToggleChecked(item.id) },
                    onTextChange = { newText -> onItemTextChange(item.id, newText) },
                    onNextPressed = { onAddNextItem(item.id) },
                    onRemove = { onRemoveItem(item.id) }
                )
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .clickable { onAddNextItem(null) }
                .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = "Добавить пункт",
                color = mutedColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun CanvasChecklistRow(
    item: ChecklistItem,
    shouldRequestFocus: Boolean,
    onFocusConsumed: () -> Unit,
    accentColor: Color,
    linkColor: Color,
    textColor: Color,
    mutedColor: Color,
    onFocused: () -> Unit,
    onUnfocused: () -> Unit,
    onToggleChecked: () -> Unit,
    onTextChange: (String) -> Unit,
    onNextPressed: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val boxShape = RoundedCornerShape(5.5.dp)
    var isFocused by remember { mutableStateOf(false) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    LaunchedEffect(shouldRequestFocus) {
        if (shouldRequestFocus) {
            runCatching {
                focusRequester.requestFocus()
                keyboard?.show()
            }
            onFocusConsumed()
        }
    }

    val urlTransformation = remember(linkColor, item.isChecked) {
        UrlHighlightVisualTransformation(
            linkColor = linkColor,
            strikeThrough = item.isChecked
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(boxShape)
                .then(
                    if (item.isChecked) {
                        Modifier.background(accentColor)
                    } else {
                        Modifier.border(1.6.dp, textColor.copy(alpha = 0.8f), boxShape)
                    }
                )
                .clickable(onClick = onToggleChecked),
            contentAlignment = Alignment.Center
        ) {
            if (item.isChecked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color(0xFF0A1D13),
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(9.dp))

        Box(modifier = Modifier.weight(1f)) {
            if (item.text.isEmpty()) {
                Text(
                    text = "Пункт списка",
                    color = mutedColor.copy(alpha = 0.65f),
                    fontSize = 14.5.sp
                )
            }
            BasicTextField(
                value = item.text,
                onValueChange = onTextChange,
                singleLine = true,
                visualTransformation = urlTransformation,
                onTextLayout = { textLayoutResult = it },
                textStyle = TextStyle(
                    color = if (item.isChecked) mutedColor else textColor,
                    fontSize = 14.5.sp,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { onNextPressed() }
                ),
                cursorBrush = SolidColor(accentColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .openUrlOnLinkTap(
                        text = item.text,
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

        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(26.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Удалить пункт",
                tint = mutedColor,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
