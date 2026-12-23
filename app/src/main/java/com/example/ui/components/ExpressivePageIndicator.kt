package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private const val MORPH_SAMPLE_COUNT = 96
private const val TWO_PI = (2.0 * PI).toFloat()

private enum class M3EShape {
    COOKIE_4,
    DIAMOND,
    COOKIE_6,
    SQUIRCLE,
}

private val ExpressiveShapeSequence = listOf(
    M3EShape.COOKIE_4,
    M3EShape.DIAMOND,
    M3EShape.COOKIE_6,
    M3EShape.SQUIRCLE,
)

/**
 * Evaluates a normalized radial distance r(theta) in [0..1] for each Material 3 Expressive shape.
 */
private fun evaluateM3EShapeRadius(shape: M3EShape, theta: Float): Float {
    return when (shape) {
        M3EShape.COOKIE_4 -> 0.84f + 0.16f * cos(4f * theta)
        M3EShape.COOKIE_6 -> 0.86f + 0.14f * cos(6f * theta)
        M3EShape.DIAMOND -> {
            val rotated = theta + (PI / 4.0).toFloat()
            val c = abs(cos(rotated)).toDouble().pow(2.6)
            val s = abs(sin(rotated)).toDouble().pow(2.6)
            val raw = (1.0 / (c + s)).pow(1.0 / 2.6).toFloat()
            (raw * 0.90f).coerceIn(0.65f, 1.0f)
        }
        M3EShape.SQUIRCLE -> {
            val c = abs(cos(theta)).toDouble().pow(3.6)
            val s = abs(sin(theta)).toDouble().pow(3.6)
            val raw = (1.0 / (c + s)).pow(1.0 / 3.6).toFloat()
            (raw * 0.88f).coerceIn(0.68f, 1.0f)
        }
    }
}

internal fun computeExpressiveIndicatorRotationDegrees(
    activePosition: Float,
    index: Int,
): Float = (activePosition - index) * 60f

/**
 * Material 3 Expressive page indicator driven continuously by [PagerState].
 * Inactive pages render as subtle 6.dp circles; the active page expands to ~12.dp
 * and smoothly morphs & rotates into a sequence of M3E shapes (cookie, diamond, flower, squircle).
 * Automatically hides when [pageCount] <= 1.
 */
@Composable
fun ExpressivePageIndicator(
    pagerState: PagerState,
    pageCount: Int,
    modifier: Modifier = Modifier,
) {
    if (pageCount <= 1) return

    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)

    val slotSizeDp = 14.dp
    val slotSpacingDp = 4.dp
    val totalWidthDp = slotSizeDp * pageCount + slotSpacingDp * (pageCount - 1)
    val indicatorHeightDp = 16.dp

    val morphPath = remember { Path() }
    val currentPageLabel = stringResource(R.string.cd_page_indicator, pagerState.currentPage + 1, pageCount)

    Canvas(
        modifier = modifier
            .width(totalWidthDp)
            .height(indicatorHeightDp)
            .semantics { contentDescription = currentPageLabel },
    ) {
        val slotSizePx = slotSizeDp.toPx()
        val slotSpacingPx = slotSpacingDp.toPx()
        val stepPx = slotSizePx + slotSpacingPx
        val centerY = size.height / 2f

        val inactiveRadius = 3.dp.toPx() // 6.dp diameter
        val activeRadius = 6.dp.toPx()   // 12.dp diameter

        val activePosition = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
            .coerceIn(0f, (pageCount - 1).toFloat())

        for (index in 0 until pageCount) {
            val centerX = slotSizePx / 2f + index * stepPx
            val distance = abs(index - activePosition)
            val linearActivity = (1f - distance).coerceIn(0f, 1f)
            // Smoothstep easing for tactile M3E settle feel
            val activity = linearActivity * linearActivity * (3f - 2f * linearActivity)

            val color = lerp(inactiveColor, activeColor, activity)

            if (activity <= 0.01f) {
                drawCircle(
                    color = color,
                    radius = inactiveRadius,
                    center = androidx.compose.ui.geometry.Offset(centerX, centerY),
                )
            } else {
                // Subtle mid-transition pop for lively elastic feel while dragging
                val midPop = sin(linearActivity * PI.toFloat()) * 0.08f
                val baseRadius = inactiveRadius + (activeRadius - inactiveRadius) * activity
                val radius = baseRadius * (1f + midPop)
                val targetShape = ExpressiveShapeSequence[index % ExpressiveShapeSequence.size]
                // Rotation smoothly sweeps through exact 60-degree symmetry across page transitions
                // and settles strictly at 0 degrees when the pager is at rest.
                val rotationDegrees = computeExpressiveIndicatorRotationDegrees(
                    activePosition = activePosition,
                    index = index,
                )

                morphPath.reset()
                for (i in 0 until MORPH_SAMPLE_COUNT) {
                    val theta = (i.toFloat() / MORPH_SAMPLE_COUNT) * TWO_PI
                    val targetR = evaluateM3EShapeRadius(targetShape, theta)
                    val morphedR = 1f + (targetR - 1f) * activity
                    val r = radius * morphedR
                    val x = centerX + r * cos(theta)
                    val y = centerY + r * sin(theta)
                    if (i == 0) {
                        morphPath.moveTo(x, y)
                    } else {
                        morphPath.lineTo(x, y)
                    }
                }
                morphPath.close()

                withTransform({
                    rotate(
                        degrees = rotationDegrees,
                        pivot = androidx.compose.ui.geometry.Offset(centerX, centerY),
                    )
                }) {
                    drawPath(
                        path = morphPath,
                        color = color,
                    )
                }
            }
        }
    }
}
