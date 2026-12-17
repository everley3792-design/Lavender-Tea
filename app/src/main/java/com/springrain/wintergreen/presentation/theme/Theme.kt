package com.springrain.wintergreen.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val LightScheme = lightColorScheme(
    primary = Palette.Ink,
    onPrimary = Palette.Parchment,
    primaryContainer = Palette.Peach,
    onPrimaryContainer = Palette.Ink,
    secondary = Palette.Lake,
    onSecondary = Palette.Parchment,
    secondaryContainer = Palette.MoonWhite,
    onSecondaryContainer = Palette.Ink,
    tertiary = Palette.Sunset,
    onTertiary = Palette.Parchment,
    tertiaryContainer = Palette.Mist,
    onTertiaryContainer = Palette.Ink,
    background = Palette.Cream,
    onBackground = Palette.Ink,
    surface = Palette.Parchment,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.Linen,
    onSurfaceVariant = Palette.Wood,
    surfaceContainerLowest = Palette.Parchment,
    surfaceContainerLow = Palette.Parchment,
    surfaceContainer = Palette.Parchment,
    surfaceContainerHigh = Palette.Parchment,
    surfaceContainerHighest = Palette.Linen,
    outline = Palette.Ink,
    outlineVariant = Palette.Stitch,
    error = Palette.Danger
)

/** 目前操作身份的代表色，供全 App 元件取用。 */
val LocalActiveColors = staticCompositionLocalOf { characterColors("everley") }

@Composable
fun SpringRainTheme(activeUserId: String = "everley", content: @Composable () -> Unit) {
    val colors = characterColors(activeUserId)
    val scheme = LightScheme.copy(primary = colors.primary, primaryContainer = colors.soft, tertiary = colors.secondary)
    CompositionLocalProvider(LocalActiveColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
