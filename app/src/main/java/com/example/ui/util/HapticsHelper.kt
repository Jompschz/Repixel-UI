package com.example.ui.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Pixel-style haptic feedback helper using VibrationEffect.Composition primitives
 * on Android 11+/12+ with safe fallbacks to HapticFeedbackConstants.
 */
object HapticsHelper {

    @Volatile
    var isEnabled: Boolean = true

    private fun resolveVibrator(context: Context): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private fun tryPlayComposition(
        context: Context,
        primitiveId: Int,
        scale: Float,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val vibrator = resolveVibrator(context) ?: return@runCatching false
            if (!vibrator.hasVibrator()) return@runCatching false
            if (!vibrator.areAllPrimitivesSupported(primitiveId)) return@runCatching false
            val effect = VibrationEffect.startComposition()
                .addPrimitive(primitiveId, scale.coerceIn(0f, 1f))
                .compose()
            vibrator.vibrate(effect)
            true
        }.getOrDefault(false)
    }

    private fun tryPlayLowTickOrTick(context: Context, lowScale: Float, tickScale: Float): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (tryPlayComposition(
                    context = context,
                    primitiveId = VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                    scale = lowScale,
                )
            ) {
                return true
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return tryPlayComposition(
                context = context,
                primitiveId = VibrationEffect.Composition.PRIMITIVE_TICK,
                scale = tickScale,
            )
        }
        return false
    }

    private fun performViewFallback(
        view: View,
        haptic: HapticFeedback,
        constant: Int,
        composeFallback: HapticFeedbackType,
    ) {
        val handled = runCatching { view.performHapticFeedback(constant) }.getOrDefault(false)
        if (!handled) {
            runCatching { haptic.performHapticFeedback(composeFallback) }
        }
    }

    /** Subtle tick fired once when starting an App Drawer open or close gesture. */
    fun playGestureStart(
        view: View,
        haptic: HapticFeedback,
        enabled: Boolean = isEnabled,
    ) {
        if (!enabled) return
        if (tryPlayLowTickOrTick(view.context, lowScale = 0.45f, tickScale = 0.35f)) return
        val constant = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                HapticFeedbackConstants.SEGMENT_TICK
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                HapticFeedbackConstants.GESTURE_START
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 ->
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        performViewFallback(view, haptic, constant, HapticFeedbackType.TextHandleMove)
    }

    /**
     * Subtle Pixel-style tick fired once when the App Drawer settles completely open ([isOpening] = true)
     * or completely closed ([isOpening] = false).
     */
    fun playGestureEnd(
        view: View,
        haptic: HapticFeedback,
        isOpening: Boolean = true,
        enabled: Boolean = isEnabled,
    ) {
        if (!enabled) return
        if (isOpening) {
            if (tryPlayLowTickOrTick(view.context, lowScale = 0.40f, tickScale = 0.30f)) return
            performViewFallback(
                view = view,
                haptic = haptic,
                constant = HapticFeedbackConstants.CLOCK_TICK,
                composeFallback = HapticFeedbackType.TextHandleMove,
            )
        } else {
            if (tryPlayLowTickOrTick(view.context, lowScale = 0.25f, tickScale = 0.18f)) return
            val constant = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                    HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 ->
                    HapticFeedbackConstants.TEXT_HANDLE_MOVE
                else -> HapticFeedbackConstants.CLOCK_TICK
            }
            performViewFallback(
                view = view,
                haptic = haptic,
                constant = constant,
                composeFallback = HapticFeedbackType.TextHandleMove,
            )
        }
    }

    /** Crisp subtle tick for UI controls such as the icon size slider and quick actions. */
    fun playSubtleTick(
        view: View,
        haptic: HapticFeedback,
        enabled: Boolean = isEnabled,
    ) {
        if (!enabled) return
        if (tryPlayLowTickOrTick(view.context, lowScale = 0.40f, tickScale = 0.32f)) return
        val constant = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                HapticFeedbackConstants.SEGMENT_TICK
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 ->
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            else -> HapticFeedbackConstants.CLOCK_TICK
        }
        performViewFallback(view, haptic, constant, HapticFeedbackType.TextHandleMove)
    }

    /** Light confirmation click when launching an app or submitting a search match. */
    fun playClick(
        view: View,
        haptic: HapticFeedback,
        enabled: Boolean = isEnabled,
    ) {
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            tryPlayComposition(
                context = view.context,
                primitiveId = VibrationEffect.Composition.PRIMITIVE_CLICK,
                scale = 0.55f,
            )
        ) {
            return
        }
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        performViewFallback(view, haptic, constant, HapticFeedbackType.TextHandleMove)
    }

    /** Firm toggle feedback when switching launcher mode or grid layout. */
    fun playModeSwitch(
        view: View,
        haptic: HapticFeedback,
        enabled: Boolean = isEnabled,
    ) {
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            tryPlayComposition(
                context = view.context,
                primitiveId = VibrationEffect.Composition.PRIMITIVE_TICK,
                scale = 0.58f,
            )
        ) {
            return
        }
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        performViewFallback(view, haptic, constant, HapticFeedbackType.LongPress)
    }

    /** Standard LONG_PRESS feedback for Home and Dock icon presses. */
    fun playLongPress(
        view: View?,
        haptic: HapticFeedback,
        enabled: Boolean = isEnabled,
    ) {
        if (!enabled) return
        val handled = view != null && runCatching {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }.getOrDefault(false)
        if (!handled) {
            runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        }
    }
}
