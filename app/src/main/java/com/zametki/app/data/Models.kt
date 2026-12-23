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
 * Free-form movable and resizable photo placed inside a note.
 * Coordinates and dimensions are stored in density-independent pixels (dp) relative to the note workspace.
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
    val sortOrder: Int = 0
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
    val checklistJson: String = "[]",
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
    val checklist: List<ChecklistItem>,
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
        if (categoryName?.contains(q, ignoreCase = true) == true) return true
        if (checklist.any { it.text.contains(q, ignoreCase = true) }) return true
        return false
    }

    fun isEmptyDraft(): Boolean {
        return title.isBlank() &&
            content.isBlank() &&
            checklist.none { it.text.isNotBlank() } &&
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

    fun decodePhotos(raw: String): List<NotePhoto> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        // First try decoding structured List<NotePhoto>
        runCatching {
            return json.decodeFromString<List<NotePhoto>>(raw)
        }
        // Fallback for legacy List<String> paths from v1.0.0
        return runCatching {
            val legacyPaths = json.decodeFromString<List<String>>(raw)
            legacyPaths.mapIndexed { idx, path ->
                NotePhoto(
                    path = path,
                    xDp = 18f,
                    yDp = 96f + idx * 190f,
                    widthDp = 240f,
                    heightDp = 180f,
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
        content = content,
        checklist = NoteJsonCodec.decodeChecklist(checklistJson),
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
