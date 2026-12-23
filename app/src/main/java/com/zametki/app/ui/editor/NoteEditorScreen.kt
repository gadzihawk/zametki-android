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

    BackHandler(enabled = state.pendingCoverCropSourcePath == null && fullscreenPhotoPath == null, onBack = handleBack)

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

    // Root Box hosts main Scaffold AND in-window overlays (CoverRegionPickerOverlay & FullScreenPhotoOverlay)
    // so Android system navigation bars are ALWAYS accurately respected!
    Box(modifier = Modifier.fillMaxSize()) {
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
                        .verticalScroll(scrollState, enabled = !isManipulatingPhoto)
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

                    // 2. Active Cover Status Banner
                    state.coverConfig?.let { cover ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (extColors.isDark) Color.White.copy(alpha = 0.07f)
                                    else Color.Black.copy(alpha = 0.05f)
                                )
                                .padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NotePhotoAsyncImage(
                                path = cover.croppedPath,
                                contentDescription = "Обложка заметки",
                                modifier = Modifier
                                    .size(width = 38.dp, height = 52.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Обложка карточки",
                                    color = cardColors.title,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.2.sp
                                )
                                Text(
                                    text = "Настроить видимую область",
                                    color = cardColors.muted,
                                    fontSize = 11.5.sp
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cardColors.accent.copy(alpha = 0.20f))
                                    .clickable {
                                        viewModel.openCoverRegionPickerForPath(cover.sourcePath)
                                    }
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Crop,
                                    contentDescription = "Выбрать область",
                                    tint = cardColors.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Область",
                                    color = cardColors.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Spacer(modifier = Modifier.width(2.dp))
                            IconButton(
                                onClick = { viewModel.removeCover() },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Убрать обложку",
                                    tint = cardColors.muted,
                                    modifier = Modifier.size(17.dp)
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

                    // 3. Note Title Input (refined 20.5sp)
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

                    Spacer(modifier = Modifier.height(12.dp))

                    // 4. Unified Note Workspace Canvas (Checklist + Text + Free-form Movable/Resizable/Rotatable Photos)
                    val maxPhotoBottomDp = remember(state.photos) {
                        state.photos.maxOfOrNull { it.yDp + it.heightDp + 160f } ?: 0f
                    }
                    val workspaceMinHeight = max(500f, maxPhotoBottomDp).dp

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

                            // Multi-line Note Body Text (refined 15sp)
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
                                            fontSize = 15.sp,
                                            lineHeight = 22.sp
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
                                        fontSize = 15.sp,
                                        lineHeight = 22.sp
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

                        // Free-form Movable, Resizable & 360° Rotatable Photos Layer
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
                                onTransformCommit = { x, y, w, h, rot ->
                                    viewModel.updatePhotoTransform(photo.id, x, y, w, h, rot)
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

        // In-window Cover Region Picker Overlay (respects Android system navigation bars 100%)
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
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (photoPickerForCover) {
                        "После выбора вы сможете выделить нужную область прямо на фото"
                    } else {
                        "Фото можно свободно перемещать, менять размер и поворачивать на любой угол"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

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

                if (photoPickerForCover && state.coverConfig != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showPhotoSourceSheet = false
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
                IconButton(onClick = onSetCoverPhoto) {
                    Icon(
                        imageVector = Icons.Outlined.Wallpaper,
                        contentDescription = "Обложка заметки",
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
