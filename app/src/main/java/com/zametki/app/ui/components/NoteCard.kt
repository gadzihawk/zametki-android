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
    val cardShape = RoundedCornerShape(20.dp)
    val timestampText = remember(note.updatedAt) {
        DateFormatter.formatNoteTimestamp(note.updatedAt)
    }

    val selectionBorderModifier = when {
        isSelected -> Modifier.border(2.6.dp, extColors.chipSelectedBg, cardShape)
        !extColors.isDark -> Modifier.border(1.dp, cardColors.border, cardShape)
        else -> Modifier
    }

    // Cover photo card style (displays exact user-cropped cover region)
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
                tint = cardColors.accent.copy(alpha = if (extColors.isDark) 0.72f else 0.55f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 10.dp)
                    .size(width = 96.dp, height = 58.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Title + Pinned Pushpin (or Selection Indicator when in multi-selection mode)
            if (note.title.isNotBlank() || note.isPinned || isSelectionMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = note.title.ifBlank { "Без названия" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 19.5.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (note.title.isBlank()) cardColors.muted else cardColors.title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (isSelectionMode) {
                        Spacer(modifier = Modifier.width(8.dp))
                        SelectionBadge(
                            isSelected = isSelected,
                            accentColor = extColors.chipSelectedBg,
                            checkTint = extColors.chipSelectedText,
                            outlineColor = cardColors.muted
                        )
                    } else if (note.isPinned) {
                        Spacer(modifier = Modifier.width(8.dp))
                        UprightPushPinIcon(
                            tint = cardColors.accent,
                            sizeDp = 18.dp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Inset rounded preview of attached note photos (when no full-card cover is set)
            if (note.photos.isNotEmpty()) {
                val firstPhoto = note.photos.first()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isGridLayout) 136.dp else 184.dp)
                        .clip(RoundedCornerShape(13.dp))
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
                                .padding(8.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.62f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "+${note.photos.size - 1}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Read-only Checklist preview (Requirement 4: checkboxes are only interactive inside the note editor)
            if (note.checklist.isNotEmpty()) {
                val visibleItems = if (isGridLayout) note.checklist.take(6) else note.checklist.take(8)
                Column(
                    verticalArrangement = Arrangement.spacedBy(9.dp)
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
                            fontSize = 12.5.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Plain text content preview
            if (note.content.isNotBlank()) {
                val maxLines = when {
                    note.photos.isNotEmpty() || note.checklist.isNotEmpty() -> 3
                    isGridLayout -> 6
                    else -> 4
                }
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.5.sp,
                        lineHeight = 22.sp
                    ),
                    color = cardColors.body,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Timestamp footer
            Text(
                text = timestampText,
                style = MaterialTheme.typography.labelMedium,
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
    val cardShape = RoundedCornerShape(20.dp)
    val sizeModifier = if (isGridLayout) {
        Modifier
            .fillMaxWidth()
            .aspectRatio(COVER_CARD_ASPECT_RATIO)
    } else {
        Modifier
            .fillMaxWidth()
            .height(236.dp)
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
        // Fill entire card with the user-cropped cover image so the selected region matches 1:1
        NotePhotoAsyncImage(
            path = coverImagePath,
            contentDescription = note.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Legibility gradient for title at top and date at bottom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.52f),
                        0.28f to Color.Black.copy(alpha = 0.22f),
                        0.55f to Color.Transparent,
                        0.80f to Color.Black.copy(alpha = 0.18f),
                        1.0f to Color.Black.copy(alpha = 0.58f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = note.title.ifBlank { "Заметка" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 20.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (isSelectionMode) {
                        Spacer(modifier = Modifier.width(8.dp))
                        SelectionBadge(
                            isSelected = isSelected,
                            accentColor = selectionAccent,
                            checkTint = selectionCheckTint,
                            outlineColor = Color.White.copy(alpha = 0.85f)
                        )
                    } else if (note.isPinned) {
                        Spacer(modifier = Modifier.width(8.dp))
                        UprightPushPinIcon(
                            tint = if (isDarkTheme) accentColor else Color(0xFFD6B4FC),
                            sizeDp = 18.dp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                if (note.content.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = note.content,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = timestampText,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.88f)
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
            .size(23.dp)
            .clip(CircleShape)
            .then(
                if (isSelected) {
                    Modifier.background(accentColor)
                } else {
                    Modifier
                        .background(Color.Black.copy(alpha = 0.22f))
                        .border(1.8.dp, outlineColor, CircleShape)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Выбрано",
                tint = checkTint,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * Pure read-only checklist row preview on the main screen card (no independent click handler).
 */
@Composable
private fun CardChecklistPreviewRow(
    item: ChecklistItem,
    accentColor: Color,
    textColor: Color,
    mutedColor: Color
) {
    val boxShape = RoundedCornerShape(6.dp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(21.dp)
                .clip(boxShape)
                .then(
                    if (item.isChecked) {
                        Modifier.background(accentColor)
                    } else {
                        Modifier.border(1.7.dp, textColor.copy(alpha = 0.85f), boxShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (item.isChecked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color(0xFF0A1D13),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = item.text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.5.sp,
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
