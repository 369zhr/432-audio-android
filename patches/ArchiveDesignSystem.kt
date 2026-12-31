package com.example.audi432

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val JadeDeep = Color(0xFF103A3B)
private val JadeCore = Color(0xFF176B67)
private val JadeGlow = Color(0xFF62C9B6)
private val JadeMist = Color(0xFFD0EBE4)
private val BronzeAccent = Color(0xFFC5A66A)
private val Paper = Color(0xFFF3F0E7)
private val PaperSurface = Color(0xFFFFFCF5)
private val Vermilion = Color(0xFF9A5145)
private val Ink = Color(0xFF252B27)
private val MutedInk = Color(0xFF656B63)
private val SuccessGreen = Color(0xFF567A61)

private val ArchiveLightColors = lightColorScheme(
    primary = JadeCore,
    onPrimary = Color.White,
    primaryContainer = JadeMist,
    onPrimaryContainer = Color(0xFF103A3B),
    secondary = BronzeAccent,
    onSecondary = Color(0xFF292216),
    secondaryContainer = Color(0xFFE9DFC9),
    onSecondaryContainer = Ink,
    tertiary = Vermilion,
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = PaperSurface,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE4EDE7),
    onSurfaceVariant = MutedInk,
    outline = Color(0xFFB7CEC5),
    error = Vermilion
)

private val ArchiveDarkColors = darkColorScheme(
    primary = JadeGlow,
    onPrimary = Color(0xFF062C2A),
    primaryContainer = Color(0xFF174B48),
    onPrimaryContainer = Color(0xFFD0F1E8),
    secondary = Color(0xFFD8BC89),
    onSecondary = Color(0xFF302617),
    secondaryContainer = Color(0xFF51452F),
    onSecondaryContainer = Color(0xFFF0E4CC),
    tertiary = Color(0xFFE2A095),
    onTertiary = Color(0xFF3B211D),
    background = Color(0xFF0B2021),
    onBackground = Color(0xFFE4F0E9),
    surface = Color(0xFF132D2D),
    onSurface = Color(0xFFE4F0E9),
    surfaceVariant = Color(0xFF204342),
    onSurfaceVariant = Color(0xFFB5CEC5),
    outline = Color(0xFF42615B),
    error = Color(0xFFE2A095)
)

private val ArchiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Shared Oriental Liquid Jade visual language for the Zhonghua Music Lab product direction.
 * The palette is centralized here so screens do not define unrelated colors.
 */
@Composable
fun ArchiveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) ArchiveDarkColors else ArchiveLightColors,
        shapes = ArchiveShapes,
        content = content
    )
}

/** A compact semantic status palette for future state components. */
object ArchiveStatusColors {
    val Success = SuccessGreen
    val Warning = Color(0xFFA97836)
    val Error = Vermilion
    val Bronze = BronzeAccent
}
