package com.zametki.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.util.Calendar

class NotesRepository(
    private val dao: NoteDao,
    private val prefs: UserPreferencesRepository,
    val mediaStorage: MediaStorageManager
) {

    val categoriesFlow: Flow<List<CategoryEntity>> = dao.observeCategories()

    val notesFlow: Flow<List<NoteUiModel>> = combine(
        dao.observeAllNotes(),
        dao.observeCategories()
    ) { notes, categories ->
        val categoryMap = categories.associate { it.id to it.name }
        notes.map { it.toUiModel(categoryMap) }
    }.flowOn(Dispatchers.Default)

    suspend fun getNoteById(id: Long): NoteUiModel? = withContext(Dispatchers.IO) {
        val entity = dao.getNoteById(id) ?: return@withContext null
        val categories = dao.getCategoriesOnce().associate { it.id to it.name }
        entity.toUiModel(categories)
    }

    suspend fun upsertNote(note: NoteEntity): Long = withContext(Dispatchers.IO) {
        dao.upsertNote(note)
    }

    suspend fun upsertNotes(notes: List<NoteEntity>) = withContext(Dispatchers.IO) {
        if (notes.isNotEmpty()) {
            dao.upsertNotes(notes)
        }
    }

    suspend fun deleteNote(id: Long): NoteEntity? = withContext(Dispatchers.IO) {
        val existing = dao.getNoteById(id)
        if (existing != null) {
            dao.deleteNoteById(id)
        }
        existing
    }

    suspend fun deleteNotesByIds(ids: List<Long>): List<NoteEntity> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyList()
        val existing = dao.getNotesByIds(ids)
        if (existing.isNotEmpty()) {
            dao.deleteNotesByIds(ids)
        }
        existing
    }

    suspend fun setPinForNotes(ids: List<Long>, isPinned: Boolean) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        dao.updatePinForIds(ids, isPinned, System.currentTimeMillis())
    }

    suspend fun setColorForNotes(ids: List<Long>, colorIndex: Int) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        dao.updateColorForIds(ids, colorIndex)
    }

    suspend fun setCategoryForNotes(ids: List<Long>, categoryId: Long?) =
        withContext(Dispatchers.IO) {
            if (ids.isEmpty()) return@withContext
            dao.updateCategoryForIds(ids, categoryId)
        }

    suspend fun addCategory(rawName: String): Long? = withContext(Dispatchers.IO) {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return@withContext null
        val existing = dao.getCategoriesOnce()
        val duplicate = existing.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        if (duplicate != null) return@withContext duplicate.id
        val nextOrder = (existing.maxOfOrNull { it.sortOrder } ?: 0) + 1
        dao.insertCategory(CategoryEntity(name = trimmed, sortOrder = nextOrder))
    }

    suspend fun renameCategory(category: CategoryEntity, newName: String) =
        withContext(Dispatchers.IO) {
            val trimmed = newName.trim()
            if (trimmed.isEmpty()) return@withContext
            dao.updateCategory(category.copy(name = trimmed))
        }

    suspend fun updateCategoriesOrder(orderedCategories: List<CategoryEntity>) =
        withContext(Dispatchers.IO) {
            if (orderedCategories.isEmpty()) return@withContext
            val reindexed = orderedCategories.mapIndexed { index, cat ->
                cat.copy(sortOrder = index + 1)
            }
            dao.updateCategories(reindexed)
        }

    suspend fun setCategoryLayoutMode(categoryId: Long, isGridLayout: Boolean) =
        withContext(Dispatchers.IO) {
            dao.updateCategoryLayoutMode(categoryId, isGridLayout)
        }

    suspend fun deleteCategory(categoryId: Long) = withContext(Dispatchers.IO) {
        dao.clearCategoryFromNotes(categoryId)
        dao.deleteCategoryById(categoryId)
    }

    /**
     * Seeds default categories and sample notes (without voice notes) on very first launch.
     */
    suspend fun ensureInitialSeed() = withContext(Dispatchers.IO) {
        val settings = prefs.getSettingsOnce()
        if (settings.hasSeededDemo) return@withContext

        if (dao.getCategoriesOnce().isEmpty() && dao.getNotesCount() == 0) {
            val personalId = dao.insertCategory(CategoryEntity(name = "Личное", sortOrder = 1))
            val workId = dao.insertCategory(CategoryEntity(name = "Работа", sortOrder = 2))
            val ideasId = dao.insertCategory(CategoryEntity(name = "Идеи", sortOrder = 3))

            val now = System.currentTimeMillis()
            val todayMorning = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 24)
            }.timeInMillis
            val yesterday = now - 24L * 60L * 60L * 1000L
            val twoDaysAgo = now - 2L * 24L * 60L * 60L * 1000L
            val fourDaysAgo = now - 4L * 24L * 60L * 60L * 1000L

            // 1. Покупки (Pinned, Forest Green, Checklist)
            dao.upsertNote(
                NoteEntity(
                    title = "Покупки",
                    content = "",
                    checklistJson = NoteJsonCodec.encodeChecklist(
                        listOf(
                            ChecklistItem(text = "Кофе", isChecked = true),
                            ChecklistItem(text = "Молоко", isChecked = true),
                            ChecklistItem(text = "Хлеб", isChecked = false),
                            ChecklistItem(text = "Яблоки", isChecked = false)
                        )
                    ),
                    colorIndex = 1,
                    categoryId = personalId,
                    isPinned = true,
                    createdAt = todayMorning,
                    updatedAt = todayMorning
                )
            )

            // 2. Япония (Pinned, Dusk Purple, Cover Photo)
            dao.upsertNote(
                NoteEntity(
                    title = "Япония",
                    content = "Саппоро • Отару",
                    isFullBleedImage = true,
                    coverConfigJson = NoteJsonCodec.encodeCoverConfig(
                        CoverCropConfig(
                            sourcePath = "file:///android_asset/demo/japan_fuji.jpg",
                            croppedPath = "file:///android_asset/demo/japan_fuji.jpg"
                        )
                    ),
                    colorIndex = 2,
                    categoryId = personalId,
                    isPinned = true,
                    createdAt = yesterday,
                    updatedAt = yesterday - 1000L
                )
            )

            // 3. Идея для фото (Charcoal/Default, movable/resizable Sunset Hiker photo inside note)
            dao.upsertNote(
                NoteEntity(
                    title = "Идея для фото",
                    content = "",
                    imagePathsJson = NoteJsonCodec.encodePhotos(
                        listOf(
                            NotePhoto(
                                path = "file:///android_asset/demo/sunset_hiker.jpg",
                                xDp = 18f,
                                yDp = 76f,
                                widthDp = 264f,
                                heightDp = 198f,
                                aspectRatio = 1.333f
                            )
                        )
                    ),
                    colorIndex = 0,
                    categoryId = ideasId,
                    isPinned = false,
                    createdAt = twoDaysAgo,
                    updatedAt = twoDaysAgo
                )
            )

            // 4. По работе (Deep Navy)
            dao.upsertNote(
                NoteEntity(
                    title = "По работе",
                    content = "Обновить макет\nОтправить отчёт",
                    colorIndex = 5,
                    categoryId = workId,
                    isPinned = false,
                    createdAt = fourDaysAgo,
                    updatedAt = fourDaysAgo + 2000L
                )
            )

            // 5. Книги (Plum with open-book decorative line art)
            dao.upsertNote(
                NoteEntity(
                    title = "Книги",
                    content = "Дюна\nСолярис",
                    colorIndex = 4,
                    categoryId = personalId,
                    isPinned = false,
                    decorationType = 1,
                    createdAt = fourDaysAgo,
                    updatedAt = fourDaysAgo
                )
            )
        }

        prefs.markDemoSeeded()
    }
}
