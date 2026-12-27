package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Reusable Material 3 Expressive switch with check/close thumb icons and high-contrast
 * MaterialTheme.colorScheme tokens across both light/dark and Monet themes.
 */
@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = colorScheme.onPrimary,
            checkedTrackColor = colorScheme.primary,
            checkedBorderColor = Color.Transparent,
            checkedIconColor = colorScheme.onPrimaryContainer,
            uncheckedThumbColor = colorScheme.onSurfaceVariant,
            uncheckedTrackColor = colorScheme.surfaceContainerHighest,
            uncheckedBorderColor = colorScheme.outline,
            uncheckedIconColor = colorScheme.surfaceContainerHighest,
            disabledCheckedThumbColor = colorScheme.surface,
            disabledCheckedTrackColor = colorScheme.onSurface.copy(alpha = 0.12f),
            disabledCheckedBorderColor = Color.Transparent,
            disabledCheckedIconColor = colorScheme.onSurface.copy(alpha = 0.38f),
            disabledUncheckedThumbColor = colorScheme.onSurface.copy(alpha = 0.38f),
            disabledUncheckedTrackColor = colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
            disabledUncheckedBorderColor = colorScheme.outline.copy(alpha = 0.38f),
            disabledUncheckedIconColor = colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
        ),
    )
}

/**
 * Material 3 Expressive rounded checkbox with softened corners, rounded check glyph,
 * and MaterialTheme.colorScheme.primary / onPrimary styling.
 */
@Composable
fun ExpressiveCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(7.dp)

    val containerColor by animateColorAsState(
        targetValue = when {
            checked && enabled -> colorScheme.primary
            checked -> colorScheme.onSurface.copy(alpha = 0.38f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 150),
        label = "expressive_checkbox_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            checked && enabled -> colorScheme.primary
            checked -> Color.Transparent
            enabled -> colorScheme.outline
            else -> colorScheme.onSurface.copy(alpha = 0.38f)
        },
        animationSpec = tween(durationMillis = 150),
        label = "expressive_checkbox_border",
    )
    val checkTint = if (enabled) colorScheme.onPrimary else colorScheme.surface

    val interactiveModifier = if (onCheckedChange != null) {
        modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
    } else {
        modifier
    }

    Box(
        modifier = interactiveModifier,
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(shape)
                .background(containerColor)
                .border(width = 2.dp, color = borderColor, shape = shape),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(
                visible = checked,
                enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.65f, animationSpec = tween(140)),
                exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.65f, animationSpec = tween(90)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = checkTint,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
