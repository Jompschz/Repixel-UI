package com.example.ui.components.rei

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

object DrawerShapePhysicsDefaults {
    const val MAX_TILT_DEGREES = 7.0f
    const val REFERENCE_VELOCITY_DP_PER_SEC = 2200f
    const val MAX_STRETCH_Y = 0.045f
    const val MAX_SQUASH_X = 0.025f
    const val IDLE_SETTLE_DELAY_MS = 64L
}

/**
 * Tracks vertical drawer scroll inertia via [NestedScrollConnection] and exposes [currentTiltDegrees]
 * backed by an [Animatable] so icon shapes can read rotation and subtle elastic stretch strictly
 * inside `Modifier.graphicsLayer` without triggering recomposition or invalidating icon bitmap caches.
 */
@Stable
class DrawerShapePhysicsState internal constructor(
    private val scope: CoroutineScope,
    private val densityScale: Float,
) {
    internal var isEnabled: Boolean = false
    internal val tiltAnim: Animatable<Float, AnimationVector1D> = Animatable(0f)

    private var lastScrollNanos: Long = 0L
    private var settleJob: Job? = null
    private var idleWatchdogJob: Job? = null

    val currentTiltDegrees: Float
        get() = if (isEnabled) tiltAnim.value else 0f

    internal fun onScrollDelta(deltaY: Float, nowNanos: Long = System.nanoTime()) {
        if (!isEnabled || abs(deltaY) < 0.05f) return

        val dtSeconds = if (lastScrollNanos == 0L) {
            0.016f
        } else {
            ((nowNanos - lastScrollNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
        }
        lastScrollNanos = nowNanos

        val dpPerSec = (deltaY / densityScale.coerceAtLeast(0.5f)) / dtSeconds
        val rawNorm = dpPerSec / DrawerShapePhysicsDefaults.REFERENCE_VELOCITY_DP_PER_SEC
        val compressed = rawNorm / (1f + abs(rawNorm) * 0.45f)
        val targetTilt = (compressed * DrawerShapePhysicsDefaults.MAX_TILT_DEGREES * 1.45f)
            .coerceIn(
                -DrawerShapePhysicsDefaults.MAX_TILT_DEGREES,
                DrawerShapePhysicsDefaults.MAX_TILT_DEGREES,
            )

        val current = tiltAnim.value
        val smoothed = current + (targetTilt - current) * 0.32f

        settleJob?.cancel()
        settleJob = null
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            tiltAnim.snapTo(smoothed)
        }

        idleWatchdogJob?.cancel()
        idleWatchdogJob = scope.launch {
            delay(DrawerShapePhysicsDefaults.IDLE_SETTLE_DELAY_MS)
            triggerSpringSettle()
        }
    }

    internal fun triggerSpringSettle(immediate: Boolean = false) {
        lastScrollNanos = 0L
        idleWatchdogJob?.cancel()
        idleWatchdogJob = null

        if (immediate || abs(tiltAnim.value) < 0.005f) {
            settleJob?.cancel()
            settleJob = null
            if (tiltAnim.value != 0f) {
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    tiltAnim.snapTo(0f)
                }
            }
            return
        }

        if (settleJob?.isActive == true) return
        settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            tiltAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.48f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (isEnabled && abs(consumed.y) > 0.05f) {
                onScrollDelta(consumed.y)
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (isEnabled) {
                triggerSpringSettle()
            }
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberDrawerShapePhysicsState(
    enabled: Boolean,
    gridState: LazyGridState,
): DrawerShapePhysicsState {
    val scope = rememberCoroutineScope()
    val densityScale = LocalDensity.current.density
    val state = remember(scope, densityScale) {
        DrawerShapePhysicsState(scope = scope, densityScale = densityScale)
    }
    state.isEnabled = enabled

    LaunchedEffect(enabled, gridState) {
        if (!enabled) {
            state.triggerSpringSettle(immediate = true)
            return@LaunchedEffect
        }
        snapshotFlow { gridState.isScrollInProgress }
            .collect { scrolling ->
                if (!scrolling) {
                    state.triggerSpringSettle()
                }
            }
    }

    return state
}
