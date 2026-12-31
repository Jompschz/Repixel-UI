package com.example.ui.util

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.example.data.IconDiskCache
import com.example.model.AppInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Memory cache key separating cached icon layer references by app, themed mode, and theme polarity,
 * while keeping [com.example.model.IconShape] clipping strictly real-time in Compose so bitmaps
 * are never duplicated per shape.
 */
data class IconLayerCacheKey(
    val componentKey: String,
    val isThemed: Boolean,
    val isDarkTheme: Boolean,
)

/**
 * Unclipped visual layers extracted from an application's launcher [Drawable] so that any
 * custom polygon, Material You theme, or animated [androidx.graphics.shapes.Morph] shape can
 * clip the icon directly without inheriting the Android system's circular adaptive mask.
 */
@Immutable
sealed interface UnclippedIconLayers {
    /**
     * Cached dominant color extracted once off the main thread for color-theory HSL bevels.
     * Null for [ThemedMonochrome], which derives its bevel directly from Monet accent tokens.
     */
    val bevelDominantColor: Color?

    /**
     * True when the icon's outer 5%–10% perimeter strip is white or near-white
     * (average relative luminance > 0.80 and average HSL saturation < 0.15).
     */
    val isWhiteBorder: Boolean

    /**
     * Saturated dominant glyph color extracted from the center logo when [isWhiteBorder] is true,
     * or null when the center logo is achromatic (white, black, or gray) or [isWhiteBorder] is false.
     */
    val bevelWhiteGlyphColor: Color?

    /**
     * Android 13+ Material You monochrome layer extracted from [AdaptiveIconDrawable.getMonochrome].
     * Tinted dynamically in Compose with Monet `ColorScheme` tokens over a solid Monet surface.
     */
    @Immutable
    data class ThemedMonochrome(
        val monochrome: ImageBitmap,
    ) : UnclippedIconLayers {
        override val bevelDominantColor: Color? get() = null
        override val isWhiteBorder: Boolean get() = false
        override val bevelWhiteGlyphColor: Color? get() = null
    }

    /**
     * Separate full-bleed background and foreground bitmaps rasterized from an [AdaptiveIconDrawable]
     * without invoking [AdaptiveIconDrawable.draw] (which applies the system circular mask).
     */
    @Immutable
    data class Adaptive(
        val background: ImageBitmap?,
        val foreground: ImageBitmap?,
        val fallbackBackgroundColor: Color,
        val dominantColor: Color = fallbackBackgroundColor,
        override val isWhiteBorder: Boolean = false,
        val whiteBorderGlyphColor: Color? = null,
    ) : UnclippedIconLayers {
        override val bevelDominantColor: Color get() = dominantColor
        override val bevelWhiteGlyphColor: Color? get() = whiteBorderGlyphColor
    }

    /**
     * Legacy opaque square icon that fills its entire bounds edge-to-edge.
     */
    @Immutable
    data class LegacySolid(
        val bitmap: ImageBitmap,
        val dominantColor: Color,
        override val isWhiteBorder: Boolean = false,
        val whiteBorderGlyphColor: Color? = null,
    ) : UnclippedIconLayers {
        override val bevelDominantColor: Color get() = dominantColor
        override val bevelWhiteGlyphColor: Color? get() = whiteBorderGlyphColor
    }

    /**
     * Legacy non-adaptive transparent/freeform icon paired with a solid dominant background color
     * so custom icon shapes fill cleanly with no circular cut-off or gray halo.
     */
    @Immutable
    data class LegacyTransparent(
        val bitmap: ImageBitmap,
        val backgroundColor: Color,
        val dominantColor: Color = backgroundColor,
        override val isWhiteBorder: Boolean = false,
        val whiteBorderGlyphColor: Color? = null,
    ) : UnclippedIconLayers {
        override val bevelDominantColor: Color get() = dominantColor
        override val bevelWhiteGlyphColor: Color? get() = whiteBorderGlyphColor
    }
}

/**
 * UI-layer helper that extracts and caches unclipped [UnclippedIconLayers] from the system
 * [android.content.pm.PackageManager] without touching data-layer repositories.
 */
object UnclippedAppIconLoader {

    private const val LAYER_RENDER_SIZE_PX = 192
    private const val ADAPTIVE_LAYER_SCALE = 1.5f // 108dp full adaptive layer / 72dp visible viewport
    private const val ADAPTIVE_BG_BLEED_SCALE = 1.12f // Extra full-bleed margin so corners never show gaps
    private const val CORNER_ALPHA_THRESHOLD = 200
    private const val WHITE_BORDER_STRIP_FRACTION = 0.08f // 8% outer perimeter strip (within 5%–10% spec)
    private const val WHITE_BORDER_LUMINANCE_THRESHOLD = 0.80
    private const val WHITE_BORDER_SATURATION_THRESHOLD = 0.15f
    private const val GLYPH_SATURATION_THRESHOLD = 0.18f

    internal data class WhiteBorderBevelAnalysis(
        val isWhiteBorder: Boolean,
        val glyphColor: Color?,
    )

    private val layerCache = object : LruCache<IconLayerCacheKey, UnclippedIconLayers>(512) {}

    private val inFlightLoads = ConcurrentHashMap<IconLayerCacheKey, Deferred<UnclippedIconLayers?>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(4)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val preloadDispatcher = Dispatchers.IO.limitedParallelism(2)

    fun getCached(
        componentKey: String,
        isThemed: Boolean = false,
        isDarkTheme: Boolean = false,
    ): UnclippedIconLayers? = layerCache.get(
        IconLayerCacheKey(
            componentKey = componentKey,
            isThemed = isThemed,
            isDarkTheme = isDarkTheme,
        )
    )

    fun evict(componentKey: String) {
        val snapshotKeys = layerCache.snapshot().keys
        for (key in snapshotKeys) {
            if (key.componentKey == componentKey) {
                layerCache.remove(key)
            }
        }
    }

    fun evictPackage(packageName: String?, context: Context? = null) {
        if (packageName.isNullOrBlank()) return
        val prefix = "$packageName/"
        val snapshotKeys = layerCache.snapshot().keys
        for (key in snapshotKeys) {
            if (key.componentKey.startsWith(prefix)) {
                layerCache.remove(key)
            }
        }
        if (context != null) {
            IconDiskCache.evictPackage(context, packageName)
        }
    }

    fun clearCache() {
        layerCache.evictAll()
    }

    suspend fun load(
        context: Context,
        app: AppInfo,
        isThemed: Boolean = false,
        isDarkTheme: Boolean = false,
    ): UnclippedIconLayers? {
        val cacheKey = IconLayerCacheKey(
            componentKey = app.componentKey,
            isThemed = isThemed,
            isDarkTheme = isDarkTheme,
        )
        // 1. Fast path: in-memory LRU cache
        layerCache.get(cacheKey)?.let { return it }
        inFlightLoads[cacheKey]?.let { return it.await() }

        val deferred = CompletableDeferred<UnclippedIconLayers?>()
        val raced = inFlightLoads.putIfAbsent(cacheKey, deferred)
        if (raced != null) {
            return raced.await()
        }

        return try {
            val result = withContext(decodeDispatcher) {
                layerCache.get(cacheKey)?.let { return@withContext it }

                // 2. Persistent disk cache under context.cacheDir (validated by app version)
                val fromDisk = IconDiskCache.readUnclippedLayers(
                    context = context,
                    app = app,
                    isThemed = isThemed,
                )?.toUnclippedIconLayers()
                if (fromDisk != null) {
                    layerCache.put(cacheKey, fromDisk)
                    return@withContext fromDisk
                }

                // 3. Cold miss: read PackageManager, rasterize layers, extract dominant color, persist to disk
                val pm = context.packageManager
                val rawDrawable = runCatching {
                    pm.getActivityIcon(ComponentName(app.packageName, app.activityName))
                }.getOrElse {
                    runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
                } ?: return@withContext null

                val extracted = extractUnclippedLayersWithRecord(
                    drawable = rawDrawable,
                    isThemed = isThemed,
                )
                IconDiskCache.writeUnclippedLayers(
                    context = context,
                    app = app,
                    isThemed = isThemed,
                    record = extracted.diskRecord,
                )
                layerCache.put(cacheKey, extracted.layers)
                extracted.layers
            }
            deferred.complete(result)
            result
        } catch (t: Throwable) {
            deferred.complete(null)
            throw t
        } finally {
            inFlightLoads.remove(cacheKey, deferred)
        }
    }

    suspend fun preload(
        context: Context,
        apps: List<AppInfo>,
        isThemed: Boolean = false,
        isDarkTheme: Boolean = false,
    ) = withContext(preloadDispatcher) {
        for (app in apps) {
            yield()
            val cacheKey = IconLayerCacheKey(
                componentKey = app.componentKey,
                isThemed = isThemed,
                isDarkTheme = isDarkTheme,
            )
            if (layerCache.get(cacheKey) != null) continue
            runCatching {
                load(
                    context = context,
                    app = app,
                    isThemed = isThemed,
                    isDarkTheme = isDarkTheme,
                )
            }
        }
    }

    private data class ExtractedLayersResult(
        val layers: UnclippedIconLayers,
        val diskRecord: IconDiskCache.UnclippedLayersRecord,
    )

    private fun IconDiskCache.UnclippedLayersRecord.toUnclippedIconLayers(): UnclippedIconLayers? {
        val glyphColor = whiteGlyphColorArgb?.let { Color(it) }
        return when (kind) {
            IconDiskCache.UnclippedKind.THEMED_MONOCHROME -> {
                val bmp = primaryBitmap ?: return null
                UnclippedIconLayers.ThemedMonochrome(monochrome = bmp.asImageBitmap())
            }
            IconDiskCache.UnclippedKind.ADAPTIVE -> {
                UnclippedIconLayers.Adaptive(
                    background = primaryBitmap?.asImageBitmap(),
                    foreground = secondaryBitmap?.asImageBitmap(),
                    fallbackBackgroundColor = Color(colorArgb),
                    dominantColor = Color(bevelColorArgb),
                    isWhiteBorder = isWhiteBorder,
                    whiteBorderGlyphColor = glyphColor,
                )
            }
            IconDiskCache.UnclippedKind.LEGACY_SOLID -> {
                val bmp = primaryBitmap ?: return null
                UnclippedIconLayers.LegacySolid(
                    bitmap = bmp.asImageBitmap(),
                    dominantColor = Color(colorArgb),
                    isWhiteBorder = isWhiteBorder,
                    whiteBorderGlyphColor = glyphColor,
                )
            }
            IconDiskCache.UnclippedKind.LEGACY_TRANSPARENT -> {
                val bmp = primaryBitmap ?: return null
                UnclippedIconLayers.LegacyTransparent(
                    bitmap = bmp.asImageBitmap(),
                    backgroundColor = Color(colorArgb),
                    dominantColor = Color(bevelColorArgb),
                    isWhiteBorder = isWhiteBorder,
                    whiteBorderGlyphColor = glyphColor,
                )
            }
        }
    }

    internal fun extractUnclippedLayers(
        drawable: Drawable,
        sizePx: Int = LAYER_RENDER_SIZE_PX,
        isThemed: Boolean = false,
    ): UnclippedIconLayers = extractUnclippedLayersWithRecord(
        drawable = drawable,
        sizePx = sizePx,
        isThemed = isThemed,
    ).layers

    private fun extractUnclippedLayersWithRecord(
        drawable: Drawable,
        sizePx: Int = LAYER_RENDER_SIZE_PX,
        isThemed: Boolean = false,
    ): ExtractedLayersResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            val safeDrawable = (drawable.constantState?.newDrawable()?.mutate() as? AdaptiveIconDrawable)
                ?: drawable

            if (isThemed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val monochromeDrawable = safeDrawable.monochrome
                if (monochromeDrawable != null) {
                    val monochromeBitmap = renderAdaptiveLayer(
                        layer = monochromeDrawable,
                        sizePx = sizePx,
                        extraScale = 1.0f,
                    )
                    return ExtractedLayersResult(
                        layers = UnclippedIconLayers.ThemedMonochrome(
                            monochrome = monochromeBitmap.asImageBitmap(),
                        ),
                        diskRecord = IconDiskCache.UnclippedLayersRecord(
                            kind = IconDiskCache.UnclippedKind.THEMED_MONOCHROME,
                            primaryBitmap = monochromeBitmap,
                            secondaryBitmap = null,
                            colorArgb = 0,
                        ),
                    )
                }
            }

            val bgDrawable = safeDrawable.background
            val fgDrawable = safeDrawable.foreground

            val bgBitmap = bgDrawable?.let {
                renderAdaptiveLayer(
                    layer = it,
                    sizePx = sizePx,
                    extraScale = ADAPTIVE_BG_BLEED_SCALE,
                )
            }
            val fgBitmap = fgDrawable?.let {
                renderAdaptiveLayer(
                    layer = it,
                    sizePx = sizePx,
                    extraScale = 1.0f,
                )
            }
            val bgDominant = bgBitmap?.let { extractDominantColor(it) }
            val fgDominant = fgBitmap?.let { extractDominantColor(it) }
            val fallbackBg = bgDominant
                ?: fgDominant?.let { fgDom -> fgBitmap?.let { deriveHarmoniousBackdrop(fgDom, it) } }
                ?: Color.White
            val bevelDominant = resolveAdaptiveBevelDominantColor(
                bgDominant = bgDominant,
                fgDominant = fgDominant,
                fallbackBg = fallbackBg,
            )
            val whiteBorderAnalysis = analyzeAdaptiveWhiteBorder(
                bgBitmap = bgBitmap,
                fgBitmap = fgBitmap,
                fallbackBg = fallbackBg,
            )

            return ExtractedLayersResult(
                layers = UnclippedIconLayers.Adaptive(
                    background = bgBitmap?.asImageBitmap(),
                    foreground = fgBitmap?.asImageBitmap(),
                    fallbackBackgroundColor = fallbackBg,
                    dominantColor = bevelDominant,
                    isWhiteBorder = whiteBorderAnalysis.isWhiteBorder,
                    whiteBorderGlyphColor = whiteBorderAnalysis.glyphColor,
                ),
                diskRecord = IconDiskCache.UnclippedLayersRecord(
                    kind = IconDiskCache.UnclippedKind.ADAPTIVE,
                    primaryBitmap = bgBitmap,
                    secondaryBitmap = fgBitmap,
                    colorArgb = fallbackBg.toArgb(),
                    bevelColorArgb = bevelDominant.toArgb(),
                    isWhiteBorder = whiteBorderAnalysis.isWhiteBorder,
                    whiteGlyphColorArgb = whiteBorderAnalysis.glyphColor?.toArgb(),
                ),
            )
        }

        val rawBitmap = renderLegacyBitmap(drawable, sizePx)
        val dominantColor = extractDominantColor(rawBitmap)
        return if (hasOpaqueCorners(rawBitmap)) {
            val whiteBorderAnalysis = analyzeBitmapWhiteBorder(rawBitmap)
            ExtractedLayersResult(
                layers = UnclippedIconLayers.LegacySolid(
                    bitmap = rawBitmap.asImageBitmap(),
                    dominantColor = dominantColor,
                    isWhiteBorder = whiteBorderAnalysis.isWhiteBorder,
                    whiteBorderGlyphColor = whiteBorderAnalysis.glyphColor,
                ),
                diskRecord = IconDiskCache.UnclippedLayersRecord(
                    kind = IconDiskCache.UnclippedKind.LEGACY_SOLID,
                    primaryBitmap = rawBitmap,
                    secondaryBitmap = null,
                    colorArgb = dominantColor.toArgb(),
                    bevelColorArgb = dominantColor.toArgb(),
                    isWhiteBorder = whiteBorderAnalysis.isWhiteBorder,
                    whiteGlyphColorArgb = whiteBorderAnalysis.glyphColor?.toArgb(),
                ),
            )
        } else {
            val backdropColor = deriveHarmoniousBackdrop(dominantColor, rawBitmap)
            val whiteBorderAnalysis = analyzeLegacyTransparentWhiteBorder(
                backdropColor = backdropColor,
                glyphBitmap = rawBitmap,
            )
            ExtractedLayersResult(
                layers = UnclippedIconLayers.LegacyTransparent(
                    bitmap = rawBitmap.asImageBitmap(),
                    backgroundColor = backdropColor,
                    dominantColor = dominantColor,
                    isWhiteBorder = whiteBorderAnalysis.isWhiteBorder,
                    whiteBorderGlyphColor = whiteBorderAnalysis.glyphColor,
                ),
                diskRecord = IconDiskCache.UnclippedLayersRecord(
                    kind = IconDiskCache.UnclippedKind.LEGACY_TRANSPARENT,
                    primaryBitmap = rawBitmap,
                    secondaryBitmap = null,
                    colorArgb = backdropColor.toArgb(),
                    bevelColorArgb = dominantColor.toArgb(),
                    isWhiteBorder = whiteBorderAnalysis.isWhiteBorder,
                    whiteGlyphColorArgb = whiteBorderAnalysis.glyphColor?.toArgb(),
                ),
            )
        }
    }

    private fun resolveAdaptiveBevelDominantColor(
        bgDominant: Color?,
        fgDominant: Color?,
        fallbackBg: Color,
    ): Color {
        // The bevel sits on the outer perimeter of the icon, so the adaptive background layer's
        // dominant color directly determines edge contrast (allowing white/very-light backgrounds
        // to trigger the cool slate-blue bevel consistently across Home, Drawer, and Preview).
        return bgDominant ?: fgDominant ?: fallbackBg
    }

    private fun renderAdaptiveLayer(
        layer: Drawable,
        sizePx: Int,
        extraScale: Float,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val totalScale = ADAPTIVE_LAYER_SCALE * extraScale
        val scaledSize = (sizePx * totalScale).roundToInt().coerceAtLeast(sizePx)
        val offset = (sizePx - scaledSize) / 2
        val freshLayer = layer.constantState?.newDrawable()?.mutate() ?: layer
        freshLayer.setBounds(offset, offset, offset + scaledSize, offset + scaledSize)
        freshLayer.draw(canvas)
        return bitmap
    }

    private fun renderLegacyBitmap(
        drawable: Drawable,
        sizePx: Int,
    ): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            val argb = if (bmp.config == Bitmap.Config.ARGB_8888) {
                bmp
            } else {
                bmp.copy(Bitmap.Config.ARGB_8888, false) ?: bmp
            }
            if (argb.width <= sizePx && argb.height <= sizePx) {
                return argb
            }
            return Bitmap.createScaledBitmap(argb, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fresh = drawable.constantState?.newDrawable()?.mutate() ?: drawable
        fresh.setBounds(0, 0, sizePx, sizePx)
        fresh.draw(canvas)
        return bitmap
    }

    private fun hasOpaqueCorners(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 4 || h <= 4) return false

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val inset1X = (w * 0.08f).roundToInt().coerceIn(1, (w / 4).coerceAtLeast(1))
        val inset2X = (w * 0.14f).roundToInt().coerceIn(inset1X, (w / 3).coerceAtLeast(inset1X))
        val inset1Y = (h * 0.08f).roundToInt().coerceIn(1, (h / 4).coerceAtLeast(1))
        val inset2Y = (h * 0.14f).roundToInt().coerceIn(inset1Y, (h / 3).coerceAtLeast(inset1Y))

        fun alphaAt(x: Int, y: Int): Int = (pixels[y * w + x] ushr 24) and 0xFF
        fun cornerOpaque(x1: Int, x2: Int, y1: Int, y2: Int): Boolean {
            var count = 0
            if (alphaAt(x1, y1) > CORNER_ALPHA_THRESHOLD) count++
            if (alphaAt(x2, y2) > CORNER_ALPHA_THRESHOLD) count++
            if (alphaAt(x1, y2) > CORNER_ALPHA_THRESHOLD) count++
            if (alphaAt(x2, y1) > CORNER_ALPHA_THRESHOLD) count++
            return count >= 3
        }

        return cornerOpaque(inset1X, inset2X, inset1Y, inset2Y) &&
            cornerOpaque(w - 1 - inset1X, w - 1 - inset2X, inset1Y, inset2Y) &&
            cornerOpaque(inset1X, inset2X, h - 1 - inset1Y, h - 1 - inset2Y) &&
            cornerOpaque(w - 1 - inset1X, w - 1 - inset2X, h - 1 - inset1Y, h - 1 - inset2Y)
    }

    /**
     * Extracts the dominant opaque color from [bitmap] using quantized RGB histogram buckets,
     * giving slight preference to vibrant brand hues over near-gray anti-aliased edge pixels.
     */
    internal fun extractDominantColor(bitmap: Bitmap): Color {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return Color(0xFF4F5D75)

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val stepX = (w / 28).coerceAtLeast(1)
        val stepY = (h / 28).coerceAtLeast(1)

        // Quantized 4-bit-per-channel buckets (16x16x16 = 4096 max keys)
        val bucketWeight = HashMap<Int, Double>(64)
        val bucketSumR = HashMap<Int, Long>(64)
        val bucketSumG = HashMap<Int, Long>(64)
        val bucketSumB = HashMap<Int, Long>(64)
        val bucketCount = HashMap<Int, Long>(64)

        var y = 0
        while (y < h) {
            val rowOffset = y * w
            var x = 0
            while (x < w) {
                val pixel = pixels[rowOffset + x]
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha >= 140) {
                    val r = (pixel ushr 16) and 0xFF
                    val g = (pixel ushr 8) and 0xFF
                    val b = pixel and 0xFF
                    val key = ((r ushr 4) shl 8) or ((g ushr 4) shl 4) or (b ushr 4)

                    val maxC = max(r, max(g, b))
                    val minC = min(r, min(g, b))
                    val saturation = if (maxC == 0) 0.0 else (maxC - minC).toDouble() / maxC.toDouble()
                    val weight = 1.0 + saturation * 1.4

                    bucketWeight[key] = (bucketWeight[key] ?: 0.0) + weight
                    bucketSumR[key] = (bucketSumR[key] ?: 0L) + r
                    bucketSumG[key] = (bucketSumG[key] ?: 0L) + g
                    bucketSumB[key] = (bucketSumB[key] ?: 0L) + b
                    bucketCount[key] = (bucketCount[key] ?: 0L) + 1L
                }
                x += stepX
            }
            y += stepY
        }

        val winningKey = bucketWeight.maxByOrNull { it.value }?.key ?: return Color(0xFF4F5D75)
        val count = (bucketCount[winningKey] ?: 1L).coerceAtLeast(1L)
        return Color(
            red = ((bucketSumR[winningKey] ?: 0L) / count).toInt().coerceIn(0, 255),
            green = ((bucketSumG[winningKey] ?: 0L) / count).toInt().coerceIn(0, 255),
            blue = ((bucketSumB[winningKey] ?: 0L) / count).toInt().coerceIn(0, 255),
        )
    }

    /**
     * Analyzes an adaptive icon's outer 8% perimeter strip across its visual composite
     * (foreground over background/fallback) to determine whether the border is white/near-white
     * (average relative luminance > 0.80 and average HSL saturation < 0.15). When white, extracts
     * the dominant saturated brand hue from the center glyph ([fgBitmap]), returning `null` if
     * the glyph itself is white, black, or gray.
     */
    internal fun analyzeAdaptiveWhiteBorder(
        bgBitmap: Bitmap?,
        fgBitmap: Bitmap?,
        fallbackBg: Color,
    ): WhiteBorderBevelAnalysis {
        val isWhite = isAdaptiveOuterPerimeterWhite(
            bgBitmap = bgBitmap,
            fgBitmap = fgBitmap,
            fallbackBg = fallbackBg,
        )
        if (!isWhite) {
            return WhiteBorderBevelAnalysis(isWhiteBorder = false, glyphColor = null)
        }
        val glyphColor = fgBitmap?.let { extractCenterVibrantGlyphColor(it, insetFraction = 0.08f) }
            ?: bgBitmap?.let { extractCenterVibrantGlyphColor(it, insetFraction = 0.16f) }
        return WhiteBorderBevelAnalysis(
            isWhiteBorder = true,
            glyphColor = glyphColor,
        )
    }

    /**
     * Analyzes a single composite or legacy solid [bitmap] by sampling its outer 8% perimeter
     * strip (within the 5%–10% perimeter band). When white/near-white, extracts the dominant
     * saturated color from the center region while ignoring white/black/gray pixels.
     */
    internal fun analyzeBitmapWhiteBorder(
        bitmap: Bitmap,
        glyphSourceBitmap: Bitmap? = null,
    ): WhiteBorderBevelAnalysis {
        if (!isOuterPerimeterWhite(bitmap)) {
            return WhiteBorderBevelAnalysis(isWhiteBorder = false, glyphColor = null)
        }
        val glyphColor = if (glyphSourceBitmap != null) {
            extractCenterVibrantGlyphColor(glyphSourceBitmap, insetFraction = 0.08f)
        } else {
            extractCenterVibrantGlyphColor(bitmap, insetFraction = 0.14f)
        }
        return WhiteBorderBevelAnalysis(
            isWhiteBorder = true,
            glyphColor = glyphColor,
        )
    }

    /**
     * Analyzes a legacy transparent icon whose outer clipped edge is formed by [backdropColor].
     */
    internal fun analyzeLegacyTransparentWhiteBorder(
        backdropColor: Color,
        glyphBitmap: Bitmap,
    ): WhiteBorderBevelAnalysis {
        if (!isSolidColorWhiteBorder(backdropColor)) {
            return WhiteBorderBevelAnalysis(isWhiteBorder = false, glyphColor = null)
        }
        val glyphColor = extractCenterVibrantGlyphColor(glyphBitmap, insetFraction = 0.06f)
        return WhiteBorderBevelAnalysis(
            isWhiteBorder = true,
            glyphColor = glyphColor,
        )
    }

    private fun isSolidColorWhiteBorder(color: Color): Boolean {
        val argb = color.toArgb()
        val lum = ColorUtils.calculateLuminance(argb)
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        return lum > WHITE_BORDER_LUMINANCE_THRESHOLD && hsl[1] < WHITE_BORDER_SATURATION_THRESHOLD
    }

    private fun isAdaptiveOuterPerimeterWhite(
        bgBitmap: Bitmap?,
        fgBitmap: Bitmap?,
        fallbackBg: Color,
    ): Boolean {
        val ref = bgBitmap ?: fgBitmap ?: return isSolidColorWhiteBorder(fallbackBg)
        val w = ref.width
        val h = ref.height
        if (w <= 0 || h <= 0) return isSolidColorWhiteBorder(fallbackBg)

        val bgPixels = bgBitmap?.takeIf { it.width == w && it.height == h }?.let { bmp ->
            IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        }
        val fgPixels = fgBitmap?.takeIf { it.width == w && it.height == h }?.let { bmp ->
            IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        }
        val fallbackArgb = fallbackBg.toArgb()

        val stripX = (w * WHITE_BORDER_STRIP_FRACTION).roundToInt().coerceIn(2, (w / 4).coerceAtLeast(2))
        val stripY = (h * WHITE_BORDER_STRIP_FRACTION).roundToInt().coerceIn(2, (h / 4).coerceAtLeast(2))
        val stepX = (w / 32).coerceAtLeast(1)
        val stepY = (h / 32).coerceAtLeast(1)
        val hsl = FloatArray(3)

        var sumLuminance = 0.0
        var sumSaturation = 0.0
        var sampleCount = 0

        var y = 0
        while (y < h) {
            val inVerticalEdge = y < stripY || y >= h - stripY
            val rowOffset = y * w
            var x = 0
            while (x < w) {
                val inHorizontalEdge = x < stripX || x >= w - stripX
                if (inVerticalEdge || inHorizontalEdge) {
                    val idx = rowOffset + x
                    val fgPixel = fgPixels?.get(idx) ?: 0
                    val fgAlpha = (fgPixel ushr 24) and 0xFF
                    val bgPixel = bgPixels?.get(idx) ?: fallbackArgb
                    val bgAlpha = (bgPixel ushr 24) and 0xFF
                    val effectivePixel = when {
                        fgAlpha >= 200 -> fgPixel
                        fgAlpha >= 32 && bgAlpha >= 140 -> ColorUtils.compositeColors(fgPixel, bgPixel)
                        bgAlpha >= 140 -> bgPixel
                        else -> fallbackArgb
                    }
                    sumLuminance += ColorUtils.calculateLuminance(effectivePixel)
                    ColorUtils.colorToHSL(effectivePixel, hsl)
                    sumSaturation += hsl[1]
                    sampleCount++
                }
                x += stepX
            }
            y += stepY
        }

        if (sampleCount == 0) return isSolidColorWhiteBorder(fallbackBg)
        val avgLuminance = sumLuminance / sampleCount
        val avgSaturation = sumSaturation / sampleCount
        return avgLuminance > WHITE_BORDER_LUMINANCE_THRESHOLD &&
            avgSaturation < WHITE_BORDER_SATURATION_THRESHOLD
    }

    /**
     * Samples the outer ~8% perimeter strip of [bitmap] (within its opaque bounds when transparent
     * padding is present) and returns true iff average relative luminance > 0.80 and average HSL
     * saturation < 0.15.
     */
    internal fun isOuterPerimeterWhite(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return false

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val stripX = (w * WHITE_BORDER_STRIP_FRACTION).roundToInt().coerceIn(2, (w / 4).coerceAtLeast(2))
        val stripY = (h * WHITE_BORDER_STRIP_FRACTION).roundToInt().coerceIn(2, (h / 4).coerceAtLeast(2))
        val stepX = (w / 32).coerceAtLeast(1)
        val stepY = (h / 32).coerceAtLeast(1)
        val hsl = FloatArray(3)

        fun evaluatePerimeterInBounds(
            left: Int,
            top: Int,
            right: Int,
            bottom: Int,
            bandX: Int,
            bandY: Int,
        ): Pair<Int, Boolean> {
            var sumLum = 0.0
            var sumSat = 0.0
            var count = 0
            var y = top
            while (y < bottom) {
                val inVEdge = y < top + bandY || y >= bottom - bandY
                val rowOffset = y * w
                var x = left
                while (x < right) {
                    val inHEdge = x < left + bandX || x >= right - bandX
                    if (inVEdge || inHEdge) {
                        val pixel = pixels[rowOffset + x]
                        val alpha = (pixel ushr 24) and 0xFF
                        if (alpha >= 140) {
                            sumLum += ColorUtils.calculateLuminance(pixel)
                            ColorUtils.colorToHSL(pixel, hsl)
                            sumSat += hsl[1]
                            count++
                        }
                    }
                    x += stepX
                }
                y += stepY
            }
            if (count == 0) return 0 to false
            val isWhite = (sumLum / count) > WHITE_BORDER_LUMINANCE_THRESHOLD &&
                (sumSat / count) < WHITE_BORDER_SATURATION_THRESHOLD
            return count to isWhite
        }

        val (outerCount, outerWhite) = evaluatePerimeterInBounds(
            left = 0,
            top = 0,
            right = w,
            bottom = h,
            bandX = stripX,
            bandY = stripY,
        )
        if (outerCount >= 8) return outerWhite

        // Fallback for icons with transparent outer padding: measure the 8% ring inside opaque bounds
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var y = 0
        while (y < h) {
            val rowOffset = y * w
            var x = 0
            while (x < w) {
                if (((pixels[rowOffset + x] ushr 24) and 0xFF) >= 140) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += stepX
            }
            y += stepY
        }
        if (maxX <= minX || maxY <= minY) return false
        val bw = maxX - minX + 1
        val bh = maxY - minY + 1
        val innerBandX = (bw * WHITE_BORDER_STRIP_FRACTION).roundToInt().coerceIn(2, (bw / 4).coerceAtLeast(2))
        val innerBandY = (bh * WHITE_BORDER_STRIP_FRACTION).roundToInt().coerceIn(2, (bh / 4).coerceAtLeast(2))
        val (_, innerWhite) = evaluatePerimeterInBounds(
            left = minX,
            top = minY,
            right = maxX + 1,
            bottom = maxY + 1,
            bandX = innerBandX,
            bandY = innerBandY,
        )
        return innerWhite
    }

    /**
     * Extracts the dominant saturated brand hue from the center glyph/logo of [bitmap], ignoring
     * white, near-white, black, and neutral gray pixels. Returns `null` when the logo is achromatic
     * so callers can apply the subtle neutral gray bevel fallback.
     */
    internal fun extractCenterVibrantGlyphColor(
        bitmap: Bitmap,
        insetFraction: Float = 0.14f,
    ): Color? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val insetX = (w * insetFraction).roundToInt().coerceIn(0, (w / 4).coerceAtLeast(0))
        val insetY = (h * insetFraction).roundToInt().coerceIn(0, (h / 4).coerceAtLeast(0))
        val left = insetX
        val right = (w - insetX).coerceAtLeast(left + 1)
        val top = insetY
        val bottom = (h - insetY).coerceAtLeast(top + 1)

        val stepX = ((right - left) / 28).coerceAtLeast(1)
        val stepY = ((bottom - top) / 28).coerceAtLeast(1)
        val hsl = FloatArray(3)

        val bucketWeight = HashMap<Int, Double>(64)
        val bucketSumR = HashMap<Int, Long>(64)
        val bucketSumG = HashMap<Int, Long>(64)
        val bucketSumB = HashMap<Int, Long>(64)
        val bucketCount = HashMap<Int, Long>(64)

        var opaqueSamples = 0
        var chromaticSamples = 0

        var y = top
        while (y < bottom) {
            val rowOffset = y * w
            var x = left
            while (x < right) {
                val pixel = pixels[rowOffset + x]
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha >= 140) {
                    opaqueSamples++
                    ColorUtils.colorToHSL(pixel, hsl)
                    val sat = hsl[1]
                    val light = hsl[2]
                    val lum = ColorUtils.calculateLuminance(pixel)
                    val isWhiteOrNearWhite = lum > WHITE_BORDER_LUMINANCE_THRESHOLD &&
                        sat < WHITE_BORDER_SATURATION_THRESHOLD
                    val isChromatic = !isWhiteOrNearWhite &&
                        sat >= GLYPH_SATURATION_THRESHOLD &&
                        light in 0.08f..0.92f
                    if (isChromatic) {
                        chromaticSamples++
                        val r = (pixel ushr 16) and 0xFF
                        val g = (pixel ushr 8) and 0xFF
                        val b = pixel and 0xFF
                        val key = ((r ushr 4) shl 8) or ((g ushr 4) shl 4) or (b ushr 4)
                        val midLightnessBoost = if (light in 0.20f..0.75f) 1.35 else 0.85
                        val weight = (1.0 + sat.toDouble() * 2.2) * midLightnessBoost

                        bucketWeight[key] = (bucketWeight[key] ?: 0.0) + weight
                        bucketSumR[key] = (bucketSumR[key] ?: 0L) + r
                        bucketSumG[key] = (bucketSumG[key] ?: 0L) + g
                        bucketSumB[key] = (bucketSumB[key] ?: 0L) + b
                        bucketCount[key] = (bucketCount[key] ?: 0L) + 1L
                    }
                }
                x += stepX
            }
            y += stepY
        }

        val minChromaticThreshold = max(3, (opaqueSamples * 0.015f).roundToInt())
        if (chromaticSamples < minChromaticThreshold) return null

        val winningKey = bucketWeight.maxByOrNull { it.value }?.key ?: return null
        val count = (bucketCount[winningKey] ?: 1L).coerceAtLeast(1L)
        return Color(
            red = ((bucketSumR[winningKey] ?: 0L) / count).toInt().coerceIn(0, 255),
            green = ((bucketSumG[winningKey] ?: 0L) / count).toInt().coerceIn(0, 255),
            blue = ((bucketSumB[winningKey] ?: 0L) / count).toInt().coerceIn(0, 255),
        )
    }

    /**
     * Produces a 100% solid backdrop color based on [dominantColor] while ensuring monochrome
     * transparent glyphs remain visibly contrasted rather than blending invisibly into their fill.
     */
    internal fun deriveHarmoniousBackdrop(
        dominantColor: Color,
        bitmap: Bitmap,
    ): Color {
        val isMonochromeGlyph = isMostlyUniformColor(bitmap, dominantColor)
        if (!isMonochromeGlyph) return dominantColor
        return if (dominantColor.luminance() > 0.58f) {
            lerp(dominantColor, Color(0xFF1E2430), 0.72f)
        } else {
            lerp(dominantColor, Color.White, 0.82f)
        }
    }

    private fun isMostlyUniformColor(bitmap: Bitmap, reference: Color): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return false
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val refR = (reference.red * 255f).roundToInt()
        val refG = (reference.green * 255f).roundToInt()
        val refB = (reference.blue * 255f).roundToInt()

        val stepX = (w / 16).coerceAtLeast(1)
        val stepY = (h / 16).coerceAtLeast(1)
        var opaqueCount = 0
        var matchingCount = 0

        var y = 0
        while (y < h) {
            val rowOffset = y * w
            var x = 0
            while (x < w) {
                val pixel = pixels[rowOffset + x]
                val alpha = (pixel ushr 24) and 0xFF
                if (alpha >= 160) {
                    opaqueCount++
                    val r = (pixel ushr 16) and 0xFF
                    val g = (pixel ushr 8) and 0xFF
                    val b = pixel and 0xFF
                    val dist = abs(r - refR) + abs(g - refG) + abs(b - refB)
                    if (dist <= 42) {
                        matchingCount++
                    }
                }
                x += stepX
            }
            y += stepY
        }

        if (opaqueCount == 0) return false
        return matchingCount.toFloat() / opaqueCount.toFloat() >= 0.96f
    }
}
