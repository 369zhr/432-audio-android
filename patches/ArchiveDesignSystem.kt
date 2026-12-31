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

private val InkJade = Color(0xFF172A25)
private val JadeRaised = Color(0xFF223A32)
private val Bronze = Color(0xFFC4A56B)
private val Paper = Color(0xFFE9DFC8)
private val PaperRaised = Color(0xFFF3EBDD)
private val Vermilion = Color(0xFF8C4438)
private val Ink = Color(0xFF34352F)
private val MutedInk = Color(0xFF756D5D)
private val SuccessGreen = Color(0xFF567A61)

private val ArchiveLightColors = lightColorScheme(
    primary = InkJade,
    onPrimary = Paper,
    primaryContainer = Color(0xFFD8CCB2),
    onPrimaryContainer = InkJade,
    secondary = Color(0xFF80663D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3D4B5),
    onSecondaryContainer = Ink,
    tertiary = Vermilion,
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = PaperRaised,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE3D8C3),
    onSurfaceVariant = MutedInk,
    outline = Color(0xFFB7A783),
    error = Vermilion
)

private val ArchiveDarkColors = darkColorScheme(
    primary = Bronze,
    onPrimary = InkJade,
    primaryContainer = JadeRaised,
    onPrimaryContainer = Paper,
    secondary = Color(0xFFD8BC83),
    onSecondary = InkJade,
    secondaryContainer = Color(0xFF51452F),
    onSecondaryContainer = Paper,
    tertiary = Color(0xFFD49A89),
    onTertiary = InkJade,
    background = InkJade,
    onBackground = Paper,
    surface = JadeRaised,
    onSurface = Paper,
    surfaceVariant = Color(0xFF34463D),
    onSurfaceVariant = Color(0xFFD0C3A8),
    outline = Color(0xFF887653),
    error = Color(0xFFE5A096)
)

private val ArchiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Shared visual language for the Oriental Archive product direction.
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
    val Bronze = Bronze
}
