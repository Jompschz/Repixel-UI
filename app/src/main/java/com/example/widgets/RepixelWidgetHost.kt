package com.example.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.util.SizeF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import com.example.model.HomeGridSize
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * Custom [AppWidgetHostView] subclass that preserves normal widget taps and scrolling
 * while reliably detecting stationary long-presses to open RepixelUI's widget context menu.
 */
class RepixelAppWidgetHostView(context: Context) : AppWidgetHostView(context) {

    var onWidgetLongPress: ((View, Rect) -> Unit)? = null

    private val touchSlop: Float = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val longPressTimeoutMs: Long = ViewConfiguration.getLongPressTimeout().toLong()

    private var downX: Float = 0f
    private var downY: Float = 0f
    private var longPressTriggered: Boolean = false
    private var isLongPressPending: Boolean = false

    private val longPressRunnable = Runnable {
        if (!isLongPressPending) return@Runnable
        isLongPressPending = false
        longPressTriggered = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val location = IntArray(2)
        getLocationInWindow(location)
        val bounds = Rect(
            location[0],
            location[1],
            location[0] + width,
            location[1] + height,
        )
        onWidgetLongPress?.invoke(this, bounds)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                longPressTriggered = false
                isLongPressPending = true
                removeCallbacks(longPressRunnable)
                postDelayed(longPressRunnable, longPressTimeoutMs)
            }

            MotionEvent.ACTION_MOVE -> {
                if (isLongPressPending) {
                    val distance = hypot((ev.rawX - downX).toDouble(), (ev.rawY - downY).toDouble())
                    if (distance > touchSlop) {
                        cancelLongPressCheck()
                    }
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                val consumedByLongPress = longPressTriggered
                cancelLongPressCheck()
                longPressTriggered = false
                if (consumedByLongPress) {
                    return true
                }
            }
        }
        return longPressTriggered || super.onInterceptTouchEvent(ev)
    }

    override fun cancelLongPress() {
        super.cancelLongPress()
        cancelLongPressCheck()
    }

    override fun onDetachedFromWindow() {
        cancelLongPressCheck()
        super.onDetachedFromWindow()
    }

    private fun cancelLongPressCheck() {
        isLongPressPending = false
        removeCallbacks(longPressRunnable)
    }
}

/**
 * Lifecycle-safe wrapper around Android's [AppWidgetHost] and [AppWidgetManager].
 *
 * Must ONLY be instantiated and started when `DebugFlags.experimentalWidgetsEnabled` is `true`,
 * ensuring zero AppWidgetService IPC or listener overhead when experimental widgets are disabled.
 */
class RepixelWidgetHost(context: Context) {

    private val appContext: Context = context.applicationContext
    private val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    private val appWidgetHost: AppWidgetHost = object : AppWidgetHost(appContext, HOST_ID) {
        override fun onCreateView(
            context: Context,
            appWidgetId: Int,
            appWidget: AppWidgetProviderInfo?,
        ): AppWidgetHostView {
            return RepixelAppWidgetHostView(context)
        }
    }

    private val viewCache = ConcurrentHashMap<Int, RepixelAppWidgetHostView>()

    @Volatile
    var isListening: Boolean = false
        private set

    fun startListening() {
        if (isListening) return
        val started = runCatching {
            appWidgetHost.startListening()
            true
        }.getOrDefault(false)
        if (started) {
            isListening = true
        }
    }

    fun stopListening() {
        if (!isListening) return
        runCatching {
            appWidgetHost.stopListening()
        }
        isListening = false
    }

    fun clearViewCache() {
        viewCache.values.forEach { view ->
            (view.parent as? ViewGroup)?.removeView(view)
            view.onWidgetLongPress = null
        }
        viewCache.clear()
    }

    fun getInstalledProvidersForPackage(
        packageName: String,
        userHandle: UserHandle = Process.myUserHandle(),
    ): List<AppWidgetProviderInfo> {
        if (packageName.isBlank()) return emptyList()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appWidgetManager.getInstalledProvidersForPackage(packageName, userHandle).orEmpty()
            } else {
                appWidgetManager.installedProviders.orEmpty().filter { info ->
                    info.provider?.packageName == packageName
                }
            }
        }.getOrDefault(emptyList())
    }

    fun getProviderInfo(
        appWidgetId: Int,
        fallbackProviderComponentKey: String = "",
    ): AppWidgetProviderInfo? {
        runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }
            .getOrNull()
            ?.let { return it }

        if (fallbackProviderComponentKey.isBlank()) return null
        val targetComponent = ComponentName.unflattenFromString(fallbackProviderComponentKey)
            ?: return null
        return getInstalledProvidersForPackage(targetComponent.packageName)
            .firstOrNull { it.provider == targetComponent }
    }

    fun allocateAppWidgetId(): Int {
        return runCatching { appWidgetHost.allocateAppWidgetId() }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
    }

    fun bindAppWidgetIdIfAllowed(
        appWidgetId: Int,
        provider: ComponentName,
        options: Bundle? = null,
    ): Boolean {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return false
        return runCatching {
            if (options != null) {
                appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider, options)
            } else {
                appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider)
            }
        }.getOrDefault(false)
    }

    fun createBindIntent(
        appWidgetId: Int,
        provider: ComponentName,
    ): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        }
    }

    fun requiresConfiguration(providerInfo: AppWidgetProviderInfo): Boolean {
        if (providerInfo.configure == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val isOptional = (providerInfo.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
            if (isOptional) return false
        }
        return true
    }

    fun startConfigureActivity(
        activity: Activity,
        appWidgetId: Int,
        requestCode: Int,
    ): Boolean {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return false
        return runCatching {
            appWidgetHost.startAppWidgetConfigureActivityForResult(
                activity,
                appWidgetId,
                0,
                requestCode,
                null,
            )
            true
        }.getOrDefault(false)
    }

    fun deleteAppWidgetId(appWidgetId: Int) {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        viewCache.remove(appWidgetId)?.let { cached ->
            (cached.parent as? ViewGroup)?.removeView(cached)
            cached.onWidgetLongPress = null
        }
        runCatching {
            appWidgetHost.deleteAppWidgetId(appWidgetId)
        }
    }

    fun createOrReuseHostView(
        context: Context,
        appWidgetId: Int,
        providerInfo: AppWidgetProviderInfo,
    ): RepixelAppWidgetHostView? {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return null
        val cached = viewCache[appWidgetId]
        if (cached != null) {
            (cached.parent as? ViewGroup)?.removeView(cached)
            return cached
        }
        val created = runCatching {
            appWidgetHost.createView(context, appWidgetId, providerInfo) as? RepixelAppWidgetHostView
        }.getOrNull() ?: return null
        created.setAppWidget(appWidgetId, providerInfo)
        viewCache[appWidgetId] = created
        return created
    }

    fun updateWidgetSize(
        hostView: AppWidgetHostView,
        widthDp: Int,
        heightDp: Int,
    ) {
        val safeW = widthDp.coerceAtLeast(1)
        val safeH = heightDp.coerceAtLeast(1)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                hostView.updateAppWidgetSize(
                    Bundle.EMPTY,
                    listOf(SizeF(safeW.toFloat(), safeH.toFloat())),
                )
            } else {
                @Suppress("DEPRECATION")
                hostView.updateAppWidgetSize(null, safeW, safeH, safeW, safeH)
            }
        }
    }

    companion object {
        const val HOST_ID: Int = 0x5250584C
        const val REQUEST_CODE_CONFIGURE_WIDGET: Int = 0x5743

        fun computeWidgetSpan(
            providerInfo: AppWidgetProviderInfo,
            gridSize: HomeGridSize,
        ): Pair<Int, Int> {
            val targetCellsW = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                providerInfo.targetCellWidth
            } else {
                0
            }
            val targetCellsH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                providerInfo.targetCellHeight
            } else {
                0
            }
            return computeWidgetSpanFromMetrics(
                minWidthDp = providerInfo.minWidth,
                minHeightDp = providerInfo.minHeight,
                targetCellWidth = targetCellsW,
                targetCellHeight = targetCellsH,
                gridSize = gridSize,
            )
        }

        fun computeWidgetSpanFromMetrics(
            minWidthDp: Int,
            minHeightDp: Int,
            targetCellWidth: Int,
            targetCellHeight: Int,
            gridSize: HomeGridSize,
        ): Pair<Int, Int> {
            val rawSpanX = if (targetCellWidth > 0) {
                targetCellWidth
            } else {
                ceil((minWidthDp.coerceAtLeast(1) + 30f) / 70f).toInt()
            }
            val rawSpanY = if (targetCellHeight > 0) {
                targetCellHeight
            } else {
                ceil((minHeightDp.coerceAtLeast(1) + 30f) / 70f).toInt()
            }
            val clampedX = rawSpanX.coerceIn(1, gridSize.columns)
            val clampedY = rawSpanY.coerceIn(1, gridSize.rows)
            return clampedX to clampedY
        }
    }
}
