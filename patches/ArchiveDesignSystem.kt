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

private val Jade = Color(0xFF34534A)
private val JadeContainer = Color(0xFFDCE9DF)
private val BronzeAccent = Color(0xFF98764A)
private val Paper = Color(0xFFF5F1E8)
private val PaperSurface = Color(0xFFFFFCF5)
private val Vermilion = Color(0xFFA65345)
private val Ink = Color(0xFF252B27)
private val MutedInk = Color(0xFF656B63)
private val SuccessGreen = Color(0xFF567A61)

private val ArchiveLightColors = lightColorScheme(
    primary = Jade,
    onPrimary = Color.White,
    primaryContainer = JadeContainer,
    onPrimaryContainer = Color(0xFF1E382F),
    secondary = BronzeAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8DDC9),
    onSecondaryContainer = Ink,
    tertiary = Vermilion,
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = PaperSurface,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEAE5D9),
    onSurfaceVariant = MutedInk,
    outline = Color(0xFFD4CDBF),
    error = Vermilion
)

private val ArchiveDarkColors = darkColorScheme(
    primary = Color(0xFFB5C9B9),
    onPrimary = Color(0xFF20352C),
    primaryContainer = Color(0xFF293D35),
    onPrimaryContainer = JadeContainer,
    secondary = Color(0xFFD6B887),
    onSecondary = Color(0xFF2A251B),
    secondaryContainer = Color(0xFF51452F),
    onSecondaryContainer = Color(0xFFF0E4CC),
    tertiary = Color(0xFFE2A095),
    onTertiary = Color(0xFF3B211D),
    background = Color(0xFF171D1A),
    onBackground = Color(0xFFE8E9DF),
    surface = Color(0xFF222A26),
    onSurface = Color(0xFFE8E9DF),
    surfaceVariant = Color(0xFF303A34),
    onSurfaceVariant = Color(0xFFB9C0B5),
    outline = Color(0xFF4A554D),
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
 * Shared visual language for the Zhonghua Music Lab product direction.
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
