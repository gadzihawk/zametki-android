package com.zametki.app.ui.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zametki.app.data.CategoryEntity
import com.zametki.app.data.ChecklistItem
import com.zametki.app.data.CoverCropConfig
import com.zametki.app.data.NoteChecklistBlock
import com.zametki.app.data.NoteEntity
import com.zametki.app.data.NoteJsonCodec
import com.zametki.app.data.NotePhoto
import com.zametki.app.data.NoteTextBlock
import com.zametki.app.data.NotesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

data class EditorUiState(
    val noteId: Long = 0L,
    val title: String = "",
    val textBlocks: List<NoteTextBlock> = emptyList(),
    val checklistBlocks: List<NoteChecklistBlock> = emptyList(),
    val photos: List<NotePhoto> = emptyList(),
    val coverConfig: CoverCropConfig? = null,
    val colorIndex: Int = 0,
    val categoryId: Long? = null,
    val isPinned: Boolean = false,
    val decorationType: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isLoaded: Boolean = false,
    val isProcessingImage: Boolean = false,
    val selectedPhotoId: String? = null,
    val focusedTextBlockId: String? = null,
    val activeFocusedTextBlockId: String? = null,
    val activeFocusedChecklistTarget: Pair<String, String>? = null,
    val isPlacingChecklist: Boolean = false,
    val pendingCoverCropSourcePath: String? = null,
    val newlyAddedChecklistItemId: String? = null
) {
    fun isBlankDraft(): Boolean {
        return title.isBlank() &&
            textBlocks.none { it.text.isNotBlank() } &&
            checklistBlocks.none { block ->
                block.items.any { it.text.isNotBlank() || it.isChecked }
            } &&
            photos.isEmpty() &&
            coverConfig == null
    }
}

class NoteEditorViewModel(
    private val initialNoteId: Long,
    private val defaultCategoryId: Long?,
    val repository: NotesRepository
) : ViewModel() {

    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()
    private var autoSaveJob: Job? = null
    private var isDirty: Boolean = false
    private var isDeletedByUser: Boolean = false

    private val _state = MutableStateFlow(
        EditorUiState(
            noteId = initialNoteId,
            categoryId = defaultCategoryId,
            textBlocks = if (initialNoteId == 0L) {
                listOf(NoteTextBlock(xDp = 18f, yDp = 8f, widthDp = 0f))
            } else {
                emptyList()
            },
            isLoaded = initialNoteId == 0L
        )
    )
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    val categories: StateFlow<List<CategoryEntity>> = repository.categoriesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private var pendingCameraFile: File? = null
    private var pendingCameraForCover: Boolean = false

    init {
        if (initialNoteId > 0L) {
            viewModelScope.launch {
                val existing = repository.getNoteById(initialNoteId)
                if (existing != null) {
                    val blocks = existing.textBlocks.ifEmpty {
                        if (existing.photos.isEmpty() && existing.checklistBlocks.isEmpty()) {
                            listOf(NoteTextBlock(xDp = 18f, yDp = 8f, widthDp = 0f))
                        } else {
                            emptyList()
                        }
                    }
                    _state.value = EditorUiState(
                        noteId = existing.id,
                        title = existing.title,
                        textBlocks = blocks,
                        checklistBlocks = existing.checklistBlocks,
                        photos = existing.photos,
                        coverConfig = existing.coverConfig,
                        colorIndex = existing.colorIndex,
                        categoryId = existing.categoryId,
                        isPinned = existing.isPinned,
                        decorationType = existing.decorationType,
                        createdAt = existing.createdAt,
                        updatedAt = existing.updatedAt,
                        isLoaded = true
                    )
                } else {
                    _state.update {
                        it.copy(
                            noteId = 0L,
                            textBlocks = listOf(NoteTextBlock(xDp = 18f, yDp = 8f, widthDp = 0f)),
                            isLoaded = true
                        )
                    }
                }
            }
        }
    }

    fun updateTitle(newTitle: String) {
        _state.update { it.copy(title = newTitle, updatedAt = System.currentTimeMillis()) }
        markDirtyAndScheduleSave()
    }

    fun onTitleFocused() {
        _state.update {
            it.copy(
                activeFocusedTextBlockId = null,
                activeFocusedChecklistTarget = null,
                selectedPhotoId = null
            )
        }
    }

    // Free-form canvas text blocks management
    fun updateTextBlockText(blockId: String, newText: String) {
        _state.update { current ->
            current.copy(
                textBlocks = current.textBlocks.map { b ->
                    if (b.id == blockId) b.copy(text = newText) else b
                },
                updatedAt = System.currentTimeMillis()
            )
        }
        markDirtyAndScheduleSave()
    }

    fun consumeTextBlockFocusRequest() {
        _state.update { it.copy(focusedTextBlockId = null) }
    }

    fun onTextBlockFocused(blockId: String) {
        _state.update {
            it.copy(
                selectedPhotoId = null,
                isPlacingChecklist = false,
                activeFocusedTextBlockId = blockId,
                activeFocusedChecklistTarget = null
            )
        }
    }

    fun onTextBlockUnfocused(unfocusedBlockId: String) {
        _state.update { current ->
            if (current.focusedTextBlockId == unfocusedBlockId) return@update current
            val filtered = current.textBlocks.filterNot { b ->
                b.id == unfocusedBlockId && b.text.isBlank()
            }
            val finalBlocks = if (filtered.isEmpty() &&
                current.photos.isEmpty() &&
                current.checklistBlocks.isEmpty()
            ) {
                listOf(NoteTextBlock(xDp = 18f, yDp = 8f, widthDp = 0f))
            } else {
                filtered
            }
            current.copy(
                textBlocks = finalBlocks,
                activeFocusedTextBlockId = if (current.activeFocusedTextBlockId == unfocusedBlockId) {
                    null
                } else {
                    current.activeFocusedTextBlockId
                }
            )
        }
    }

    fun placeOrFocusTextBlockAt(tapXDp: Float, tapYDp: Float, canvasWidthDp: Float) {
        _state.update { current ->
            val (targetX, targetY, targetWidth) = computeSmartPlacement(
                tapXDp = tapXDp,
                tapYDp = tapYDp,
                canvasWidthDp = canvasWidthDp,
                photos = current.photos
            )
            val cleanBlocks = current.textBlocks.filter { it.text.isNotBlank() }
            val newBlock = NoteTextBlock(
                id = UUID.randomUUID().toString(),
                text = "",
                xDp = targetX,
                yDp = targetY,
                widthDp = targetWidth
            )
            current.copy(
                textBlocks = cleanBlocks + newBlock,
                focusedTextBlockId = newBlock.id,
                activeFocusedTextBlockId = newBlock.id,
                activeFocusedChecklistTarget = null,
                isPlacingChecklist = false,
                selectedPhotoId = null
            )
        }
    }

    // Positioned Free-form Checklist Blocks management
    fun onChecklistToolbarClick(measuredTextBlockHeights: Map<String, Float>) {
        val current = _state.value

        // 1. If already waiting for user to tap a spot on canvas, toggle off
        if (current.isPlacingChecklist) {
            _state.update { it.copy(isPlacingChecklist = false) }
            return
        }

        // 2. If a checklist item is currently focused, add a new item right below it in that checklist block
        val activeChecklist = current.activeFocusedChecklistTarget
        if (activeChecklist != null) {
            addChecklistItemToBlock(
                blockId = activeChecklist.first,
                afterItemId = activeChecklist.second
            )
            return
        }

        // 3. If a text block at a chosen position on the canvas is currently focused, create checklist right there!
        val activeTextId = current.activeFocusedTextBlockId
        val activeTextBlock = activeTextId?.let { id ->
            current.textBlocks.firstOrNull { it.id == id }
        }
        if (activeTextBlock != null) {
            val newItem = ChecklistItem(id = UUID.randomUUID().toString(), text = "", isChecked = false)
            if (activeTextBlock.text.isBlank()) {
                val newChecklistBlock = NoteChecklistBlock(
                    id = UUID.randomUUID().toString(),
                    items = listOf(newItem),
                    xDp = activeTextBlock.xDp,
                    yDp = activeTextBlock.yDp,
                    widthDp = activeTextBlock.widthDp
                )
                _state.update { st ->
                    st.copy(
                        textBlocks = st.textBlocks.filterNot { it.id == activeTextBlock.id },
                        checklistBlocks = st.checklistBlocks + newChecklistBlock,
                        newlyAddedChecklistItemId = newItem.id,
                        activeFocusedTextBlockId = null,
                        activeFocusedChecklistTarget = newChecklistBlock.id to newItem.id,
                        isPlacingChecklist = false,
                        selectedPhotoId = null,
                        updatedAt = System.currentTimeMillis()
                    )
                }
            } else {
                val trimmedText = activeTextBlock.text.trimEnd('\n', '\r')
                val blockH = measuredTextBlockHeights[activeTextBlock.id]
                    ?: ((trimmedText.count { it == '\n' } + 1) * 21f)
                val spawnY = activeTextBlock.yDp + blockH + 8f
                val newChecklistBlock = NoteChecklistBlock(
                    id = UUID.randomUUID().toString(),
                    items = listOf(newItem),
                    xDp = activeTextBlock.xDp,
                    yDp = spawnY,
                    widthDp = activeTextBlock.widthDp
                )
                _state.update { st ->
                    st.copy(
                        textBlocks = st.textBlocks.map {
                            if (it.id == activeTextBlock.id) it.copy(text = trimmedText) else it
                        },
                        checklistBlocks = st.checklistBlocks + newChecklistBlock,
                        newlyAddedChecklistItemId = newItem.id,
                        activeFocusedTextBlockId = null,
                        activeFocusedChecklistTarget = newChecklistBlock.id to newItem.id,
                        isPlacingChecklist = false,
                        selectedPhotoId = null,
                        updatedAt = System.currentTimeMillis()
                    )
                }
            }
            markDirtyAndScheduleSave()
            return
        }

        // 4. Nothing focused yet -> arm "choose spot on canvas" mode so next tap places checklist right where tapped!
        _state.update {
            it.copy(
                isPlacingChecklist = true,
                selectedPhotoId = null
            )
        }
    }

    fun placeChecklistBlockAt(tapXDp: Float, tapYDp: Float, canvasWidthDp: Float) {
        val newItem = ChecklistItem(id = UUID.randomUUID().toString(), text = "", isChecked = false)
        _state.update { current ->
            val (targetX, targetY, targetWidth) = computeSmartPlacement(
                tapXDp = tapXDp,
                tapYDp = tapYDp,
                canvasWidthDp = canvasWidthDp,
                photos = current.photos
            )
            val newBlock = NoteChecklistBlock(
                id = UUID.randomUUID().toString(),
                items = listOf(newItem),
                xDp = targetX,
                yDp = targetY,
                widthDp = targetWidth
            )
            // Clean unused blank starter text blocks so canvas stays uncluttered
            val cleanTextBlocks = current.textBlocks.filter { it.text.isNotBlank() }
            current.copy(
                textBlocks = cleanTextBlocks,
                checklistBlocks = current.checklistBlocks + newBlock,
                newlyAddedChecklistItemId = newItem.id,
                activeFocusedTextBlockId = null,
                activeFocusedChecklistTarget = newBlock.id to newItem.id,
                isPlacingChecklist = false,
                selectedPhotoId = null,
                updatedAt = System.currentTimeMillis()
            )
        }
        markDirtyAndScheduleSave()
    }

    fun onChecklistItemFocused(blockId: String, itemId: String) {
        _state.update {
            it.copy(
                selectedPhotoId = null,
                isPlacingChecklist = false,
                activeFocusedTextBlockId = null,
                activeFocusedChecklistTarget = blockId to itemId
            )
        }
    }

    fun onChecklistItemUnfocused(blockId: String, itemId: String) {
        _state.update { current ->
            val curTarget = current.activeFocusedChecklistTarget
            if (curTarget?.first == blockId && curTarget.second == itemId) {
                current.copy(activeFocusedChecklistTarget = null)
            } else {
                current
            }
        }
    }

    fun addChecklistItemToBlock(blockId: String, afterItemId: String? = null) {
        val newItem = ChecklistItem(id = UUID.randomUUID().toString(), text = "", isChecked = false)
        _state.update { current ->
            val updatedBlocks = current.checklistBlocks.map { block ->
                if (block.id != blockId) {
                    block
                } else {
                    val list = block.items.toMutableList()
                    val idx = if (afterItemId != null) {
                        list.indexOfFirst { it.id == afterItemId }
                    } else {
                        -1
                    }
                    if (idx >= 0) {
                        list.add(idx + 1, newItem)
                    } else {
                        list.add(newItem)
                    }
                    block.copy(items = list)
                }
            }
            current.copy(
                checklistBlocks = updatedBlocks,
                newlyAddedChecklistItemId = newItem.id,
                activeFocusedChecklistTarget = blockId to newItem.id,
                isPlacingChecklist = false,
                selectedPhotoId = null,
                updatedAt = System.currentTimeMillis()
            )
        }
        markDirtyAndScheduleSave()
    }

    fun consumeNewlyAddedChecklistFocus() {
        _state.update { it.copy(newlyAddedChecklistItemId = null) }
    }

    fun updateChecklistItemText(blockId: String, itemId: String, newText: String) {
        if (newText.contains('\n')) {
            val lines = newText.split('\n')
            val firstLine = lines.first()
            val extraItems = lines.drop(1)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { ChecklistItem(text = it, isChecked = false) }

            _state.update { current ->
                val updatedBlocks = current.checklistBlocks.map { block ->
                    if (block.id != blockId) {
                        block
                    } else {
                        val result = mutableListOf<ChecklistItem>()
                        for (item in block.items) {
                            if (item.id == itemId) {
                                result.add(item.copy(text = firstLine))
                                result.addAll(extraItems)
                            } else {
                                result.add(item)
                            }
                        }
                        block.copy(items = result)
                    }
                }
                current.copy(checklistBlocks = updatedBlocks, updatedAt = System.currentTimeMillis())
            }
        } else {
            _state.update { current ->
                val updatedBlocks = current.checklistBlocks.map { block ->
                    if (block.id != blockId) {
                        block
                    } else {
                        block.copy(
                            items = block.items.map {
                                if (it.id == itemId) it.copy(text = newText) else it
                            }
                        )
                    }
                }
                current.copy(
                    checklistBlocks = updatedBlocks,
                    updatedAt = System.currentTimeMillis()
                )
            }
        }
        markDirtyAndScheduleSave()
    }

    fun toggleChecklistItem(blockId: String, itemId: String) {
        _state.update { current ->
            val updatedBlocks = current.checklistBlocks.map { block ->
                if (block.id != blockId) {
                    block
                } else {
                    block.copy(
                        items = block.items.map {
                            if (it.id == itemId) it.copy(isChecked = !it.isChecked) else it
                        }
                    )
                }
            }
            current.copy(
                checklistBlocks = updatedBlocks,
                updatedAt = System.currentTimeMillis()
            )
        }
        markDirtyAndScheduleSave()
    }

    fun removeChecklistItem(blockId: String, itemId: String) {
        _state.update { current ->
            val updatedBlocks = current.checklistBlocks.mapNotNull { block ->
                if (block.id != blockId) {
                    block
                } else {
                    val remaining = block.items.filterNot { it.id == itemId }
                    if (remaining.isEmpty()) null else block.copy(items = remaining)
                }
            }
            val nextTextBlocks = if (updatedBlocks.isEmpty() &&
                current.photos.isEmpty() &&
                current.textBlocks.isEmpty()
            ) {
                listOf(NoteTextBlock(xDp = 18f, yDp = 8f, widthDp = 0f))
            } else {
                current.textBlocks
            }
            current.copy(
                checklistBlocks = updatedBlocks,
                textBlocks = nextTextBlocks,
                activeFocusedChecklistTarget = if (current.activeFocusedChecklistTarget?.second == itemId) {
                    null
                } else {
                    current.activeFocusedChecklistTarget
                },
                updatedAt = System.currentTimeMillis()
            )
        }
        markDirtyAndScheduleSave()
    }

    private fun computeSmartPlacement(
        tapXDp: Float,
        tapYDp: Float,
        canvasWidthDp: Float,
        photos: List<NotePhoto>
    ): Triple<Float, Float, Float> {
        val safeCanvasW = canvasWidthDp.coerceAtLeast(240f)
        val photoBounds = photos.map { rotatedAabb(it) }
        val targetY = (tapYDp - 10f).coerceAtLeast(4f)
        val overlappingPhotos = photoBounds.filter { (_, pTop, _, pBot) ->
            targetY in (pTop - 18f)..(pBot + 10f)
        }

        val targetX: Float
        val targetWidth: Float

        if (overlappingPhotos.isNotEmpty()) {
            val rightBlocking = overlappingPhotos
                .filter { (pLeft, _, _, _) -> pLeft > tapXDp + 16f }
                .minByOrNull { it[0] }
            val leftBlocking = overlappingPhotos
                .filter { (_, _, pRight, _) -> pRight <= tapXDp + 12f }
                .maxByOrNull { it[2] }

            targetX = when {
                leftBlocking != null -> max(
                    leftBlocking[2] + 10f,
                    if (tapXDp - leftBlocking[2] < 44f) leftBlocking[2] + 10f else tapXDp - 6f
                )
                tapXDp < 56f -> 18f
                else -> tapXDp - 6f
            }.coerceIn(10f, (safeCanvasW - 84f).coerceAtLeast(10f))

            val rightLimit = rightBlocking?.get(0)?.minus(10f) ?: (safeCanvasW - 14f)
            targetWidth = (rightLimit - targetX).coerceAtLeast(64f)
        } else {
            targetX = if (tapXDp < 92f) 18f else (tapXDp - 6f).coerceAtMost(safeCanvasW - 110f)
            targetWidth = 0f
        }
        return Triple(targetX, targetY, targetWidth)
    }

    private fun rotatedAabb(photo: NotePhoto): FloatArray {
        val rad = Math.toRadians(photo.rotationDeg.toDouble())
        val cosA = abs(cos(rad)).toFloat()
        val sinA = abs(sin(rad)).toFloat()
        val aabbW = photo.widthDp * cosA + photo.heightDp * sinA
        val aabbH = photo.widthDp * sinA + photo.heightDp * cosA
        val cx = photo.xDp + photo.widthDp * 0.5f
        val cy = photo.yDp + photo.heightDp * 0.5f
        return floatArrayOf(
            cx - aabbW * 0.5f,
            cy - aabbH * 0.5f,
            cx + aabbW * 0.5f,
            cy + aabbH * 0.5f
        )
    }

    fun togglePin() {
        _state.update { it.copy(isPinned = !it.isPinned, updatedAt = System.currentTimeMillis()) }
        markDirtyAndScheduleSave()
    }

    fun selectColor(colorIndex: Int) {
        _state.update { it.copy(colorIndex = colorIndex, updatedAt = System.currentTimeMillis()) }
        markDirtyAndScheduleSave()
    }

    fun toggleBookDecoration() {
        _state.update {
            val next = if (it.decorationType == 1) 0 else 1
            it.copy(decorationType = next, updatedAt = System.currentTimeMillis())
        }
        markDirtyAndScheduleSave()
    }

    fun selectCategory(categoryId: Long?) {
        _state.update { it.copy(categoryId = categoryId, updatedAt = System.currentTimeMillis()) }
        markDirtyAndScheduleSave()
    }

    fun createAndAssignCategory(name: String) {
        viewModelScope.launch {
            val newId = repository.addCategory(name)
            if (newId != null) {
                selectCategory(newId)
            }
        }
    }

    // Free-form movable, resizable & rotatable photos inside the note
    fun selectPhoto(photoId: String?) {
        _state.update { current ->
            if (photoId == null) {
                if (current.selectedPhotoId == null) return@update current
                current.copy(selectedPhotoId = null)
            } else {
                val target = current.photos.firstOrNull { it.id == photoId }
                val reordered = if (target != null) {
                    current.photos.filterNot { it.id == photoId } + target
                } else {
                    current.photos
                }
                current.copy(
                    photos = reordered,
                    selectedPhotoId = photoId,
                    focusedTextBlockId = null,
                    activeFocusedTextBlockId = null,
                    activeFocusedChecklistTarget = null,
                    isPlacingChecklist = false
                )
            }
        }
    }

    fun updatePhotoTransform(
        photoId: String,
        xDp: Float,
        yDp: Float,
        widthDp: Float,
        heightDp: Float,
        rotationDeg: Float
    ) {
        _state.update { current ->
            current.copy(
                photos = current.photos.map { p ->
                    if (p.id == photoId) {
                        p.copy(
                            xDp = xDp,
                            yDp = yDp,
                            widthDp = widthDp,
                            heightDp = heightDp,
                            rotationDeg = rotationDeg
                        )
                    } else {
                        p
                    }
                },
                updatedAt = System.currentTimeMillis()
            )
        }
        markDirtyAndScheduleSave()
    }

    fun importNotePhotosFromGallery(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(isProcessingImage = true) }
            val importedInfos = uris.mapNotNull { uri ->
                repository.mediaStorage.importPhotoFromUri(uri)
            }
            if (importedInfos.isNotEmpty()) {
                _state.update { current ->
                    val baseSpawnY = computeInitialSpawnY(current)
                    val added = importedInfos.mapIndexed { index, info ->
                        val defaultW = 200f
                        val defaultH = (defaultW / info.aspectRatio).coerceIn(72f, 340f)
                        NotePhoto(
                            path = info.path,
                            xDp = 24f + (index % 3) * 18f,
                            yDp = baseSpawnY + index * 32f,
                            widthDp = defaultW,
                            heightDp = defaultH,
                            aspectRatio = info.aspectRatio
                        )
                    }
                    val cleanBlocks = current.textBlocks.filter { it.text.isNotBlank() }
                    current.copy(
                        textBlocks = cleanBlocks,
                        photos = current.photos + added,
                        selectedPhotoId = added.last().id,
                        focusedTextBlockId = null,
                        activeFocusedTextBlockId = null,
                        activeFocusedChecklistTarget = null,
                        isPlacingChecklist = false,
                        isProcessingImage = false,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                markDirtyAndScheduleSave()
            } else {
                _state.update { it.copy(isProcessingImage = false) }
            }
        }
    }

    private fun computeInitialSpawnY(current: EditorUiState): Float {
        val maxTextY = current.textBlocks
            .filter { it.text.isNotBlank() }
            .maxOfOrNull { b ->
                val lines = b.text.count { it == '\n' } + 1
                b.yDp + lines * 22f + 20f
            } ?: 48f
        val maxChecklistY = current.checklistBlocks
            .maxOfOrNull { cb ->
                cb.yDp + cb.items.size * 32f + 36f
            } ?: 0f
        val existingPhotoBottom = current.photos.maxOfOrNull { it.yDp + 36f } ?: 0f
        return max(max(maxTextY, maxChecklistY), existingPhotoBottom).coerceAtMost(360f)
    }

    // Cover photo & region picker workflow
    fun importCoverSourceFromGallery(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isProcessingImage = true) }
            val imported = repository.mediaStorage.importPhotoFromUri(uri)
            _state.update {
                it.copy(
                    isProcessingImage = false,
                    pendingCoverCropSourcePath = imported?.path
                )
            }
        }
    }

    fun openCoverRegionPickerForPath(sourcePath: String) {
        _state.update { it.copy(pendingCoverCropSourcePath = sourcePath) }
    }

    fun dismissCoverRegionPicker() {
        _state.update { it.copy(pendingCoverCropSourcePath = null) }
    }

    fun applyCoverCrop(
        sourcePath: String,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float
    ) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    pendingCoverCropSourcePath = null,
                    isProcessingImage = true
                )
            }
            val croppedFile = repository.mediaStorage.cropCoverRegion(
                sourcePath = sourcePath,
                normLeft = normLeft,
                normTop = normTop,
                normRight = normRight,
                normBottom = normBottom
            )
            if (croppedFile != null) {
                val previousCover = _state.value.coverConfig
                val newConfig = CoverCropConfig(
                    sourcePath = sourcePath,
                    croppedPath = croppedFile,
                    normLeft = normLeft,
                    normTop = normTop,
                    normRight = normRight,
                    normBottom = normBottom
                )
                _state.update {
                    it.copy(
                        coverConfig = newConfig,
                        isProcessingImage = false,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                if (previousCover != null &&
                    previousCover.croppedPath != previousCover.sourcePath &&
                    previousCover.croppedPath != croppedFile
                ) {
                    repository.mediaStorage.deleteLocalFileIfOwned(previousCover.croppedPath)
                }
                markDirtyAndScheduleSave()
            } else {
                _state.update { it.copy(isProcessingImage = false) }
            }
        }
    }

    fun removeCover() {
        val oldCover = _state.value.coverConfig ?: return
        _state.update {
            it.copy(
                coverConfig = null,
                updatedAt = System.currentTimeMillis()
            )
        }
        viewModelScope.launch {
            if (oldCover.croppedPath != oldCover.sourcePath) {
                repository.mediaStorage.deleteLocalFileIfOwned(oldCover.croppedPath)
            }
            val sourceStillUsedInNote = _state.value.photos.any { it.path == oldCover.sourcePath }
            if (!sourceStillUsedInNote) {
                repository.mediaStorage.deleteLocalFileIfOwned(oldCover.sourcePath)
            }
        }
        markDirtyAndScheduleSave()
    }

    fun prepareCameraCaptureUri(forCover: Boolean): Uri {
        val (file, uri) = repository.mediaStorage.createTempCameraFile()
        pendingCameraFile = file
        pendingCameraForCover = forCover
        return uri
    }

    fun onCameraCaptureResult(success: Boolean) {
        val tempFile = pendingCameraFile
        val forCover = pendingCameraForCover
        pendingCameraFile = null
        pendingCameraForCover = false

        if (!success || tempFile == null || !tempFile.exists()) {
            runCatching { tempFile?.delete() }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isProcessingImage = true) }
            val info = repository.mediaStorage.importPhotoFromUri(Uri.fromFile(tempFile))
            runCatching { tempFile.delete() }

            if (info == null) {
                _state.update { it.copy(isProcessingImage = false) }
                return@launch
            }

            if (forCover) {
                _state.update {
                    it.copy(
                        isProcessingImage = false,
                        pendingCoverCropSourcePath = info.path
                    )
                }
            } else {
                _state.update { current ->
                    val defaultW = 200f
                    val defaultH = (defaultW / info.aspectRatio).coerceIn(72f, 340f)
                    val newPhoto = NotePhoto(
                        path = info.path,
                        xDp = 24f,
                        yDp = computeInitialSpawnY(current),
                        widthDp = defaultW,
                        heightDp = defaultH,
                        aspectRatio = info.aspectRatio
                    )
                    val cleanBlocks = current.textBlocks.filter { it.text.isNotBlank() }
                    current.copy(
                        textBlocks = cleanBlocks,
                        photos = current.photos + newPhoto,
                        selectedPhotoId = newPhoto.id,
                        focusedTextBlockId = null,
                        activeFocusedTextBlockId = null,
                        activeFocusedChecklistTarget = null,
                        isPlacingChecklist = false,
                        isProcessingImage = false,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                markDirtyAndScheduleSave()
            }
        }
    }

    fun removePhoto(photoId: String) {
        val target = _state.value.photos.firstOrNull { it.id == photoId } ?: return
        _state.update { current ->
            val remainingPhotos = current.photos.filterNot { it.id == photoId }
            val blocks = if (remainingPhotos.isEmpty() &&
                current.textBlocks.isEmpty() &&
                current.checklistBlocks.isEmpty()
            ) {
                listOf(NoteTextBlock(xDp = 18f, yDp = 8f, widthDp = 0f))
            } else {
                current.textBlocks
            }
            current.copy(
                photos = remainingPhotos,
                textBlocks = blocks,
                selectedPhotoId = if (current.selectedPhotoId == photoId) null else current.selectedPhotoId,
                updatedAt = System.currentTimeMillis()
            )
        }
        viewModelScope.launch {
            val usedByCover = _state.value.coverConfig?.sourcePath == target.path ||
                _state.value.coverConfig?.croppedPath == target.path
            val usedByAnotherPhoto = _state.value.photos.any { it.path == target.path }
            if (!usedByCover && !usedByAnotherPhoto) {
                repository.mediaStorage.deleteLocalFileIfOwned(target.path)
            }
        }
        markDirtyAndScheduleSave()
    }

    private fun markDirtyAndScheduleSave() {
        if (isDeletedByUser) return
        isDirty = true
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(250L)
            persistSnapshot()
        }
    }

    fun flushSaveAsync() {
        if (isDeletedByUser) return
        autoSaveJob?.cancel()
        saveScope.launch {
            withContext(NonCancellable) {
                persistSnapshot()
            }
        }
    }

    private suspend fun persistSnapshot() {
        saveMutex.withLock {
            if (isDeletedByUser) return
            val snap = _state.value
            if (!snap.isLoaded) return

            if (snap.isBlankDraft()) {
                if (initialNoteId == 0L && snap.noteId > 0L) {
                    repository.deleteNote(snap.noteId)
                    _state.update { it.copy(noteId = 0L) }
                }
                isDirty = false
                return
            }

            if (!isDirty && snap.noteId > 0L) return

            val nonBlankBlocks = snap.textBlocks.filter { it.text.isNotBlank() }
            val summarizedContent = NoteJsonCodec.summarizeBlocksToContent(nonBlankBlocks)
            val flattenedChecklist = NoteJsonCodec.flattenChecklistBlocks(snap.checklistBlocks)

            val entity = NoteEntity(
                id = snap.noteId,
                title = snap.title.trimEnd(),
                content = summarizedContent,
                textBlocksJson = NoteJsonCodec.encodeTextBlocks(nonBlankBlocks),
                checklistJson = NoteJsonCodec.encodeChecklist(flattenedChecklist),
                checklistBlocksJson = NoteJsonCodec.encodeChecklistBlocks(snap.checklistBlocks),
                imagePathsJson = NoteJsonCodec.encodePhotos(snap.photos),
                isFullBleedImage = snap.coverConfig != null,
                coverConfigJson = NoteJsonCodec.encodeCoverConfig(snap.coverConfig),
                colorIndex = snap.colorIndex,
                categoryId = snap.categoryId,
                isPinned = snap.isPinned,
                decorationType = snap.decorationType,
                createdAt = snap.createdAt,
                updatedAt = snap.updatedAt
            )
            val savedId = repository.upsertNote(entity)
            if (snap.noteId == 0L && savedId > 0L) {
                _state.update { it.copy(noteId = savedId) }
            }
            isDirty = false
        }
    }

    fun markDeletedAndGetId(): Long? {
        isDeletedByUser = true
        autoSaveJob?.cancel()
        return _state.value.noteId.takeIf { it > 0L }
    }

    override fun onCleared() {
        flushSaveAsync()
        super.onCleared()
    }

    companion object {
        fun factory(
            noteId: Long,
            defaultCategoryId: Long?,
            repository: NotesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NoteEditorViewModel(
                    initialNoteId = noteId,
                    defaultCategoryId = defaultCategoryId,
                    repository = repository
                ) as T
            }
        }
    }
}
