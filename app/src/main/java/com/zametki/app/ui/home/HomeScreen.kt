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
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zametki.app.data.CategoryEntity
import com.zametki.app.ui.components.LayoutToggleIcon
import com.zametki.app.ui.components.NoteCard
import com.zametki.app.ui.components.ThemeToggleIcon
import com.zametki.app.ui.components.UprightPushPinIcon
import com.zametki.app.ui.theme.LocalZametkiColors
import com.zametki.app.ui.theme.NoteCardPalette
import kotlinx.coroutines.launch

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
                    shape = RoundedCornerShape(20.dp),
                    color = extColors.fabBg,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(end = 4.dp, bottom = 6.dp)
                        .size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Новая заметка",
                            tint = extColors.fabIcon,
                            modifier = Modifier.size(34.dp)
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
            // 1. Header: either normal "Заметки" bar OR Multi-Selection bar with Settings button
            AnimatedContent(
                targetState = state.isSelectionMode,
                label = "header_mode"
            ) { inSelectionMode ->
                if (inSelectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { viewModel.clearSelection() }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Отменить выделение",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Text(
                                text = "Выбрано: ${state.selectedNoteIds.size}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(onClick = { viewModel.selectAllVisibleNotes() }) {
                                Icon(
                                    imageVector = Icons.Outlined.SelectAll,
                                    contentDescription = "Выбрать все",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            Surface(
                                onClick = { showSelectionSettingsSheet = true },
                                shape = RoundedCornerShape(18.dp),
                                color = extColors.chipSelectedBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "Настройки выбранных заметок",
                                        tint = extColors.chipSelectedText,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Настройки",
                                        color = extColors.chipSelectedText,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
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
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(onClick = { viewModel.toggleLayoutMode() }) {
                                LayoutToggleIcon(
                                    isGrid = state.settings.isGridLayout,
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            IconButton(onClick = { viewModel.toggleTheme() }) {
                                ThemeToggleIcon(
                                    isDarkTheme = state.settings.isDarkTheme,
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
            }

            // 2. Pill Search Bar (text-only search, no voice button)
            SearchBarPill(
                query = state.searchQuery,
                onQueryChange = viewModel::onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Horizontal Category Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "cat_all") {
                    CategoryChip(
                        label = "Все",
                        isSelected = state.selectedCategoryId == null,
                        onClick = { viewModel.onSelectCategory(null) }
                    )
                }

                items(
                    items = state.categories,
                    key = { "cat_${it.id}" }
                ) { category ->
                    CategoryChip(
                        label = category.name,
                        isSelected = state.selectedCategoryId == category.id,
                        onClick = { viewModel.onSelectCategory(category.id) },
                        onLongClick = { editingCategory = category }
                    )
                }

                item(key = "cat_add_button") {
                    AddCategoryChip(
                        onClick = { showCreateCategoryDialog = true }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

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
                        bottom = 104.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalItemSpacing = 12.dp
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

    // Create Category Dialog (from filter bar)
    if (showCreateCategoryDialog) {
        CreateCategoryDialog(
            onDismiss = { showCreateCategoryDialog = false },
            onConfirm = { name ->
                viewModel.addCategory(name, selectAfterCreate = true)
                showCreateCategoryDialog = false
            }
        )
    }

    // Create Category Dialog (for selected notes batch assignment)
    if (showCreateCategoryForSelectionDialog) {
        CreateCategoryDialog(
            onDismiss = { showCreateCategoryForSelectionDialog = false },
            onConfirm = { name ->
                viewModel.createCategoryAndAssignSelected(name)
                showCreateCategoryForSelectionDialog = false
            }
        )
    }

    // Edit / Delete Category Dialog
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

    // Multi-Selection Batch Actions Menu (opened when user presses "Настройки")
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

@Composable
private fun SearchBarPill(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extColors = LocalZametkiColors.current

    Row(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(extColors.searchBarBg)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = "Поиск",
            tint = extColors.searchBarIcon,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Поиск по заметкам",
                    color = extColors.searchBarPlaceholder,
                    fontSize = 16.sp
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 16.sp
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
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Очистить поиск",
                    tint = extColors.searchBarIcon,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val extColors = LocalZametkiColors.current
    val bg = if (isSelected) extColors.chipSelectedBg else extColors.chipUnselectedBg
    val contentColor = if (isSelected) extColors.chipSelectedText else extColors.chipUnselectedText

    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun AddCategoryChip(
    onClick: () -> Unit
) {
    val extColors = LocalZametkiColors.current
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(extColors.chipUnselectedBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Добавить категорию",
                tint = extColors.chipUnselectedText,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Категория",
                color = extColors.chipUnselectedText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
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
        Spacer(modifier = Modifier.height(8.dp))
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
        title = { Text("Новая категория") },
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
        title = { Text("Категория «${category.name}»") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Название") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "При удалении категории сами заметки не удаляются и остаются во вкладке «Все».",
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
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Действия с выбранными ($selectedCount)",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(16.dp))

            // 1. Batch Color Picker
            Text(
                text = "Изменить цвет карточек",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(NoteCardPalette.presets, key = { it.index }) { spec ->
                    val swatchBg = if (extColors.isDark) spec.darkBg else spec.lightBg
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(swatchBg)
                            .border(1.5.dp, extColors.divider, CircleShape)
                            .clickable { onSelectColor(spec.index) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 2. Batch Category Assignment
            Text(
                text = "Переместить в категорию",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "batch_cat_none") {
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(extColors.chipUnselectedBg)
                            .clickable { onAssignCategory(null) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Без категории",
                            color = extColors.chipUnselectedText,
                            fontSize = 13.5.sp
                        )
                    }
                }
                items(categories, key = { "batch_cat_${it.id}" }) { cat ->
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(extColors.chipUnselectedBg)
                            .clickable { onAssignCategory(cat.id) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.name,
                            color = extColors.chipUnselectedText,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                item(key = "batch_cat_new") {
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, extColors.divider, RoundedCornerShape(18.dp))
                            .clickable(onClick = onCreateNewCategory)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = extColors.chipUnselectedText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Новая",
                                color = extColors.chipUnselectedText,
                                fontSize = 13.5.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Batch Pin / Unpin
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onApplyPin)
                    .padding(vertical = 14.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UprightPushPinIcon(
                    tint = MaterialTheme.colorScheme.onSurface,
                    filled = shouldPin,
                    sizeDp = 21.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = if (shouldPin) "Закрепить выбранные" else "Открепить выбранные",
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            // 4. Batch Delete
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onDeleteSelected)
                    .padding(vertical = 14.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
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
