package com.example.ui.theme

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource

/**
 * Wrapper around Android 12+ (`android.R.color.system_*`) tonal palettes plus launcher-specific
 * tokens (`searchBarBg`, `themedIconBg`, `themedIconFg`).
 *
 * When `usePixelSystemPalette` is enabled on API 31+, tokens are loaded directly from the
 * system's tonal palettes. When disabled or running on API < 31, all tokens safely fall back
 * to the active [ColorScheme] roles.
 */
@Immutable
data class PixelPalette(
    val isSystemPaletteActive: Boolean,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val outline: Color,
    val outlineVariant: Color,
    val searchBarBg: Color,
    val searchBarContent: Color,
    val drawerBg: Color,
    val drawerContent: Color,
    val themedIconBg: Color,
    val themedIconFg: Color,
) {
    fun toColorScheme(darkTheme: Boolean): ColorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest,
            outline = outline,
            outlineVariant = outlineVariant,
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest,
            outline = outline,
            outlineVariant = outlineVariant,
        )
    }
}

fun pixelPaletteFromColorScheme(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
): PixelPalette = PixelPalette(
    isSystemPaletteActive = false,
    primary = colorScheme.primary,
    onPrimary = colorScheme.onPrimary,
    primaryContainer = colorScheme.primaryContainer,
    onPrimaryContainer = colorScheme.onPrimaryContainer,
    secondary = colorScheme.secondary,
    onSecondary = colorScheme.onSecondary,
    secondaryContainer = colorScheme.secondaryContainer,
    onSecondaryContainer = colorScheme.onSecondaryContainer,
    tertiary = colorScheme.tertiary,
    onTertiary = colorScheme.onTertiary,
    tertiaryContainer = colorScheme.tertiaryContainer,
    onTertiaryContainer = colorScheme.onTertiaryContainer,
    background = colorScheme.background,
    onBackground = colorScheme.onBackground,
    surface = colorScheme.surface,
    onSurface = colorScheme.onSurface,
    surfaceVariant = colorScheme.surfaceVariant,
    onSurfaceVariant = colorScheme.onSurfaceVariant,
    surfaceContainerLowest = colorScheme.surfaceContainerLowest,
    surfaceContainerLow = colorScheme.surfaceContainerLow,
    surfaceContainer = colorScheme.surfaceContainer,
    surfaceContainerHigh = colorScheme.surfaceContainerHigh,
    surfaceContainerHighest = colorScheme.surfaceContainerHighest,
    outline = colorScheme.outline,
    outlineVariant = colorScheme.outlineVariant,
    searchBarBg = colorScheme.surfaceContainerHighest,
    searchBarContent = colorScheme.onSurface,
    drawerBg = colorScheme.surfaceContainer,
    drawerContent = colorScheme.onSurface,
    themedIconBg = if (darkTheme) {
        colorScheme.surfaceContainerHighest
    } else {
        colorScheme.primaryContainer
    },
    themedIconFg = if (darkTheme) {
        colorScheme.primary
    } else {
        colorScheme.onPrimaryContainer
    },
)

@Composable
fun rememberPixelPalette(
    darkTheme: Boolean,
    usePixelSystemPalette: Boolean,
    fallbackColorScheme: ColorScheme,
): PixelPalette {
    return if (usePixelSystemPalette && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        loadPixelSystemPaletteApi31(darkTheme = darkTheme)
    } else {
        pixelPaletteFromColorScheme(
            colorScheme = fallbackColorScheme,
            darkTheme = darkTheme,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun loadPixelSystemPaletteApi31(darkTheme: Boolean): PixelPalette {
    return if (darkTheme) {
        PixelPalette(
            isSystemPaletteActive = true,
            primary = colorResource(android.R.color.system_accent1_200),
            onPrimary = colorResource(android.R.color.system_accent1_800),
            primaryContainer = colorResource(android.R.color.system_accent1_800),
            onPrimaryContainer = colorResource(android.R.color.system_accent1_100),
            secondary = colorResource(android.R.color.system_accent2_200),
            onSecondary = colorResource(android.R.color.system_accent2_800),
            secondaryContainer = colorResource(android.R.color.system_accent2_800),
            onSecondaryContainer = colorResource(android.R.color.system_accent2_100),
            tertiary = colorResource(android.R.color.system_accent3_200),
            onTertiary = colorResource(android.R.color.system_accent3_800),
            tertiaryContainer = colorResource(android.R.color.system_accent3_800),
            onTertiaryContainer = colorResource(android.R.color.system_accent3_100),
            background = colorResource(android.R.color.system_neutral1_900),
            onBackground = colorResource(android.R.color.system_neutral1_50),
            surface = colorResource(android.R.color.system_neutral1_900),
            onSurface = colorResource(android.R.color.system_neutral1_50),
            surfaceVariant = colorResource(android.R.color.system_neutral1_800),
            onSurfaceVariant = colorResource(android.R.color.system_neutral2_200),
            surfaceContainerLowest = colorResource(android.R.color.system_neutral1_1000),
            surfaceContainerLow = colorResource(android.R.color.system_neutral1_800),
            surfaceContainer = colorResource(android.R.color.system_neutral1_800),
            surfaceContainerHigh = colorResource(android.R.color.system_neutral1_700),
            surfaceContainerHighest = colorResource(android.R.color.system_neutral1_700),
            outline = colorResource(android.R.color.system_neutral2_400),
            outlineVariant = colorResource(android.R.color.system_neutral2_700),
            searchBarBg = colorResource(android.R.color.system_accent1_700),
            searchBarContent = colorResource(android.R.color.system_accent1_100),
            drawerBg = colorResource(android.R.color.system_accent2_700),
            drawerContent = colorResource(android.R.color.system_accent2_200),
            themedIconBg = colorResource(android.R.color.system_neutral1_800),
            themedIconFg = colorResource(android.R.color.system_accent1_200),
        )
    } else {
        PixelPalette(
            isSystemPaletteActive = true,
            primary = colorResource(android.R.color.system_accent1_600),
            onPrimary = colorResource(android.R.color.system_neutral1_0),
            primaryContainer = colorResource(android.R.color.system_accent1_100),
            onPrimaryContainer = colorResource(android.R.color.system_accent1_900),
            secondary = colorResource(android.R.color.system_accent2_600),
            onSecondary = colorResource(android.R.color.system_neutral1_0),
            secondaryContainer = colorResource(android.R.color.system_accent2_100),
            onSecondaryContainer = colorResource(android.R.color.system_accent2_900),
            tertiary = colorResource(android.R.color.system_accent3_600),
            onTertiary = colorResource(android.R.color.system_neutral1_0),
            tertiaryContainer = colorResource(android.R.color.system_accent3_100),
            onTertiaryContainer = colorResource(android.R.color.system_accent3_900),
            background = colorResource(android.R.color.system_neutral1_50),
            onBackground = colorResource(android.R.color.system_neutral1_900),
            surface = colorResource(android.R.color.system_neutral1_50),
            onSurface = colorResource(android.R.color.system_neutral1_900),
            surfaceVariant = colorResource(android.R.color.system_neutral2_100),
            onSurfaceVariant = colorResource(android.R.color.system_neutral2_700),
            surfaceContainerLowest = colorResource(android.R.color.system_neutral1_0),
            surfaceContainerLow = colorResource(android.R.color.system_neutral1_100),
            surfaceContainer = colorResource(android.R.color.system_neutral2_100),
            surfaceContainerHigh = colorResource(android.R.color.system_neutral2_200),
            surfaceContainerHighest = colorResource(android.R.color.system_neutral2_200),
            outline = colorResource(android.R.color.system_neutral2_500),
            outlineVariant = colorResource(android.R.color.system_neutral2_200),
            searchBarBg = colorResource(android.R.color.system_accent1_100),
            searchBarContent = colorResource(android.R.color.system_accent1_700),
            drawerBg = colorResource(android.R.color.system_accent2_200),
            drawerContent = colorResource(android.R.color.system_accent2_700),
            themedIconBg = colorResource(android.R.color.system_accent1_100),
            themedIconFg = colorResource(android.R.color.system_accent1_700),
        )
    }
}

val LocalPixelPalette = staticCompositionLocalOf<PixelPalette> {
    pixelPaletteFromColorScheme(
        colorScheme = RepixelLightColorScheme,
        darkTheme = false,
    )
}
