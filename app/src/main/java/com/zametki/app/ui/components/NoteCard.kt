package com.zametki.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zametki.app.data.ChecklistItem
import com.zametki.app.data.NoteUiModel
import com.zametki.app.ui.editor.COVER_CARD_ASPECT_RATIO
import com.zametki.app.ui.theme.LocalZametkiColors
import com.zametki.app.ui.theme.NoteCardPalette
import com.zametki.app.util.DateFormatter
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: NoteUiModel,
    isGridLayout: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extColors = LocalZametkiColors.current
    val cardColors = remember(note.colorIndex, extColors.isDark) {
        NoteCardPalette.resolve(note.colorIndex, extColors.isDark)
    }
    val cardShape = RoundedCornerShape(18.dp)
    val timestampText = remember(note.updatedAt) {
        DateFormatter.formatNoteTimestamp(note.updatedAt)
    }

    val selectionBorderModifier = when {
        isSelected -> Modifier.border(2.3.dp, extColors.chipSelectedBg, cardShape)
        !extColors.isDark -> Modifier.border(1.dp, cardColors.border, cardShape)
        else -> Modifier
    }

    val cover = note.coverConfig
    if (cover != null) {
        CoverPhotoNoteCard(
            note = note,
            coverImagePath = cover.croppedPath,
            isGridLayout = isGridLayout,
            isSelectionMode = isSelectionMode,
            isSelected = isSelected,
            selectionAccent = extColors.chipSelectedBg,
            selectionCheckTint = extColors.chipSelectedText,
            accentColor = cardColors.accent,
            isDarkTheme = extColors.isDark,
            borderModifier = selectionBorderModifier,
            timestampText = timestampText,
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = modifier
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardColors.background)
            .then(selectionBorderModifier)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        if (note.decorationType == 1) {
            OpenBookDecoration(
                tint = cardColors.accent.copy(alpha = if (extColors.isDark) 0.70f else 0.52f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 9.dp, bottom = 9.dp)
                    .size(width = 84.dp, height = 50.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp)
        ) {
            if (note.title.isNotBlank() || note.isPinned || isSelectionMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = note.title.ifBlank { "Без названия" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.8.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (note.title.isBlank()) cardColors.muted else cardColors.title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (isSelectionMode) {
                        Spacer(modifier = Modifier.width(6.dp))
                        SelectionBadge(
                            isSelected = isSelected,
                            accentColor = extColors.chipSelectedBg,
                            checkTint = extColors.chipSelectedText,
                            outlineColor = cardColors.muted
                        )
                    } else if (note.isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        UprightPushPinIcon(
                            tint = cardColors.accent,
                            sizeDp = 16.dp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (note.photos.isNotEmpty()) {
                val firstPhoto = note.photos.first()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isGridLayout) 124.dp else 172.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.14f))
                ) {
                    NotePhotoAsyncImage(
                        path = firstPhoto.path,
                        contentDescription = note.title,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (note.photos.size > 1) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.62f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "+${note.photos.size - 1}",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (note.checklist.isNotEmpty()) {
                val visibleItems = if (isGridLayout) note.checklist.take(6) else note.checklist.take(8)
                Column(
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    visibleItems.forEach { item ->
                        CardChecklistPreviewRow(
                            item = item,
                            accentColor = cardColors.accent,
                            textColor = cardColors.body,
                            mutedColor = cardColors.muted
                        )
                    }
                    val remaining = note.checklist.size - visibleItems.size
                    if (remaining > 0) {
                        Text(
                            text = "+ ещё $remaining",
                            color = cardColors.muted,
                            fontSize = 11.5.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (note.content.isNotBlank()) {
                val maxLines = when {
                    note.photos.isNotEmpty() || note.checklist.isNotEmpty() -> 3
                    isGridLayout -> 6
                    else -> 4
                }
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    ),
                    color = cardColors.body,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(11.dp))
            }

            Text(
                text = timestampText,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.2.sp),
                color = cardColors.muted
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverPhotoNoteCard(
    note: NoteUiModel,
    coverImagePath: String,
    isGridLayout: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    selectionAccent: Color,
    selectionCheckTint: Color,
    accentColor: Color,
    isDarkTheme: Boolean,
    borderModifier: Modifier,
    timestampText: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(18.dp)
    val sizeModifier = if (isGridLayout) {
        Modifier
            .fillMaxWidth()
            .aspectRatio(COVER_CARD_ASPECT_RATIO)
    } else {
        Modifier
            .fillMaxWidth()
            .height(220.dp)
    }

    Box(
        modifier = modifier
            .then(sizeModifier)
            .clip(cardShape)
            .background(Color(0xFF282236))
            .then(borderModifier)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        NotePhotoAsyncImage(
            path = coverImagePath,
            contentDescription = note.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.50f),
                        0.26f to Color.Black.copy(alpha = 0.18f),
                        0.55f to Color.Transparent,
                        0.80f to Color.Black.copy(alpha = 0.16f),
                        1.0f to Color.Black.copy(alpha = 0.55f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(13.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = note.title.ifBlank { "Заметка" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (isSelectionMode) {
                        Spacer(modifier = Modifier.width(6.dp))
                        SelectionBadge(
                            isSelected = isSelected,
                            accentColor = selectionAccent,
                            checkTint = selectionCheckTint,
                            outlineColor = Color.White.copy(alpha = 0.85f)
                        )
                    } else if (note.isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        UprightPushPinIcon(
                            tint = if (isDarkTheme) accentColor else Color(0xFFD6B4FC),
                            sizeDp = 16.dp
                        )
                    }
                }
                if (note.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = note.content,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.2.sp),
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = timestampText,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.2.sp),
                color = Color.White.copy(alpha = 0.86f)
            )
        }
    }
}

@Composable
private fun SelectionBadge(
    isSelected: Boolean,
    accentColor: Color,
    checkTint: Color,
    outlineColor: Color
) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .then(
                if (isSelected) {
                    Modifier.background(accentColor)
                } else {
                    Modifier
                        .background(Color.Black.copy(alpha = 0.16f))
                        .border(1.6.dp, outlineColor, CircleShape)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Выбрано",
                tint = checkTint,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun CardChecklistPreviewRow(
    item: ChecklistItem,
    accentColor: Color,
    textColor: Color,
    mutedColor: Color
) {
    val boxShape = RoundedCornerShape(5.dp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(17.dp)
                .clip(boxShape)
                .then(
                    if (item.isChecked) {
                        Modifier.background(accentColor)
                    } else {
                        Modifier.border(1.5.dp, textColor.copy(alpha = 0.80f), boxShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (item.isChecked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color(0xFF0A1D13),
                    modifier = Modifier.size(12.5.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = item.text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.5.sp,
                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
            ),
            color = if (item.isChecked) mutedColor else textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NotePhotoAsyncImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val model: Any = remember(path) {
        if (path.startsWith("file:///android_asset/") || path.startsWith("content://")) {
            path
        } else {
            File(path)
        }
    }
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(model)
            .crossfade(true)
            .build(),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
    )
}
