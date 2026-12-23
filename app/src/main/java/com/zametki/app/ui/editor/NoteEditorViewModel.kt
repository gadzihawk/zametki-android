package com.zametki.app.ui.editor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zametki.app.data.CategoryEntity
import com.zametki.app.data.ChecklistItem
import com.zametki.app.data.CoverCropConfig
import com.zametki.app.data.NoteEntity
import com.zametki.app.data.NoteJsonCodec
import com.zametki.app.data.NotePhoto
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
import kotlin.math.max

data class EditorUiState(
    val noteId: Long = 0L,
    val title: String = "",
    val content: String = "",
    val checklist: List<ChecklistItem> = emptyList(),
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
    val pendingCoverCropSourcePath: String? = null,
    val newlyAddedChecklistId: String? = null
) {
    fun isBlankDraft(): Boolean {
        return title.isBlank() &&
            content.isBlank() &&
            checklist.none { it.text.isNotBlank() } &&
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
                    _state.value = EditorUiState(
                        noteId = existing.id,
                        title = existing.title,
                        content = existing.content,
                        checklist = existing.checklist,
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
                    _state.update { it.copy(noteId = 0L, isLoaded = true) }
                }
            }
        }
    }

    fun updateTitle(newTitle: String) {
        _state.update { it.copy(title = newTitle, updatedAt = System.currentTimeMillis()) }
        markDirtyAndScheduleSave()
    }

    fun updateContent(newContent: String) {
        _state.update { it.copy(content = newContent, updatedAt = System.currentTimeMillis()) }
        markDirtyAndScheduleSave()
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

    // Checklist management
    fun addChecklistItem(afterItemId: String? = null) {
        val newItem = ChecklistItem(id = UUID.randomUUID().toString(), text = "", isChecked = false)
        _state.update { current ->
            val list = current.checklist.toMutableList()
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
            current.copy(
                checklist = list,
                newlyAddedChecklistId = newItem.id,
                selectedPhotoId = null,
                updatedAt = System.currentTimeMillis()
            )
        }
        markDirtyAndScheduleSave()
    }

    fun consumeNewlyAddedChecklistFocus() {
        _state.update { it.copy(newlyAddedChecklistId = null) }
    }

    fun updateChecklistItemText(itemId: String, newText: String) {
        if (newText.contains('\n')) {
            val lines = newText.split('\n')
            val firstLine = lines.first()
            val extraItems = lines.drop(1)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { ChecklistItem(text = it, isChecked = false) }

            _state.update { current ->
                val result = mutableListOf<ChecklistItem>()
                for (item in current.checklist) {
                    if (item.id == itemId) {
                        result.add(item.copy(text = firstLine))
                        result.addAll(extraItems)
                    } else {
                        result.add(item)
                    }
                }
                current.copy(checklist = result, updatedAt = System.currentTimeMillis())
            }
        } else {
            _state.update { current ->
                current.copy(
                    checklist = current.checklist.map {
                        if (it.id == itemId) it.copy(text = newText) else it
                    },
                    updatedAt = System.currentTimeMillis()
                )
            }
        }
        markDirtyAndScheduleSave()
    }

    fun toggleChecklistItem(itemId: String) {
        _state.update { current ->
            current.copy(
                checklist = current.checklist.map {
                    if (it.id == itemId) it.copy(isChecked = !it.isChecked) else it
                },
                updatedAt = System.currentTimeMillis()
            )
        }
        markDirtyAndScheduleSave()
    }

    fun removeChecklistItem(itemId: String) {
        _state.update { current ->
            current.copy(
                checklist = current.checklist.filterNot { it.id == itemId },
                updatedAt = System.currentTimeMillis()
            )
        }
        markDirtyAndScheduleSave()
    }

    // Free-form movable & resizable photos inside the note
    fun selectPhoto(photoId: String?) {
        _state.update { current ->
            if (photoId == null) {
                current.copy(selectedPhotoId = null)
            } else {
                // Move selected photo to end of list so it renders on top z-order
                val target = current.photos.firstOrNull { it.id == photoId }
                val reordered = if (target != null) {
                    current.photos.filterNot { it.id == photoId } + target
                } else {
                    current.photos
                }
                current.copy(photos = reordered, selectedPhotoId = photoId)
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
                        val defaultW = 220f
                        val defaultH = (defaultW / info.aspectRatio).coerceIn(72f, 360f)
                        NotePhoto(
                            path = info.path,
                            xDp = 20f + (index % 3) * 18f,
                            yDp = baseSpawnY + index * 32f,
                            widthDp = defaultW,
                            heightDp = defaultH,
                            aspectRatio = info.aspectRatio
                        )
                    }
                    current.copy(
                        photos = current.photos + added,
                        selectedPhotoId = added.last().id,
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
        val textLines = current.content.count { it == '\n' } + 1
        val estimatedTextBottom = 70f +
            (if (current.checklist.isNotEmpty()) current.checklist.size * 42f + 44f else 0f) +
            (if (current.content.isNotBlank()) textLines * 24f + 24f else 24f)
        val existingPhotoBottom = current.photos.maxOfOrNull { it.yDp + 36f } ?: 0f
        return max(estimatedTextBottom, existingPhotoBottom).coerceAtMost(420f)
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
                // Delete old generated cropped file if different from source and note photos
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
                    val defaultW = 220f
                    val defaultH = (defaultW / info.aspectRatio).coerceIn(72f, 360f)
                    val newPhoto = NotePhoto(
                        path = info.path,
                        xDp = 20f,
                        yDp = computeInitialSpawnY(current),
                        widthDp = defaultW,
                        heightDp = defaultH,
                        aspectRatio = info.aspectRatio
                    )
                    current.copy(
                        photos = current.photos + newPhoto,
                        selectedPhotoId = newPhoto.id,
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
            current.copy(
                photos = current.photos.filterNot { it.id == photoId },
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

            val entity = NoteEntity(
                id = snap.noteId,
                title = snap.title.trimEnd(),
                content = snap.content.trimEnd(),
                checklistJson = NoteJsonCodec.encodeChecklist(snap.checklist),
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
