package com.example.model

import androidx.compose.runtime.Immutable

/**
 * Local time-of-day blocks used by Aura's Smart Time Suggestions module:
 * - [LATE_NIGHT]: 00:00 – 05:59
 * - [MORNING]: 06:00 – 10:59
 * - [MIDDAY]: 11:00 – 14:59
 * - [AFTERNOON]: 15:00 – 19:59
 * - [NIGHT]: 20:00 – 23:59
 */
enum class AuraTimeBlock {
    LATE_NIGHT,
    MORNING,
    MIDDAY,
    AFTERNOON,
    NIGHT,
    ;

    companion object {
        fun fromHour(hourOfDay: Int): AuraTimeBlock {
            val normalized = ((hourOfDay % 24) + 24) % 24
            return when (normalized) {
                in 0..5 -> LATE_NIGHT
                in 6..10 -> MORNING
                in 11..14 -> MIDDAY
                in 15..19 -> AFTERNOON
                else -> NIGHT
            }
        }
    }
}

@Immutable
data class AuraSettings(
    val enabled: Boolean = false,
    val smartTimeSuggestionsEnabled: Boolean = true,
    val enhancedAccuracyEnabled: Boolean = false,
) {
    val isSmartTimeSuggestionsActive: Boolean
        get() = enabled && smartTimeSuggestionsEnabled
}
