package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

@Immutable
data class DebugFlags(
    val optimizedDrawerOpacity: Float = DEFAULT_OPTIMIZED_DRAWER_OPACITY,
    val experimentalWidgetsEnabled: Boolean = DEFAULT_EXPERIMENTAL_WIDGETS_ENABLED,
    val newContextualMenuEnabled: Boolean = DEFAULT_NEW_CONTEXTUAL_MENU_ENABLED,
    val iconDarkBevelOpacity: Float = DEFAULT_ICON_DARK_BEVEL_OPACITY,
    val fuzzySearchEnabled: Boolean = DEFAULT_FUZZY_SEARCH_ENABLED,
    val fuzzyMinQueryLength: Int = DEFAULT_FUZZY_MIN_QUERY_LENGTH,
    val fuzzyMaxEdits: Int = DEFAULT_FUZZY_MAX_EDITS,
    val ownWallpaperResumeScale: Float = DEFAULT_OWN_WALLPAPER_RESUME_SCALE,
    val usePixelSystemPalette: Boolean = DEFAULT_USE_PIXEL_SYSTEM_PALETTE,
) {
    companion object {
        const val DEFAULT_OPTIMIZED_DRAWER_OPACITY = 0.90f
        const val MIN_OPTIMIZED_DRAWER_OPACITY = 0.50f
        const val MAX_OPTIMIZED_DRAWER_OPACITY = 0.90f
        const val OPTIMIZED_DRAWER_OPACITY_STEP = 0.20f
        const val DEFAULT_EXPERIMENTAL_WIDGETS_ENABLED = true
        const val DEFAULT_NEW_CONTEXTUAL_MENU_ENABLED = true
        const val DEFAULT_ICON_DARK_BEVEL_OPACITY = 0.20f
        const val MIN_ICON_DARK_BEVEL_OPACITY = 0.10f
        const val MAX_ICON_DARK_BEVEL_OPACITY = 0.50f
        const val ICON_DARK_BEVEL_OPACITY_STEP = 0.05f
        const val ICON_DARK_BEVEL_OPACITY_SLIDER_STEPS = 7
        const val DEFAULT_FUZZY_SEARCH_ENABLED = true
        const val DEFAULT_FUZZY_MIN_QUERY_LENGTH = 3
        const val MIN_FUZZY_MIN_QUERY_LENGTH = 2
        const val MAX_FUZZY_MIN_QUERY_LENGTH = 5
        const val FUZZY_MIN_QUERY_LENGTH_SLIDER_STEPS = 2
        const val DEFAULT_FUZZY_MAX_EDITS = 2
        const val MIN_FUZZY_MAX_EDITS = 0
        const val MAX_FUZZY_MAX_EDITS = 2
        const val FUZZY_MAX_EDITS_SLIDER_STEPS = 1
        const val DEFAULT_OWN_WALLPAPER_RESUME_SCALE = 1.04f
        const val MIN_OWN_WALLPAPER_RESUME_SCALE = 1.00f
        const val MAX_OWN_WALLPAPER_RESUME_SCALE = 1.08f
        const val OWN_WALLPAPER_RESUME_SCALE_SLIDER_STEPS = 7
        const val DEFAULT_USE_PIXEL_SYSTEM_PALETTE = false

        fun normalizeOptimizedDrawerOpacity(raw: Float): Float {
            val clamped = raw.coerceIn(MIN_OPTIMIZED_DRAWER_OPACITY, MAX_OPTIMIZED_DRAWER_OPACITY)
            val stepIndex = kotlin.math.round(
                (clamped - MIN_OPTIMIZED_DRAWER_OPACITY) / OPTIMIZED_DRAWER_OPACITY_STEP
            ).toInt().coerceIn(0, 2)
            return when (stepIndex) {
                0 -> 0.50f
                1 -> 0.70f
                else -> 0.90f
            }
        }

        fun iconDarkBevelOpacityPercent(raw: Float): Int {
            val clamped = raw.coerceIn(MIN_ICON_DARK_BEVEL_OPACITY, MAX_ICON_DARK_BEVEL_OPACITY)
            val stepIndex = kotlin.math.round(
                (clamped - MIN_ICON_DARK_BEVEL_OPACITY) / ICON_DARK_BEVEL_OPACITY_STEP
            ).toInt().coerceIn(0, 8)
            return 10 + stepIndex * 5
        }

        fun normalizeIconDarkBevelOpacity(raw: Float): Float =
            iconDarkBevelOpacityPercent(raw) / 100f

        fun normalizeFuzzyMinQueryLength(raw: Int): Int =
            raw.coerceIn(MIN_FUZZY_MIN_QUERY_LENGTH, MAX_FUZZY_MIN_QUERY_LENGTH)

        fun normalizeFuzzyMaxEdits(raw: Int): Int =
            raw.coerceIn(MIN_FUZZY_MAX_EDITS, MAX_FUZZY_MAX_EDITS)

        fun normalizeOwnWallpaperResumeScale(raw: Float): Float {
            val clamped = raw.coerceIn(MIN_OWN_WALLPAPER_RESUME_SCALE, MAX_OWN_WALLPAPER_RESUME_SCALE)
            val hundredths = kotlin.math.round(clamped * 100f).toInt().coerceIn(100, 108)
            return hundredths / 100f
        }

        fun resolveEffectiveSurfaceOpacity(
            configuredOpacity: Float,
            isBlurConfigured: Boolean,
        ): Float = if (isBlurConfigured) {
            normalizeOptimizedDrawerOpacity(configuredOpacity)
        } else {
            1.0f
        }

        fun resolveEffectiveDrawerOpacity(
            configuredOpacity: Float,
            isBlurConfigured: Boolean,
        ): Float = resolveEffectiveSurfaceOpacity(
            configuredOpacity = configuredOpacity,
            isBlurConfigured = isBlurConfigured,
        )
    }
}

val LocalDebugFlags = compositionLocalOf { DebugFlags() }
