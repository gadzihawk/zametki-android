package com.zametki.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MintAccentDark = Color(0xFF9AF5C4)
val MintAccentLight = Color(0xFF7BE8B0)
val OnMintDark = Color(0xFF0A1A12)

@Immutable
data class ZametkiExtendedColors(
    val isDark: Boolean,
    val appBackground: Color,
    val searchBarBg: Color,
    val searchBarPlaceholder: Color,
    val searchBarIcon: Color,
    val chipUnselectedBg: Color,
    val chipUnselectedText: Color,
    val chipSelectedBg: Color,
    val chipSelectedText: Color,
    val fabBg: Color,
    val fabIcon: Color,
    val sheetBg: Color,
    val divider: Color
)

val LocalZametkiColors = staticCompositionLocalOf {
    ZametkiExtendedColors(
        isDark = true,
        appBackground = Color(0xFF000000),
        searchBarBg = Color(0xFF222328),
        searchBarPlaceholder = Color(0xFF8E929A),
        searchBarIcon = Color(0xFFD0D3DA),
        chipUnselectedBg = Color(0xFF222328),
        chipUnselectedText = Color(0xFFE0E2E8),
        chipSelectedBg = MintAccentDark,
        chipSelectedText = OnMintDark,
        fabBg = MintAccentDark,
        fabIcon = OnMintDark,
        sheetBg = Color(0xFF18191D),
        divider = Color(0xFF2C2E35)
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = MintAccentDark,
    onPrimary = OnMintDark,
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF18191D),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF222328),
    onSurfaceVariant = Color(0xFFB5B9C2)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF14995E),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F5F8),
    onBackground = Color(0xFF111418),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111418),
    surfaceVariant = Color(0xFFE6EAF0),
    onSurfaceVariant = Color(0xFF565E69)
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.15).sp
    ),
    bodyLarge = TextStyle(
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 18.5.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Normal
    )
)

@Composable
fun ZametkiTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val extended = if (darkTheme) {
        ZametkiExtendedColors(
            isDark = true,
            appBackground = Color(0xFF000000),
            searchBarBg = Color(0xFF222328),
            searchBarPlaceholder = Color(0xFF8E929A),
            searchBarIcon = Color(0xFFD0D3DA),
            chipUnselectedBg = Color(0xFF222328),
            chipUnselectedText = Color(0xFFE0E2E8),
            chipSelectedBg = MintAccentDark,
            chipSelectedText = OnMintDark,
            fabBg = MintAccentDark,
            fabIcon = OnMintDark,
            sheetBg = Color(0xFF18191D),
            divider = Color(0xFF2C2E35)
        )
    } else {
        ZametkiExtendedColors(
            isDark = false,
            appBackground = Color(0xFFF3F5F8),
            searchBarBg = Color(0xFFE6EAF0),
            searchBarPlaceholder = Color(0xFF6E7682),
            searchBarIcon = Color(0xFF3E4550),
            chipUnselectedBg = Color(0xFFE6EAF0),
            chipUnselectedText = Color(0xFF2C323B),
            chipSelectedBg = MintAccentLight,
            chipSelectedText = OnMintDark,
            fabBg = MintAccentLight,
            fabIcon = OnMintDark,
            sheetBg = Color(0xFFFFFFFF),
            divider = Color(0xFFE0E4EC)
        )
    }

    CompositionLocalProvider(LocalZametkiColors provides extended) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
