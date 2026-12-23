package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.IconShape
import com.example.model.InitialSetupState
import com.example.ui.components.toComposeShape
import com.example.ui.util.RepixelHaptics

/**
 * Clean Material 3 Expressive first-launch warm-up screen displayed only while the persistent
 * disk icon cache is initially populated (or rebuilt after the cache directory is cleared).
 */
@Composable
fun InitialSetupScreen(
    state: InitialSetupState,
    onContinue: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = true) {
        // Prevent dismissing the warm-up overlay before tapping Continue
    }

    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    val surfaceColor = colorScheme.surfaceContainerLowest
    val primaryGlow = colorScheme.primaryContainer.copy(alpha = 0.42f)
    val tertiaryGlow = colorScheme.tertiaryContainer.copy(alpha = 0.28f)

    val cookieShape = remember { IconShape.COOKIE_12_SIDED.toComposeShape() }
    val squircleShape = remember { IconShape.SQUIRCLE.toComposeShape() }

    val infiniteTransition = rememberInfiniteTransition(label = "initial_setup_emblem")
    val haloRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "initial_setup_halo_rotation",
    )
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "initial_setup_halo_scale",
    )

    val animatedProgress by animateFloatAsState(
        targetValue = state.progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "initial_setup_progress",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceColor)
            .drawBehind {
                val center = Offset(size.width * 0.5f, size.height * 0.44f)
                val primaryRadius = size.minDimension * 0.58f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow, Color.Transparent),
                        center = center,
                        radius = primaryRadius,
                    ),
                    radius = primaryRadius,
                    center = center,
                )
                val secondaryCenter = Offset(size.width * 0.54f, size.height * 0.48f)
                val secondaryRadius = size.minDimension * 0.42f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiaryGlow, Color.Transparent),
                        center = secondaryCenter,
                        radius = secondaryRadius,
                    ),
                    radius = secondaryRadius,
                    center = secondaryCenter,
                )
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 32.dp)
            .testTag("initial_setup_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.size(124.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .graphicsLayer {
                            rotationZ = haloRotation
                            scaleX = haloScale
                            scaleY = haloScale
                        }
                        .clip(cookieShape)
                        .background(colorScheme.primaryContainer.copy(alpha = 0.65f)),
                )

                Surface(
                    shape = squircleShape,
                    color = colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier.size(84.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.repixel_launcher_icon),
                        contentDescription = stringResource(R.string.cd_repixel_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(squircleShape),
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(
                    if (state.isReadyToContinue) {
                        R.string.initial_setup_ready
                    } else {
                        R.string.initial_setup_preparing_icons
                    }
                ),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("initial_setup_status_text"),
            )

            Spacer(modifier = Modifier.height(32.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 248.dp)
                    .height(8.dp)
                    .clip(CircleShape)
                    .testTag("initial_setup_progress_bar"),
                color = colorScheme.primary,
                trackColor = colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                drawStopIndicator = {},
            )

            Spacer(modifier = Modifier.height(12.dp))

            val progressCaption = if (state.totalCount > 0) {
                stringResource(
                    R.string.initial_setup_progress_count,
                    state.processedCount.coerceIn(0, state.totalCount),
                    state.totalCount,
                )
            } else {
                ""
            }
            Text(
                text = progressCaption,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .height(20.dp)
                    .testTag("initial_setup_progress_count"),
            )

            Spacer(modifier = Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.isReadyToContinue,
                    enter = fadeIn(animationSpec = tween(240)) + scaleIn(
                        initialScale = 0.92f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ),
                ) {
                    Button(
                        onClick = {
                            RepixelHaptics.performSubtleTick(view, haptic)
                            onContinue()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .widthIn(min = 180.dp)
                            .testTag("initial_setup_continue_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.initial_setup_continue),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
