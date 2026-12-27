package com.example.ui.drawer

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.graphics.shapes.toPath
import com.example.model.AppInfo
import com.example.model.IconBevelStrength
import com.example.model.IconShape
import com.example.model.IconType
import com.example.model.ProcessedAppIcon
import com.example.ui.components.toRoundedPolygon
import com.example.ui.util.UnclippedAppIconLoader
import com.example.ui.util.UnclippedIconLayers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Exact-pixel pre-rasterized icon pair stored in [OptimizedDrawerIconCache]:
 * - [preMasked]: exact `sizePx x sizePx` bitmap pre-clipped to the REI resting [IconShape]
 *   with optical scale & optional bevel baked off-thread so scrolling items draw a single
 *   [ImageBitmap] without `clip()`, `shadow()`, or `RoundedPolygon`/`Morph` work.
 * - [unclipped]: exact `sizePx x sizePx` unclipped composite bitmap used only during active
 *   touch/press interactions when [androidx.graphics.shapes.Morph] + `rotationZ` animate in
 *   `graphicsLayer`.
 */
@Immutable
data class OptimizedDrawerIconEntry(
    val preMasked: ImageBitmap,
    val unclipped: ImageBitmap,
)

data class OptimizedDrawerIconKey(
    val componentKey: String,
    val sizePx: Int,
    val isThemed: Boolean,
    val isDarkTheme: Boolean,
    val shape: IconShape,
    val enhancedIcons: Boolean,
    val bevelStrength: IconBevelStrength,
    val bevelSoftGlow: Boolean,
    val monetBgArgb: Int,
    val monetFgArgb: Int,
    val fallbackContainerArgb: Int,
)

/**
 * Off-main-thread pre-rasterizer & `LruCache` for [OptimizedAppDrawer].
 *
 * Reads existing in-memory icon caches ([UnclippedAppIconLoader.getCached] / [getCachedIcon])
 * first to avoid disk I/O during composition/binding, falling back to async loading only on a
 * true cold miss, and decodes/scales every bitmap to the exact grid cell icon pixel size on
 * [Dispatchers.Default].
 */
object OptimizedDrawerIconCache {

    private const val CACHE_CAPACITY = 512
    private const val LEGACY_SOLID_BLEED_SCALE = 1.42f
    private const val LEGACY_TRANSPARENT_ICON_FRACTION = 0.68f
    private const val ADAPTIVE_LAYER_SCALE = 1.5f

    private val entryCache = object : LruCache<OptimizedDrawerIconKey, OptimizedDrawerIconEntry>(CACHE_CAPACITY) {}
    private val inFlight = ConcurrentHashMap<OptimizedDrawerIconKey, Deferred<OptimizedDrawerIconEntry?>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val rasterizeDispatcher = Dispatchers.Default.limitedParallelism(4)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val prewarmDispatcher = Dispatchers.Default.limitedParallelism(2)

    fun getCached(key: OptimizedDrawerIconKey): OptimizedDrawerIconEntry? = entryCache.get(key)

    fun clear() {
        entryCache.evictAll()
    }

    suspend fun loadOrRasterize(
        context: Context,
        app: AppInfo,
        key: OptimizedDrawerIconKey,
        loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
        getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    ): OptimizedDrawerIconEntry? {
        entryCache.get(key)?.let { return it }
        inFlight[key]?.let { return it.await() }

        val deferred = CompletableDeferred<OptimizedDrawerIconEntry?>()
        val raced = inFlight.putIfAbsent(key, deferred)
        if (raced != null) {
            return raced.await()
        }

        return try {
            val existingUnclipped = UnclippedAppIconLoader.getCached(
                componentKey = app.componentKey,
                isThemed = key.isThemed,
                isDarkTheme = key.isDarkTheme,
            )
            val existingProcessed = getCachedIcon(app)

            val resolvedUnclipped = existingUnclipped ?: runCatching {
                UnclippedAppIconLoader.load(
                    context = context,
                    app = app,
                    isThemed = key.isThemed,
                    isDarkTheme = key.isDarkTheme,
                )
            }.getOrNull()

            val resolvedProcessed = if (resolvedUnclipped == null) {
                existingProcessed ?: runCatching { loadIcon(app) }.getOrNull()
            } else {
                existingProcessed
            }

            val entry = withContext(rasterizeDispatcher) {
                entryCache.get(key)?.let { return@withContext it }

                if (resolvedUnclipped != null) {
                    rasterizeFromUnclipped(layers = resolvedUnclipped, key = key)
                } else if (resolvedProcessed != null) {
                    rasterizeFromProcessed(processed = resolvedProcessed, key = key)
                } else {
                    rasterizeFromPackageManager(context = context, app = app, key = key)
                }?.also { built ->
                    entryCache.put(key, built)
                }
            }
            deferred.complete(entry)
            entry
        } catch (t: Throwable) {
            deferred.complete(null)
            throw t
        } finally {
            inFlight.remove(key, deferred)
        }
    }

    suspend fun prewarmAll(
        context: Context,
        apps: List<AppInfo>,
        keyForApp: (AppInfo) -> OptimizedDrawerIconKey,
        loadIcon: suspend (AppInfo) -> ProcessedAppIcon?,
        getCachedIcon: (AppInfo) -> ProcessedAppIcon?,
    ) = withContext(prewarmDispatcher) {
        for (app in apps) {
            yield()
            val key = keyForApp(app)
            if (entryCache.get(key) != null) continue
            runCatching {
                loadOrRasterize(
                    context = context,
                    app = app,
                    key = key,
                    loadIcon = loadIcon,
                    getCachedIcon = getCachedIcon,
                )
            }
        }
    }

    private fun rasterizeFromPackageManager(
        context: Context,
        app: AppInfo,
        key: OptimizedDrawerIconKey,
    ): OptimizedDrawerIconEntry? {
        val pm = context.packageManager
        val drawable = runCatching {
            pm.getActivityIcon(ComponentName(app.packageName, app.activityName))
        }.getOrElse {
            runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
        } ?: return null

        val sizePx = key.sizePx.coerceAtLeast(1)
        val unclippedBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(unclippedBitmap)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            val safe = (drawable.constantState?.newDrawable()?.mutate() as? AdaptiveIconDrawable) ?: drawable
            drawScaledDrawable(safe.background, canvas, sizePx, ADAPTIVE_LAYER_SCALE * 1.12f)
            drawScaledDrawable(safe.foreground, canvas, sizePx, ADAPTIVE_LAYER_SCALE)
        } else if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(src, null, Rect(0, 0, sizePx, sizePx), paint)
        } else {
            drawScaledDrawable(drawable, canvas, sizePx, 1.0f)
        }

        val maskedBitmap = buildPreMaskedBitmap(unclippedBitmap, key)
        return OptimizedDrawerIconEntry(
            preMasked = maskedBitmap.asImageBitmap(),
            unclipped = unclippedBitmap.asImageBitmap(),
        )
    }

    private fun drawScaledDrawable(
        drawable: Drawable?,
        canvas: Canvas,
        sizePx: Int,
        scale: Float,
    ) {
        if (drawable == null) return
        val scaledSize = (sizePx * scale).roundToInt().coerceAtLeast(sizePx)
        val offset = (sizePx - scaledSize) / 2
        val fresh = drawable.constantState?.newDrawable()?.mutate() ?: drawable
        fresh.setBounds(offset, offset, offset + scaledSize, offset + scaledSize)
        fresh.draw(canvas)
    }

    private fun rasterizeFromUnclipped(
        layers: UnclippedIconLayers,
        key: OptimizedDrawerIconKey,
    ): OptimizedDrawerIconEntry {
        val sizePx = key.sizePx.coerceAtLeast(1)
        val unclippedBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(unclippedBitmap)
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val fallbackFilter = if (key.isThemed) {
            val cm = ColorMatrix().apply { setSaturation(0.20f) }
            ColorMatrixColorFilter(cm)
        } else {
            null
        }
        val overlayColorArgb = if (key.isThemed) {
            Color(key.monetBgArgb).copy(alpha = if (key.isDarkTheme) 0.20f else 0.24f).toArgb()
        } else {
            0
        }

        when (layers) {
            is UnclippedIconLayers.ThemedMonochrome -> {
                canvas.drawColor(key.monetBgArgb)
                val monochromePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(key.monetFgArgb, PorterDuff.Mode.SRC_IN)
                }
                canvas.drawBitmap(
                    layers.monochrome.asAndroidBitmap(),
                    null,
                    Rect(0, 0, sizePx, sizePx),
                    monochromePaint,
                )
            }

            is UnclippedIconLayers.Adaptive -> {
                bitmapPaint.colorFilter = fallbackFilter
                val bg = layers.background
                if (bg != null) {
                    val bgRect = scaledCenteredRect(sizePx, 1.12f)
                    canvas.drawBitmap(bg.asAndroidBitmap(), null, bgRect, bitmapPaint)
                } else {
                    val resolvedBg = if (key.isThemed) {
                        lerp(layers.fallbackBackgroundColor, Color(key.monetBgArgb), 0.55f).toArgb()
                    } else {
                        layers.fallbackBackgroundColor.toArgb()
                    }
                    canvas.drawColor(resolvedBg)
                }
                layers.foreground?.let { fg ->
                    canvas.drawBitmap(fg.asAndroidBitmap(), null, Rect(0, 0, sizePx, sizePx), bitmapPaint)
                }
                if (overlayColorArgb != 0) {
                    canvas.drawColor(overlayColorArgb)
                }
            }

            is UnclippedIconLayers.LegacySolid -> {
                bitmapPaint.colorFilter = fallbackFilter
                val bleedRect = scaledCenteredRect(sizePx, 1.10f)
                canvas.drawBitmap(layers.bitmap.asAndroidBitmap(), null, bleedRect, bitmapPaint)
                if (overlayColorArgb != 0) {
                    canvas.drawColor(overlayColorArgb)
                }
            }

            is UnclippedIconLayers.LegacyTransparent -> {
                val resolvedBg = if (key.isThemed) {
                    lerp(layers.backgroundColor, Color(key.monetBgArgb), 0.65f).toArgb()
                } else {
                    layers.backgroundColor.toArgb()
                }
                canvas.drawColor(resolvedBg)
                bitmapPaint.colorFilter = fallbackFilter
                val insetRect = scaledCenteredRect(sizePx, LEGACY_TRANSPARENT_ICON_FRACTION)
                canvas.drawBitmap(layers.bitmap.asAndroidBitmap(), null, insetRect, bitmapPaint)
            }
        }

        val maskedBitmap = buildPreMaskedBitmap(unclippedBitmap, key)
        return OptimizedDrawerIconEntry(
            preMasked = maskedBitmap.asImageBitmap(),
            unclipped = unclippedBitmap.asImageBitmap(),
        )
    }

    private fun rasterizeFromProcessed(
        processed: ProcessedAppIcon,
        key: OptimizedDrawerIconKey,
    ): OptimizedDrawerIconEntry {
        val sizePx = key.sizePx.coerceAtLeast(1)
        val unclippedBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(unclippedBitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (key.isThemed) {
            paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.20f) })
        }

        when (processed.iconType) {
            IconType.ADAPTIVE -> {
                canvas.drawBitmap(
                    processed.bitmap.asAndroidBitmap(),
                    null,
                    scaledCenteredRect(sizePx, 1.03f),
                    paint,
                )
            }

            IconType.LEGACY_SOLID -> {
                canvas.drawBitmap(
                    processed.bitmap.asAndroidBitmap(),
                    null,
                    scaledCenteredRect(sizePx, LEGACY_SOLID_BLEED_SCALE),
                    paint,
                )
            }

            IconType.LEGACY_TRANSPARENT -> {
                val baseContainer = Color(key.fallbackContainerArgb)
                val avg = processed.averageColor
                val backdrop = if (avg != null) lerp(baseContainer, avg, 0.22f) else baseContainer
                canvas.drawColor(backdrop.toArgb())
                canvas.drawBitmap(
                    processed.bitmap.asAndroidBitmap(),
                    null,
                    scaledCenteredRect(sizePx, LEGACY_TRANSPARENT_ICON_FRACTION),
                    paint,
                )
            }
        }

        val maskedBitmap = buildPreMaskedBitmap(unclippedBitmap, key)
        return OptimizedDrawerIconEntry(
            preMasked = maskedBitmap.asImageBitmap(),
            unclipped = unclippedBitmap.asImageBitmap(),
        )
    }

    private fun buildPreMaskedBitmap(
        unclippedSource: Bitmap,
        key: OptimizedDrawerIconKey,
    ): Bitmap {
        val sizePx = key.sizePx.coerceAtLeast(1)
        val maskedBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(maskedBitmap)

        val clipPath = key.shape.toRoundedPolygon().toPath()
        val matrix = Matrix().apply {
            setScale(sizePx.toFloat(), sizePx.toFloat())
        }
        clipPath.transform(matrix)

        canvas.save()
        canvas.clipPath(clipPath)

        val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(unclippedSource, null, Rect(0, 0, sizePx, sizePx), drawPaint)

        if (key.enhancedIcons) {
            drawBakedBevelOverlay(
                canvas = canvas,
                clipPath = clipPath,
                sizePx = sizePx,
                isDarkTheme = key.isDarkTheme,
                strength = key.bevelStrength,
                softGlowEnabled = key.bevelSoftGlow,
            )
        }
        canvas.restore()

        return maskedBitmap
    }

    private fun drawBakedBevelOverlay(
        canvas: Canvas,
        clipPath: Path,
        sizePx: Int,
        isDarkTheme: Boolean,
        strength: IconBevelStrength,
        softGlowEnabled: Boolean,
    ) {
        val densityScale = (sizePx / 56f).coerceAtLeast(0.75f)
        val strokeWidthPx = (strength.strokeWidthDp * densityScale).coerceAtLeast(1.25f)
        val centerX = sizePx / 2f
        val (topHighlightAlpha, bottomShadowAlpha) = if (isDarkTheme) {
            0.36f to 0.40f
        } else {
            0.42f to 0.32f
        }

        if (softGlowEnabled) {
            val sheenTopAlpha = if (isDarkTheme) 0.14f else 0.18f
            val sheenBottomAlpha = if (isDarkTheme) 0.12f else 0.08f
            val softBloomAlpha = if (isDarkTheme) 0.18f else 0.22f

            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = LinearGradient(
                    centerX,
                    0f,
                    centerX,
                    sizePx.toFloat(),
                    intArrayOf(
                        Color.White.copy(alpha = sheenTopAlpha).toArgb(),
                        Color.White.copy(alpha = sheenTopAlpha * 0.44f).toArgb(),
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                        Color.Black.copy(alpha = sheenBottomAlpha).toArgb(),
                    ),
                    floatArrayOf(0.00f, 0.18f, 0.48f, 0.72f, 1.00f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(clipPath, sheenPaint)

            val bloomWidthPx = (strokeWidthPx * 2.2f).coerceAtLeast(2.6f * densityScale)
            val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = bloomWidthPx * 2f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                shader = LinearGradient(
                    centerX,
                    0f,
                    centerX,
                    sizePx.toFloat(),
                    intArrayOf(
                        Color.White.copy(alpha = softBloomAlpha).toArgb(),
                        android.graphics.Color.TRANSPARENT,
                    ),
                    floatArrayOf(0.00f, 0.34f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(clipPath, bloomPaint)
        }

        val bevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeWidthPx * 2f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                centerX,
                0f,
                centerX,
                sizePx.toFloat(),
                intArrayOf(
                    Color.White.copy(alpha = topHighlightAlpha).toArgb(),
                    Color.White.copy(alpha = topHighlightAlpha * 0.72f).toArgb(),
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                    Color.Black.copy(alpha = bottomShadowAlpha * 0.72f).toArgb(),
                    Color.Black.copy(alpha = bottomShadowAlpha).toArgb(),
                ),
                floatArrayOf(0.00f, 0.24f, 0.47f, 0.53f, 0.76f, 1.00f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(clipPath, bevelPaint)
    }

    private fun scaledCenteredRect(sizePx: Int, scale: Float): RectF {
        val scaled = sizePx * scale
        val inset = (sizePx - scaled) / 2f
        return RectF(inset, inset, inset + scaled, inset + scaled)
    }
}
