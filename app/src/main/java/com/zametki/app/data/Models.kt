package com.zametki.app.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Immutable
@Serializable
data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val isChecked: Boolean = false
)

/**
 * Free-form checklist block positioned anywhere on the note canvas (above, below, left, or right of photos).
 */
@Immutable
@Serializable
data class NoteChecklistBlock(
    val id: String = UUID.randomUUID().toString(),
    val items: List<ChecklistItem> = emptyList(),
    val xDp: Float = 18f,
    val yDp: Float = 8f,
    val widthDp: Float = 0f
)

/**
 * Free-form text block positioned anywhere on the note canvas (above, below, left, or right of photos).
 */
@Immutable
@Serializable
data class NoteTextBlock(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val xDp: Float = 18f,
    val yDp: Float = 8f,
    val widthDp: Float = 0f // 0f means stretch automatically from xDp to right margin
)

/**
 * Free-form movable, resizable, and 360-degree rotatable photo placed inside a note.
 */
@Immutable
@Serializable
data class NotePhoto(
    val id: String = UUID.randomUUID().toString(),
    val path: String,
    val xDp: Float = 18f,
    val yDp: Float = 120f,
    val widthDp: Float = 220f,
    val heightDp: Float = 165f,
    val aspectRatio: Float = 1.333f,
    val rotationDeg: Float = 0f
)

/**
 * Stores the exact user-selected crop region for a note's cover image,
 * along with the original source path so the visible region can be re-adjusted anytime.
 */
@Immutable
@Serializable
data class CoverCropConfig(
    val sourcePath: String,
    val croppedPath: String,
    val normLeft: Float = 0f,
    val normTop: Float = 0f,
    val normRight: Float = 1f,
    val normBottom: Float = 1f
)

@Immutable
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val isGridLayout: Boolean = true
)

@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["isPinned", "updatedAt"]),
        Index(value = ["categoryId"])
    ]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String = "",
    val content: String = "",
    val textBlocksJson: String = "[]",
    val checklistJson: String = "[]",
    val checklistBlocksJson: String = "[]",
    val imagePathsJson: String = "[]",
    val isFullBleedImage: Boolean = false,
    val coverConfigJson: String? = null,
    val colorIndex: Int = 0,
    val categoryId: Long? = null,
    val isPinned: Boolean = false,
    val decorationType: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
data class NoteUiModel(
    val id: Long,
    val title: String,
    val content: String,
    val textBlocks: List<NoteTextBlock>,
    val checklist: List<ChecklistItem>,
    val checklistBlocks: List<NoteChecklistBlock>,
    val photos: List<NotePhoto>,
    val coverConfig: CoverCropConfig?,
    val colorIndex: Int,
    val categoryId: Long?,
    val categoryName: String?,
    val isPinned: Boolean,
    val decorationType: Int,
    val createdAt: Long,
    val updatedAt: Long
) {
    fun matchesQuery(rawQuery: String): Boolean {
        val q = rawQuery.trim()
        if (q.isEmpty()) return true
        if (title.contains(q, ignoreCase = true)) return true
        if (content.contains(q, ignoreCase = true)) return true
        if (textBlocks.any { it.text.contains(q, ignoreCase = true) }) return true
        if (categoryName?.contains(q, ignoreCase = true) == true) return true
        if (checklist.any { it.text.contains(q, ignoreCase = true) }) return true
        if (checklistBlocks.any { block -> block.items.any { it.text.contains(q, ignoreCase = true) } }) return true
        return false
    }

    fun isEmptyDraft(): Boolean {
        return title.isBlank() &&
            content.isBlank() &&
            textBlocks.none { it.text.isNotBlank() } &&
            checklist.none { it.text.isNotBlank() } &&
            checklistBlocks.none { block -> block.items.any { it.text.isNotBlank() } } &&
            photos.isEmpty() &&
            coverConfig == null
    }
}

object NoteJsonCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun decodeChecklist(raw: String): List<ChecklistItem> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching { json.decodeFromString<List<ChecklistItem>>(raw) }
            .getOrDefault(emptyList())
    }

    fun encodeChecklist(items: List<ChecklistItem>): String {
        if (items.isEmpty()) return "[]"
        return json.encodeToString(items)
    }

    fun decodeChecklistBlocks(
        rawBlocksJson: String,
        fallbackChecklistJson: String = "[]"
    ): List<NoteChecklistBlock> {
        if (rawBlocksJson.isNotBlank() && rawBlocksJson != "[]") {
            val parsed = runCatching {
                json.decodeFromString<List<NoteChecklistBlock>>(rawBlocksJson)
            }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) return parsed
        }
        val legacyItems = decodeChecklist(fallbackChecklistJson)
        return if (legacyItems.isNotEmpty()) {
            listOf(
                NoteChecklistBlock(
                    items = legacyItems,
                    xDp = 18f,
                    yDp = 8f,
                    widthDp = 0f
                )
            )
        } else {
            emptyList()
        }
    }

    fun encodeChecklistBlocks(blocks: List<NoteChecklistBlock>): String {
        val cleaned = blocks.mapNotNull { block ->
            val validItems = block.items.filter { it.text.isNotBlank() || it.isChecked }
            if (validItems.isEmpty()) null else block.copy(items = validItems)
        }
        if (cleaned.isEmpty()) return "[]"
        return json.encodeToString(cleaned)
    }

    fun flattenChecklistBlocks(blocks: List<NoteChecklistBlock>): List<ChecklistItem> {
        return blocks
            .sortedWith(compareBy<NoteChecklistBlock>({ (it.yDp / 24f).toInt() }, { it.xDp }))
            .flatMap { block -> block.items.filter { it.text.isNotBlank() || it.isChecked } }
    }

    fun decodeTextBlocks(raw: String, fallbackContent: String = ""): List<NoteTextBlock> {
        if (raw.isNotBlank() && raw != "[]") {
            val parsed = runCatching { json.decodeFromString<List<NoteTextBlock>>(raw) }
                .getOrDefault(emptyList())
            if (parsed.isNotEmpty()) return parsed
        }
        return if (fallbackContent.isNotBlank()) {
            listOf(NoteTextBlock(text = fallbackContent, xDp = 18f, yDp = 8f, widthDp = 0f))
        } else {
            emptyList()
        }
    }

    fun encodeTextBlocks(blocks: List<NoteTextBlock>): String {
        val nonBlank = blocks.filter { it.text.isNotBlank() }
        if (nonBlank.isEmpty()) return "[]"
        return json.encodeToString(nonBlank)
    }

    fun summarizeBlocksToContent(blocks: List<NoteTextBlock>): String {
        return blocks
            .filter { it.text.isNotBlank() }
            .sortedWith(compareBy<NoteTextBlock>({ (it.yDp / 24f).toInt() }, { it.xDp }))
            .joinToString("\n") { it.text.trimEnd() }
    }

    fun decodePhotos(raw: String): List<NotePhoto> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        runCatching {
            return json.decodeFromString<List<NotePhoto>>(raw)
        }
        return runCatching {
            val legacyPaths = json.decodeFromString<List<String>>(raw)
            legacyPaths.mapIndexed { idx, path ->
                NotePhoto(
                    path = path,
                    xDp = 18f,
                    yDp = 96f + idx * 190f,
                    widthDp = 220f,
                    heightDp = 165f,
                    aspectRatio = 1.333f
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodePhotos(photos: List<NotePhoto>): String {
        if (photos.isEmpty()) return "[]"
        return json.encodeToString(photos)
    }

    fun decodeCoverConfig(raw: String?): CoverCropConfig? {
        if (raw.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<CoverCropConfig>(raw) }.getOrNull()
    }

    fun encodeCoverConfig(config: CoverCropConfig?): String? {
        if (config == null) return null
        return json.encodeToString(config)
    }
}

fun NoteEntity.toUiModel(categoriesById: Map<Long, String>): NoteUiModel {
    val decodedPhotos = NoteJsonCodec.decodePhotos(imagePathsJson)
    val decodedChecklistBlocks = NoteJsonCodec.decodeChecklistBlocks(
        rawBlocksJson = checklistBlocksJson,
        fallbackChecklistJson = checklistJson
    )
    val resolvedChecklist = NoteJsonCodec.flattenChecklistBlocks(decodedChecklistBlocks)
        .ifEmpty { NoteJsonCodec.decodeChecklist(checklistJson) }

    // Offset fallback legacy text slightly down if legacy checklist also occupies top (18f, 8f)
    val decodedBlocks = NoteJsonCodec.decodeTextBlocks(textBlocksJson, content).let { blocks ->
        if (textBlocksJson == "[]" &&
            checklistBlocksJson == "[]" &&
            decodedChecklistBlocks.isNotEmpty() &&
            blocks.size == 1 &&
            blocks.first().yDp <= 12f
        ) {
            val shiftY = 16f + resolvedChecklist.size * 34f
            listOf(blocks.first().copy(yDp = shiftY))
        } else {
            blocks
        }
    }

    val resolvedContent = if (content.isNotBlank()) {
        content
    } else {
        NoteJsonCodec.summarizeBlocksToContent(decodedBlocks)
    }
    val explicitCover = NoteJsonCodec.decodeCoverConfig(coverConfigJson)
    val resolvedCover = explicitCover ?: if (isFullBleedImage && decodedPhotos.isNotEmpty()) {
        CoverCropConfig(
            sourcePath = decodedPhotos.first().path,
            croppedPath = decodedPhotos.first().path
        )
    } else {
        null
    }

    return NoteUiModel(
        id = id,
        title = title,
        content = resolvedContent,
        textBlocks = decodedBlocks,
        checklist = resolvedChecklist,
        checklistBlocks = decodedChecklistBlocks,
        photos = decodedPhotos,
        coverConfig = resolvedCover,
        colorIndex = colorIndex,
        categoryId = categoryId,
        categoryName = categoryId?.let { categoriesById[it] },
        isPinned = isPinned,
        decorationType = decorationType,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
