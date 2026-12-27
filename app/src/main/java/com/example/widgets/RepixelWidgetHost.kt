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
import android.util.Log
import android.util.SizeF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.RemoteViews
import com.example.model.HomeGridSize
import com.example.model.WidgetResizeBounds
import com.example.ui.util.AppDebugLog
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * Custom [AppWidgetHostView] subclass that:
 * 1. Preserves normal widget taps and scrolling while detecting stationary long-presses
 *    to open RepixelUI's widget context menu.
 * 2. Forces an explicit measure + layout pass whenever async [updateAppWidget] or
 *    [requestLayout] occurs inside a Jetpack Compose `AndroidView` container (where
 *    `AndroidViewHolder` otherwise skips re-measuring dynamically added `RemoteViews`
 *    children when the outer Compose bounds remain unchanged).
 */
class RepixelAppWidgetHostView(context: Context) : AppWidgetHostView(context) {

    var onWidgetLongPress: ((View, Rect) -> Unit)? = null
    var onContentUpdated: ((RepixelAppWidgetHostView) -> Unit)? = null
    var onWidgetDragStart: ((rawX: Float, rawY: Float) -> Unit)? = null
    var onWidgetDragMove: ((rawX: Float, rawY: Float) -> Unit)? = null
    var onWidgetDragEnd: ((rawX: Float, rawY: Float) -> Unit)? = null
    var onWidgetDragCancel: (() -> Unit)? = null

    private val touchSlop: Float = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val longPressTimeoutMs: Long = ViewConfiguration.getLongPressTimeout().toLong()

    private var downX: Float = 0f
    private var downY: Float = 0f
    private var longPressDownX: Float = 0f
    private var longPressDownY: Float = 0f
    private var longPressTriggered: Boolean = false
    private var isLongPressPending: Boolean = false
    private var isDraggingWidget: Boolean = false
    private var relayoutPosted: Boolean = false

    private val measureAndLayoutRunnable = Runnable {
        relayoutPosted = false
        val w = width
        val h = height
        if (w > 0 && h > 0) {
            measure(
                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY),
            )
            layout(left, top, right, bottom)
        }
    }

    private val longPressRunnable = Runnable {
        if (!isLongPressPending) return@Runnable
        isLongPressPending = false
        longPressTriggered = true
        isDraggingWidget = false
        longPressDownX = downX
        longPressDownY = downY
        parent?.requestDisallowInterceptTouchEvent(true)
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

    init {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        setPadding(0, 0, 0, 0)
    }

    override fun updateAppWidget(remoteViews: RemoteViews?) {
        super.updateAppWidget(remoteViews)
        setPadding(0, 0, 0, 0)
        // Ensure inflated RemoteViews child fills the host bounds cleanly inside AndroidView
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val lp = child.layoutParams
            if (lp == null || lp.width != ViewGroup.LayoutParams.MATCH_PARENT || lp.height != ViewGroup.LayoutParams.MATCH_PARENT) {
                child.layoutParams = LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
        }
        scheduleComposeRelayout()
        val msg = "updateAppWidget id=$appWidgetId hasRemoteViews=${remoteViews != null} " +
            "childCount=$childCount size=${width}x${height} measured=${measuredWidth}x${measuredHeight}"
        Log.d(RepixelWidgetHost.LOG_TAG, msg)
        AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
        onContentUpdated?.invoke(this)
    }

    override fun requestLayout() {
        super.requestLayout()
        scheduleComposeRelayout()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            scheduleComposeRelayout()
            val msg = "onSizeChanged id=$appWidgetId size=${w}x${h} childCount=$childCount"
            Log.d(RepixelWidgetHost.LOG_TAG, msg)
            AppDebugLog.log(RepixelWidgetHost.LOG_TAG, msg)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scheduleComposeRelayout()
    }

    private fun scheduleComposeRelayout() {
        if (!relayoutPosted && width > 0 && height > 0) {
            relayoutPosted = true
            post(measureAndLayoutRunnable)
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                longPressTriggered = false
                isDraggingWidget = false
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
                } else if (longPressTriggered) {
                    return true
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> {
                val consumedByLongPress = longPressTriggered
                cancelLongPressCheck()
                longPressTriggered = false
                isDraggingWidget = false
                parent?.requestDisallowInterceptTouchEvent(false)
                if (consumedByLongPress) {
                    return true
                }
            }
        }
        return longPressTriggered || super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!longPressTriggered && !isDraggingWidget) {
            return super.onTouchEvent(ev)
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (!isDraggingWidget) {
                    val distance = hypot(
                        (ev.rawX - longPressDownX).toDouble(),
                        (ev.rawY - longPressDownY).toDouble(),
                    )
                    if (distance > touchSlop) {
                        isDraggingWidget = true
                        onWidgetDragStart?.invoke(ev.rawX, ev.rawY)
                    }
                } else {
                    onWidgetDragMove?.invoke(ev.rawX, ev.rawY)
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                val wasDragging = isDraggingWidget
                isDraggingWidget = false
                longPressTriggered = false
                cancelLongPressCheck()
                parent?.requestDisallowInterceptTouchEvent(false)
                if (wasDragging) {
                    onWidgetDragEnd?.invoke(ev.rawX, ev.rawY)
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                // Once onWidgetDragStart fires, Compose's root PointerEventPass.Initial consumes
                // subsequent pointer events and intentionally dispatches ACTION_CANCEL to the
                // underlying AndroidView; clear local touch flags without aborting the live drag.
                isDraggingWidget = false
                longPressTriggered = false
                cancelLongPressCheck()
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return true
    }

    override fun cancelLongPress() {
        super.cancelLongPress()
        cancelLongPressCheck()
    }

    override fun onDetachedFromWindow() {
        cancelLongPressCheck()
        isDraggingWidget = false
        longPressTriggered = false
        removeCallbacks(measureAndLayoutRunnable)
        relayoutPosted = false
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
    private val boundInfoCache = ConcurrentHashMap<Int, AppWidgetProviderInfo>()
    private val unboundIdCache: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    @Volatile
    var isListening: Boolean = false
        private set

    fun startListening() {
        if (isListening) {
            logDebug("startListening() skipped (already listening=true)")
            return
        }
        val started = runCatching {
            appWidgetHost.startListening()
            true
        }.onFailure { error ->
            logDebug("startListening() FAILED: ${error.javaClass.simpleName}: ${error.message}")
        }.getOrDefault(false)
        if (started) {
            isListening = true
            logDebug("startListening() ACTIVE (isListening=true, cachedViews=${viewCache.size})")
        }
    }

    fun stopListening() {
        if (!isListening) return
        runCatching {
            appWidgetHost.stopListening()
        }.onFailure { error ->
            logDebug("stopListening() error: ${error.javaClass.simpleName}: ${error.message}")
        }
        isListening = false
        logDebug("stopListening() completed (isListening=false)")
    }

    fun clearViewCache() {
        viewCache.values.forEach { view ->
            (view.parent as? ViewGroup)?.removeView(view)
            view.onWidgetLongPress = null
            view.onContentUpdated = null
            view.onWidgetDragStart = null
            view.onWidgetDragMove = null
            view.onWidgetDragEnd = null
            view.onWidgetDragCancel = null
        }
        viewCache.clear()
        boundInfoCache.clear()
        unboundIdCache.clear()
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

    /**
     * Returns the set of appWidgetIds currently allocated to this host in [AppWidgetService],
     * or `null` on API < 26 where [AppWidgetHost.getAppWidgetIds] is unavailable.
     */
    fun getAllocatedAppWidgetIds(): Set<Int>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return runCatching {
            appWidgetHost.appWidgetIds.toSet()
        }.getOrNull()
    }

    /**
     * Clears cached lookup state for [appWidgetId] (call right after a fresh bind or configure).
     */
    fun invalidateProviderCache(appWidgetId: Int) {
        boundInfoCache.remove(appWidgetId)
        unboundIdCache.remove(appWidgetId)
    }

    /**
     * Returns the bound [AppWidgetProviderInfo] for [appWidgetId] ONLY if [appWidgetId] is
     * genuinely allocated and bound in [AppWidgetManager]. Never fakes a binding from
     * `installedProviders` and avoids `E/AppWidgetManager: App widget provider info is null`
     * spam by checking [getAllocatedAppWidgetIds] and negative-caching unbound IDs.
     */
    fun getBoundProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return null
        boundInfoCache[appWidgetId]?.let { return it }
        if (appWidgetId in unboundIdCache) return null
        val allocated = getAllocatedAppWidgetIds()
        if (allocated != null && appWidgetId !in allocated) {
            unboundIdCache.add(appWidgetId)
            return null
        }
        val info = runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()
        if (info != null) {
            boundInfoCache[appWidgetId] = info
        } else {
            unboundIdCache.add(appWidgetId)
        }
        return info
    }

    /**
     * Looks up an installed [AppWidgetProviderInfo] by flattened component key (for picker or
     * re-bind flows only — does NOT imply any appWidgetId is currently bound to it).
     */
    fun findInstalledProvider(providerComponentKey: String): AppWidgetProviderInfo? {
        if (providerComponentKey.isBlank()) return null
        val targetComponent = ComponentName.unflattenFromString(providerComponentKey)
            ?: return null
        return getInstalledProvidersForPackage(targetComponent.packageName)
            .firstOrNull { it.provider == targetComponent }
    }

    fun getProviderInfo(
        appWidgetId: Int,
        fallbackProviderComponentKey: String = "",
    ): AppWidgetProviderInfo? {
        return getBoundProviderInfo(appWidgetId)
            ?: findInstalledProvider(fallbackProviderComponentKey)
    }

    fun allocateAppWidgetId(): Int {
        return runCatching { appWidgetHost.allocateAppWidgetId() }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
    }

    fun bindAppWidgetIdIfAllowed(
        appWidgetId: Int,
        provider: ComponentName,
        profile: UserHandle? = null,
        options: Bundle? = null,
    ): Boolean {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return false
        val bound = runCatching {
            if (profile != null) {
                appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, profile, provider, options)
            } else if (options != null) {
                appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider, options)
            } else {
                appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, provider)
            }
        }.getOrDefault(false)
        if (bound) {
            invalidateProviderCache(appWidgetId)
        }
        return bound
    }

    fun createBindIntent(
        appWidgetId: Int,
        provider: ComponentName,
        profile: UserHandle? = null,
    ): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
            if (profile != null) {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, profile)
            }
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
        invalidateProviderCache(appWidgetId)
        viewCache.remove(appWidgetId)?.let { cached ->
            (cached.parent as? ViewGroup)?.removeView(cached)
            cached.onWidgetLongPress = null
            cached.onContentUpdated = null
            cached.onWidgetDragStart = null
            cached.onWidgetDragMove = null
            cached.onWidgetDragEnd = null
            cached.onWidgetDragCancel = null
        }
        runCatching {
            appWidgetHost.deleteAppWidgetId(appWidgetId)
        }
    }

    /**
     * Creates or reuses a [RepixelAppWidgetHostView] for [appWidgetId].
     *
     * IMPORTANT: Must be invoked from `AndroidView(factory = { ... })` rather than composition
     * `remember`, so any cached view is detached from its old parent only immediately before
     * being attached to the new `AndroidViewHolder`. Always enforces MATCH_PARENT layout params
     * and avoids calling `setAppWidget()` a second time after `AppWidgetHost.createView()`.
     */
    fun createOrReuseHostView(
        context: Context,
        appWidgetId: Int,
        providerInfo: AppWidgetProviderInfo,
    ): RepixelAppWidgetHostView? {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            logDebug("createOrReuseHostView aborted: INVALID_APPWIDGET_ID")
            return null
        }
        val boundInfo = getBoundProviderInfo(appWidgetId)
        if (boundInfo == null) {
            logDebug(
                "createOrReuseHostView aborted: id=$appWidgetId is NOT bound in AppWidgetManager " +
                    "(provider=${providerInfo.provider?.flattenToShortString()})"
            )
            return null
        }
        if (!isListening) {
            logDebug("createOrReuseHostView id=$appWidgetId while isListening=false -> starting listener")
            startListening()
        }
        val cached = viewCache[appWidgetId]
        if (cached != null) {
            (cached.parent as? ViewGroup)?.removeView(cached)
            cached.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            cached.setPadding(0, 0, 0, 0)
            logDebug(
                "createOrReuseHostView REUSED id=$appWidgetId provider=${providerInfo.provider?.flattenToShortString()} " +
                    "childCount=${cached.childCount} measured=${cached.measuredWidth}x${cached.measuredHeight} " +
                    "isListening=$isListening"
            )
            return cached
        }
        val created = runCatching {
            // AppWidgetHost.createView() internally invokes onCreateView(), setAppWidget(),
            // registers the view in mViews, and inflates the initial RemoteViews.
            appWidgetHost.createView(context, appWidgetId, boundInfo) as? RepixelAppWidgetHostView
        }.onFailure { error ->
            logDebug(
                "createOrReuseHostView EXCEPTION id=$appWidgetId provider=${providerInfo.provider?.flattenToShortString()} " +
                    "error=${error.javaClass.simpleName}: ${error.message}"
            )
        }.getOrNull()

        if (created == null) {
            logDebug(
                "createOrReuseHostView RETURNED NULL id=$appWidgetId provider=${providerInfo.provider?.flattenToShortString()} " +
                    "isListening=$isListening"
            )
            return null
        }

        created.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        created.setPadding(0, 0, 0, 0)
        viewCache[appWidgetId] = created
        logDebug(
            "createOrReuseHostView CREATED id=$appWidgetId provider=${providerInfo.provider?.flattenToShortString()} " +
                "childCount=${created.childCount} measured=${created.measuredWidth}x${created.measuredHeight} " +
                "isListening=$isListening"
        )
        return created
    }

    fun updateWidgetSize(
        hostView: AppWidgetHostView,
        widthDp: Int,
        heightDp: Int,
    ) {
        if (widthDp <= 0 || heightDp <= 0) {
            logDebug("updateWidgetSize skipped non-positive dp: ${widthDp}x${heightDp} id=${hostView.appWidgetId}")
            return
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                hostView.updateAppWidgetSize(
                    Bundle.EMPTY,
                    listOf(SizeF(widthDp.toFloat(), heightDp.toFloat())),
                )
            } else {
                @Suppress("DEPRECATION")
                hostView.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
            }
            logDebug(
                "updateWidgetSize id=${hostView.appWidgetId} dp=${widthDp}x${heightDp} " +
                    "childCount=${hostView.childCount} measured=${hostView.measuredWidth}x${hostView.measuredHeight}"
            )
        }.onFailure { error ->
            logDebug("updateWidgetSize FAILED id=${hostView.appWidgetId}: ${error.javaClass.simpleName}: ${error.message}")
        }
    }

    fun updateWidgetSizeForId(
        appWidgetId: Int,
        widthDp: Int,
        heightDp: Int,
    ) {
        val hostView = viewCache[appWidgetId] ?: return
        updateWidgetSize(hostView = hostView, widthDp = widthDp, heightDp = heightDp)
    }

    private fun logDebug(message: String) {
        Log.d(LOG_TAG, message)
        AppDebugLog.log(LOG_TAG, message)
    }

    companion object {
        const val LOG_TAG: String = "RepixelWidgets"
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

        /**
         * Computes discrete grid resize bounds (`minSpanX`, `minSpanY`, `maxSpanX`, `maxSpanY`)
         * and allowed axes from [AppWidgetProviderInfo] clamped to `gridSize.columns × gridSize.rows`.
         */
        fun computeWidgetResizeBounds(
            providerInfo: AppWidgetProviderInfo?,
            currentSpanX: Int,
            currentSpanY: Int,
            gridSize: HomeGridSize,
        ): WidgetResizeBounds {
            if (providerInfo == null) {
                val safeX = currentSpanX.coerceIn(1, gridSize.columns)
                val safeY = currentSpanY.coerceIn(1, gridSize.rows)
                return WidgetResizeBounds(
                    canResizeHorizontal = false,
                    canResizeVertical = false,
                    minSpanX = safeX,
                    minSpanY = safeY,
                    maxSpanX = safeX,
                    maxSpanY = safeY,
                )
            }
            val maxResizeW = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                providerInfo.maxResizeWidth
            } else {
                0
            }
            val maxResizeH = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                providerInfo.maxResizeHeight
            } else {
                0
            }
            return computeWidgetResizeBoundsFromMetrics(
                resizeMode = providerInfo.resizeMode,
                minResizeWidthDp = providerInfo.minResizeWidth,
                minResizeHeightDp = providerInfo.minResizeHeight,
                maxResizeWidthDp = maxResizeW,
                maxResizeHeightDp = maxResizeH,
                currentSpanX = currentSpanX,
                currentSpanY = currentSpanY,
                gridSize = gridSize,
            )
        }

        fun computeWidgetResizeBoundsFromMetrics(
            resizeMode: Int,
            minResizeWidthDp: Int,
            minResizeHeightDp: Int,
            maxResizeWidthDp: Int,
            maxResizeHeightDp: Int,
            currentSpanX: Int,
            currentSpanY: Int,
            gridSize: HomeGridSize,
        ): WidgetResizeBounds {
            val safeCurrentX = currentSpanX.coerceIn(1, gridSize.columns)
            val safeCurrentY = currentSpanY.coerceIn(1, gridSize.rows)
            val canHorizontal = (resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0
            val canVertical = (resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0

            fun dpToCells(dp: Int, maxCells: Int): Int =
                ceil((dp.coerceAtLeast(1) + 30f) / 70f).toInt().coerceIn(1, maxCells)

            val minX = if (!canHorizontal) {
                safeCurrentX
            } else if (minResizeWidthDp > 0) {
                dpToCells(minResizeWidthDp, gridSize.columns)
            } else {
                1
            }
            val minY = if (!canVertical) {
                safeCurrentY
            } else if (minResizeHeightDp > 0) {
                dpToCells(minResizeHeightDp, gridSize.rows)
            } else {
                1
            }

            val maxX = if (!canHorizontal) {
                safeCurrentX
            } else if (maxResizeWidthDp > 0) {
                dpToCells(maxResizeWidthDp, gridSize.columns).coerceIn(minX, gridSize.columns)
            } else {
                gridSize.columns
            }
            val maxY = if (!canVertical) {
                safeCurrentY
            } else if (maxResizeHeightDp > 0) {
                dpToCells(maxResizeHeightDp, gridSize.rows).coerceIn(minY, gridSize.rows)
            } else {
                gridSize.rows
            }

            return WidgetResizeBounds(
                canResizeHorizontal = canHorizontal,
                canResizeVertical = canVertical,
                minSpanX = minX,
                minSpanY = minY,
                maxSpanX = maxX,
                maxSpanY = maxY,
            )
        }
    }
}
