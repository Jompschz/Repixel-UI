package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.example.model.AppAuraRecord
import com.example.model.AuraColorMode
import com.example.model.AuraSettings
import com.example.model.AuraStyle
import com.example.model.AuraVisualState

val LocalAuraSettings = compositionLocalOf { AuraSettings() }
val LocalAppAuraMap = compositionLocalOf<Map<String, AppAuraRecord>> { emptyMap() }

/**
 * Resolves the active halo tint according to [AuraColorMode] and [AuraVisualState].
 */
fun resolveAuraColor(
    auraState: AuraVisualState,
    colorMode: AuraColorMode,
    primaryColor: Color,
    secondaryColor: Color,
    tertiaryColor: Color,
    priorityAccentColor: Color = tertiaryColor,
    appIconDominantColor: Color? = null,
): Color = when (auraState) {
    AuraVisualState.NONE -> Color.Transparent
    AuraVisualState.NOTIFICATION -> when (colorMode) {
        AuraColorMode.MONET -> primaryColor
        AuraColorMode.APP_ICON -> appIconDominantColor?.copy(alpha = 1f) ?: primaryColor
        AuraColorMode.PRIORITY -> primaryColor
    }
    AuraVisualState.PRIORITY -> when (colorMode) {
        AuraColorMode.MONET -> primaryColor
        AuraColorMode.APP_ICON -> appIconDominantColor?.copy(alpha = 1f) ?: tertiaryColor
        AuraColorMode.PRIORITY -> priorityAccentColor
    }
    AuraVisualState.MEDIA -> when (colorMode) {
        AuraColorMode.MONET -> tertiaryColor
        AuraColorMode.APP_ICON -> appIconDominantColor?.copy(alpha = 1f) ?: tertiaryColor
        AuraColorMode.PRIORITY -> secondaryColor
    }
}

/**
 * Draws an outline-aligned notification / media playback halo behind an app icon using purely
 * lightweight [drawBehind] concentric or crisp strokes (no blur, no RenderEffect).
 */
fun Modifier.notificationAura(
    auraState: AuraVisualState,
    notificationCount: Int,
    shape: Shape,
    color: Color,
    style: AuraStyle,
    animatePulse: Boolean,
): Modifier {
    if (auraState == AuraVisualState.NONE || color.alpha <= 0f) {
        return this
    }

    val shouldAnimatePulse = auraState == AuraVisualState.MEDIA && animatePulse
    if (!shouldAnimatePulse) {
        return drawBehind {
            drawAuraOutlineRings(
                style = style,
                notificationCount = notificationCount,
                shape = shape,
                color = color,
                pulseAlphaMultiplier = 1f,
            )
        }
    }

    return composed {
        val transition = rememberInfiniteTransition(label = "aura_media_pulse")
        val pulseAlpha by transition.animateFloat(
            initialValue = 0.50f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = AURA_MEDIA_PULSE_DURATION_MS,
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "aura_media_pulse_alpha",
        )
        drawBehind {
            drawAuraOutlineRings(
                style = style,
                notificationCount = notificationCount,
                shape = shape,
                color = color,
                pulseAlphaMultiplier = pulseAlpha,
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAuraOutlineRings(
    style: AuraStyle,
    notificationCount: Int,
    shape: Shape,
    color: Color,
    pulseAlphaMultiplier: Float,
) {
    if (size.width <= 0f || size.height <= 0f) return

    val outline = shape.createOutline(size, layoutDirection, this)
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val hasMultiple = notificationCount > 1

    when (style) {
        AuraStyle.SOFT -> {
            val innerOffsetPx = 1.6.dp.toPx()
            val midOffsetPx = 3.4.dp.toPx()
            val outerOffsetPx = 5.2.dp.toPx()

            val innerStrokePx = (if (hasMultiple) 2.2.dp else 1.7.dp).toPx()
            val midStrokePx = 2.0.dp.toPx()
            val outerStrokePx = 2.2.dp.toPx()

            val innerAlpha = (if (hasMultiple) 0.62f else 0.50f) * pulseAlphaMultiplier
            val midAlpha = (if (hasMultiple) 0.30f else 0.25f) * pulseAlphaMultiplier
            val outerAlpha = (if (hasMultiple) 0.14f else 0.10f) * pulseAlphaMultiplier

            drawScaledAuraStroke(
                outline = outline,
                center = center,
                radialOffsetPx = outerOffsetPx,
                strokeWidthPx = outerStrokePx,
                color = color.copy(alpha = outerAlpha.coerceIn(0f, 1f)),
            )
            drawScaledAuraStroke(
                outline = outline,
                center = center,
                radialOffsetPx = midOffsetPx,
                strokeWidthPx = midStrokePx,
                color = color.copy(alpha = midAlpha.coerceIn(0f, 1f)),
            )
            drawScaledAuraStroke(
                outline = outline,
                center = center,
                radialOffsetPx = innerOffsetPx,
                strokeWidthPx = innerStrokePx,
                color = color.copy(alpha = innerAlpha.coerceIn(0f, 1f)),
            )
        }

        AuraStyle.CRISP -> {
            val ringOffsetPx = 2.2.dp.toPx()
            val ringStrokePx = (if (hasMultiple) 2.6.dp else 2.0.dp).toPx()
            val ringAlpha = (if (hasMultiple) 0.96f else 0.85f) * pulseAlphaMultiplier

            drawScaledAuraStroke(
                outline = outline,
                center = center,
                radialOffsetPx = ringOffsetPx,
                strokeWidthPx = ringStrokePx,
                color = color.copy(alpha = ringAlpha.coerceIn(0f, 1f)),
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawScaledAuraStroke(
    outline: androidx.compose.ui.graphics.Outline,
    center: Offset,
    radialOffsetPx: Float,
    strokeWidthPx: Float,
    color: Color,
) {
    if (color.alpha <= 0.001f) return
    val scaleX = (size.width + radialOffsetPx * 2f) / size.width
    val scaleY = (size.height + radialOffsetPx * 2f) / size.height
    scale(
        scaleX = scaleX,
        scaleY = scaleY,
        pivot = center,
    ) {
        drawOutline(
            outline = outline,
            color = color,
            style = Stroke(width = strokeWidthPx),
        )
    }
}

private const val AURA_MEDIA_PULSE_DURATION_MS = 2_500
