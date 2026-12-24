package com.zametki.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zametki.app.data.AppSettings
import com.zametki.app.data.CategoryEntity
import com.zametki.app.data.NoteEntity
import com.zametki.app.data.NoteUiModel
import com.zametki.app.data.NotesRepository
import com.zametki.app.data.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val notes: List<NoteUiModel> = emptyList(),
    val totalNotesCount: Int = 0,
    val categories: List<CategoryEntity> = emptyList(),
    val selectedCategoryId: Long? = null,
    val searchQuery: String = "",
    val selectedNoteIds: Set<Long> = emptySet(),
    val settings: AppSettings = AppSettings(),
    val currentIsGridLayout: Boolean = true,
    val isReady: Boolean = false
) {
    val isSelectionMode: Boolean
        get() = selectedNoteIds.isNotEmpty()
}

class HomeViewModel(
    private val repository: NotesRepository,
    private val prefs: UserPreferencesRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<Long?>(null)
    private val _selectedNoteIds = MutableStateFlow<Set<Long>>(emptySet())

    private var recentlyDeletedNotes: List<NoteEntity> = emptyList()

    private val baseDataFlow = combine(
        repository.notesFlow,
        repository.categoriesFlow,
        _selectedCategoryId,
        _searchQuery
    ) { allNotes, categories, selectedCatId, query ->
        val validCatId = if (selectedCatId != null && categories.none { it.id == selectedCatId }) {
            null
        } else {
            selectedCatId
        }
        val filtered = allNotes.filter { note ->
            val categoryMatch = validCatId == null || note.categoryId == validCatId
            categoryMatch && note.matchesQuery(query)
        }
        Quad(allNotes, filtered, categories, validCatId to query)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        baseDataFlow,
        _selectedNoteIds,
        prefs.settingsFlow
    ) { (allNotes, filteredNotes, categories, catAndQuery), selectedIds, settings ->
        val existingIds = allNotes.mapTo(HashSet()) { it.id }
        val cleanSelectedIds = selectedIds.intersect(existingIds)
        val activeCatId = catAndQuery.first
        val activeCategory = activeCatId?.let { id -> categories.firstOrNull { it.id == id } }
        val effectiveIsGrid = activeCategory?.isGridLayout ?: settings.isGridLayout

        HomeUiState(
            notes = filteredNotes,
            totalNotesCount = allNotes.size,
            categories = categories,
            selectedCategoryId = activeCatId,
            searchQuery = catAndQuery.second,
            selectedNoteIds = cleanSelectedIds,
            settings = settings,
            currentIsGridLayout = effectiveIsGrid,
            isReady = true
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState()
        )

    init {
        viewModelScope.launch {
            repository.ensureInitialSeed()
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onSelectCategory(categoryId: Long?) {
        _selectedCategoryId.value = categoryId
    }

    fun toggleTheme() {
        viewModelScope.launch {
            val current = uiState.value.settings.isDarkTheme
            prefs.setDarkTheme(!current)
        }
    }

    fun toggleLayoutMode() {
        val snapshot = uiState.value
        val nextIsGrid = !snapshot.currentIsGridLayout
        val catId = snapshot.selectedCategoryId
        viewModelScope.launch {
            if (catId == null) {
                prefs.setGridLayout(nextIsGrid)
            } else {
                repository.setCategoryLayoutMode(catId, nextIsGrid)
            }
        }
    }

    // Multi-selection actions
    fun toggleNoteSelection(noteId: Long) {
        _selectedNoteIds.update { current ->
            if (current.contains(noteId)) current - noteId else current + noteId
        }
    }

    fun selectAllVisibleNotes() {
        val visibleIds = uiState.value.notes.map { it.id }.toSet()
        _selectedNoteIds.update { current ->
            if (visibleIds.isNotEmpty() && current.containsAll(visibleIds)) {
                emptySet()
            } else {
                current + visibleIds
            }
        }
    }

    fun clearSelection() {
        _selectedNoteIds.value = emptySet()
    }

    fun setPinForSelectedNotes(shouldPin: Boolean) {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        _selectedNoteIds.value = emptySet()
        viewModelScope.launch {
            repository.setPinForNotes(ids, shouldPin)
        }
    }

    fun setColorForSelectedNotes(colorIndex: Int) {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        _selectedNoteIds.value = emptySet()
        viewModelScope.launch {
            repository.setColorForNotes(ids, colorIndex)
        }
    }

    fun setCategoryForSelectedNotes(categoryId: Long?) {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        _selectedNoteIds.value = emptySet()
        viewModelScope.launch {
            repository.setCategoryForNotes(ids, categoryId)
        }
    }

    fun createCategoryAndAssignSelected(name: String) {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        _selectedNoteIds.value = emptySet()
        viewModelScope.launch {
            val newCatId = repository.addCategory(name)
            if (newCatId != null) {
                repository.setCategoryForNotes(ids, newCatId)
            }
        }
    }

    fun deleteSelectedNotesWithUndo(onDeleted: (count: Int) -> Unit) {
        val ids = uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        _selectedNoteIds.value = emptySet()
        viewModelScope.launch {
            val deleted = repository.deleteNotesByIds(ids)
            if (deleted.isNotEmpty()) {
                recentlyDeletedNotes = deleted
                onDeleted(deleted.size)
            }
        }
    }

    fun deleteSingleNoteWithUndo(noteId: Long, onDeleted: () -> Unit) {
        viewModelScope.launch {
            val deleted = repository.deleteNote(noteId)
            if (deleted != null) {
                recentlyDeletedNotes = listOf(deleted)
                onDeleted()
            }
        }
    }

    fun undoDelete() {
        val backup = recentlyDeletedNotes
        if (backup.isEmpty()) return
        recentlyDeletedNotes = emptyList()
        viewModelScope.launch {
            repository.upsertNotes(backup)
        }
    }

    fun addCategory(name: String, selectAfterCreate: Boolean = false) {
        viewModelScope.launch {
            val newId = repository.addCategory(name)
            if (selectAfterCreate && newId != null) {
                _selectedCategoryId.value = newId
            }
        }
    }

    fun renameCategory(category: CategoryEntity, newName: String) {
        viewModelScope.launch {
            repository.renameCategory(category, newName)
        }
    }

    fun reorderCategories(orderedCategories: List<CategoryEntity>) {
        viewModelScope.launch {
            repository.updateCategoriesOrder(orderedCategories)
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            if (_selectedCategoryId.value == category.id) {
                _selectedCategoryId.value = null
            }
            repository.deleteCategory(category.id)
        }
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    companion object {
        fun factory(
            repository: NotesRepository,
            prefs: UserPreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return HomeViewModel(repository, prefs) as T
            }
        }
    }
}
