package com.example.data

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import com.example.model.AppInfo

enum class AppLaunchOutcome {
    NORMAL,
    FREEFORM,
    FALLBACK_NORMAL,
    FAILED,
}

/**
 * Lightweight native freeform launch coordinator using standard Android [ActivityOptions]
 * (with automatic fallback to normal launch on OEM/OS denial or failure).
 *
 * Intentionally does NOT inject any synthetic window title bar over third-party activities.
 */
object FreeformLaunchHelper {

    internal const val WINDOWING_MODE_FULLSCREEN = 1
    internal const val WINDOWING_MODE_FREEFORM = 5
    internal const val KEY_WINDOWING_MODE = "android.activity.windowingMode"

    fun buildStandardLaunchIntent(app: AppInfo): Intent {
        return Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
    }

    fun buildFreeformLaunchIntent(
        app: AppInfo,
        reorderToFront: Boolean = false,
    ): Intent {
        return Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = if (reorderToFront) {
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            } else {
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
        }
    }

    fun computeDefaultFreeformBounds(context: Context): Rect {
        val metrics = context.resources.displayMetrics
        val screenW = metrics.widthPixels.coerceAtLeast(360)
        val screenH = metrics.heightPixels.coerceAtLeast(640)
        val windowW = (screenW * 0.80f).toInt().coerceIn(300, screenW)
        val windowH = (screenH * 0.60f).toInt().coerceIn(400, screenH)
        val left = ((screenW - windowW) / 2).coerceAtLeast(0)
        // Offset slightly downward so the compact top-right controller pill stays unobstructed
        val top = ((screenH - windowH) * 0.56f).toInt().coerceAtLeast(0)
        return Rect(
            left,
            top,
            (left + windowW).coerceAtMost(screenW),
            (top + windowH).coerceAtMost(screenH),
        )
    }

    @SuppressLint("DiscouragedPrivateApi")
    fun buildFreeformActivityOptionsBundle(
        context: Context,
        bounds: Rect = computeDefaultFreeformBounds(context),
    ): Bundle {
        val options = ActivityOptions.makeBasic()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            options.launchBounds = bounds
        }
        applyWindowingModeBestEffort(options, WINDOWING_MODE_FREEFORM)
        val bundle = options.toBundle() ?: Bundle()
        bundle.putInt(KEY_WINDOWING_MODE, WINDOWING_MODE_FREEFORM)
        return bundle
    }

    @SuppressLint("DiscouragedPrivateApi")
    fun buildFullscreenActivityOptionsBundle(): Bundle {
        val options = ActivityOptions.makeBasic()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            options.launchBounds = null
        }
        applyWindowingModeBestEffort(options, WINDOWING_MODE_FULLSCREEN)
        val bundle = options.toBundle() ?: Bundle()
        bundle.putInt(KEY_WINDOWING_MODE, WINDOWING_MODE_FULLSCREEN)
        return bundle
    }

    fun shouldLaunchInFreeform(
        app: AppInfo,
        freeformEnabled: Boolean,
        selectedPackages: Set<String>,
        forceNormal: Boolean = false,
    ): Boolean {
        return freeformEnabled && !forceNormal && app.packageName in selectedPackages
    }

    fun launchApp(
        context: Context,
        app: AppInfo,
        freeformEnabled: Boolean,
        selectedPackages: Set<String>,
        fallbackToNormal: Boolean = true,
        forceNormal: Boolean = false,
        reorderToFront: Boolean = false,
        startActivityFn: (Intent, Bundle?) -> Unit = { intent, options ->
            if (options != null) {
                context.startActivity(intent, options)
            } else {
                context.startActivity(intent)
            }
        },
    ): AppLaunchOutcome {
        if (!shouldLaunchInFreeform(app, freeformEnabled, selectedPackages, forceNormal)) {
            val normalIntent = buildStandardLaunchIntent(app)
            val normalOptions = if (forceNormal) buildFullscreenActivityOptionsBundle() else null
            val ok = runCatching {
                startActivityFn(normalIntent, normalOptions)
                true
            }.getOrElse {
                if (normalOptions != null) {
                    runCatching {
                        startActivityFn(normalIntent, null)
                        true
                    }.getOrDefault(false)
                } else {
                    false
                }
            }
            return if (ok) AppLaunchOutcome.NORMAL else AppLaunchOutcome.FAILED
        }

        val freeformIntent = buildFreeformLaunchIntent(app, reorderToFront = reorderToFront)
        val freeformOptions = runCatching {
            buildFreeformActivityOptionsBundle(context)
        }.getOrNull()

        val freeformSucceeded = if (freeformOptions != null) {
            runCatching {
                startActivityFn(freeformIntent, freeformOptions)
                true
            }.getOrDefault(false)
        } else {
            false
        }

        if (freeformSucceeded) {
            return AppLaunchOutcome.FREEFORM
        }

        if (!fallbackToNormal) {
            return AppLaunchOutcome.FAILED
        }

        val fallbackOk = runCatching {
            startActivityFn(buildStandardLaunchIntent(app), null)
            true
        }.getOrDefault(false)
        return if (fallbackOk) AppLaunchOutcome.FALLBACK_NORMAL else AppLaunchOutcome.FAILED
    }

    private fun applyWindowingModeBestEffort(options: ActivityOptions, windowingMode: Int) {
        runCatching {
            val method = ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode",
                Int::class.javaPrimitiveType,
            )
            method.invoke(options, windowingMode)
        }
    }
}
