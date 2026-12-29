package com.example.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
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
    private var lastRawX: Float = 0f
    private var lastRawY: Float = 0f
    private var longPressDownX: Float = 0f
    private var longPressDownY: Float = 0f
    private var longPressTriggered: Boolean = false
    private var isLongPressPending: Boolean = false
    private var isDraggingWidget: Boolean = false
    private var relayoutPosted: Boolean = false
    private var isSendingCancelToChildren: Boolean = false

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
        longPressDownX = lastRawX
        longPressDownY = lastRawY
        parent?.requestDisallowInterceptTouchEvent(true)
        // Cancel pressed state in any clickable RemoteViews child before opening menu/drag.
        val now = android.os.SystemClock.uptimeMillis()
        val cancelEvent = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        isSendingCancelToChildren = true
        try {
            super.dispatchTouchEvent(cancelEvent)
        } finally {
            isSendingCancelToChildren = false
            cancelEvent.recycle()
        }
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

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (isSendingCancelToChildren) {
            return super.dispatchTouchEvent(ev)
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                lastRawX = ev.rawX
                lastRawY = ev.rawY
                longPressTriggered = false
                isDraggingWidget = false
                isLongPressPending = true
                removeCallbacks(longPressRunnable)
                postDelayed(longPressRunnable, longPressTimeoutMs)
                val childHandled = super.dispatchTouchEvent(ev)
                // Keep receiving MOVE/UP/CANCEL even when RemoteViews has no clickable child,
                // without disallowing HorizontalPager interception until longPress triggers.
                return childHandled || isLongPressPending
            }

            MotionEvent.ACTION_MOVE -> {
                lastRawX = ev.rawX
                lastRawY = ev.rawY
                if (isLongPressPending) {
                    val distance = hypot((ev.rawX - downX).toDouble(), (ev.rawY - downY).toDouble())
                    if (distance > touchSlop) {
                        cancelLongPressCheck()
                    }
                }
                if (longPressTriggered || isDraggingWidget) {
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
                return super.dispatchTouchEvent(ev)
            }

            MotionEvent.ACTION_UP -> {
                val wasTriggered = longPressTriggered
                val wasDragging = isDraggingWidget
                cancelLongPressCheck()
                longPressTriggered = false
                isDraggingWidget = false
                parent?.requestDisallowInterceptTouchEvent(false)
                if (wasTriggered || wasDragging) {
                    if (wasDragging) {
                        onWidgetDragEnd?.invoke(ev.rawX, ev.rawY)
                    }
                    return true
                }
                return super.dispatchTouchEvent(ev)
            }

            MotionEvent.ACTION_CANCEL -> {
                // Once onWidgetDragStart fires, Compose's root PointerEventPass.Initial consumes
                // subsequent pointer events and intentionally dispatches ACTION_CANCEL to the
                // underlying AndroidView; clear local touch flags without aborting the live drag.
                val wasTriggered = longPressTriggered || isDraggingWidget
                cancelLongPressCheck()
                longPressTriggered = false
                isDraggingWidget = false
                parent?.requestDisallowInterceptTouchEvent(false)
                if (wasTriggered) {
                    return true
                }
                return super.dispatchTouchEvent(ev)
            }
        }
        return super.dispatchTouchEvent(ev)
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

    /**
     * Captures a snapshot bitmap of a currently laid-out [RepixelAppWidgetHostView] so the
     * floating drag overlay can glide the real widget visuals smoothly under the finger.
     *
     * Uses a hardware-accelerated [android.graphics.RenderNode] + [android.graphics.HardwareRenderer]
     * on API 29+ so Material 3 [android.graphics.drawable.RippleDrawable] (`STYLE_PATTERNED`) and
     * hardware bitmaps inside widgets never hit a software Canvas. Returns `null` if the view is
     * absent, unmeasured, empty, or capture fails.
     */
    fun captureWidgetSnapshot(appWidgetId: Int): Bitmap? {
        val hostView = viewCache[appWidgetId] ?: return null
        val w = hostView.width
        val h = hostView.height
        if (w <= 0 || h <= 0 || hostView.childCount == 0) return null
        hostView.jumpDrawablesToCurrentState()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            captureHostViewHardware(hostView, w, h)
        } else {
            runCatching {
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                hostView.draw(canvas)
                bitmap
            }.getOrNull()
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun captureHostViewHardware(hostView: View, w: Int, h: Int): Bitmap? {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return null
        var imageReader: android.media.ImageReader? = null
        var renderer: android.graphics.HardwareRenderer? = null
        var image: android.media.Image? = null
        return try {
            val renderNode = android.graphics.RenderNode("repixel_widget_snapshot").apply {
                setPosition(0, 0, w, h)
            }
            val recordingCanvas = renderNode.beginRecording(w, h)
            try {
                hostView.draw(recordingCanvas)
            } finally {
                renderNode.endRecording()
            }

            imageReader = android.media.ImageReader.newInstance(
                w,
                h,
                android.graphics.PixelFormat.RGBA_8888,
                1,
            )
            renderer = android.graphics.HardwareRenderer().apply {
                setSurface(imageReader.surface)
                setContentRoot(renderNode)
                setLightSourceAlpha(0f, 0f)
            }
            val syncResult = renderer.createRenderRequest()
                .setWaitForPresent(true)
                .syncAndDraw()
            if (syncResult != android.graphics.HardwareRenderer.SYNC_OK &&
                syncResult != android.graphics.HardwareRenderer.SYNC_REDRAW_REQUESTED
            ) {
                return null
            }

            image = imageReader.acquireLatestImage() ?: return null
            val plane = image.planes.firstOrNull() ?: return null
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            if (pixelStride <= 0 || rowStride < w * pixelStride) return null
            val rowPadding = rowStride - pixelStride * w
            val paddedWidth = w + rowPadding / pixelStride
            val paddedBitmap = Bitmap.createBitmap(paddedWidth, h, Bitmap.Config.ARGB_8888)
            paddedBitmap.copyPixelsFromBuffer(buffer)
            if (paddedWidth == w) {
                paddedBitmap
            } else {
                val cropped = Bitmap.createBitmap(paddedBitmap, 0, 0, w, h)
                paddedBitmap.recycle()
                cropped
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { image?.close() }
            runCatching { renderer?.destroy() }
            runCatching { imageReader?.close() }
        }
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

    fun getAllInstalledProviders(): List<AppWidgetProviderInfo> {
        return runCatching {
            val collected = LinkedHashMap<String, AppWidgetProviderInfo>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val userManager = appContext.getSystemService(UserManager::class.java)
                val profiles = userManager?.userProfiles?.takeIf { it.isNotEmpty() }
                    ?: listOf(Process.myUserHandle())
                for (profile in profiles) {
                    val list = runCatching {
                        appWidgetManager.getInstalledProvidersForProfile(profile).orEmpty()
                    }.getOrDefault(emptyList())
                    for (info in list) {
                        val comp = info.provider ?: continue
                        val key = "${comp.flattenToShortString()}@${info.profile?.hashCode() ?: 0}"
                        collected.putIfAbsent(key, info)
                    }
                }
            }
            if (collected.isEmpty()) {
                for (info in appWidgetManager.installedProviders.orEmpty()) {
                    val comp = info.provider ?: continue
                    val key = comp.flattenToShortString()
                    collected.putIfAbsent(key, info)
                }
            }
            collected.values.toList()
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

        private fun pxToDpInt(px: Int, density: Float): Int {
            if (px <= 0) return 0
            val safeDensity = density.takeIf { it > 0f } ?: 1f
            return kotlin.math.round(px / safeDensity).toInt().coerceAtLeast(1)
        }

        private fun minDpToCells(
            dp: Int,
            maxCells: Int,
            cellSpanDpAtCount: ((Int) -> Float)? = null,
        ): Int {
            val googleCells = ceil((dp.coerceAtLeast(1) + 30f) / 70f).toInt().coerceIn(1, maxCells)
            if (cellSpanDpAtCount == null) return googleCells
            var actualFit = maxCells
            for (k in 1..maxCells) {
                if (cellSpanDpAtCount(k) + 1f >= dp) {
                    actualFit = k
                    break
                }
            }
            return minOf(googleCells, actualFit).coerceIn(1, maxCells)
        }

        private fun maxDpToCells(
            dp: Int,
            minCells: Int,
            gridMaxCells: Int,
            cellSpanDpAtCount: ((Int) -> Float)? = null,
        ): Int {
            val googleCells = ceil((dp.coerceAtLeast(1) + 30f) / 70f).toInt().coerceIn(1, gridMaxCells)
            val resolved = if (cellSpanDpAtCount == null) {
                googleCells
            } else {
                var actualMaxFit = 1
                for (k in gridMaxCells downTo 1) {
                    if (cellSpanDpAtCount(k) <= dp + 1f) {
                        actualMaxFit = k
                        break
                    }
                }
                maxOf(googleCells, actualMaxFit)
            }
            return resolved.coerceIn(minCells, gridMaxCells)
        }

        fun computeWidgetSpan(
            providerInfo: AppWidgetProviderInfo,
            gridSize: HomeGridSize,
            density: Float = 1f,
            gridMetrics: com.example.model.HomeGridLayoutMetrics? = null,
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
                minWidthDp = pxToDpInt(providerInfo.minWidth, density),
                minHeightDp = pxToDpInt(providerInfo.minHeight, density),
                targetCellWidth = targetCellsW,
                targetCellHeight = targetCellsH,
                gridSize = gridSize,
                density = density,
                gridMetrics = gridMetrics,
            )
        }

        fun computeWidgetSpanFromMetrics(
            minWidthDp: Int,
            minHeightDp: Int,
            targetCellWidth: Int,
            targetCellHeight: Int,
            gridSize: HomeGridSize,
            density: Float = 1f,
            gridMetrics: com.example.model.HomeGridLayoutMetrics? = null,
        ): Pair<Int, Int> {
            val safeDensity = density.takeIf { it > 0f } ?: 1f
            val validMetrics = gridMetrics?.takeIf { it.isValid }
            val colSpanDp: ((Int) -> Float)? = validMetrics?.let { m ->
                { k -> ((m.cellWidthPx * k + m.columnSpacingPx * (k - 1).coerceAtLeast(0)) / safeDensity - 8f).coerceAtLeast(1f) }
            }
            val rowSpanDp: ((Int) -> Float)? = validMetrics?.let { m ->
                { k -> ((m.rowHeightPx * k) / safeDensity - 8f).coerceAtLeast(1f) }
            }
            val rawSpanX = if (targetCellWidth > 0) {
                targetCellWidth
            } else {
                minDpToCells(minWidthDp, gridSize.columns, colSpanDp)
            }
            val rawSpanY = if (targetCellHeight > 0) {
                targetCellHeight
            } else {
                minDpToCells(minHeightDp, gridSize.rows, rowSpanDp)
            }
            val clampedX = rawSpanX.coerceIn(1, gridSize.columns)
            val clampedY = rawSpanY.coerceIn(1, gridSize.rows)
            return clampedX to clampedY
        }

        /**
         * Computes discrete grid resize bounds (`minSpanX`, `minSpanY`, `maxSpanX`, `maxSpanY`)
         * and allowed axes from [AppWidgetProviderInfo] clamped to `gridSize.columns × gridSize.rows`.
         * Converts Android's pixel-based dimension fields to dp using [density] and compares
         * against actual grid cell sizes when [gridMetrics] is available.
         */
        fun computeWidgetResizeBounds(
            providerInfo: AppWidgetProviderInfo?,
            currentSpanX: Int,
            currentSpanY: Int,
            gridSize: HomeGridSize,
            density: Float = 1f,
            gridMetrics: com.example.model.HomeGridLayoutMetrics? = null,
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
            val maxResizeWPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                providerInfo.maxResizeWidth
            } else {
                0
            }
            val maxResizeHPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                providerInfo.maxResizeHeight
            } else {
                0
            }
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
            val rawMinW = pxToDpInt(providerInfo.minWidth, density)
            val rawMinH = pxToDpInt(providerInfo.minHeight, density)
            val rawMinResizeW = pxToDpInt(providerInfo.minResizeWidth, density)
            val rawMinResizeH = pxToDpInt(providerInfo.minResizeHeight, density)
            // AOSP Launcher3 rule: minimum resize dimension never exceeds default minWidth/minHeight.
            val effectiveMinResizeW = when {
                rawMinResizeW <= 0 -> 0
                rawMinW > 0 -> minOf(rawMinResizeW, rawMinW)
                else -> rawMinResizeW
            }
            val effectiveMinResizeH = when {
                rawMinResizeH <= 0 -> 0
                rawMinH > 0 -> minOf(rawMinResizeH, rawMinH)
                else -> rawMinResizeH
            }
            val rawMaxResizeW = pxToDpInt(maxResizeWPx, density)
            val rawMaxResizeH = pxToDpInt(maxResizeHPx, density)
            val effectiveMaxResizeW = if (rawMaxResizeW > 0 && effectiveMinResizeW > 0 && rawMaxResizeW < effectiveMinResizeW) {
                0
            } else {
                rawMaxResizeW
            }
            val effectiveMaxResizeH = if (rawMaxResizeH > 0 && effectiveMinResizeH > 0 && rawMaxResizeH < effectiveMinResizeH) {
                0
            } else {
                rawMaxResizeH
            }
            val bounds = computeWidgetResizeBoundsFromMetrics(
                resizeMode = providerInfo.resizeMode,
                minResizeWidthDp = effectiveMinResizeW,
                minResizeHeightDp = effectiveMinResizeH,
                maxResizeWidthDp = effectiveMaxResizeW,
                maxResizeHeightDp = effectiveMaxResizeH,
                currentSpanX = currentSpanX,
                currentSpanY = currentSpanY,
                gridSize = gridSize,
                density = density,
                gridMetrics = gridMetrics,
            )
            val cappedMinX = if (bounds.canResizeHorizontal && targetCellsW in 1..gridSize.columns) {
                minOf(bounds.minSpanX, targetCellsW)
            } else {
                bounds.minSpanX
            }
            val cappedMinY = if (bounds.canResizeVertical && targetCellsH in 1..gridSize.rows) {
                minOf(bounds.minSpanY, targetCellsH)
            } else {
                bounds.minSpanY
            }
            return bounds.copy(
                minSpanX = cappedMinX.coerceIn(1, bounds.maxSpanX),
                minSpanY = cappedMinY.coerceIn(1, bounds.maxSpanY),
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
            density: Float = 1f,
            gridMetrics: com.example.model.HomeGridLayoutMetrics? = null,
        ): WidgetResizeBounds {
            val safeCurrentX = currentSpanX.coerceIn(1, gridSize.columns)
            val safeCurrentY = currentSpanY.coerceIn(1, gridSize.rows)
            val canHorizontal = (resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0
            val canVertical = (resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0
            val safeDensity = density.takeIf { it > 0f } ?: 1f
            val validMetrics = gridMetrics?.takeIf { it.isValid }
            val colSpanDp: ((Int) -> Float)? = validMetrics?.let { m ->
                { k -> ((m.cellWidthPx * k + m.columnSpacingPx * (k - 1).coerceAtLeast(0)) / safeDensity - 8f).coerceAtLeast(1f) }
            }
            val rowSpanDp: ((Int) -> Float)? = validMetrics?.let { m ->
                { k -> ((m.rowHeightPx * k) / safeDensity - 8f).coerceAtLeast(1f) }
            }

            val minX = if (!canHorizontal) {
                safeCurrentX
            } else if (minResizeWidthDp > 0) {
                minDpToCells(minResizeWidthDp, gridSize.columns, colSpanDp)
            } else {
                1
            }
            val minY = if (!canVertical) {
                safeCurrentY
            } else if (minResizeHeightDp > 0) {
                minDpToCells(minResizeHeightDp, gridSize.rows, rowSpanDp)
            } else {
                1
            }

            val maxX = if (!canHorizontal) {
                safeCurrentX
            } else if (maxResizeWidthDp > 0) {
                maxDpToCells(maxResizeWidthDp, minX, gridSize.columns, colSpanDp)
            } else {
                gridSize.columns
            }
            val maxY = if (!canVertical) {
                safeCurrentY
            } else if (maxResizeHeightDp > 0) {
                maxDpToCells(maxResizeHeightDp, minY, gridSize.rows, rowSpanDp)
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

        /**
         * Resolves the initial `(spanX, spanY)` when adding a widget to Home.
         * Prioritizes `2×2` whenever the grid supports it and the provider's resize bounds allow
         * both `spanX = 2` and `spanY = 2`; otherwise preserves the provider's natural span.
         */
        fun computePreferredAddWidgetSpan(
            providerInfo: AppWidgetProviderInfo,
            gridSize: HomeGridSize,
            density: Float = 1f,
            gridMetrics: com.example.model.HomeGridLayoutMetrics? = null,
        ): Pair<Int, Int> {
            val (naturalX, naturalY) = computeWidgetSpan(
                providerInfo = providerInfo,
                gridSize = gridSize,
                density = density,
                gridMetrics = gridMetrics,
            )
            val bounds = computeWidgetResizeBounds(
                providerInfo = providerInfo,
                currentSpanX = naturalX,
                currentSpanY = naturalY,
                gridSize = gridSize,
                density = density,
                gridMetrics = gridMetrics,
            )
            return selectPreferredAddWidgetSpan(
                naturalSpanX = naturalX,
                naturalSpanY = naturalY,
                resizeBounds = bounds,
                gridSize = gridSize,
            )
        }

        fun selectPreferredAddWidgetSpan(
            naturalSpanX: Int,
            naturalSpanY: Int,
            resizeBounds: WidgetResizeBounds,
            gridSize: HomeGridSize,
        ): Pair<Int, Int> {
            val safeNaturalX = naturalSpanX.coerceIn(1, gridSize.columns)
            val safeNaturalY = naturalSpanY.coerceIn(1, gridSize.rows)
            val supportsTwoByTwo = gridSize.columns >= 2 &&
                gridSize.rows >= 2 &&
                2 in resizeBounds.minSpanX..resizeBounds.maxSpanX &&
                2 in resizeBounds.minSpanY..resizeBounds.maxSpanY
            return if (supportsTwoByTwo) 2 to 2 else safeNaturalX to safeNaturalY
        }
    }
}
