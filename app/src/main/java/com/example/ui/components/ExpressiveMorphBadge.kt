package com.example.ui.components

import android.graphics.Matrix
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

/**
 * Compact Material 3 Expressive animated shape-morphing attention badge.
 *
 * Smoothly morphs between a soft circle and a 7-lobed scalloped cookie polygon using
 * `androidx.graphics.shapes.Morph`, paired with a subtle breathing scale and gentle rotation.
 */
@Composable
fun ExpressiveMorphBadge(
    modifier: Modifier = Modifier,
    size: Dp = 12.dp,
    color: Color = MaterialTheme.colorScheme.tertiary,
    contentDescription: String? = null,
) {
    val morph = remember {
        val circle = RoundedPolygon.circle(numVertices = 10)
        val cookie = RoundedPolygon.star(
            numVerticesPerRadius = 7,
            radius = 1f,
            innerRadius = 0.72f,
            rounding = CornerRounding(radius = 0.30f),
            innerRounding = CornerRounding(radius = 0.30f),
        )
        Morph(start = circle, end = cookie)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "expressive_morph_badge")
    val morphProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "morph_progress",
    )
    val rotationDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "morph_rotation",
    )

    val composePath = remember { Path() }
    val androidPath = remember(composePath) { composePath.asAndroidPath() }
    val transformMatrix = remember { Matrix() }

    val semanticModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    Canvas(
        modifier = semanticModifier.size(size),
    ) {
        val clampedProgress = morphProgress.coerceIn(0f, 1f)
        val breathingScale = lerp(0.92f, 1f, clampedProgress)
        val radiusPx = (this.size.minDimension / 2f) * breathingScale

        androidPath.rewind()
        morph.toPath(progress = clampedProgress, path = androidPath)
        transformMatrix.reset()
        transformMatrix.setRotate(rotationDeg)
        transformMatrix.postScale(radiusPx, radiusPx)
        transformMatrix.postTranslate(this.size.width / 2f, this.size.height / 2f)
        androidPath.transform(transformMatrix)

        drawPath(
            path = composePath,
            color = color,
        )
    }
}

/**
 * Reusable [AnimatedVisibility] wrapper (fade + scale) for [ExpressiveMorphBadge], suitable for
 * Settings category cards, toggle rows, and pending-permission indicators.
 */
@Composable
fun AnimatedExpressiveMorphBadge(
    visible: Boolean,
    modifier: Modifier = Modifier,
    badgeModifier: Modifier = Modifier,
    size: Dp = 12.dp,
    color: Color = MaterialTheme.colorScheme.tertiary,
    contentDescription: String? = null,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)) + scaleIn(
            initialScale = 0.55f,
            animationSpec = tween(220),
        ),
        exit = fadeOut(animationSpec = tween(180)) + scaleOut(
            targetScale = 0.55f,
            animationSpec = tween(180),
        ),
        modifier = modifier,
    ) {
        ExpressiveMorphBadge(
            modifier = badgeModifier,
            size = size,
            color = color,
            contentDescription = contentDescription,
        )
    }
}
