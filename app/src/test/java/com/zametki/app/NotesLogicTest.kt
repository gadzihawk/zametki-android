package com.zametki.app

import com.zametki.app.data.ChecklistItem
import com.zametki.app.data.CoverCropConfig
import com.zametki.app.data.NoteEntity
import com.zametki.app.data.NoteJsonCodec
import com.zametki.app.data.NotePhoto
import com.zametki.app.data.toUiModel
import com.zametki.app.ui.theme.NoteCardPalette
import com.zametki.app.util.DateFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NotesLogicTest {

    @Test
    fun cyrillicCaseInsensitiveSearchMatchesTitleContentChecklistAndCategory() {
        val checklist = listOf(
            ChecklistItem(id = "1", text = "Кофе", isChecked = true),
            ChecklistItem(id = "2", text = "Молоко", isChecked = false)
        )
        val entity = NoteEntity(
            id = 42L,
            title = "Покупки",
            content = "Саппоро • Отару",
            checklistJson = NoteJsonCodec.encodeChecklist(checklist),
            categoryId = 7L,
            isPinned = true
        )
        val uiModel = entity.toUiModel(mapOf(7L to "Личное"))

        assertTrue(uiModel.matchesQuery(""))
        assertTrue(uiModel.matchesQuery("покупки"))
        assertTrue(uiModel.matchesQuery("ПОКУПКИ"))
        assertTrue(uiModel.matchesQuery("кофе"))
        assertTrue(uiModel.matchesQuery("МОЛОКО"))
        assertTrue(uiModel.matchesQuery("саппоро"))
        assertTrue(uiModel.matchesQuery("личное"))
        assertFalse(uiModel.matchesQuery("несуществующий текст"))
    }

    @Test
    fun freeformPhotoAndCoverCropJsonRoundTripAndLegacyCompatibility() {
        val photo = NotePhoto(
            id = "p1",
            path = "/data/user/0/com.zametki.app/files/note_images/photo_1.jpg",
            xDp = 42.5f,
            yDp = 168f,
            widthDp = 260f,
            heightDp = 195f,
            aspectRatio = 1.333f,
            rotationDeg = -27.5f
        )
        val encodedPhotos = NoteJsonCodec.encodePhotos(listOf(photo))
        val decodedPhotos = NoteJsonCodec.decodePhotos(encodedPhotos)
        assertEquals(1, decodedPhotos.size)
        assertEquals(42.5f, decodedPhotos.first().xDp, 0.001f)
        assertEquals(168f, decodedPhotos.first().yDp, 0.001f)
        assertEquals(260f, decodedPhotos.first().widthDp, 0.001f)
        assertEquals(-27.5f, decodedPhotos.first().rotationDeg, 0.001f)

        // Legacy v1.0.0 List<String> JSON compatibility
        val legacyDecoded = NoteJsonCodec.decodePhotos("""["/data/legacy_img.jpg"]""")
        assertEquals(1, legacyDecoded.size)
        assertEquals("/data/legacy_img.jpg", legacyDecoded.first().path)

        // Cover crop region config round-trip
        val cover = CoverCropConfig(
            sourcePath = "/data/src.jpg",
            croppedPath = "/data/cropped.jpg",
            normLeft = 0.12f,
            normTop = 0.25f,
            normRight = 0.88f,
            normBottom = 0.95f
        )
        val decodedCover = NoteJsonCodec.decodeCoverConfig(NoteJsonCodec.encodeCoverConfig(cover))
        assertNotNull(decodedCover)
        assertEquals(0.12f, decodedCover!!.normLeft, 0.001f)
        assertEquals(0.95f, decodedCover.normBottom, 0.001f)

        // Free-form text blocks above, beside, and below photo
        val blocks = listOf(
            com.zametki.app.data.NoteTextBlock(text = "Снизу под фото", xDp = 18f, yDp = 320f),
            com.zametki.app.data.NoteTextBlock(text = "Сверху над фото", xDp = 18f, yDp = 10f),
            com.zametki.app.data.NoteTextBlock(text = "Справа от фото", xDp = 210f, yDp = 140f, widthDp = 140f)
        )
        val encodedBlocks = NoteJsonCodec.encodeTextBlocks(blocks)
        val decodedBlocks = NoteJsonCodec.decodeTextBlocks(encodedBlocks)
        assertEquals(3, decodedBlocks.size)
        val summary = NoteJsonCodec.summarizeBlocksToContent(decodedBlocks)
        assertEquals("Сверху над фото\nСправа от фото\nСнизу под фото", summary)
    }

    @Test
    fun blankDraftDetectionHandlesFreeformPhotosAndCovers() {
        val blankEntity = NoteEntity(
            id = 1L,
            title = "   ",
            content = "",
            checklistJson = NoteJsonCodec.encodeChecklist(listOf(ChecklistItem(text = "  ")))
        )
        assertTrue(blankEntity.toUiModel(emptyMap()).isEmptyDraft())

        val coverOnlyEntity = NoteEntity(
            id = 2L,
            coverConfigJson = NoteJsonCodec.encodeCoverConfig(
                CoverCropConfig(sourcePath = "/data/s.jpg", croppedPath = "/data/c.jpg")
            )
        )
        assertFalse(coverOnlyEntity.toUiModel(emptyMap()).isEmptyDraft())
    }

    @Test
    fun russianDateFormattingMatchesDesign() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 24, 15, 45, 0)
        }.timeInMillis

        val todayMorning = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 24, 10, 24, 0)
        }.timeInMillis

        val yesterday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 18, 0, 0)
        }.timeInMillis

        val dec22 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 22, 12, 0, 0)
        }.timeInMillis

        assertEquals("Сегодня, 10:24", DateFormatter.formatNoteTimestamp(todayMorning, now))
        assertEquals("Вчера", DateFormatter.formatNoteTimestamp(yesterday, now))
        assertEquals("22 декабря", DateFormatter.formatNoteTimestamp(dec22, now))
    }

    @Test
    fun cardPaletteResolvesAllPresetsInBothThemes() {
        assertEquals(9, NoteCardPalette.presets.size)
        for (i in 0 until 9) {
            val dark = NoteCardPalette.resolve(i, isDarkTheme = true)
            val light = NoteCardPalette.resolve(i, isDarkTheme = false)
            assertFalse(dark.background == light.background)
        }
    }

    @Test
    fun linkifyDetectsUrlsAccuratelyAndIgnoresEmailsAndTrailingPunctuation() {
        val text = "Ссылки: https://kaspi.kz/shop, www.google.com и t.me/durov! Почта test@gmail.com не ссылка. Вики: https://ru.wikipedia.org/wiki/Дюна_(роман)."
        val matches = com.zametki.app.util.LinkifyHelper.findUrls(text)
        assertEquals(4, matches.size)
        assertEquals("https://kaspi.kz/shop", matches[0].normalizedUrl)
        assertEquals("https://www.google.com", matches[1].normalizedUrl)
        assertEquals("https://t.me/durov", matches[2].normalizedUrl)
        assertEquals("https://ru.wikipedia.org/wiki/Дюна_(роман)", matches[3].normalizedUrl)
    }

    @Test
    fun positionedChecklistBlocksAndPerCategoryLayoutRoundTrip() {
        val bottomList = com.zametki.app.data.NoteChecklistBlock(
            xDp = 18f,
            yDp = 340f,
            items = listOf(ChecklistItem(text = "Нижний пункт", isChecked = false))
        )
        val rightList = com.zametki.app.data.NoteChecklistBlock(
            xDp = 220f,
            yDp = 120f,
            widthDp = 140f,
            items = listOf(ChecklistItem(text = "Пункт справа от фото", isChecked = true))
        )
        val raw = NoteJsonCodec.encodeChecklistBlocks(listOf(bottomList, rightList))
        val decoded = NoteJsonCodec.decodeChecklistBlocks(raw)
        assertEquals(2, decoded.size)

        val flattened = NoteJsonCodec.flattenChecklistBlocks(decoded)
        assertEquals(listOf("Пункт справа от фото", "Нижний пункт"), flattened.map { it.text })

        val catGrid = com.zametki.app.data.CategoryEntity(id = 1, name = "Личное", isGridLayout = true)
        val catList = catGrid.copy(id = 2, name = "Работа", isGridLayout = false)
        assertTrue(catGrid.isGridLayout)
        assertFalse(catList.isGridLayout)
    }
}
