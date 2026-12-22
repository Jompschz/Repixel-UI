package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.ScreenshotCaptureObserver
import com.example.ui.util.RepixelHaptics
import kotlinx.coroutines.delay

/**
 * Full-screen transparent "Capturar fondo" screen (`windowShowWallpaper="true"`) that hides
 * system bars in immersive mode, fades out a subtle instruction pill after 2.5 seconds (or on tap),
 * and watches [android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI] via a
 * [ScreenshotCaptureObserver] to automatically save `filesDir/blur_wallpaper.jpg`.
 */
@Composable
fun CaptureWallpaperScreen(
    onScreenshotCaptured: suspend (Uri) -> Boolean,
    onCancel: () -> Unit,
    hintAutoFadeDelayMs: Long = 2_500L,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val hostActivity = remember(context) { context.findActivity() }
    val latestOnScreenshotCaptured by rememberUpdatedState(onScreenshotCaptured)
    val latestOnCancel by rememberUpdatedState(onCancel)

    var hintVisible by remember { mutableStateOf(true) }

    BackHandler(enabled = true) {
        RepixelHaptics.performSubtleTick(view, haptic)
        latestOnCancel()
    }

    LaunchedEffect(hintAutoFadeDelayMs) {
        delay(hintAutoFadeDelayMs)
        hintVisible = false
    }

    // Hide status bar & navigation bar in immersive mode while capturing the wallpaper.
    DisposableEffect(hostActivity, view) {
        val window = hostActivity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Register MediaStore ContentObserver while active, and unregister onDispose / ON_DESTROY.
    DisposableEffect(context, lifecycleOwner) {
        val captureObserver = ScreenshotCaptureObserver(
            context = context,
            scope = scope,
            sessionStartTimeMs = System.currentTimeMillis(),
            onScreenshotDetected = { uri ->
                val saved = latestOnScreenshotCaptured(uri)
                if (saved) {
                    RepixelHaptics.performModeSwitch(view, haptic)
                }
                saved
            },
        )
        captureObserver.register()

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) {
                captureObserver.unregister()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            captureObserver.unregister()
        }
    }

    val screenTitle = stringResource(R.string.capture_wallpaper_title)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .semantics { contentDescription = screenTitle }
            .pointerInput(Unit) {
                detectTapGestures {
                    hintVisible = false
                }
            }
            .testTag("capture_wallpaper_screen"),
    ) {
        AnimatedVisibility(
            visible = hintVisible,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(350)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 48.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("capture_wallpaper_hint_pill"),
            ) {
                Text(
                    text = stringResource(R.string.capture_wallpaper_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
