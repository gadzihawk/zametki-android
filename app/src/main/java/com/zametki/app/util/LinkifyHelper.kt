package com.zametki.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration

data class UrlMatch(
    val start: Int,
    val endExclusive: Int,
    val rawText: String,
    val normalizedUrl: String
)

object LinkifyHelper {

    const val URL_TAG = "URL_LINK"

    private val urlRegex = Regex(
        pattern = """(?i)(?:https?://[^\s<>"]+|www\.[a-z0-9а-яё.-]+\.[a-zа-яё]{2,}[^\s<>"]*|(?:[a-z0-9а-яё](?:[a-z0-9а-яё-]{0,61}[a-z0-9а-яё])?\.)+(?:com|ru|kz|org|net|io|me|app|dev|tv|co|info|biz|su|by|ua|uz|kg|edu|gov|рф)(?:/[^\s<>"]*)?)"""
    )

    private val trailingPunctuation = charArrayOf('.', ',', '!', '?', ';', ':', '"', '\'', '»', ']')

    fun linkColor(isDarkTheme: Boolean): Color {
        return if (isDarkTheme) Color(0xFF68B7FF) else Color(0xFF0B63CE)
    }

    fun findUrls(text: String): List<UrlMatch> {
        if (text.isBlank()) return emptyList()
        val results = mutableListOf<UrlMatch>()
        for (m in urlRegex.findAll(text)) {
            val start = m.range.first
            // Skip email domain part (e.g. user@gmail.com)
            if (start > 0 && (text[start - 1] == '@' || text[start - 1].isLetterOrDigit())) {
                continue
            }

            var endExcl = m.range.last + 1
            // Strip trailing punctuation cleanly while preserving balanced Wikipedia-style parentheses
            while (endExcl > start) {
                val lastChar = text[endExcl - 1]
                if (lastChar in trailingPunctuation) {
                    endExcl--
                } else if (lastChar == ')') {
                    val candidate = text.substring(start, endExcl)
                    val opens = candidate.count { it == '(' }
                    val closes = candidate.count { it == ')' }
                    if (closes > opens) {
                        endExcl--
                    } else {
                        break
                    }
                } else {
                    break
                }
            }

            if (endExcl <= start + 3) continue
            val raw = text.substring(start, endExcl)
            val normalized = normalizeUrl(raw)
            results.add(
                UrlMatch(
                    start = start,
                    endExclusive = endExcl,
                    rawText = raw,
                    normalizedUrl = normalized
                )
            )
        }
        return results
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun buildHighlightedAnnotatedString(
        text: String,
        linkColor: Color,
        strikeThrough: Boolean = false
    ): AnnotatedString {
        val matches = findUrls(text)
        if (matches.isEmpty()) {
            return AnnotatedString(text)
        }
        val decoration = if (strikeThrough) {
            TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
        } else {
            TextDecoration.Underline
        }
        return buildAnnotatedString {
            append(text)
            for (m in matches) {
                addStyle(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = decoration
                    ),
                    start = m.start,
                    end = m.endExclusive
                )
                addStringAnnotation(
                    tag = URL_TAG,
                    annotation = m.normalizedUrl,
                    start = m.start,
                    end = m.endExclusive
                )
            }
        }
    }

    /**
     * Accurately checks whether [tapPosition] (in the text composable's local pixel coordinates)
     * landed directly on a rendered URL glyph, ignoring empty space to the right/left of the line.
     */
    fun hitTestUrlInLayout(
        text: String,
        layout: TextLayoutResult?,
        tapPosition: Offset
    ): String? {
        if (layout == null || text.isEmpty()) return null
        val matches = findUrls(text)
        if (matches.isEmpty()) return null

        if (tapPosition.y < -4f || tapPosition.y > layout.size.height + 4f) return null
        if (layout.lineCount <= 0) return null

        val clampedY = tapPosition.y.coerceIn(0f, layout.size.height.toFloat().coerceAtLeast(0f))
        val line = layout.getLineForVerticalPosition(clampedY)
        if (line < 0 || line >= layout.lineCount) return null

        if (tapPosition.y < layout.getLineTop(line) - 6f ||
            tapPosition.y > layout.getLineBottom(line) + 6f
        ) {
            return null
        }

        val lineLeft = minOf(layout.getLineLeft(line), layout.getLineRight(line))
        val lineRight = maxOf(layout.getLineLeft(line), layout.getLineRight(line))
        if (tapPosition.x < lineLeft - 4f || tapPosition.x > lineRight + 4f) {
            return null
        }

        val offset = layout.getOffsetForPosition(tapPosition)
        val directHit = matches.firstOrNull { offset >= it.start && offset < it.endExclusive }
        if (directHit != null) return directHit.normalizedUrl

        val boundaryHit = matches.firstOrNull { offset == it.endExclusive && it.endExclusive > it.start }
        if (boundaryHit != null) {
            val lastCharBox = runCatching { layout.getBoundingBox(boundaryHit.endExclusive - 1) }.getOrNull()
            if (lastCharBox != null && tapPosition.x <= lastCharBox.right + 6f) {
                return boundaryHit.normalizedUrl
            }
        }
        return null
    }

    fun openUrl(context: Context, url: String) {
        val normalized = normalizeUrl(url)
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
        }
    }
}

class UrlHighlightVisualTransformation(
    private val linkColor: Color,
    private val strikeThrough: Boolean = false
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = LinkifyHelper.buildHighlightedAnnotatedString(
            text = text.text,
            linkColor = linkColor,
            strikeThrough = strikeThrough
        )
        return TransformedText(highlighted, OffsetMapping.Identity)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UrlHighlightVisualTransformation) return false
        return linkColor == other.linkColor && strikeThrough == other.strikeThrough
    }

    override fun hashCode(): Int {
        return 31 * linkColor.hashCode() + strikeThrough.hashCode()
    }
}

fun Modifier.openUrlOnLinkTap(
    text: String,
    isFieldFocused: Boolean,
    getLayout: () -> TextLayoutResult?,
    onOpenUrl: (String) -> Unit
): Modifier = this.pointerInput(text, isFieldFocused) {
    if (LinkifyHelper.findUrls(text).isEmpty()) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(
            pass = PointerEventPass.Initial,
            requireUnconsumed = false
        )
        val hitUrl = LinkifyHelper.hitTestUrlInLayout(
            text = text,
            layout = getLayout(),
            tapPosition = down.position
        ) ?: return@awaitEachGesture

        val startTime = System.currentTimeMillis()
        val startPos = down.position
        val slop = viewConfiguration.touchSlop
        val longPressMs = viewConfiguration.longPressTimeoutMillis

        if (!isFieldFocused) {
            down.consume()
        }

        var canceled = false
        var releasedCleanly = false

        while (true) {
            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
            if (System.currentTimeMillis() - startTime >= longPressMs) {
                canceled = true
                break
            }
            val change = event.changes.firstOrNull { it.id == down.id }
                ?: event.changes.firstOrNull()
            if (change == null || !change.pressed) {
                change?.consume()
                releasedCleanly = true
                break
            }
            if ((change.position - startPos).getDistance() > slop) {
                canceled = true
                break
            }
        }

        if (releasedCleanly && !canceled) {
            onOpenUrl(hitUrl)
        }
    }
}
