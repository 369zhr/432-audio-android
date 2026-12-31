package com.example.audi432

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Brand materials are intentionally separate:
 * Verdigris Liquid Jade is the signature stone-like material.
 * Cyan Liquid Glass is a cooler, lighter supporting material.
 */
object BrandMaterials {
    // Verdigris Liquid Jade — deep, saturated, flowing.
    val JadeShadow = Color(0xFF10352F)
    val JadeDeep = Color(0xFF185849)
    val JadeCore = Color(0xFF287661)
    val JadeFlow = Color(0xFF4C997A)
    val JadeTranslucence = Color(0xFF8BC5A2)
    val JadeHighlight = Color(0xFFC5E5CE)
    val BronzeInclusion = Color(0xFFAD9668)

    // Cyan Liquid Glass — separate cool-glass identity.
    val CyanDeep = Color(0xFF164653)
    val CyanCore = Color(0xFF48C5CC)
    val CyanLight = Color(0xFFD8F5F2)
}

private val Paper = Color(0xFFF3F0E7)
private val PaperSurface = Color(0xFFFFFCF5)
private val Ink = Color(0xFF252B27)
private val MutedInk = Color(0xFF656B63)
private val Vermilion = Color(0xFF9A5145)
private val SuccessGreen = Color(0xFF567A61)

private val ArchiveLightColors = lightColorScheme(
    primary = BrandMaterials.JadeDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE9DF),
    onPrimaryContainer = Color(0xFF102F2A),
    secondary = BrandMaterials.BronzeInclusion,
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
    primary = BrandMaterials.JadeTranslucence,
    onPrimary = Color(0xFF10352F),
    primaryContainer = BrandMaterials.JadeDeep,
    onPrimaryContainer = Color(0xFFE5F3E9),
    secondary = Color(0xFFC9B17D),
    onSecondary = Color(0xFF302617),
    secondaryContainer = Color(0xFF51452F),
    onSecondaryContainer = Color(0xFFF0E4CC),
    tertiary = Color(0xFFE2A095),
    onTertiary = Color(0xFF3B211D),
    background = Color(0xFF0D2521),
    onBackground = Color(0xFFE5EEE8),
    surface = Color(0xFF15342D),
    onSurface = Color(0xFFE5EEE8),
    surfaceVariant = Color(0xFF20463A),
    onSurfaceVariant = Color(0xFFB7C9BF),
    outline = Color(0xFF3C6255),
    error = Color(0xFFE2A095)
)

private val SolidJadeDarkColors = darkColorScheme(
    primary = Color(0xFFC0D0B8),
    onPrimary = Color(0xFF203A30),
    primaryContainer = Color(0xFF496A52),
    onPrimaryContainer = Color(0xFFF0F1E5),
    secondary = Color(0xFFD4C39A),
    onSecondary = Color(0xFF342C1D),
    secondaryContainer = Color(0xFF5A5038),
    onSecondaryContainer = Color(0xFFF2EAD7),
    tertiary = Color(0xFFC49A82),
    onTertiary = Color(0xFF35241D),
    background = Color(0xFF182F27),
    onBackground = Color(0xFFE6E9DC),
    surface = Color(0xFF294438),
    onSurface = Color(0xFFE6E9DC),
    surfaceVariant = Color(0xFF385646),
    onSurfaceVariant = Color(0xFFC4CEBC),
    outline = Color(0xFF718875),
    error = Color(0xFFE2A095)
)

enum class JadeThemeMode { LIQUID, SOLID }

class JadeThemeController(initial: JadeThemeMode, private val persist: (JadeThemeMode) -> Unit) {
    var mode by mutableStateOf(initial)
        private set
    fun selectMode(value: JadeThemeMode) {
        mode = value
        persist(value)
    }
}

val LocalJadeThemeController = compositionLocalOf<JadeThemeController> {
    error("JadeThemeController is not provided")
}

private val ArchiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ArchiveTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("appearance", 0) }
    val initialMode = if (prefs.getBoolean("liquid_jade", true)) JadeThemeMode.LIQUID else JadeThemeMode.SOLID
    val controller = remember {
        JadeThemeController(initialMode) { mode ->
            prefs.edit().putBoolean("liquid_jade", mode == JadeThemeMode.LIQUID).apply()
        }
    }
    val colors = when {
        !darkTheme -> ArchiveLightColors
        controller.mode == JadeThemeMode.LIQUID -> ArchiveDarkColors
        else -> SolidJadeDarkColors
    }
    CompositionLocalProvider(LocalJadeThemeController provides controller) {
        MaterialTheme(colorScheme = colors, shapes = ArchiveShapes, content = content)
    }
}

object ArchiveStatusColors {
    val Success = SuccessGreen
    val Warning = Color(0xFFA97836)
    val Error = Vermilion
    val Bronze = BrandMaterials.BronzeInclusion
}

/**
 * Signature surface: bronze-green pigment appears embedded inside deep translucent jade.
 * Layered gradients create depth and soft internal light without expensive blur effects.
 */
@Composable
fun BronzeLiquidJadePanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        BrandMaterials.JadeDeep,
                        BrandMaterials.JadeCore,
                        BrandMaterials.JadeDeep,
                        BrandMaterials.JadeShadow
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        BrandMaterials.JadeTranslucence.copy(alpha = 0.42f),
                        BrandMaterials.JadeFlow.copy(alpha = 0.24f),
                        BrandMaterials.BronzeInclusion.copy(alpha = 0.16f),
                        BrandMaterials.JadeShadow.copy(alpha = 0.58f)
                    )
                ),
                shape = shape
            )
    ) {
        // Soft internal glow: a jade-like depth cue, not a cyan glass shine.
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            BrandMaterials.JadeTranslucence.copy(alpha = 0.16f),
                            BrandMaterials.JadeFlow.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            BrandMaterials.JadeHighlight.copy(alpha = 0.10f),
                            Color.Transparent,
                            BrandMaterials.BronzeInclusion.copy(alpha = 0.018f)
                        )
                    )
                )
        )
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            content = content
        )
    }
}

/** Supporting cyan glass: brighter, cooler and optically lighter than the jade material. */
@Composable
fun CyanLiquidGlassPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        BrandMaterials.CyanLight.copy(alpha = 0.92f),
                        BrandMaterials.CyanCore.copy(alpha = 0.38f),
                        BrandMaterials.CyanDeep.copy(alpha = 0.24f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.82f),
                        BrandMaterials.CyanCore.copy(alpha = 0.42f),
                        BrandMaterials.CyanDeep.copy(alpha = 0.24f)
                    )
                ),
                shape = shape
            )
    ) {
        Column(
            Modifier.fillMaxWidth().padding(18.dp),
            content = content
        )
    }
}
