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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cardColors = remember(state.colorIndex, extColors.isDark) {
        NoteCardPalette.resolve(state.colorIndex, extColors.isDark)
    }
    val editorBg = remember(state.colorIndex, extColors.isDark, cardColors) {
        if (state.colorIndex == 0) extColors.appBackground else cardColors.background
    }

    var showColorStrip by rememberSaveable { mutableStateOf(false) }
    var showNotePhotoSheet by rememberSaveable { mutableStateOf(false) }
    var showCoverOptionsSheet by rememberSaveable { mutableStateOf(false) }
    var showNewCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var fullscreenPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }

    var isManipulatingCanvasElement by remember { mutableStateOf(false) }
    val textBlockHeightsDp = remember { mutableStateMapOf<String, Float>() }

    // Tracks whether the current touch gesture began on a photo (so touching anywhere outside immediately clears photo selection!)
    var photoTouchToken by remember { mutableLongStateOf(0L) }
    var photoWasSelectedBeforeCurrentTap by remember { mutableStateOf(false) }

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

    BackHandler(
        enabled = state.pendingCoverCropSourcePath == null && fullscreenPhotoPath == null,
        onBack = handleBack
    )

    val multipleNotePhotosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            focusManager.clearFocus()
            viewModel.importNotePhotosFromGallery(uris)
        }
    }

    val fallbackMultiplePhotosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            focusManager.clearFocus()
            viewModel.importNotePhotosFromGallery(uris)
        }
    }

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

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        viewModel.onCameraCaptureResult(success)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Global deselection detector: runs on Final pass after any child photo had a chance to increment photoTouchToken.
            // If a pointer pressed down anywhere outside all photos while a photo was selected, immediately clear selection!
            .pointerInput(state.selectedPhotoId) {
                awaitEachGesture {
                    val tokenAtStart = photoTouchToken
                    awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                    val hadSelected = state.selectedPhotoId != null
                    photoWasSelectedBeforeCurrentTap = hadSelected
                    if (hadSelected) {
                        // Wait until children process Initial/Main passes in this frame
                        val finalEvent = awaitPointerEvent(pass = PointerEventPass.Final)
                        if (photoTouchToken == tokenAtStart && finalEvent.changes.any { it.pressed }) {
                            viewModel.selectPhoto(null)
                        }
                    }
                }
            }
    ) {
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
                            .padding(horizontal = 6.dp, vertical = 4.dp),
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
                            // Top Cover Icon: single clean entry point for all cover configuration (Requirement 3)
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    showCoverOptionsSheet = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Wallpaper,
                                    contentDescription = "Обложка карточки",
                                    tint = if (state.coverConfig != null) cardColors.accent else cardColors.title,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            IconButton(onClick = { viewModel.togglePin() }) {
                                UprightPushPinIcon(
                                    tint = if (state.isPinned) cardColors.accent else cardColors.muted,
                                    filled = state.isPinned,
                                    sizeDp = 19.dp
                                )
                            }

                            IconButton(onClick = { showColorStrip = !showColorStrip }) {
                                Icon(
                                    imageVector = Icons.Outlined.Palette,
                                    contentDescription = "Цвет карточки",
                                    tint = if (showColorStrip) cardColors.accent else cardColors.title,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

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
                                    tint = cardColors.title,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showColorStrip,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(NoteCardPalette.presets, key = { it.index }) { spec ->
                                    val swatchBg = if (extColors.isDark) spec.darkBg else spec.lightBg
                                    val swatchAccent = if (extColors.isDark) spec.darkAccent else spec.lightAccent
                                    val isSelected = state.colorIndex == spec.index

                                    Box(
                                        modifier = Modifier
                                            .size(35.dp)
                                            .clip(CircleShape)
                                            .background(swatchBg)
                                            .border(
                                                width = if (isSelected) 2.3.dp else 1.dp,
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
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                item(key = "book_decor_toggle") {
                                    val active = state.decorationType == 1
                                    Box(
                                        modifier = Modifier
                                            .height(35.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(
                                                if (active) cardColors.accent.copy(alpha = 0.22f)
                                                else Color.Black.copy(alpha = 0.12f)
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (active) cardColors.accent else cardColors.muted.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(18.dp)
                                            )
                                            .clickable { viewModel.toggleBookDecoration() }
                                            .padding(horizontal = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Outlined.AutoStories,
                                                contentDescription = "Иллюстрация книги",
                                                tint = if (active) cardColors.accent else cardColors.body,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "Узор",
                                                fontSize = 12.sp,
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
                        focusManager.clearFocus()
                        showNotePhotoSheet = true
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
                        tint = cardColors.accent.copy(alpha = 0.24f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp, bottom = 20.dp)
                            .size(width = 124.dp, height = 75.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState, enabled = !isManipulatingCanvasElement)
                ) {
                    // 1. Category selector pills
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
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
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .border(
                                        1.dp,
                                        cardColors.muted.copy(alpha = 0.4f),
                                        RoundedCornerShape(15.dp)
                                    )
                                    .clickable { showNewCategoryDialog = true }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Новая категория",
                                        tint = cardColors.body,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Категория",
                                        fontSize = 12.sp,
                                        color = cardColors.body
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (state.isProcessingImage) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = cardColors.accent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Обработка изображения...",
                                fontSize = 12.5.sp,
                                color = cardColors.body
                            )
                        }
                    }

                    // 2. Note Title Input (no redundant cover banner inside note body!)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        if (state.title.isEmpty()) {
                            Text(
                                text = "Заголовок",
                                style = TextStyle(
                                    fontSize = 20.5.sp,
                                    lineHeight = 26.sp,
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
                                fontSize = 20.5.sp,
                                lineHeight = 26.sp,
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

                    Spacer(modifier = Modifier.height(10.dp))

                    // 3. Optional Checklist Section
                    if (state.checklist.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    .clickable { viewModel.addChecklistItem() }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = cardColors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Добавить пункт",
                                    color = cardColors.muted,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // 4. True 2D Free-Form Note Canvas:
                    // Tap ANYWHERE (above, below, left, or right of photos) to write right at that position!
                    val maxPhotoBottomDp = remember(state.photos) {
                        state.photos.maxOfOrNull { it.yDp + it.heightDp + 220f } ?: 0f
                    }
                    val maxTextBottomDp = state.textBlocks.maxOfOrNull { b ->
                        val h = textBlockHeightsDp[b.id] ?: ((b.text.count { it == '\n' } + 1) * 24f)
                        b.yDp + h + 200f
                    } ?: 0f
                    val workspaceMinHeight = max(560f, max(maxPhotoBottomDp, maxTextBottomDp)).dp

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = workspaceMinHeight)
                    ) {
                        val canvasWidthDp = maxWidth.value

                        // Background Tap-Anywhere Surface
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .pointerInput(canvasWidthDp) {
                                    detectTapGestures { tapOffsetPx ->
                                        if (photoWasSelectedBeforeCurrentTap) {
                                            // First tap after editing a photo simply dismisses photo selection cleanly (Requirement 1)
                                            viewModel.selectPhoto(null)
                                            focusManager.clearFocus()
                                        } else {
                                            // Tap anywhere on empty canvas spawns & focuses a text block right there (Requirement 2)!
                                            val tapXDp = tapOffsetPx.x / density.density
                                            val tapYDp = tapOffsetPx.y / density.density
                                            viewModel.placeOrFocusTextBlockAt(
                                                tapXDp = tapXDp,
                                                tapYDp = tapYDp,
                                                canvasWidthDp = canvasWidthDp
                                            )
                                        }
                                    }
                                }
                        ) {
                            // Subtle hint when canvas is completely empty
                            if (state.textBlocks.none { it.text.isNotBlank() } &&
                                state.photos.isEmpty() &&
                                state.checklist.isEmpty() &&
                                state.textBlocks.isEmpty()
                            ) {
                                Text(
                                    text = "Текст заметки...",
                                    style = TextStyle(fontSize = 14.8.sp, lineHeight = 21.sp),
                                    color = cardColors.muted.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(start = 18.dp, top = 8.dp)
                                )
                            }
                        }

                        // Free-form Text Blocks Layer (above, below, left, or right of photos!)
                        state.textBlocks.forEachIndexed { idx, block ->
                            key(block.id) {
                                val blockHeight = textBlockHeightsDp[block.id] ?: 26f
                                val liveMaxWidthDp = remember(
                                    block.xDp,
                                    block.yDp,
                                    block.widthDp,
                                    blockHeight,
                                    state.photos,
                                    canvasWidthDp
                                ) {
                                    computeLiveBlockWidthDp(
                                        blockX = block.xDp,
                                        blockY = block.yDp,
                                        blockH = blockHeight,
                                        explicitWidth = block.widthDp,
                                        canvasWidthDp = canvasWidthDp,
                                        photos = state.photos
                                    )
                                }

                                FreeformTextBlockItem(
                                    block = block,
                                    shouldRequestFocus = state.focusedTextBlockId == block.id,
                                    showPlaceholderIfEmpty = idx == 0 &&
                                        state.textBlocks.size == 1 &&
                                        state.photos.isEmpty() &&
                                        state.checklist.isEmpty(),
                                    canvasWidthDp = canvasWidthDp,
                                    dynamicMaxWidthDp = liveMaxWidthDp,
                                    accentColor = cardColors.accent,
                                    textColor = cardColors.body,
                                    mutedColor = cardColors.muted,
                                    onFocusConsumed = viewModel::consumeTextBlockFocusRequest,
                                    onFocused = {
                                        viewModel.selectPhoto(null)
                                    },
                                    onUnfocused = {
                                        viewModel.onTextBlockUnfocused(block.id)
                                    },
                                    onTextChange = { newText ->
                                        viewModel.updateTextBlockText(block.id, newText)
                                    },
                                    onPositionCommit = { nx, ny ->
                                        viewModel.updateTextBlockPosition(
                                            block.id,
                                            nx,
                                            ny,
                                            canvasWidthDp
                                        )
                                    },
                                    onHeightMeasured = { hDp ->
                                        textBlockHeightsDp[block.id] = hDp
                                    },
                                    onDeleteBlock = {
                                        viewModel.removeTextBlock(block.id)
                                    },
                                    onDraggingStateChange = { dragging ->
                                        isManipulatingCanvasElement = dragging
                                    }
                                )
                            }
                        }

                        // Free-form Movable, Resizable & 360° Rotatable Photos Layer
                        state.photos.forEach { photo ->
                            key(photo.id) {
                                FreeformPhotoItem(
                                    photo = photo,
                                    isSelected = state.selectedPhotoId == photo.id,
                                    canvasWidthDp = canvasWidthDp,
                                    accentColor = cardColors.accent,
                                    onNotifyPhotoPointerDown = {
                                        photoTouchToken++
                                    },
                                    onSelect = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                        viewModel.selectPhoto(photo.id)
                                    },
                                    onInteractionStateChange = { active ->
                                        isManipulatingCanvasElement = active
                                    },
                                    onTransformCommit = { x, y, w, h, rot ->
                                        viewModel.updatePhotoTransform(photo.id, x, y, w, h, rot)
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
        }

        // In-window Cover Region Picker Overlay
        state.pendingCoverCropSourcePath?.let { srcPath ->
            CoverRegionPickerOverlay(
                sourcePath = srcPath,
                initialConfig = state.coverConfig,
                mediaStorage = viewModel.repository.mediaStorage,
                onDismiss = viewModel::dismissCoverRegionPicker,
                onConfirmRegion = { l, t, r, b ->
                    viewModel.applyCoverCrop(srcPath, l, t, r, b)
                }
            )
        }

        // In-window Fullscreen Photo Viewer Overlay
        fullscreenPhotoPath?.let { photoPath ->
            FullScreenPhotoOverlay(
                path = photoPath,
                onDismiss = { fullscreenPhotoPath = null }
            )
        }
    }

    // Bottom sheet for adding in-note free-form photos (bottom toolbar Image icon)
    if (showNotePhotoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotePhotoSheet = false },
            containerColor = extColors.sheetBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Добавить фото в заметку",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Фото можно свободно двигать, вращать, менять размер и писать текст вокруг него",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showNotePhotoSheet = false
                            runCatching {
                                multipleNotePhotosLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }.onFailure {
                                fallbackMultiplePhotosLauncher.launch("image/*")
                            }
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Выбрать из галереи", style = MaterialTheme.typography.bodyLarge)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showNotePhotoSheet = false
                            runCatching {
                                val uri = viewModel.prepareCameraCaptureUri(forCover = false)
                                cameraLauncher.launch(uri)
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    "Камера недоступна на устройстве",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Сделать снимок камерой", style = MaterialTheme.typography.bodyLarge)
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Bottom sheet for Top Bar Cover Icon (handles region edit, choosing photo, or removing cover)
    if (showCoverOptionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCoverOptionsSheet = false },
            containerColor = extColors.sheetBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Обложка карточки",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(12.dp))

                state.coverConfig?.let { currentCover ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showCoverOptionsSheet = false
                                viewModel.openCoverRegionPickerForPath(currentCover.sourcePath)
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Crop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Изменить видимую область", style = MaterialTheme.typography.bodyLarge)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showCoverOptionsSheet = false
                            runCatching {
                                coverPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }.onFailure {
                                fallbackCoverLauncher.launch("image/*")
                            }
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (state.coverConfig != null) "Заменить фото из галереи" else "Выбрать из галереи",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            showCoverOptionsSheet = false
                            runCatching {
                                val uri = viewModel.prepareCameraCaptureUri(forCover = true)
                                cameraLauncher.launch(uri)
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    "Камера недоступна на устройстве",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Сделать снимок камерой", style = MaterialTheme.typography.bodyLarge)
                }

                if (state.coverConfig != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showCoverOptionsSheet = false
                                viewModel.removeCover()
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Убрать обложку",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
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
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (selected) accentColor else Color.Transparent)
            .then(
                if (!selected) {
                    Modifier.border(1.dp, mutedColor.copy(alpha = 0.4f), RoundedCornerShape(15.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Color(0xFF0A1A12) else textColor,
            maxLines = 1,
            softWrap = false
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
    val boxShape = RoundedCornerShape(5.5.dp)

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

        Spacer(modifier = Modifier.width(10.dp))

        Box(modifier = Modifier.weight(1f)) {
            if (item.text.isEmpty()) {
                Text(
                    text = "Пункт списка",
                    color = mutedColor.copy(alpha = 0.65f),
                    fontSize = 14.8.sp
                )
            }
            BasicTextField(
                value = item.text,
                onValueChange = onTextChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = if (item.isChecked) mutedColor else textColor,
                    fontSize = 14.8.sp,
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
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Удалить пункт",
                tint = mutedColor,
                modifier = Modifier.size(16.dp)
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
    onAddPhotoToNote: () -> Unit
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
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onAddChecklistItem) {
                    Icon(
                        imageVector = Icons.Outlined.CheckBox,
                        contentDescription = "Список с галочками",
                        tint = textColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(onClick = onAddPhotoToNote) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = "Добавить фото в заметку",
                        tint = textColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(onClick = onToggleColors) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = "Цвет карточки",
                        tint = textColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            Text(
                text = DateFormatter.formatNoteTimestamp(updatedAt),
                color = mutedColor,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(end = 10.dp)
            )
        }
    }
}

@Composable
private fun FullScreenPhotoOverlay(
    path: String,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(110f)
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

private fun computeLiveBlockWidthDp(
    blockX: Float,
    blockY: Float,
    blockH: Float,
    explicitWidth: Float,
    canvasWidthDp: Float,
    photos: List<com.zametki.app.data.NotePhoto>
): Float {
    val safeCanvasW = canvasWidthDp.coerceAtLeast(240f)
    val availRight = (safeCanvasW - blockX - 14f).coerceAtLeast(64f)
    val blockBottom = blockY + blockH.coerceAtLeast(22f)

    var nearestBlockingLeft: Float? = null
    for (p in photos) {
        val rad = Math.toRadians(p.rotationDeg.toDouble())
        val cosA = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
        val sinA = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
        val aabbW = p.widthDp * cosA + p.heightDp * sinA
        val aabbH = p.widthDp * sinA + p.heightDp * cosA
        val cx = p.xDp + p.widthDp * 0.5f
        val cy = p.yDp + p.heightDp * 0.5f
        val pLeft = cx - aabbW * 0.5f
        val pTop = cy - aabbH * 0.5f
        val pBot = cy + aabbH * 0.5f

        val overlapsVertically = blockBottom > (pTop + 4f) && (blockY + 4f) < pBot
        if (overlapsVertically && pLeft > blockX + 54f) {
            if (nearestBlockingLeft == null || pLeft < nearestBlockingLeft) {
                nearestBlockingLeft = pLeft
            }
        }
    }

    val photoLimited = nearestBlockingLeft?.let { (it - blockX - 10f).coerceAtLeast(64f) } ?: availRight
    return if (explicitWidth > 40f) {
        minOf(explicitWidth, photoLimited, availRight)
    } else {
        minOf(photoLimited, availRight)
    }
}
