package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.model.InvocationHaloStyle
import com.example.ui.theme.HaloVibrantAzure
import com.example.ui.theme.HaloVibrantCyan
import com.example.ui.theme.HaloVibrantLavender
import com.example.ui.theme.HaloVibrantPeriwinkle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Stable
class InvocationHaloController(
    private val scope: CoroutineScope,
) {
    var isVisible by mutableStateOf(false)
        private set

    var originBounds by mutableStateOf<Rect?>(null)
        private set

    val expansion = Animatable(0f)
    val alpha = Animatable(0f)
    val sweepPhase = Animatable(0f)

    private var activeJob: Job? = null

    fun trigger(origin: Rect?) {
        activeJob?.cancel()
        originBounds = origin
        isVisible = true
        activeJob = scope.launch {
            expansion.snapTo(0f)
            alpha.snapTo(0f)
            sweepPhase.snapTo(0f)

            val sweepJob = launch {
                sweepPhase.animateTo(
                    targetValue = 0.65f,
                    animationSpec = tween(durationMillis = 560, easing = LinearEasing),
                )
            }

            try {
                // Phase 1 (~300ms): rise from the split search bar contour to the display frame
                coroutineScope {
                    launch {
                        alpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing),
                        )
                    }
                    launch {
                        expansion.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        )
                    }
                }

                // Phase 2 (~220ms): dissolve smoothly as the search experience takes over
                coroutineScope {
                    launch {
                        alpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        )
                    }
                    launch {
                        expansion.animateTo(
                            targetValue = 1.015f,
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        )
                    }
                }
            } finally {
                sweepJob.cancel()
            }

            expansion.snapTo(0f)
            alpha.snapTo(0f)
            isVisible = false
        }
    }

    fun retractAndCancel() {
        if (!isVisible && activeJob == null) return
        activeJob?.cancel()
        activeJob = scope.launch {
            val retractSpring = spring<Float>(
                dampingRatio = 0.88f,
                stiffness = Spring.StiffnessMedium,
            )
            coroutineScope {
                launch {
                    expansion.animateTo(
                        targetValue = 0f,
                        animationSpec = retractSpring,
                    )
                }
                launch {
                    alpha.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.94f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                }
            }
            expansion.snapTo(0f)
            alpha.snapTo(0f)
            isVisible = false
            activeJob = null
        }
    }

    fun resetImmediate() {
        activeJob?.cancel()
        activeJob = null
        isVisible = false
        scope.launch {
            expansion.snapTo(0f)
            alpha.snapTo(0f)
            sweepPhase.snapTo(0f)
        }
    }
}

@Composable
fun rememberInvocationHaloController(
    scope: CoroutineScope,
): InvocationHaloController = remember(scope) {
    InvocationHaloController(scope)
}

@Composable
fun InvocationHaloOverlay(
    controller: InvocationHaloController,
    style: InvocationHaloStyle,
    liveOriginBounds: Rect? = null,
    modifier: Modifier = Modifier,
) {
    if (!controller.isVisible) return

    val scheme = MaterialTheme.colorScheme
    val palette = remember(style, scheme) {
        when (style) {
            InvocationHaloStyle.MONET -> listOf(
                scheme.primary,
                scheme.secondary,
                scheme.tertiary,
                scheme.outline,
            )
            InvocationHaloStyle.VIBRANT_GRADIENT -> listOf(
                HaloVibrantAzure,
                HaloVibrantCyan,
                HaloVibrantPeriwinkle,
                HaloVibrantLavender,
            )
        }
    }
    val outerAlphaMultiplier = if (style == InvocationHaloStyle.MONET) 0.20f else 0.26f
    val midAlphaMultiplier = if (style == InvocationHaloStyle.MONET) 0.40f else 0.50f
    val coreAlphaMultiplier = if (style == InvocationHaloStyle.MONET) 0.86f else 0.96f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("invocation_halo_overlay"),
    ) {
        val safeAlpha = controller.alpha.value.coerceIn(0f, 1f)
        if (safeAlpha <= 0.002f) return@Canvas

        val normExpansion = controller.expansion.value.coerceIn(0f, 1f)

        val fallbackOrigin = Rect(
            left = 94.dp.toPx(),
            top = (size.height - 74.dp.toPx()).coerceAtLeast(0f),
            right = (size.width - 24.dp.toPx()).coerceAtLeast(94.dp.toPx()),
            bottom = (size.height - 14.dp.toPx()).coerceAtLeast(0f),
        )
        val pillBounds = liveOriginBounds?.takeIf { it.width > 4f && it.height > 4f }
            ?: controller.originBounds?.takeIf { it.width > 4f && it.height > 4f }
            ?: fallbackOrigin

        // Hug strictly around the pill figure itself with only a subtle breathing aura
        val outsetPx = lerp(0.5.dp.toPx(), 2.5.dp.toPx(), normExpansion)
        val currentLeft = pillBounds.left - outsetPx
        val currentTop = pillBounds.top - outsetPx
        val currentRight = pillBounds.right + outsetPx
        val currentBottom = pillBounds.bottom + outsetPx

        val rectWidth = (currentRight - currentLeft).coerceAtLeast(2f)
        val rectHeight = (currentBottom - currentTop).coerceAtLeast(2f)
        val topLeft = Offset(currentLeft, currentTop)
        val rectSize = Size(rectWidth, rectHeight)
        val center = Offset(
            x = currentLeft + rectWidth * 0.5f,
            y = currentTop + rectHeight * 0.5f,
        )

        // Exact pill (stadium) corner radius matching CircleShape
        val cornerRadiusPx = (rectHeight * 0.5f).coerceAtLeast(0f)
        val cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)

        val phase = controller.sweepPhase.value
        val outerStrokePx = lerp(7.dp.toPx(), 11.dp.toPx(), normExpansion)
        val midStrokePx = lerp(3.8.dp.toPx(), 5.8.dp.toPx(), normExpansion)
        val coreStrokePx = lerp(1.8.dp.toPx(), 2.6.dp.toPx(), normExpansion)

        // Soft outer aura hugging only the search pill
        drawRoundRect(
            brush = buildCyclicSweepBrush(
                colors = palette,
                phase = phase,
                alpha = safeAlpha * outerAlphaMultiplier,
                center = center,
            ),
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = cornerRadius,
            style = Stroke(
                width = outerStrokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Mid luminous band around the pill contour
        drawRoundRect(
            brush = buildCyclicSweepBrush(
                colors = palette,
                phase = phase,
                alpha = safeAlpha * midAlphaMultiplier,
                center = center,
            ),
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = cornerRadius,
            style = Stroke(
                width = midStrokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Crisp luminous rim tracing the pill outline
        drawRoundRect(
            brush = buildCyclicSweepBrush(
                colors = palette,
                phase = phase,
                alpha = safeAlpha * coreAlphaMultiplier,
                center = center,
            ),
            topLeft = topLeft,
            size = rectSize,
            cornerRadius = cornerRadius,
            style = Stroke(
                width = coreStrokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

private fun buildCyclicSweepBrush(
    colors: List<Color>,
    phase: Float,
    alpha: Float,
    center: Offset,
): Brush {
    val count = colors.size
    if (count == 0) {
        return Brush.sweepGradient(listOf(Color.Transparent, Color.Transparent), center = center)
    }
    val wrappedPhase = ((phase % 1f) + 1f) % 1f
    val shifted = ArrayList<Pair<Float, Color>>(count + 2)

    val seamColor = sampleCyclicColor(colors, (1f - wrappedPhase) % 1f).copy(alpha = alpha)
    shifted.add(0f to seamColor)

    for (index in 0 until count) {
        val stop = (index.toFloat() / count.toFloat() + wrappedPhase) % 1f
        if (stop > 0.001f && stop < 0.999f) {
            shifted.add(stop to colors[index].copy(alpha = alpha))
        }
    }

    shifted.sortBy { it.first }
    shifted.add(1f to seamColor)

    return Brush.sweepGradient(
        colorStops = shifted.toTypedArray(),
        center = center,
    )
}

private fun sampleCyclicColor(colors: List<Color>, t: Float): Color {
    val count = colors.size
    val scaled = (((t % 1f) + 1f) % 1f) * count
    val index0 = scaled.toInt() % count
    val index1 = (index0 + 1) % count
    val fraction = scaled - scaled.toInt()
    return lerpColor(colors[index0], colors[index1], fraction)
}
