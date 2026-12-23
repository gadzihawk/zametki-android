package com.zametki.app.ui.editor

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zametki.app.data.ChecklistItem
import com.zametki.app.ui.components.NotePhotoAsyncImage
import com.zametki.app.ui.components.OpenBookDecoration
import com.zametki.app.ui.components.UprightPushPinIcon
import com.zametki.app.ui.home.CreateCategoryDialog
import com.zametki.app.ui.theme.LocalZametkiColors
import com.zametki.app.ui.theme.NoteCardPalette
import com.zametki.app.util.DateFormatter
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    viewModel: NoteEditorViewModel,
    onNavigateBack: () -> Unit,
    onDeleteExistingNote: (Long) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    val extColors = LocalZametkiColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cardColors = remember(state.colorIndex, extColors.isDark) {
        NoteCardPalette.resolve(state.colorIndex, extColors.isDark)
    }
    val editorBg = remember(state.colorIndex, extColors.isDark, cardColors) {
        if (state.colorIndex == 0) extColors.appBackground else cardColors.background
    }

    var showColorStrip by rememberSaveable { mutableStateOf(false) }
    var showPhotoSourceSheet by rememberSaveable { mutableStateOf(false) }
    var photoPickerForCover by rememberSaveable { mutableStateOf(false) }
    var showNewCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var fullscreenPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }

    // Disable vertical scroll while dragging or resizing a free-form photo so gestures never conflict
    var isManipulatingPhoto by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.flushSaveAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val handleBack = {
        viewModel.flushSaveAsync()
        onNavigateBack()
    }

    BackHandler(onBack = handleBack)

    // In-note free-form photos gallery picker
    val multipleNotePhotosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importNotePhotosFromGallery(uris)
        }
    }

    val fallbackMultiplePhotosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importNotePhotosFromGallery(uris)
        }
    }

    // Cover photo gallery picker (single image -> opens CoverRegionPickerDialog)
    val coverPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importCoverSourceFromGallery(uri)
        }
    }

    val fallbackCoverLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.importCoverSourceFromGallery(uri)
        }
    }

    // Camera capture (works for either in-note photo or cover photo)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        viewModel.onCameraCaptureResult(success)
    }

    Scaffold(
        containerColor = editorBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(editorBg)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = handleBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            tint = cardColors.title
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Cover setup / adjust button
                        IconButton(
                            onClick = {
                                val currentCover = state.coverConfig
                                if (currentCover != null) {
                                    viewModel.openCoverRegionPickerForPath(currentCover.sourcePath)
                                } else {
                                    photoPickerForCover = true
                                    showPhotoSourceSheet = true
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Wallpaper,
                                contentDescription = "Обложка заметки",
                                tint = if (state.coverConfig != null) cardColors.accent else cardColors.title
                            )
                        }

                        // Pin toggle
                        IconButton(onClick = { viewModel.togglePin() }) {
                            UprightPushPinIcon(
                                tint = if (state.isPinned) cardColors.accent else cardColors.muted,
                                filled = state.isPinned,
                                sizeDp = 21.dp
                            )
                        }

                        // Color palette strip toggle
                        IconButton(onClick = { showColorStrip = !showColorStrip }) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = "Цвет карточки",
                                tint = if (showColorStrip) cardColors.accent else cardColors.title
                            )
                        }

                        // Delete note
                        IconButton(
                            onClick = {
                                val existingId = viewModel.markDeletedAndGetId()
                                if (existingId != null) {
                                    onDeleteExistingNote(existingId)
                                } else {
                                    onNavigateBack()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Удалить заметку",
                                tint = cardColors.title
                            )
                        }
                    }
                }

                // Expandable Color Picker Strip
                AnimatedVisibility(
                    visible = showColorStrip,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(NoteCardPalette.presets, key = { it.index }) { spec ->
                                val swatchBg = if (extColors.isDark) spec.darkBg else spec.lightBg
                                val swatchAccent = if (extColors.isDark) spec.darkAccent else spec.lightAccent
                                val isSelected = state.colorIndex == spec.index

                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(swatchBg)
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) swatchAccent else cardColors.muted.copy(alpha = 0.45f),
                                            shape = CircleShape
                                        )
                                        .clickable { viewModel.selectColor(spec.index) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = spec.nameRu,
                                            tint = swatchAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            item(key = "book_decor_toggle") {
                                val active = state.decorationType == 1
                                Box(
                                    modifier = Modifier
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(19.dp))
                                        .background(
                                            if (active) cardColors.accent.copy(alpha = 0.22f)
                                            else Color.Black.copy(alpha = 0.12f)
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (active) cardColors.accent else cardColors.muted.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(19.dp)
                                        )
                                        .clickable { viewModel.toggleBookDecoration() }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoStories,
                                            contentDescription = "Иллюстрация книги",
                                            tint = if (active) cardColors.accent else cardColors.body,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Узор",
                                            fontSize = 13.sp,
                                            color = if (active) cardColors.accent else cardColors.body
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            EditorBottomToolbar(
                updatedAt = state.updatedAt,
                textColor = cardColors.title,
                mutedColor = cardColors.muted,
                containerColor = editorBg,
                onToggleColors = { showColorStrip = !showColorStrip },
                onAddChecklistItem = { viewModel.addChecklistItem() },
                onAddPhotoToNote = {
                    photoPickerForCover = false
                    showPhotoSourceSheet = true
                },
                onSetCoverPhoto = {
                    val existingCover = state.coverConfig
                    if (existingCover != null) {
                        viewModel.openCoverRegionPickerForPath(existingCover.sourcePath)
                    } else {
                        photoPickerForCover = true
                        showPhotoSourceSheet = true
                    }
                }
            )
        }
    ) { innerPadding ->
        val scrollState = rememberScrollState()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(editorBg)
                .padding(innerPadding)
        ) {
            if (state.decorationType == 1) {
                OpenBookDecoration(
                    tint = cardColors.accent.copy(alpha = 0.25f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 24.dp)
                        .size(width = 140.dp, height = 85.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState, enabled = !isManipulatingPhoto)
            ) {
                // 1. Category selector pills
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "editor_cat_none") {
                        EditorCategoryPill(
                            label = "Без категории",
                            selected = state.categoryId == null,
                            accentColor = cardColors.accent,
                            textColor = cardColors.body,
                            mutedColor = cardColors.muted,
                            onClick = { viewModel.selectCategory(null) }
                        )
                    }
                    items(categories, key = { "editor_cat_${it.id}" }) { cat ->
                        EditorCategoryPill(
                            label = cat.name,
                            selected = state.categoryId == cat.id,
                            accentColor = cardColors.accent,
                            textColor = cardColors.body,
                            mutedColor = cardColors.muted,
                            onClick = { viewModel.selectCategory(cat.id) }
                        )
                    }
                    item(key = "editor_cat_new") {
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    1.dp,
                                    cardColors.muted.copy(alpha = 0.4f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable { showNewCategoryDialog = true }
                                .padding(horizontal = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Новая категория",
                                    tint = cardColors.body,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Категория",
                                    fontSize = 12.5.sp,
                                    color = cardColors.body
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 2. Active Cover Status Banner (allows adjusting visible region or changing/removing cover)
                state.coverConfig?.let { cover ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (extColors.isDark) Color.White.copy(alpha = 0.07f)
                                else Color.Black.copy(alpha = 0.05f)
                            )
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NotePhotoAsyncImage(
                            path = cover.croppedPath,
                            contentDescription = "Обложка заметки",
                            modifier = Modifier
                                .size(width = 44.dp, height = 58.dp)
                                .clip(RoundedCornerShape(9.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Обложка карточки",
                                color = cardColors.title,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Нажмите «Область», чтобы настроить кадр",
                                color = cardColors.muted,
                                fontSize = 12.sp
                            )
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(cardColors.accent.copy(alpha = 0.20f))
                                .clickable {
                                    viewModel.openCoverRegionPickerForPath(cover.sourcePath)
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Crop,
                                contentDescription = "Выбрать область",
                                tint = cardColors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Область",
                                color = cardColors.accent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { viewModel.removeCover() },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Убрать обложку",
                                tint = cardColors.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (state.isProcessingImage) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = cardColors.accent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Обработка изображения...",
                            fontSize = 13.sp,
                            color = cardColors.body
                        )
                    }
                }

                // 3. Note Title Input
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    if (state.title.isEmpty()) {
                        Text(
                            text = "Заголовок",
                            style = TextStyle(
                                fontSize = 25.sp,
                                lineHeight = 31.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = cardColors.muted.copy(alpha = 0.7f)
                        )
                    }
                    BasicTextField(
                        value = state.title,
                        onValueChange = viewModel::updateTitle,
                        textStyle = TextStyle(
                            color = cardColors.title,
                            fontSize = 25.sp,
                            lineHeight = 31.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next
                        ),
                        cursorBrush = SolidColor(cardColors.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 4. Unified Note Workspace Canvas (Checklist + Text + Free-form Movable & Resizable Photos)
                val maxPhotoBottomDp = remember(state.photos) {
                    state.photos.maxOfOrNull { it.yDp + it.heightDp + 160f } ?: 0f
                }
                val workspaceMinHeight = max(520f, maxPhotoBottomDp).dp

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = workspaceMinHeight)
                        .pointerInput(state.selectedPhotoId) {
                            if (state.selectedPhotoId != null) {
                                detectTapGestures {
                                    viewModel.selectPhoto(null)
                                }
                            }
                        }
                ) {
                    val canvasWidthDp = maxWidth.value

                    // Underlying Checklist + Body Text layer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 80.dp)
                    ) {
                        if (state.checklist.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                state.checklist.forEach { item ->
                                    EditorChecklistRow(
                                        item = item,
                                        shouldRequestFocus = state.newlyAddedChecklistId == item.id,
                                        onFocusConsumed = viewModel::consumeNewlyAddedChecklistFocus,
                                        accentColor = cardColors.accent,
                                        textColor = cardColors.body,
                                        mutedColor = cardColors.muted,
                                        onToggleChecked = {
                                            viewModel.selectPhoto(null)
                                            viewModel.toggleChecklistItem(item.id)
                                        },
                                        onTextChange = { newText ->
                                            viewModel.updateChecklistItemText(item.id, newText)
                                        },
                                        onNextPressed = {
                                            viewModel.addChecklistItem(afterItemId = item.id)
                                        },
                                        onRemove = { viewModel.removeChecklistItem(item.id) }
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            viewModel.selectPhoto(null)
                                            viewModel.addChecklistItem()
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = cardColors.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Добавить пункт",
                                        color = cardColors.muted,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        // Multi-line Note Body Text
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .defaultMinSize(minHeight = 360.dp)
                        ) {
                            if (state.content.isEmpty()) {
                                Text(
                                    text = if (state.checklist.isEmpty()) {
                                        "Текст заметки..."
                                    } else {
                                        "Дополнительная заметка..."
                                    },
                                    style = TextStyle(
                                        fontSize = 17.sp,
                                        lineHeight = 24.sp
                                    ),
                                    color = cardColors.muted.copy(alpha = 0.65f)
                                )
                            }
                            BasicTextField(
                                value = state.content,
                                onValueChange = {
                                    if (state.selectedPhotoId != null) {
                                        viewModel.selectPhoto(null)
                                    }
                                    viewModel.updateContent(it)
                                },
                                textStyle = TextStyle(
                                    color = cardColors.body,
                                    fontSize = 17.sp,
                                    lineHeight = 24.sp
                                ),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences
                                ),
                                cursorBrush = SolidColor(cardColors.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 360.dp)
                            )
                        }
                    }

                    // Free-form Movable & Resizable Photos Layer
                    state.photos.forEach { photo ->
                        FreeformPhotoItem(
                            photo = photo,
                            isSelected = state.selectedPhotoId == photo.id,
                            canvasWidthDp = canvasWidthDp,
                            accentColor = cardColors.accent,
                            onSelect = { viewModel.selectPhoto(photo.id) },
                            onInteractionStateChange = { active ->
                                isManipulatingPhoto = active
                            },
                            onTransformCommit = { x, y, w, h ->
                                viewModel.updatePhotoTransform(photo.id, x, y, w, h)
                            },
                            onSetAsCover = {
                                viewModel.openCoverRegionPickerForPath(photo.path)
                            },
                            onOpenFullscreen = {
                                fullscreenPhotoPath = photo.path
                            },
                            onDelete = {
                                viewModel.removePhoto(photo.id)
                            }
                        )
                    }
                }
            }
        }
    }

    // Photo source chooser sheet (works for both "Добавить фото в заметку" and "Обложка заметки")
    if (showPhotoSourceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPhotoSourceSheet = false },
            containerColor = extColors.sheetBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (photoPickerForCover) {
                        "Выбрать фото для обложки"
                    } else {
                        "Добавить фото в заметку"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (photoPickerForCover) {
                        "После выбора откроется настройка видимой области обложки"
                    } else {
                        "Фото можно свободно перемещать и менять его размер пальцами"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val forCover = photoPickerForCover
                            showPhotoSourceSheet = false
                            if (forCover) {
                                runCatching {
                                    coverPhotoLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }.onFailure {
                                    fallbackCoverLauncher.launch("image/*")
                                }
                            } else {
                                runCatching {
                                    multipleNotePhotosLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }.onFailure {
                                    fallbackMultiplePhotosLauncher.launch("image/*")
                                }
                            }
                        }
                        .padding(vertical = 14.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text("Выбрать из галереи", style = MaterialTheme.typography.bodyLarge)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val forCover = photoPickerForCover
                            showPhotoSourceSheet = false
                            runCatching {
                                val uri = viewModel.prepareCameraCaptureUri(forCover = forCover)
                                cameraLauncher.launch(uri)
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    "Камера недоступна на устройстве",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .padding(vertical = 14.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text("Сделать снимок камерой", style = MaterialTheme.typography.bodyLarge)
                }

                if (photoPickerForCover && state.coverConfig != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showPhotoSourceSheet = false
                                viewModel.removeCover()
                            }
                            .padding(vertical = 14.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = "Убрать текущую обложку",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Cover Region Picker Dialog (Requirement 5)
    state.pendingCoverCropSourcePath?.let { srcPath ->
        CoverRegionPickerDialog(
            sourcePath = srcPath,
            initialConfig = state.coverConfig,
            noteTitlePreview = state.title,
            mediaStorage = viewModel.repository.mediaStorage,
            onDismiss = viewModel::dismissCoverRegionPicker,
            onConfirmRegion = { l, t, r, b ->
                viewModel.applyCoverCrop(srcPath, l, t, r, b)
            }
        )
    }

    if (showNewCategoryDialog) {
        CreateCategoryDialog(
            onDismiss = { showNewCategoryDialog = false },
            onConfirm = { name ->
                viewModel.createAndAssignCategory(name)
                showNewCategoryDialog = false
            }
        )
    }

    fullscreenPhotoPath?.let { photoPath ->
        FullScreenPhotoDialog(
            path = photoPath,
            onDismiss = { fullscreenPhotoPath = null }
        )
    }
}

@Composable
private fun EditorCategoryPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    textColor: Color,
    mutedColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accentColor else Color.Transparent)
            .then(
                if (!selected) {
                    Modifier.border(1.dp, mutedColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color(0xFF0A1A12) else textColor
        )
    }
}

@Composable
private fun EditorChecklistRow(
    item: ChecklistItem,
    shouldRequestFocus: Boolean,
    onFocusConsumed: () -> Unit,
    accentColor: Color,
    textColor: Color,
    mutedColor: Color,
    onToggleChecked: () -> Unit,
    onTextChange: (String) -> Unit,
    onNextPressed: () -> Unit,
    onRemove: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val boxShape = RoundedCornerShape(6.dp)

    LaunchedEffect(shouldRequestFocus) {
        if (shouldRequestFocus) {
            runCatching { focusRequester.requestFocus() }
            onFocusConsumed()
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(23.dp)
                .clip(boxShape)
                .then(
                    if (item.isChecked) {
                        Modifier.background(accentColor)
                    } else {
                        Modifier.border(1.8.dp, textColor.copy(alpha = 0.8f), boxShape)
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
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Box(modifier = Modifier.weight(1f)) {
            if (item.text.isEmpty()) {
                Text(
                    text = "Пункт списка",
                    color = mutedColor.copy(alpha = 0.65f),
                    fontSize = 16.5.sp
                )
            }
            BasicTextField(
                value = item.text,
                onValueChange = onTextChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = if (item.isChecked) mutedColor else textColor,
                    fontSize = 16.5.sp,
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
                    .focusRequester(focusRequester)
            )
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Удалить пункт",
                tint = mutedColor,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun EditorBottomToolbar(
    updatedAt: Long,
    textColor: Color,
    mutedColor: Color,
    containerColor: Color,
    onToggleColors: () -> Unit,
    onAddChecklistItem: () -> Unit,
    onAddPhotoToNote: () -> Unit,
    onSetCoverPhoto: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(containerColor)
            .navigationBarsPadding()
            .imePadding()
    ) {
        HorizontalDivider(color = mutedColor.copy(alpha = 0.18f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onAddChecklistItem) {
                    Icon(
                        imageVector = Icons.Outlined.CheckBox,
                        contentDescription = "Список с галочками",
                        tint = textColor
                    )
                }
                IconButton(onClick = onAddPhotoToNote) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = "Добавить фото в заметку",
                        tint = textColor
                    )
                }
                IconButton(onClick = onSetCoverPhoto) {
                    Icon(
                        imageVector = Icons.Outlined.Wallpaper,
                        contentDescription = "Обложка заметки",
                        tint = textColor
                    )
                }
                IconButton(onClick = onToggleColors) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = "Цвет карточки",
                        tint = textColor
                    )
                }
            }

            Text(
                text = DateFormatter.formatNoteTimestamp(updatedAt),
                color = mutedColor,
                fontSize = 12.sp,
                modifier = Modifier.padding(end = 10.dp)
            )
        }
    }
}

@Composable
private fun FullScreenPhotoDialog(
    path: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 4f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                }
        ) {
            NotePhotoAsyncImage(
                path = path,
                contentDescription = "Просмотр фотографии",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Закрыть",
                    tint = Color.White
                )
            }
        }
    }
}
