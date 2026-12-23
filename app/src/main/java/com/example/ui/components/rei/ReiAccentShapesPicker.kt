package com.example.ui.components.rei

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.IconShape
import com.example.ui.components.labelResId
import com.example.ui.components.toComposeShape
import com.example.ui.util.RepixelHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Stateless Material 3 Expressive selector for the REI Expressive accent shape pool.
 * [baseShape] is shown locked with a subtle "Base" indicator so users understand it is
 * always part of REI, while at least one accent shape must remain active (`size >= 1`).
 */
@Composable
fun ReiAccentShapesPicker(
    availableShapes: List<IconShape>,
    baseShape: IconShape,
    enabledAccentShapes: Set<IconShape>,
    onToggleAccentShape: (IconShape) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(availableShapes) { availableShapes.chunked(3) }
    val effectiveAccents = remember(enabledAccentShapes, baseShape) {
        enabledAccentShapes - baseShape
    }
    val hasMultipleAccents = effectiveAccents.size > 1

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("rei_accent_shapes_picker"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { rowShapes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowShapes.forEach { shape ->
                    val isBase = shape == baseShape
                    val isAccentSelected = !isBase && shape in effectiveAccents
                    val isLastAccent = isAccentSelected && !hasMultipleAccents
                    ReiAccentShapeTile(
                        shape = shape,
                        isBase = isBase,
                        isAccentSelected = isAccentSelected,
                        showCheckBadge = isAccentSelected && hasMultipleAccents,
                        isLastAccent = isLastAccent,
                        onClick = { onToggleAccentShape(shape) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(3 - rowShapes.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ReiAccentShapeTile(
    shape: IconShape,
    isBase: Boolean,
    isAccentSelected: Boolean,
    showCheckBadge: Boolean,
    isLastAccent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val tapPulseScale = remember { Animatable(1f) }
    var pulseJob by remember { mutableStateOf<Job?>(null) }

    val label = stringResource(shape.labelResId())
    val stateLabel = when {
        isBase -> stringResource(R.string.cd_rei_shape_locked_base, label)
        isAccentSelected -> stringResource(R.string.cd_rei_shape_enabled, label)
        else -> stringResource(R.string.cd_rei_shape_disabled, label)
    }

    val isActiveVisual = isBase || isAccentSelected
    val tileAlpha by animateFloatAsState(
        targetValue = if (isActiveVisual) 1f else 0.48f,
        animationSpec = tween(durationMillis = 180),
        label = "rei_accent_tile_alpha",
    )
    val tileScale by animateFloatAsState(
        targetValue = if (isActiveVisual) 1f else 0.93f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "rei_accent_tile_scale",
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isBase -> MaterialTheme.colorScheme.tertiaryContainer
            isAccentSelected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = 180),
        label = "rei_accent_container_color",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isBase -> MaterialTheme.colorScheme.tertiary
            isAccentSelected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "rei_accent_border_color",
    )
    val glyphColor by animateColorAsState(
        targetValue = when {
            isBase -> MaterialTheme.colorScheme.tertiary
            isAccentSelected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 180),
        label = "rei_accent_glyph_color",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isBase -> MaterialTheme.colorScheme.onTertiaryContainer
            isAccentSelected -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 180),
        label = "rei_accent_text_color",
    )

    Surface(
        onClick = {
            if (isBase) return@Surface
            RepixelHaptics.performSubtleTick(view, haptic)
            if (isLastAccent) {
                pulseJob?.cancel()
                pulseJob = scope.launch {
                    tapPulseScale.animateTo(
                        targetValue = 0.95f,
                        animationSpec = tween(durationMillis = 70),
                    )
                    tapPulseScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = 0.55f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                }
            } else {
                onClick()
            }
        },
        enabled = !isBase,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(
            width = if (isBase) 1.5.dp else if (isAccentSelected) 2.dp else 1.dp,
            color = borderColor,
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 84.dp)
            .graphicsLayer {
                val combinedScale = tileScale * tapPulseScale.value
                alpha = tileAlpha
                scaleX = combinedScale
                scaleY = combinedScale
            }
            .semantics {
                role = Role.Checkbox
                toggleableState = ToggleableState(isActiveVisual)
                if (isBase) disabled()
                contentDescription = stateLabel
            }
            .testTag("rei_accent_shape_option_${shape.name.lowercase()}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            if (isBase) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("rei_accent_shape_base_badge_${shape.name.lowercase()}"),
                ) {
                    Text(
                        text = stringResource(R.string.rei_shape_base_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            } else {
                AnimatedVisibility(
                    visible = showCheckBadge,
                    enter = fadeIn(animationSpec = tween(durationMillis = 160)) +
                        scaleIn(
                            initialScale = 0.5f,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                    exit = fadeOut(animationSpec = tween(durationMillis = 150)) +
                        scaleOut(
                            targetScale = 0.5f,
                            animationSpec = tween(durationMillis = 150),
                        ),
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .testTag("rei_accent_shape_check_${shape.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .graphicsLayer {
                            scaleX = shape.visualScale
                            scaleY = shape.visualScale
                            clip = false
                        }
                        .clip(shape.toComposeShape())
                        .background(glyphColor),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isActiveVisual) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
