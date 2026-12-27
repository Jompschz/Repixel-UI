package com.example.model

import androidx.compose.runtime.Immutable

enum class AuraStyle {
    SOFT,
    CRISP,
    ;

    companion object {
        fun fromPersistedName(rawName: String?): AuraStyle = when (rawName) {
            "CRISP" -> CRISP
            "SOFT" -> SOFT
            else -> SOFT
        }
    }
}

enum class AuraColorMode {
    MONET,
    APP_ICON,
    PRIORITY,
    ;

    companion object {
        fun fromPersistedName(rawName: String?): AuraColorMode = when (rawName) {
            "APP_ICON" -> APP_ICON
            "PRIORITY" -> PRIORITY
            "MONET" -> MONET
            else -> MONET
        }
    }
}

enum class AuraVisualState {
    NONE,
    NOTIFICATION,
    PRIORITY,
    MEDIA,
}

enum class AuraSurface {
    NONE,
    HOME_OR_DOCK,
    DRAWER,
}

@Immutable
data class AuraSettings(
    val enabled: Boolean = false,
    val style: AuraStyle = AuraStyle.SOFT,
    val colorMode: AuraColorMode = AuraColorMode.MONET,
    val mediaPlaybackEnabled: Boolean = true,
    val showInDrawer: Boolean = true,
    val pulseEnabled: Boolean = true,
)

@Immutable
data class AppAuraRecord(
    val notificationCount: Int = 0,
    val isPriority: Boolean = false,
    val isMediaPlaying: Boolean = false,
    val latestTitle: String? = null,
    val latestText: String? = null,
) {
    fun resolveVisualState(mediaPlaybackEnabled: Boolean): AuraVisualState = when {
        notificationCount > 0 && isPriority -> AuraVisualState.PRIORITY
        notificationCount > 0 -> AuraVisualState.NOTIFICATION
        mediaPlaybackEnabled && isMediaPlaying -> AuraVisualState.MEDIA
        else -> AuraVisualState.NONE
    }

    val hasNotifications: Boolean
        get() = notificationCount > 0
}
