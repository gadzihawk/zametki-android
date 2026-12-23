package com.zametki.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zametki.app.data.CategoryEntity
import com.zametki.app.ui.components.LayoutToggleIcon
import com.zametki.app.ui.components.NoteCard
import com.zametki.app.ui.components.ThemeToggleIcon
import com.zametki.app.ui.components.UprightPushPinIcon
import com.zametki.app.ui.theme.LocalZametkiColors
import com.zametki.app.ui.theme.NoteCardPalette
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenNewNote: (preselectedCategoryId: Long?) -> Unit,
    onOpenExistingNote: (noteId: Long) -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extColors = LocalZametkiColors.current
    val scope = rememberCoroutineScope()

    var showCreateCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var showCreateCategoryForSelectionDialog by rememberSaveable { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showSelectionSettingsSheet by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = state.isSelectionMode) {
        viewModel.clearSelection()
    }

    Scaffold(
        containerColor = extColors.appBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        },
        floatingActionButton = {
            if (!state.isSelectionMode) {
                Surface(
                    onClick = {
                        onOpenNewNote(state.selectedCategoryId)
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = extColors.fabBg,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(end = 4.dp, bottom = 6.dp)
                        .size(58.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Новая заметка",
                            tint = extColors.fabIcon,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(extColors.appBackground)
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            // 1. Header: either normal "Заметки" bar OR single-line Multi-Selection bar with Settings button
            AnimatedContent(
                targetState = state.isSelectionMode,
                label = "header_mode"
            ) { inSelectionMode ->
                if (inSelectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.clearSelection() },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Отменить выделение",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Выбрано: ${state.selectedNoteIds.size}",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { viewModel.selectAllVisibleNotes() },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SelectAll,
                                    contentDescription = "Выбрать все",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            Surface(
                                onClick = { showSelectionSettingsSheet = true },
                                shape = RoundedCornerShape(16.dp),
                                color = extColors.chipSelectedBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "Настройки выбранных заметок",
                                        tint = extColors.chipSelectedText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Настройки",
                                        color = extColors.chipSelectedText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Заметки",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(onClick = { viewModel.toggleLayoutMode() }) {
                                LayoutToggleIcon(
                                    isGrid = state.settings.isGridLayout,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.toggleTheme() }) {
                                ThemeToggleIcon(
                                    isDarkTheme = state.settings.isDarkTheme,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Compact Pill Search Bar
            SearchBarPill(
                query = state.searchQuery,
                onQueryChange = viewModel::onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(11.dp))

            // 3. Horizontal Drag-to-Reorder Category Filter Chips
            ReorderableCategoriesBar(
                categories = state.categories,
                selectedCategoryId = state.selectedCategoryId,
                onSelectCategory = viewModel::onSelectCategory,
                onReorderCategories = viewModel::reorderCategories,
                onEditCategory = { editingCategory = it },
                onAddCategoryClick = { showCreateCategoryDialog = true }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 4. Staggered Grid (2 columns) or List (1 column) of Notes
            if (state.isReady && state.notes.isEmpty()) {
                EmptyNotesPlaceholder(
                    isSearching = state.searchQuery.isNotBlank() || state.selectedCategoryId != null,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp)
                )
            } else {
                val columns = if (state.settings.isGridLayout) 2 else 1
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 2.dp,
                        bottom = 96.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalItemSpacing = 10.dp
                ) {
                    items(
                        items = state.notes,
                        key = { it.id }
                    ) { note ->
                        val isCardSelected = state.selectedNoteIds.contains(note.id)
                        NoteCard(
                            note = note,
                            isGridLayout = state.settings.isGridLayout,
                            isSelectionMode = state.isSelectionMode,
                            isSelected = isCardSelected,
                            onClick = {
                                if (state.isSelectionMode) {
                                    viewModel.toggleNoteSelection(note.id)
                                } else {
                                    onOpenExistingNote(note.id)
                                }
                            },
                            onLongClick = {
                                viewModel.toggleNoteSelection(note.id)
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    if (showCreateCategoryDialog) {
        CreateCategoryDialog(
            onDismiss = { showCreateCategoryDialog = false },
            onConfirm = { name ->
                viewModel.addCategory(name, selectAfterCreate = true)
                showCreateCategoryDialog = false
            }
        )
    }

    if (showCreateCategoryForSelectionDialog) {
        CreateCategoryDialog(
            onDismiss = { showCreateCategoryForSelectionDialog = false },
            onConfirm = { name ->
                viewModel.createCategoryAndAssignSelected(name)
                showCreateCategoryForSelectionDialog = false
            }
        )
    }

    editingCategory?.let { cat ->
        ManageCategoryDialog(
            category = cat,
            onDismiss = { editingCategory = null },
            onRename = { newName ->
                viewModel.renameCategory(cat, newName)
                editingCategory = null
            },
            onDelete = {
                viewModel.deleteCategory(cat)
                editingCategory = null
            }
        )
    }

    if (showSelectionSettingsSheet && state.isSelectionMode) {
        val selectedNotes = remember(state.notes, state.selectedNoteIds) {
            state.notes.filter { state.selectedNoteIds.contains(it.id) }
        }
        val shouldPinBatch = remember(selectedNotes) {
            selectedNotes.isEmpty() || selectedNotes.any { !it.isPinned }
        }

        MultiNoteActionsSheet(
            selectedCount = state.selectedNoteIds.size,
            shouldPin = shouldPinBatch,
            categories = state.categories,
            onDismiss = { showSelectionSettingsSheet = false },
            onApplyPin = {
                showSelectionSettingsSheet = false
                viewModel.setPinForSelectedNotes(shouldPinBatch)
            },
            onSelectColor = { colorIdx ->
                showSelectionSettingsSheet = false
                viewModel.setColorForSelectedNotes(colorIdx)
            },
            onAssignCategory = { catId ->
                showSelectionSettingsSheet = false
                viewModel.setCategoryForSelectedNotes(catId)
            },
            onCreateNewCategory = {
                showSelectionSettingsSheet = false
                showCreateCategoryForSelectionDialog = true
            },
            onDeleteSelected = {
                showSelectionSettingsSheet = false
                viewModel.deleteSelectedNotesWithUndo { deletedCount ->
                    scope.launch {
                        val msg = if (deletedCount == 1) {
                            "Заметка удалена"
                        } else {
                            "Удалено заметок: $deletedCount"
                        }
                        val res = snackbarHostState.showSnackbar(
                            message = msg,
                            actionLabel = "Отменить",
                            duration = SnackbarDuration.Short
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            viewModel.undoDelete()
                        }
                    }
                }
            }
        )
    }
}

/**
 * Horizontal categories bar supporting:
 * - Tap to filter by category
 * - Long-press + horizontal drag to freely reorder categories (persisted to SQLite)
 * - Long-press without dragging to rename or delete a category
 */
@Composable
private fun ReorderableCategoriesBar(
    categories: List<CategoryEntity>,
    selectedCategoryId: Long?,
    onSelectCategory: (Long?) -> Unit,
    onReorderCategories: (List<CategoryEntity>) -> Unit,
    onEditCategory: (CategoryEntity) -> Unit,
    onAddCategoryClick: () -> Unit
) {
    val extColors = LocalZametkiColors.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val gapPx = with(density) { 8.dp.toPx() }
    val scrollState = rememberScrollState()

    var localList by remember { mutableStateOf(categories) }
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val itemWidthsPx = remember { mutableStateMapOf<Long, Float>() }

    LaunchedEffect(categories, draggedId) {
        if (draggedId == null) {
            localList = categories
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState, enabled = draggedId == null)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Fixed "Все" pill at start
        CategoryChipPill(
            label = "Все",
            isSelected = selectedCategoryId == null,
            isDragging = false,
            onClick = { onSelectCategory(null) }
        )

        // User-orderable categories
        localList.forEach { category ->
            key(category.id) {
                val isDraggingThis = draggedId == category.id

                Box(
                    modifier = Modifier
                        .zIndex(if (isDraggingThis) 10f else 1f)
                        .onSizeChanged { sz ->
                            itemWidthsPx[category.id] = sz.width.toFloat()
                        }
                        .graphicsLayer {
                            if (isDraggingThis) {
                                translationX = dragOffsetX
                                scaleX = 1.07f
                                scaleY = 1.07f
                            }
                        }
                        .pointerInput(category.id) {
                            var maxAbsMoved = 0f
                            var didSwapAny = false

                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggedId = category.id
                                    dragOffsetX = 0f
                                    maxAbsMoved = 0f
                                    didSwapAny = false
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetX += dragAmount.x
                                    maxAbsMoved = maxOf(maxAbsMoved, abs(dragOffsetX))

                                    val curIdx = localList.indexOfFirst { it.id == category.id }
                                    if (curIdx != -1) {
                                        // Check swap right
                                        if (dragOffsetX > 0f && curIdx < localList.lastIndex) {
                                            val rightCat = localList[curIdx + 1]
                                            val rightW = itemWidthsPx[rightCat.id] ?: 160f
                                            val threshold = (rightW + gapPx) * 0.55f
                                            if (dragOffsetX > threshold) {
                                                val mut = localList.toMutableList()
                                                mut[curIdx] = rightCat
                                                mut[curIdx + 1] = localList[curIdx]
                                                localList = mut
                                                dragOffsetX -= (rightW + gapPx)
                                                didSwapAny = true
                                                haptics.performHapticFeedback(
                                                    HapticFeedbackType.TextHandleMove
                                                )
                                            }
                                        } else if (dragOffsetX < 0f && curIdx > 0) {
                                            // Check swap left
                                            val leftCat = localList[curIdx - 1]
                                            val leftW = itemWidthsPx[leftCat.id] ?: 160f
                                            val threshold = -((leftW + gapPx) * 0.55f)
                                            if (dragOffsetX < threshold) {
                                                val mut = localList.toMutableList()
                                                mut[curIdx] = leftCat
                                                mut[curIdx - 1] = localList[curIdx]
                                                localList = mut
                                                dragOffsetX += (leftW + gapPx)
                                                didSwapAny = true
                                                haptics.performHapticFeedback(
                                                    HapticFeedbackType.TextHandleMove
                                                )
                                            }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    val finalOrder = localList
                                    draggedId = null
                                    dragOffsetX = 0f
                                    if (didSwapAny) {
                                        onReorderCategories(finalOrder)
                                    } else if (maxAbsMoved < with(density) { 10.dp.toPx() }) {
                                        // Long-press & release in place opens rename/delete modal
                                        onEditCategory(category)
                                    }
                                },
                                onDragCancel = {
                                    val finalOrder = localList
                                    draggedId = null
                                    dragOffsetX = 0f
                                    if (didSwapAny) {
                                        onReorderCategories(finalOrder)
                                    }
                                }
                            )
                        }
                ) {
                    CategoryChipPill(
                        label = category.name,
                        isSelected = selectedCategoryId == category.id,
                        isDragging = isDraggingThis,
                        onClick = { onSelectCategory(category.id) }
                    )
                }
            }
        }

        // "+ Категория" chip at end
        Box(
            modifier = Modifier
                .height(35.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(extColors.chipUnselectedBg)
                .clickable(onClick = onAddCategoryClick)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Добавить категорию",
                    tint = extColors.chipUnselectedText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "Категория",
                    color = extColors.chipUnselectedText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun CategoryChipPill(
    label: String,
    isSelected: Boolean,
    isDragging: Boolean,
    onClick: () -> Unit
) {
    val extColors = LocalZametkiColors.current
    val bg = if (isSelected) extColors.chipSelectedBg else extColors.chipUnselectedBg
    val contentColor = if (isSelected) extColors.chipSelectedText else extColors.chipUnselectedText
    val pillShape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .height(35.dp)
            .then(
                if (isDragging) {
                    Modifier
                        .shadow(8.dp, pillShape)
                        .border(1.8.dp, extColors.chipSelectedBg, pillShape)
                } else {
                    Modifier
                }
            )
            .clip(pillShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 13.5.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SearchBarPill(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extColors = LocalZametkiColors.current

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(extColors.searchBarBg)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = "Поиск",
            tint = extColors.searchBarIcon,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Поиск по заметкам",
                    color = extColors.searchBarPlaceholder,
                    fontSize = 14.5.sp,
                    maxLines = 1
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 14.5.sp
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }

        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Очистить поиск",
                    tint = extColors.searchBarIcon,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyNotesPlaceholder(
    isSearching: Boolean,
    modifier: Modifier = Modifier
) {
    val extColors = LocalZametkiColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isSearching) "Ничего не найдено" else "Пока нет заметок",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isSearching) {
                "Попробуйте изменить поисковый запрос или выбрать категорию «Все»"
            } else {
                "Нажмите на кнопку «+» внизу справа, чтобы создать первую заметку"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = extColors.searchBarPlaceholder,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun CreateCategoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новая категория", fontSize = 18.sp) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Название категории") },
                placeholder = { Text("Например: Учёба, Поездки") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank()
            ) {
                Text("Создать")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun ManageCategoryDialog(
    category: CategoryEntity,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit
) {
    var text by rememberSaveable(category.id) { mutableStateOf(category.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Категория «${category.name}»", fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Название") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Совет: чтобы поменять порядок категорий, зажмите чип категории на главном экране и перетащите влево или вправо.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (text.isNotBlank()) onRename(text.trim()) },
                enabled = text.isNotBlank()
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) {
                    Text("Отмена")
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultiNoteActionsSheet(
    selectedCount: Int,
    shouldPin: Boolean,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onApplyPin: () -> Unit,
    onSelectColor: (Int) -> Unit,
    onAssignCategory: (Long?) -> Unit,
    onCreateNewCategory: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    val extColors = LocalZametkiColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = extColors.sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Действия с выбранными ($selectedCount)",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Изменить цвет карточек",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(NoteCardPalette.presets, key = { it.index }) { spec ->
                    val swatchBg = if (extColors.isDark) spec.darkBg else spec.lightBg
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(swatchBg)
                            .border(1.5.dp, extColors.divider, CircleShape)
                            .clickable { onSelectColor(spec.index) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Переместить в категорию",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "batch_cat_none") {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(extColors.chipUnselectedBg)
                            .clickable { onAssignCategory(null) }
                            .padding(horizontal = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Без категории",
                            color = extColors.chipUnselectedText,
                            fontSize = 13.sp
                        )
                    }
                }
                items(categories, key = { "batch_cat_${it.id}" }) { cat ->
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(extColors.chipUnselectedBg)
                            .clickable { onAssignCategory(cat.id) }
                            .padding(horizontal = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.name,
                            color = extColors.chipUnselectedText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                item(key = "batch_cat_new") {
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .border(1.dp, extColors.divider, RoundedCornerShape(17.dp))
                            .clickable(onClick = onCreateNewCategory)
                            .padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = extColors.chipUnselectedText,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Новая",
                                color = extColors.chipUnselectedText,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onApplyPin)
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UprightPushPinIcon(
                    tint = MaterialTheme.colorScheme.onSurface,
                    filled = shouldPin,
                    sizeDp = 19.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = if (shouldPin) "Закрепить выбранные" else "Открепить выбранные",
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onDeleteSelected)
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Удалить выбранные ($selectedCount)",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
