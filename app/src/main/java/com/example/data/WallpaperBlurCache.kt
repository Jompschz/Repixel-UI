package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class WallpaperAccessState {
    SYSTEM_WALLPAPER,
    LIVE_WALLPAPER,
    PERMISSION_REQUIRED,
    UNAVAILABLE,
}

@Immutable
data class WallpaperBlurSnapshot(
    val bitmap: ImageBitmap? = null,
    val sharpBitmap: ImageBitmap? = null,
    val accessState: WallpaperAccessState = WallpaperAccessState.UNAVAILABLE,
    val hasBlurWallpaper: Boolean = false,
    val realBlurEnabled: Boolean = false,
)

/**
 * Off-main-thread static wallpaper blur cache ("baked blur").
 *
 * Uses the saved clean wallpaper screenshot (`blur_wallpaper.jpg`) when Real Blur is enabled,
 * or falls back to reading the active static system wallpaper via [WallpaperManager.getWallpaperFile]
 * (with fallback to [WallpaperManager.getDrawable]), downscales it to ~15% of screen size,
 * applies a fast O(N) software StackBlur once, and caches the resulting [ImageBitmap] in memory
 * until the wallpaper changes.
 */
class WallpaperBlurCache(
    private val context: Context,
) {
    private data class CacheFingerprint(
        val wallpaperId: Int,
        val isLiveWallpaper: Boolean,
        val hasPermission: Boolean,
        val realBlurEnabled: Boolean,
        val loadSharpWallpaper: Boolean,
        val blurFileModifiedMs: Long,
        val targetLongSidePx: Int,
    )

    private data class SharpWallpaperFingerprint(
        val wallpaperId: Int,
        val isLiveWallpaper: Boolean,
        val hasPermission: Boolean,
        val blurFileModifiedMs: Long,
        val sharpLongSidePx: Int,
    )

    private sealed interface SystemWallpaperResult {
        data class Success(val bitmap: Bitmap) : SystemWallpaperResult
        data object PermissionRequired : SystemWallpaperResult
        data object Unavailable : SystemWallpaperResult
    }

    private val mutex = Mutex()
    private var lastFingerprint: CacheFingerprint? = null
    @Volatile
    private var lastSharpFingerprint: SharpWallpaperFingerprint? = null
    @Volatile
    private var cachedSharpBitmap: ImageBitmap? = null

    private val _snapshot = MutableStateFlow(
        WallpaperBlurSnapshot(
            bitmap = null,
            accessState = if (hasWallpaperReadPermission(context)) {
                WallpaperAccessState.UNAVAILABLE
            } else {
                WallpaperAccessState.PERMISSION_REQUIRED
            },
            hasBlurWallpaper = blurWallpaperFile().let { it.exists() && it.length() > 0L },
            realBlurEnabled = false,
        )
    )
    val snapshot: StateFlow<WallpaperBlurSnapshot> = _snapshot.asStateFlow()

    val hasCachedSharpBitmap: Boolean
        get() = _snapshot.value.sharpBitmap != null

    fun blurWallpaperFile(): File = File(context.filesDir, BLUR_WALLPAPER_FILENAME)

    fun hasSavedBlurWallpaper(): Boolean = blurWallpaperFile().let { it.exists() && it.length() > 0L }

    /**
     * Synchronously preloads the saved sharp wallpaper into memory if it is already on disk and
     * not yet cached, so Compose can render the own-wallpaper backdrop from the very first frame.
     */
    fun preloadSharpWallpaperIfCachedOnDisk(
        screenWidthPx: Int = 0,
        screenHeightPx: Int = 0,
    ): Boolean {
        if (_snapshot.value.sharpBitmap != null) return true
        val blurFile = blurWallpaperFile()
        if (!blurFile.exists() || blurFile.length() <= 0L) return false

        val metrics = context.resources.displayMetrics
        val refW = if (screenWidthPx > 0) screenWidthPx else metrics.widthPixels.coerceAtLeast(720)
        val refH = if (screenHeightPx > 0) screenHeightPx else metrics.heightPixels.coerceAtLeast(1280)
        val sharpLongSide = max(refW, refH).coerceIn(CAPTURED_WALLPAPER_MAX_SIDE_PX, SHARP_WALLPAPER_MAX_SIDE_PX)
        val decoded = decodeDownscaledFile(blurFile, sharpLongSide) ?: return false
        val imageBitmap = decoded.asImageBitmap()

        val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
        val isLive = runCatching { wm?.wallpaperInfo != null }.getOrDefault(false)
        val wallpaperId = runCatching {
            wm?.getWallpaperId(WallpaperManager.FLAG_SYSTEM) ?: -1
        }.getOrDefault(-1)
        val sharpFingerprint = SharpWallpaperFingerprint(
            wallpaperId = wallpaperId,
            isLiveWallpaper = isLive,
            hasPermission = hasWallpaperReadPermission(context),
            blurFileModifiedMs = blurFile.lastModified(),
            sharpLongSidePx = sharpLongSide,
        )

        cachedSharpBitmap = imageBitmap
        lastSharpFingerprint = sharpFingerprint
        _snapshot.value = _snapshot.value.copy(
            sharpBitmap = imageBitmap,
            hasBlurWallpaper = true,
        )
        return true
    }

    /**
     * Checks whether the system wallpaper, permission state, or saved blur screenshot has changed
     * and, only when needed, downscales and blurs the wallpaper off the main thread.
     */
    suspend fun refreshIfNeeded(
        screenWidthPx: Int = 0,
        screenHeightPx: Int = 0,
        force: Boolean = false,
        realBlurEnabled: Boolean = _snapshot.value.realBlurEnabled,
        loadSharpWallpaper: Boolean = lastFingerprint?.loadSharpWallpaper ?: false,
        forceReloadSharp: Boolean = false,
    ) = withContext(Dispatchers.Default) {
        mutex.withLock {
            val metrics = context.resources.displayMetrics
            val refW = if (screenWidthPx > 0) screenWidthPx else metrics.widthPixels.coerceAtLeast(720)
            val refH = if (screenHeightPx > 0) screenHeightPx else metrics.heightPixels.coerceAtLeast(1280)
            val targetLongSide = (max(refW, refH) * DOWNSCALE_FRACTION)
                .roundToInt()
                .coerceIn(MIN_BLUR_LONG_SIDE_PX, MAX_BLUR_LONG_SIDE_PX)
            val sharpLongSide = max(refW, refH)
                .coerceIn(CAPTURED_WALLPAPER_MAX_SIDE_PX, SHARP_WALLPAPER_MAX_SIDE_PX)

            val blurFile = blurWallpaperFile()
            val hasBlurFile = blurFile.exists() && blurFile.length() > 0L
            val blurFileModified = if (hasBlurFile) blurFile.lastModified() else 0L
            val hasPermission = hasWallpaperReadPermission(context)

            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            val isLive = runCatching { wm?.wallpaperInfo != null }.getOrDefault(false)
            val wallpaperId = runCatching {
                wm?.getWallpaperId(WallpaperManager.FLAG_SYSTEM) ?: -1
            }.getOrDefault(-1)

            val fingerprint = CacheFingerprint(
                wallpaperId = wallpaperId,
                isLiveWallpaper = isLive,
                hasPermission = hasPermission,
                realBlurEnabled = realBlurEnabled,
                loadSharpWallpaper = loadSharpWallpaper,
                blurFileModifiedMs = blurFileModified,
                targetLongSidePx = targetLongSide,
            )
            val sharpFingerprint = SharpWallpaperFingerprint(
                wallpaperId = wallpaperId,
                isLiveWallpaper = isLive,
                hasPermission = hasPermission,
                blurFileModifiedMs = blurFileModified,
                sharpLongSidePx = sharpLongSide,
            )

            val sharpCacheValid = if (loadSharpWallpaper) {
                !forceReloadSharp && cachedSharpBitmap != null && sharpFingerprint == lastSharpFingerprint
            } else {
                cachedSharpBitmap == null
            }
            if (!force && fingerprint == lastFingerprint && sharpCacheValid) {
                return@withLock
            }

            val baseSnapshot = when {
                realBlurEnabled && hasBlurFile -> {
                    val decoded = decodeDownscaledFile(blurFile, targetLongSide)
                    if (decoded != null) {
                        val blurred = stackBlur(decoded, BLUR_RADIUS)
                        if (blurred !== decoded) decoded.recycle()
                        WallpaperBlurSnapshot(
                            bitmap = blurred.asImageBitmap(),
                            accessState = WallpaperAccessState.SYSTEM_WALLPAPER,
                            hasBlurWallpaper = true,
                            realBlurEnabled = true,
                        )
                    } else {
                        loadSystemWallpaperSnapshot(
                            wm = wm,
                            isLive = isLive,
                            hasPermission = hasPermission,
                            refW = refW,
                            refH = refH,
                            targetLongSide = targetLongSide,
                            hasBlurWallpaper = false,
                            realBlurEnabled = true,
                        )
                    }
                }

                else -> {
                    loadSystemWallpaperSnapshot(
                        wm = wm,
                        isLive = isLive,
                        hasPermission = hasPermission,
                        refW = refW,
                        refH = refH,
                        targetLongSide = targetLongSide,
                        hasBlurWallpaper = hasBlurFile,
                        realBlurEnabled = realBlurEnabled,
                    )
                }
            }

            val sharpBitmap = if (loadSharpWallpaper) {
                val existingSharp = cachedSharpBitmap
                if (!forceReloadSharp && existingSharp != null && sharpFingerprint == lastSharpFingerprint) {
                    existingSharp
                } else {
                    loadSharpWallpaperImageBitmap(
                        blurFile = blurFile,
                        hasBlurFile = hasBlurFile,
                        wm = wm,
                        isLive = isLive,
                        hasPermission = hasPermission,
                        refW = refW,
                        refH = refH,
                    ).also { loaded ->
                        cachedSharpBitmap = loaded
                        lastSharpFingerprint = if (loaded != null) sharpFingerprint else null
                    }
                }
            } else {
                cachedSharpBitmap = null
                lastSharpFingerprint = null
                null
            }

            val nextSnapshot = baseSnapshot.copy(sharpBitmap = sharpBitmap)
            lastFingerprint = fingerprint
            _snapshot.value = nextSnapshot
        }
    }

    private fun loadSharpWallpaperImageBitmap(
        blurFile: File,
        hasBlurFile: Boolean,
        wm: WallpaperManager?,
        isLive: Boolean,
        hasPermission: Boolean,
        refW: Int,
        refH: Int,
    ): ImageBitmap? {
        val sharpLongSide = max(refW, refH).coerceIn(CAPTURED_WALLPAPER_MAX_SIDE_PX, SHARP_WALLPAPER_MAX_SIDE_PX)
        if (hasBlurFile) {
            val decoded = decodeDownscaledFile(blurFile, sharpLongSide)
            if (decoded != null) {
                return decoded.asImageBitmap()
            }
        }
        if (isLive) return null
        return when (
            val result = extractSystemWallpaperBitmap(
                wm = wm,
                hasPermission = hasPermission,
                screenWidthPx = refW,
                screenHeightPx = refH,
                targetLongSidePx = sharpLongSide,
            )
        ) {
            is SystemWallpaperResult.Success -> result.bitmap.asImageBitmap()
            else -> null
        }
    }

    private fun loadSystemWallpaperSnapshot(
        wm: WallpaperManager?,
        isLive: Boolean,
        hasPermission: Boolean,
        refW: Int,
        refH: Int,
        targetLongSide: Int,
        hasBlurWallpaper: Boolean = false,
        realBlurEnabled: Boolean = false,
    ): WallpaperBlurSnapshot {
        if (isLive) {
            return WallpaperBlurSnapshot(
                bitmap = null,
                accessState = WallpaperAccessState.LIVE_WALLPAPER,
                hasBlurWallpaper = hasBlurWallpaper,
                realBlurEnabled = realBlurEnabled,
            )
        }

        return when (
            val result = extractSystemWallpaperBitmap(
                wm = wm,
                hasPermission = hasPermission,
                screenWidthPx = refW,
                screenHeightPx = refH,
                targetLongSidePx = targetLongSide,
            )
        ) {
            is SystemWallpaperResult.Success -> {
                val blurred = stackBlur(result.bitmap, BLUR_RADIUS)
                if (blurred !== result.bitmap) result.bitmap.recycle()
                WallpaperBlurSnapshot(
                    bitmap = blurred.asImageBitmap(),
                    accessState = WallpaperAccessState.SYSTEM_WALLPAPER,
                    hasBlurWallpaper = hasBlurWallpaper,
                    realBlurEnabled = realBlurEnabled,
                )
            }

            SystemWallpaperResult.PermissionRequired -> {
                WallpaperBlurSnapshot(
                    bitmap = null,
                    accessState = WallpaperAccessState.PERMISSION_REQUIRED,
                    hasBlurWallpaper = hasBlurWallpaper,
                    realBlurEnabled = realBlurEnabled,
                )
            }

            SystemWallpaperResult.Unavailable -> {
                WallpaperBlurSnapshot(
                    bitmap = null,
                    accessState = WallpaperAccessState.UNAVAILABLE,
                    hasBlurWallpaper = hasBlurWallpaper,
                    realBlurEnabled = realBlurEnabled,
                )
            }
        }
    }

    /**
     * Reliably reads the static system wallpaper via [WallpaperManager.getWallpaperFile] first
     * (using [BitmapFactory.decodeFileDescriptor] inside `.use {}`), falling back to
     * [WallpaperManager.getDrawable] if the file descriptor is null. Explicitly catches
     * [SecurityException] to expose [WallpaperAccessState.PERMISSION_REQUIRED].
     */
    @SuppressLint("MissingPermission")
    private fun extractSystemWallpaperBitmap(
        wm: WallpaperManager?,
        hasPermission: Boolean,
        screenWidthPx: Int,
        screenHeightPx: Int,
        targetLongSidePx: Int,
    ): SystemWallpaperResult {
        if (wm == null) return SystemWallpaperResult.Unavailable

        // 1. Primary path: WallpaperManager.getWallpaperFile(FLAG_SYSTEM)
        try {
            val fromFile = decodeWallpaperFromFileDescriptor(wm, targetLongSidePx)
            if (fromFile != null) {
                return SystemWallpaperResult.Success(fromFile)
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "System wallpaper file read requires media/storage permission", se)
            return SystemWallpaperResult.PermissionRequired
        } catch (t: Throwable) {
            Log.w(TAG, "getWallpaperFile failed; trying WallpaperManager.drawable fallback", t)
        }

        // 2. Fallback path: WallpaperManager.drawable
        try {
            val drawable: Drawable? = wm.drawable
            if (drawable != null) {
                val bmp = drawableToDownscaledBitmap(drawable, screenWidthPx, screenHeightPx, targetLongSidePx)
                if (bmp != null) {
                    return SystemWallpaperResult.Success(bmp)
                }
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "System wallpaper drawable read requires media/storage permission", se)
            return SystemWallpaperResult.PermissionRequired
        } catch (t: Throwable) {
            Log.w(TAG, "WallpaperManager.drawable failed", t)
        }

        return if (!hasPermission) {
            SystemWallpaperResult.PermissionRequired
        } else {
            SystemWallpaperResult.Unavailable
        }
    }

    @SuppressLint("MissingPermission")
    private fun decodeWallpaperFromFileDescriptor(
        wm: WallpaperManager,
        targetLongSidePx: Int,
    ): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val hasBounds = wm.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.use { pfd ->
            BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, boundsOpts)
            boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0
        } ?: return null

        val rawBitmap = wm.getWallpaperFile(WallpaperManager.FLAG_SYSTEM)?.use { pfd ->
            val decodeOpts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                if (hasBounds) {
                    inSampleSize = computeInSampleSize(
                        boundsOpts.outWidth,
                        boundsOpts.outHeight,
                        targetLongSidePx,
                    )
                }
            }
            BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, decodeOpts)
        } ?: return null

        val scaled = downscaleBitmap(rawBitmap, targetLongSidePx)
        if (scaled !== rawBitmap) rawBitmap.recycle()
        return scaled
    }

    private fun drawableToDownscaledBitmap(
        drawable: Drawable,
        screenWidthPx: Int,
        screenHeightPx: Int,
        targetLongSidePx: Int,
    ): Bitmap? {
        return runCatching {
            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                val bmp = drawable.bitmap
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
                    val soft = bmp.copy(Bitmap.Config.ARGB_8888, false) ?: return@runCatching null
                    val scaled = downscaleBitmap(soft, targetLongSidePx)
                    if (scaled !== soft) soft.recycle()
                    scaled
                } else {
                    downscaleBitmap(bmp, targetLongSidePx)
                }
            } else {
                downscaleDrawable(drawable, screenWidthPx, screenHeightPx, targetLongSidePx)
            }
        }.getOrNull()
    }

    /**
     * Copies a clean wallpaper screenshot [uri] into `filesDir/blur_wallpaper.jpg` and immediately
     * generates/updates the cached blurred bitmap.
     */
    suspend fun saveCapturedBlurWallpaperUri(
        uri: Uri,
        enableRealBlur: Boolean = true,
        loadSharpWallpaper: Boolean = lastFingerprint?.loadSharpWallpaper ?: false,
    ): Boolean = withContext(Dispatchers.IO) {
        val saved = saveUriToInternalFile(
            uri = uri,
            targetFile = blurWallpaperFile(),
            maxLongSidePx = CAPTURED_WALLPAPER_MAX_SIDE_PX,
        )
        if (saved) {
            refreshIfNeeded(
                realBlurEnabled = enableRealBlur,
                loadSharpWallpaper = loadSharpWallpaper,
                force = true,
                forceReloadSharp = true,
            )
        }
        saved
    }

    private fun saveUriToInternalFile(
        uri: Uri,
        targetFile: File,
        maxLongSidePx: Int,
    ): Boolean = runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return@runCatching false

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(srcW, srcH, maxLongSidePx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching false

        val scaled = downscaleBitmap(rawBitmap, maxLongSidePx)
        if (scaled !== rawBitmap) rawBitmap.recycle()

        val tempFile = File(targetFile.parentFile ?: context.filesDir, "${targetFile.name}.tmp")
        FileOutputStream(tempFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        scaled.recycle()
        if (targetFile.exists()) targetFile.delete()
        tempFile.renameTo(targetFile)
    }.getOrDefault(false)

    /**
     * Emits whenever the system reports a wallpaper change via [Intent.ACTION_WALLPAPER_CHANGED]
     * or [WallpaperManager.OnColorsChangedListener].
     */
    @Suppress("DEPRECATION")
    fun observeWallpaperChanges(): Flow<Unit> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_WALLPAPER_CHANGED) {
                    trySend(Unit)
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_WALLPAPER_CHANGED)
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
        }

        val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
        val colorsListener = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wm != null) {
            WallpaperManager.OnColorsChangedListener { _: WallpaperColors?, which: Int ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    trySend(Unit)
                }
            }.also { listener ->
                runCatching {
                    wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
                }
            }
        } else {
            null
        }

        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && wm != null && colorsListener != null) {
                runCatching { wm.removeOnColorsChangedListener(colorsListener) }
            }
        }
    }

    private fun decodeDownscaledFile(file: File, targetLongSidePx: Int): Bitmap? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, targetLongSidePx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return@runCatching null
            val scaled = downscaleBitmap(raw, targetLongSidePx)
            if (scaled !== raw) raw.recycle()
            scaled
        }.getOrNull()
    }

    companion object {
        private const val TAG = "WallpaperBlurCache"
        const val BLUR_WALLPAPER_FILENAME = "blur_wallpaper.jpg"
        private const val DOWNSCALE_FRACTION = 0.15f
        private const val MIN_BLUR_LONG_SIDE_PX = 144
        private const val MAX_BLUR_LONG_SIDE_PX = 320
        private const val CAPTURED_WALLPAPER_MAX_SIDE_PX = 1080
        private const val SHARP_WALLPAPER_MAX_SIDE_PX = 1920
        private const val BLUR_RADIUS = 14

        fun requiredWallpaperPermission(): String {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_IMAGES
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
        }

        fun hasWallpaperReadPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                requiredWallpaperPermission(),
            ) == PackageManager.PERMISSION_GRANTED
        }

        fun computeColorSignature(
            colors: WallpaperColors?,
            wallpaperId: Int = -1,
        ): String? {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && colors != null) {
                val primary = colors.primaryColor.toArgb()
                val secondary = colors.secondaryColor?.toArgb()?.toString() ?: "none"
                val tertiary = colors.tertiaryColor?.toArgb()?.toString() ?: "none"
                val hints = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) colors.colorHints else 0
                return "$primary:$secondary:$tertiary:$hints"
            }
            return if (wallpaperId >= 0) "id=$wallpaperId" else null
        }

        fun computeWallpaperColorSignature(context: Context): String? {
            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull() ?: return null
            val wallpaperId = runCatching {
                wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
            }.getOrDefault(-1)
            val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                runCatching { wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
            } else {
                null
            }
            return computeColorSignature(colors = colors, wallpaperId = wallpaperId)
        }

        private fun computeInSampleSize(srcW: Int, srcH: Int, targetLongSide: Int): Int {
            var sampleSize = 1
            val longSide = max(srcW, srcH)
            while (longSide / (sampleSize * 2) >= targetLongSide) {
                sampleSize *= 2
            }
            return sampleSize.coerceAtLeast(1)
        }

        internal fun downscaleBitmap(source: Bitmap, targetLongSidePx: Int): Bitmap {
            val srcW = source.width.coerceAtLeast(1)
            val srcH = source.height.coerceAtLeast(1)
            val longSide = max(srcW, srcH)
            val scale = min(1f, targetLongSidePx.toFloat() / longSide.toFloat())
            val dstW = (srcW * scale).roundToInt().coerceAtLeast(2)
            val dstH = (srcH * scale).roundToInt().coerceAtLeast(2)

            val output = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val dstRect = android.graphics.Rect(0, 0, dstW, dstH)
            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(source, null, dstRect, paint)
            return output
        }

        private fun downscaleDrawable(
            drawable: Drawable,
            fallbackW: Int,
            fallbackH: Int,
            targetLongSidePx: Int,
        ): Bitmap {
            val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: fallbackW.coerceAtLeast(1)
            val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: fallbackH.coerceAtLeast(1)
            val longSide = max(intrinsicW, intrinsicH)
            val scale = min(1f, targetLongSidePx.toFloat() / longSide.toFloat())
            val dstW = (intrinsicW * scale).roundToInt().coerceAtLeast(2)
            val dstH = (intrinsicH * scale).roundToInt().coerceAtLeast(2)

            val output = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val prevBounds = android.graphics.Rect(drawable.bounds)
            drawable.setBounds(0, 0, dstW, dstH)
            drawable.draw(canvas)
            drawable.bounds = prevBounds
            return output
        }

        /**
         * Computes the exact sub-region ([IntOffset], [IntSize]) of a full-screen
         * `ContentScale.Crop` wallpaper bitmap that sits directly behind [targetBoundsInRoot].
         */
        fun computeCroppedWallpaperSourceRect(
            bitmapWidth: Int,
            bitmapHeight: Int,
            rootWidthPx: Float,
            rootHeightPx: Float,
            targetBoundsInRoot: Rect,
        ): Pair<IntOffset, IntSize>? {
            if (bitmapWidth <= 0 || bitmapHeight <= 0 || rootWidthPx <= 0f || rootHeightPx <= 0f) {
                return null
            }
            if (targetBoundsInRoot.width <= 0f || targetBoundsInRoot.height <= 0f) {
                return null
            }

            val scale = max(rootWidthPx / bitmapWidth.toFloat(), rootHeightPx / bitmapHeight.toFloat())
            if (scale <= 0f) return null

            val drawnW = bitmapWidth * scale
            val drawnH = bitmapHeight * scale
            val offsetX = (rootWidthPx - drawnW) / 2f
            val offsetY = (rootHeightPx - drawnH) / 2f

            val srcLeft = ((targetBoundsInRoot.left - offsetX) / scale)
                .roundToInt()
                .coerceIn(0, (bitmapWidth - 1).coerceAtLeast(0))
            val srcTop = ((targetBoundsInRoot.top - offsetY) / scale)
                .roundToInt()
                .coerceIn(0, (bitmapHeight - 1).coerceAtLeast(0))
            val srcRight = ((targetBoundsInRoot.right - offsetX) / scale)
                .roundToInt()
                .coerceIn((srcLeft + 1).coerceAtMost(bitmapWidth), bitmapWidth)
            val srcBottom = ((targetBoundsInRoot.bottom - offsetY) / scale)
                .roundToInt()
                .coerceIn((srcTop + 1).coerceAtMost(bitmapHeight), bitmapHeight)

            val srcW = (srcRight - srcLeft).coerceAtLeast(1)
            val srcH = (srcBottom - srcTop).coerceAtLeast(1)
            return IntOffset(srcLeft, srcTop) to IntSize(srcW, srcH)
        }

        /**
         * Fast O(N) software StackBlur (Mario Klingemann algorithm) on ARGB_8888 pixels.
         */
        fun stackBlur(source: Bitmap, radius: Int): Bitmap {
            val w = source.width
            val h = source.height
            if (radius < 1 || w < 2 || h < 2) {
                return source.copy(Bitmap.Config.ARGB_8888, false)
            }

            val bitmap = source.copy(Bitmap.Config.ARGB_8888, true)

            val pix = IntArray(w * h)
            bitmap.getPixels(pix, 0, w, 0, 0, w, h)

            val wm = w - 1
            val hm = h - 1
            val wh = w * h
            val div = radius + radius + 1

            val r = IntArray(wh)
            val g = IntArray(wh)
            val b = IntArray(wh)
            var rsum: Int
            var gsum: Int
            var bsum: Int
            var x: Int
            var y: Int
            var i: Int
            var p: Int
            var yp: Int
            var yi: Int
            var yw: Int
            val vmin = IntArray(max(w, h))

            var divsum = (div + 1) shr 1
            divsum *= divsum
            val dv = IntArray(256 * divsum)
            i = 0
            while (i < 256 * divsum) {
                dv[i] = i / divsum
                i++
            }

            yi = 0
            yw = 0

            val stack = Array(div) { IntArray(3) }
            var stackpointer: Int
            var stackstart: Int
            var sir: IntArray
            var rbs: Int
            val r1 = radius + 1
            var routsum: Int
            var goutsum: Int
            var boutsum: Int
            var rinsum: Int
            var ginsum: Int
            var binsum: Int

            y = 0
            while (y < h) {
                bsum = 0
                gsum = 0
                rsum = 0
                boutsum = 0
                goutsum = 0
                routsum = 0
                binsum = 0
                ginsum = 0
                rinsum = 0
                i = -radius
                while (i <= radius) {
                    p = pix[yi + min(wm, max(i, 0))]
                    sir = stack[i + radius]
                    sir[0] = (p and 0xff0000) shr 16
                    sir[1] = (p and 0x00ff00) shr 8
                    sir[2] = p and 0x0000ff
                    rbs = r1 - abs(i)
                    rsum += sir[0] * rbs
                    gsum += sir[1] * rbs
                    bsum += sir[2] * rbs
                    if (i > 0) {
                        rinsum += sir[0]
                        ginsum += sir[1]
                        binsum += sir[2]
                    } else {
                        routsum += sir[0]
                        goutsum += sir[1]
                        boutsum += sir[2]
                    }
                    i++
                }
                stackpointer = radius

                x = 0
                while (x < w) {
                    r[yi] = dv[rsum]
                    g[yi] = dv[gsum]
                    b[yi] = dv[bsum]

                    rsum -= routsum
                    gsum -= goutsum
                    bsum -= boutsum

                    stackstart = stackpointer - radius + div
                    sir = stack[stackstart % div]

                    routsum -= sir[0]
                    goutsum -= sir[1]
                    boutsum -= sir[2]

                    if (y == 0) {
                        vmin[x] = min(x + radius + 1, wm)
                    }
                    p = pix[yw + vmin[x]]

                    sir[0] = (p and 0xff0000) shr 16
                    sir[1] = (p and 0x00ff00) shr 8
                    sir[2] = p and 0x0000ff

                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]

                    rsum += rinsum
                    gsum += ginsum
                    bsum += binsum

                    stackpointer = (stackpointer + 1) % div
                    sir = stack[stackpointer % div]

                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]

                    rinsum -= sir[0]
                    ginsum -= sir[1]
                    binsum -= sir[2]

                    yi++
                    x++
                }
                yw += w
                y++
            }

            x = 0
            while (x < w) {
                bsum = 0
                gsum = 0
                rsum = 0
                boutsum = 0
                goutsum = 0
                routsum = 0
                binsum = 0
                ginsum = 0
                rinsum = 0
                yp = -radius * w
                i = -radius
                while (i <= radius) {
                    yi = max(0, yp) + x
                    sir = stack[i + radius]
                    sir[0] = r[yi]
                    sir[1] = g[yi]
                    sir[2] = b[yi]
                    rbs = r1 - abs(i)

                    rsum += r[yi] * rbs
                    gsum += g[yi] * rbs
                    bsum += b[yi] * rbs

                    if (i > 0) {
                        rinsum += sir[0]
                        ginsum += sir[1]
                        binsum += sir[2]
                    } else {
                        routsum += sir[0]
                        goutsum += sir[1]
                        boutsum += sir[2]
                    }

                    if (i < hm) {
                        yp += w
                    }
                    i++
                }
                yi = x
                stackpointer = radius
                y = 0
                while (y < h) {
                    pix[yi] = (0xff000000.toInt() and pix[yi]) or
                        (dv[rsum] shl 16) or
                        (dv[gsum] shl 8) or
                        dv[bsum]

                    rsum -= routsum
                    gsum -= goutsum
                    bsum -= boutsum

                    stackstart = stackpointer - radius + div
                    sir = stack[stackstart % div]

                    routsum -= sir[0]
                    goutsum -= sir[1]
                    boutsum -= sir[2]

                    if (x == 0) {
                        vmin[y] = min(y + r1, hm) * w
                    }
                    p = x + vmin[y]

                    sir[0] = r[p]
                    sir[1] = g[p]
                    sir[2] = b[p]

                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]

                    rsum += rinsum
                    gsum += ginsum
                    bsum += binsum

                    stackpointer = (stackpointer + 1) % div
                    sir = stack[stackpointer]

                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]

                    rinsum -= sir[0]
                    ginsum -= sir[1]
                    binsum -= sir[2]

                    yi += w
                    y++
                }
                x++
            }

            bitmap.setPixels(pix, 0, w, 0, 0, w, h)
            return bitmap
        }
    }
}
