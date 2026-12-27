package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

@Immutable
data class DebugFlags(
    val morphStartThreshold: Float = DEFAULT_MORPH_START_THRESHOLD,
    val useOptimizedDrawer: Boolean = DEFAULT_USE_OPTIMIZED_DRAWER,
    val optimizedDrawerOpacity: Float = DEFAULT_OPTIMIZED_DRAWER_OPACITY,
    val experimentalWidgetsEnabled: Boolean = DEFAULT_EXPERIMENTAL_WIDGETS_ENABLED,
) {
    companion object {
        const val DEFAULT_MORPH_START_THRESHOLD = 0.90f
        const val MIN_MORPH_START_THRESHOLD = 0.00f
        const val MAX_MORPH_START_THRESHOLD = 0.90f
        const val MORPH_START_THRESHOLD_STEP = 0.05f
        const val DEFAULT_USE_OPTIMIZED_DRAWER = true
        const val DEFAULT_OPTIMIZED_DRAWER_OPACITY = 0.90f
        const val MIN_OPTIMIZED_DRAWER_OPACITY = 0.50f
        const val MAX_OPTIMIZED_DRAWER_OPACITY = 0.90f
        const val OPTIMIZED_DRAWER_OPACITY_STEP = 0.20f
        const val DEFAULT_EXPERIMENTAL_WIDGETS_ENABLED = false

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
    }
}

val LocalDebugFlags = compositionLocalOf { DebugFlags() }
