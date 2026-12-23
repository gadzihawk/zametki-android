package com.zametki.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class CardColorSpec(
    val index: Int,
    val nameRu: String,
    val darkBg: Color,
    val darkBorder: Color,
    val darkAccent: Color,
    val darkTitle: Color,
    val darkBody: Color,
    val darkMuted: Color,
    val lightBg: Color,
    val lightBorder: Color,
    val lightAccent: Color,
    val lightTitle: Color,
    val lightBody: Color,
    val lightMuted: Color
)

@Immutable
data class ResolvedCardColors(
    val background: Color,
    val border: Color,
    val accent: Color,
    val title: Color,
    val body: Color,
    val muted: Color
)

object NoteCardPalette {

    val presets: List<CardColorSpec> = listOf(
        // 0: Default Charcoal / Clean White ("Идея для фото")
        CardColorSpec(
            index = 0,
            nameRu = "Стандартный",
            darkBg = Color(0xFF232429),
            darkBorder = Color(0xFF2E3037),
            darkAccent = Color(0xFF9AF5C4),
            darkTitle = Color(0xFFFFFFFF),
            darkBody = Color(0xFFE5E7EC),
            darkMuted = Color(0xFF9BA0A8),
            lightBg = Color(0xFFFFFFFF),
            lightBorder = Color(0xFFE1E5EC),
            lightAccent = Color(0xFF159960),
            lightTitle = Color(0xFF111418),
            lightBody = Color(0xFF2B3139),
            lightMuted = Color(0xFF707884)
        ),
        // 1: Forest Green ("Покупки")
        CardColorSpec(
            index = 1,
            nameRu = "Изумрудный",
            darkBg = Color(0xFF1F382B),
            darkBorder = Color(0xFF2A4A39),
            darkAccent = Color(0xFF8EF5BE),
            darkTitle = Color(0xFFFFFFFF),
            darkBody = Color(0xFFEBF5EF),
            darkMuted = Color(0xFF9EB5A8),
            lightBg = Color(0xFFDFF5E8),
            lightBorder = Color(0xFFBBE7CD),
            lightAccent = Color(0xFF138450),
            lightTitle = Color(0xFF0D261A),
            lightBody = Color(0xFF1C3D2C),
            lightMuted = Color(0xFF4F7662)
        ),
        // 2: Dusk Purple ("Япония")
        CardColorSpec(
            index = 2,
            nameRu = "Лавандовый",
            darkBg = Color(0xFF46395B),
            darkBorder = Color(0xFF574770),
            darkAccent = Color(0xFFD6B4FC),
            darkTitle = Color(0xFFFFFFFF),
            darkBody = Color(0xFFF0EAF9),
            darkMuted = Color(0xFFC4B7D8),
            lightBg = Color(0xFFECE5FA),
            lightBorder = Color(0xFFD4C5F2),
            lightAccent = Color(0xFF663CA9),
            lightTitle = Color(0xFF211536),
            lightBody = Color(0xFF362654),
            lightMuted = Color(0xFF695987)
        ),
        // 3: Warm Terracotta Brown ("Голосовая запись")
        CardColorSpec(
            index = 3,
            nameRu = "Терракотовый",
            darkBg = Color(0xFF443029),
            darkBorder = Color(0xFF573E35),
            darkAccent = Color(0xFFF49B56),
            darkTitle = Color(0xFFFFFFFF),
            darkBody = Color(0xFFF5EAE5),
            darkMuted = Color(0xFFC0AAA0),
            lightBg = Color(0xFFFAE7DD),
            lightBorder = Color(0xFFF1CCB8),
            lightAccent = Color(0xFFC95E16),
            lightTitle = Color(0xFF2E180E),
            lightBody = Color(0xFF4A2A1B),
            lightMuted = Color(0xFF84604F)
        ),
        // 4: Deep Plum ("Книги")
        CardColorSpec(
            index = 4,
            nameRu = "Сливовый",
            darkBg = Color(0xFF412B42),
            darkBorder = Color(0xFF533754),
            darkAccent = Color(0xFFE3A8E8),
            darkTitle = Color(0xFFFFFFFF),
            darkBody = Color(0xFFF3E8F4),
            darkMuted = Color(0xFFC0A4C2),
            lightBg = Color(0xFFF6E3F7),
            lightBorder = Color(0xFFE8C4EA),
            lightAccent = Color(0xFF8C3592),
            lightTitle = Color(0xFF2B122D),
            lightBody = Color(0xFF472349),
            lightMuted = Color(0xFF7D5880)
        ),
        // 5: Deep Navy ("По работе")
        CardColorSpec(
            index = 5,
            nameRu = "Сапфировый",
            darkBg = Color(0xFF1C2B42),
            darkBorder = Color(0xFF273B59),
            darkAccent = Color(0xFF8AB8FE),
            darkTitle = Color(0xFFFFFFFF),
            darkBody = Color(0xFFE7EFFA),
            darkMuted = Color(0xFF98ACC8),
            lightBg = Color(0xFFE1ECFC),
            lightBorder = Color(0xFFC1D7F8),
            lightAccent = Color(0xFF1E5BB8),
            lightTitle = Color(0xFF10203B),
            lightBody = Color(0xFF21375C),
            lightMuted = Color(0xFF587199)
        ),
        // 6: Warm Amber
        CardColorSpec(
            index = 6,
            nameRu = "Янтарный",
            darkBg = Color(0xFF3E341D),
            darkBorder = Color(0xFF524527),
            darkAccent = Color(0xFFF7CF66),
            darkTitle = Color(0xFFFFFFFF),
            darkBody = Color(0xFFF6EFE0),
            darkMuted = Color(0xFFC3B594),
            lightBg = Color(0xFFFDF1CF),
            lightBorder = Color(0xFFF4DB99),
            lightAccent = Color(0xFFA06F00),
            lightTitle = Color(0xFF2B2006),
            lightBody = Color(0xFF4A3910),
            lightMuted = Color(0xFF816E41)
        ),
        // 7: Coral Rose
        CardColorSpec(
            index = 7,
            nameRu = "Коралловый",
            darkBg = Color(0xFF44242D),
            darkBorder = Color(0xFF582F3B),
            darkAccent = Color(0xFFFEA3B8),
            darkTitle = Color(0xFFFFFFFF),
            darkBody = Color(0xFFF7E6EA),
            darkMuted = Color(0xFFC59EA7),
            lightBg = Color(0xFFFCE2E8),
            lightBorder = Color(0xFFF5C0CD),
            lightAccent = Color(0xFFB52B52),
            lightTitle = Color(0xFF2E1019),
            lightBody = Color(0xFF4D202D),
            lightMuted = Color(0xFF865563)
        ),
        // 8: Ocean Teal
        CardColorSpec(
            index = 8,
            nameRu = "Морской",
            darkBg = Color(0xFF1A383C),
            darkBorder = Color(0xFF244B50),
            darkAccent = Color(0xFF7BE8F2),
            darkTitle = Color(0xFFFFFFFF),
            darkBody = Color(0xFFE5F5F7),
            darkMuted = Color(0xFF95B8BD),
            lightBg = Color(0xFFDCF4F7),
            lightBorder = Color(0xFFB5E5EB),
            lightAccent = Color(0xFF0D7480),
            lightTitle = Color(0xFF0C272B),
            lightBody = Color(0xFF1C4146),
            lightMuted = Color(0xFF51797F)
        )
    )

    fun resolve(colorIndex: Int, isDarkTheme: Boolean): ResolvedCardColors {
        val spec = presets.getOrElse(colorIndex) { presets.first() }
        return if (isDarkTheme) {
            ResolvedCardColors(
                background = spec.darkBg,
                border = spec.darkBorder,
                accent = spec.darkAccent,
                title = spec.darkTitle,
                body = spec.darkBody,
                muted = spec.darkMuted
            )
        } else {
            ResolvedCardColors(
                background = spec.lightBg,
                border = spec.lightBorder,
                accent = spec.lightAccent,
                title = spec.lightTitle,
                body = spec.lightBody,
                muted = spec.lightMuted
            )
        }
    }
}
