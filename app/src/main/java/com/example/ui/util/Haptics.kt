package com.example.ui.util

import android.view.View
import androidx.compose.ui.hapticfeedback.HapticFeedback

object RepixelHaptics {
    fun performAppLaunch(view: View, haptic: HapticFeedback) {
        HapticsHelper.playClick(view, haptic)
    }

    fun performModeSwitch(view: View, haptic: HapticFeedback) {
        HapticsHelper.playModeSwitch(view, haptic)
    }

    fun performSubtleTick(view: View, haptic: HapticFeedback) {
        HapticsHelper.playSubtleTick(view, haptic)
    }

    fun performLongPress(haptic: HapticFeedback) {
        HapticsHelper.playLongPress(view = null, haptic = haptic)
    }

    fun performLongPress(view: View, haptic: HapticFeedback) {
        HapticsHelper.playLongPress(view = view, haptic = haptic)
    }
}
