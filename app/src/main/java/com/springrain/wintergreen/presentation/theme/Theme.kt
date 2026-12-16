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
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

private val LightScheme = lightColorScheme(
    primary = Palette.Holly,
    onPrimary = Palette.Parchment,
    primaryContainer = Palette.MoonWhite,
    onPrimaryContainer = Palette.Holly,
    secondary = Palette.Lake,
    onSecondary = Palette.Parchment,
    secondaryContainer = Palette.MoonWhite,
    onSecondaryContainer = Palette.Holly,
    tertiary = Palette.Sunset,
    onTertiary = Palette.Parchment,
    tertiaryContainer = Palette.Mist,
    onTertiaryContainer = Palette.WoodDeep,
    background = Palette.Cream,
    onBackground = Palette.WoodDeep,
    surface = Palette.Parchment,
    onSurface = Palette.WoodDeep,
    surfaceVariant = Palette.Linen,
    onSurfaceVariant = Palette.Wood,
    surfaceContainer = Palette.Parchment,
    surfaceContainerHigh = Palette.Linen,
    surfaceContainerLow = Palette.Cream,
    outline = Palette.Stitch,
    outlineVariant = Palette.Linen,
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
