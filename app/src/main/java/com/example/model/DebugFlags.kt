package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

@Immutable
data class DebugFlags(
    val morphStartThreshold: Float = DEFAULT_MORPH_START_THRESHOLD,
) {
    companion object {
        const val DEFAULT_MORPH_START_THRESHOLD = 0.90f
        const val MIN_MORPH_START_THRESHOLD = 0.00f
        const val MAX_MORPH_START_THRESHOLD = 0.90f
        const val MORPH_START_THRESHOLD_STEP = 0.05f
    }
}

val LocalDebugFlags = compositionLocalOf { DebugFlags() }
