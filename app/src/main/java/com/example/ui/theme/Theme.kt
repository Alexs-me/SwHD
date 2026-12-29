package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

enum class PixelThemeVariant(val displayName: String) {
    MINECRAFT_DARK("Pixel Klasik"),
    EMERALD_FOREST("Hutan Zamrud"),
    DEEPSLATE_STONE("Batu Deepslate")
}

private val MinecraftDarkColorScheme = darkColorScheme(
    primary = GrassGreen,
    onPrimary = TextPrimary,
    primaryContainer = DarkGreen,
    onPrimaryContainer = TextPrimary,
    secondary = GoldAccent,
    onSecondary = BorderDark,
    secondaryContainer = DirtBrown,
    onSecondaryContainer = TextPrimary,
    tertiary = DiamondInfo,
    onTertiary = BorderDark,
    background = DeepBackground,
    onBackground = TextPrimary,
    surface = PanelBackground,
    onSurface = TextPrimary,
    surfaceVariant = PanelElevated,
    onSurfaceVariant = TextSecondary,
    outline = StoneGray,
    outlineVariant = BorderLight,
    error = RedstoneError,
    onError = TextPrimary,
    errorContainer = RedstoneDark,
    onErrorContainer = TextPrimary
)

private val EmeraldForestColorScheme = MinecraftDarkColorScheme.copy(
    primary = GrassGreenLight,
    primaryContainer = DarkGreen,
    secondary = GoldAccent,
    background = DeepBackground.copy(red = 0.07f, green = 0.11f, blue = 0.07f),
    surface = PanelBackground.copy(red = 0.13f, green = 0.18f, blue = 0.13f),
    surfaceVariant = PanelElevated.copy(red = 0.17f, green = 0.24f, blue = 0.17f)
)

private val DeepslateStoneColorScheme = MinecraftDarkColorScheme.copy(
    primary = StoneGrayLight,
    onPrimary = BorderDark,
    primaryContainer = StoneGrayDark,
    secondary = DiamondInfo,
    onSecondary = BorderDark,
    background = DeepBackground.copy(red = 0.08f, green = 0.09f, blue = 0.11f),
    surface = PanelBackground.copy(red = 0.15f, green = 0.16f, blue = 0.19f),
    surfaceVariant = PanelElevated.copy(red = 0.20f, green = 0.22f, blue = 0.26f)
)

// Sharp blocky Minecraft-style shapes
val PixelShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(2.dp),
    large = RoundedCornerShape(2.dp),
    extraLarge = RoundedCornerShape(2.dp)
)

@Composable
fun SwCiputihTheme(
    variant: PixelThemeVariant = PixelThemeVariant.MINECRAFT_DARK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (variant) {
        PixelThemeVariant.MINECRAFT_DARK -> MinecraftDarkColorScheme
        PixelThemeVariant.EMERALD_FOREST -> EmeraldForestColorScheme
        PixelThemeVariant.DEEPSLATE_STONE -> DeepslateStoneColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SwCiputihTypography,
        shapes = PixelShapes,
        content = content
    )
}
