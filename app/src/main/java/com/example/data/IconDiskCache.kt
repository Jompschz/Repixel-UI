package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.example.model.AppInfo
import com.example.model.IconType
import com.example.model.ProcessedAppIcon
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Persistent disk cache stored under [Context.getCacheDir] for rasterized launcher icon bitmaps
 * (foreground/background/monochrome/legacy) and extracted dominant colors.
 *
 * Entries are indexed by `componentKey` + variant and validated against each package's
 * `(versionCode, lastUpdateTime)` stamp so app updates automatically invalidate stale icons
 * without clearing unrelated packages.
 */
object IconDiskCache {

    private const val CACHE_DIR_NAME = "repixel_icon_cache_v1"
    private const val WARM_MARKER_FILE = ".precache_complete"
    private const val FORMAT_VERSION = 2

    enum class UnclippedKind {
        THEMED_MONOCHROME,
        ADAPTIVE,
        LEGACY_SOLID,
        LEGACY_TRANSPARENT,
    }

    data class UnclippedLayersRecord(
        val kind: UnclippedKind,
        val primaryBitmap: Bitmap?,
        val secondaryBitmap: Bitmap?,
        val colorArgb: Int,
        val bevelColorArgb: Int = colorArgb,
        val isWhiteBorder: Boolean = false,
        val whiteGlyphColorArgb: Int? = null,
    )

    private val packageVersionCache = ConcurrentHashMap<String, String>()

    internal fun cacheDirectory(context: Context): File {
        return File(context.cacheDir, CACHE_DIR_NAME)
    }

    /**
     * Returns true when a completed pre-cache exists on disk with at least one cached metadata entry.
     * If the OS or user clears the cache directory, this returns false so the initial setup screen
     * can warm the cache again cleanly.
     */
    fun hasWarmCache(context: Context): Boolean {
        val dir = cacheDirectory(context)
        if (!dir.isDirectory) return false
        val marker = File(dir, WARM_MARKER_FILE)
        if (!marker.isFile) return false
        val files = dir.listFiles() ?: return false
        return files.any { it.isFile && it.name.endsWith(".meta") }
    }

    fun markWarmCacheComplete(context: Context) {
        runCatching {
            val dir = ensureCacheDir(context) ?: return
            writeTextAtomically(
                target = File(dir, WARM_MARKER_FILE),
                content = "v=$FORMAT_VERSION\n",
            )
        }
    }

    fun getPackageVersionStamp(context: Context, packageName: String): String {
        packageVersionCache[packageName]?.let { return it }
        val stamp = computePackageVersionStamp(context, packageName)
        packageVersionCache[packageName] = stamp
        return stamp
    }

    fun evictPackage(context: Context, packageName: String?) {
        if (packageName.isNullOrBlank()) return
        packageVersionCache.remove(packageName)
        val dir = cacheDirectory(context)
        if (!dir.isDirectory) return
        val pkgPrefix = "${hashPrefix(packageName, 12)}_"
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name.startsWith(pkgPrefix)) {
                runCatching { file.delete() }
            }
        }
    }

    fun clearAll(context: Context) {
        packageVersionCache.clear()
        val dir = cacheDirectory(context)
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    fun readUnclippedLayers(
        context: Context,
        app: AppInfo,
        isThemed: Boolean,
    ): UnclippedLayersRecord? {
        val dir = cacheDirectory(context)
        if (!dir.isDirectory) return null

        val variant = if (isThemed) "unclipped_themed" else "unclipped_std"
        val stem = entryStem(app.packageName, app.componentKey, variant)
        val metaFile = File(dir, "$stem.meta")
        if (!metaFile.isFile) return null

        val meta = readMetaMap(metaFile) ?: run {
            deleteStemFiles(dir, stem)
            return null
        }

        val version = meta["v"]?.toIntOrNull()
        val expectedPkgVer = getPackageVersionStamp(context, app.packageName)
        if (version != FORMAT_VERSION || meta["pkgVer"] != expectedPkgVer) {
            deleteStemFiles(dir, stem)
            return null
        }

        val kind = meta["kind"]?.let { raw ->
            UnclippedKind.entries.firstOrNull { it.name == raw }
        } ?: run {
            deleteStemFiles(dir, stem)
            return null
        }
        val colorArgb = meta["color"]?.toIntOrNull() ?: 0
        val bevelColorArgb = meta["bevelColor"]?.toIntOrNull() ?: colorArgb
        val hasPrimary = meta["hasP"] == "1"
        val hasSecondary = meta["hasS"] == "1"

        val primaryBitmap = if (hasPrimary) {
            decodeBitmapSafe(File(dir, "${stem}_p.png")) ?: run {
                deleteStemFiles(dir, stem)
                return null
            }
        } else {
            null
        }
        val secondaryBitmap = if (hasSecondary) {
            decodeBitmapSafe(File(dir, "${stem}_s.png")) ?: run {
                deleteStemFiles(dir, stem)
                return null
            }
        } else {
            null
        }

        val hasWhiteBorderMeta = meta.containsKey("whiteBorder")
        var isWhiteBorder = meta["whiteBorder"] == "1"
        var whiteGlyphColorArgb = meta["whiteGlyphColor"]?.toIntOrNull()

        if (!hasWhiteBorderMeta && kind != UnclippedKind.THEMED_MONOCHROME) {
            val analysis = when (kind) {
                UnclippedKind.ADAPTIVE -> {
                    com.example.ui.util.UnclippedAppIconLoader.analyzeAdaptiveWhiteBorder(
                        bgBitmap = primaryBitmap,
                        fgBitmap = secondaryBitmap,
                        fallbackBg = Color(colorArgb),
                    )
                }
                UnclippedKind.LEGACY_SOLID -> {
                    primaryBitmap?.let {
                        com.example.ui.util.UnclippedAppIconLoader.analyzeBitmapWhiteBorder(it)
                    } ?: com.example.ui.util.UnclippedAppIconLoader.WhiteBorderBevelAnalysis(false, null)
                }
                UnclippedKind.LEGACY_TRANSPARENT -> {
                    primaryBitmap?.let {
                        com.example.ui.util.UnclippedAppIconLoader.analyzeLegacyTransparentWhiteBorder(
                            backdropColor = Color(colorArgb),
                            glyphBitmap = it,
                        )
                    } ?: com.example.ui.util.UnclippedAppIconLoader.WhiteBorderBevelAnalysis(false, null)
                }
                UnclippedKind.THEMED_MONOCHROME -> {
                    com.example.ui.util.UnclippedAppIconLoader.WhiteBorderBevelAnalysis(false, null)
                }
            }
            isWhiteBorder = analysis.isWhiteBorder
            whiteGlyphColorArgb = analysis.glyphColor?.toArgb()
            val upgradedMeta = buildString {
                append("v=").append(FORMAT_VERSION).append('\n')
                append("pkgVer=").append(expectedPkgVer).append('\n')
                append("kind=").append(kind.name).append('\n')
                append("color=").append(colorArgb).append('\n')
                append("bevelColor=").append(bevelColorArgb).append('\n')
                append("whiteBorder=").append(if (isWhiteBorder) "1" else "0").append('\n')
                if (whiteGlyphColorArgb != null) {
                    append("whiteGlyphColor=").append(whiteGlyphColorArgb).append('\n')
                }
                append("hasP=").append(if (primaryBitmap != null) "1" else "0").append('\n')
                append("hasS=").append(if (secondaryBitmap != null) "1" else "0").append('\n')
            }
            writeTextAtomically(metaFile, upgradedMeta)
        }

        return UnclippedLayersRecord(
            kind = kind,
            primaryBitmap = primaryBitmap,
            secondaryBitmap = secondaryBitmap,
            colorArgb = colorArgb,
            bevelColorArgb = bevelColorArgb,
            isWhiteBorder = isWhiteBorder,
            whiteGlyphColorArgb = whiteGlyphColorArgb,
        )
    }

    fun writeUnclippedLayers(
        context: Context,
        app: AppInfo,
        isThemed: Boolean,
        record: UnclippedLayersRecord,
    ) {
        runCatching {
            val dir = ensureCacheDir(context) ?: return
            val variant = if (isThemed) "unclipped_themed" else "unclipped_std"
            val stem = entryStem(app.packageName, app.componentKey, variant)
            val pkgVer = getPackageVersionStamp(context, app.packageName)

            val primaryFile = File(dir, "${stem}_p.png")
            val secondaryFile = File(dir, "${stem}_s.png")

            val wrotePrimary = if (record.primaryBitmap != null) {
                writeBitmapAtomically(primaryFile, record.primaryBitmap)
            } else {
                runCatching { primaryFile.delete() }
                true
            }
            val wroteSecondary = if (record.secondaryBitmap != null) {
                writeBitmapAtomically(secondaryFile, record.secondaryBitmap)
            } else {
                runCatching { secondaryFile.delete() }
                true
            }
            if (!wrotePrimary || !wroteSecondary) {
                deleteStemFiles(dir, stem)
                return
            }

            val metaContent = buildString {
                append("v=").append(FORMAT_VERSION).append('\n')
                append("pkgVer=").append(pkgVer).append('\n')
                append("kind=").append(record.kind.name).append('\n')
                append("color=").append(record.colorArgb).append('\n')
                append("bevelColor=").append(record.bevelColorArgb).append('\n')
                append("whiteBorder=").append(if (record.isWhiteBorder) "1" else "0").append('\n')
                if (record.whiteGlyphColorArgb != null) {
                    append("whiteGlyphColor=").append(record.whiteGlyphColorArgb).append('\n')
                }
                append("hasP=").append(if (record.primaryBitmap != null) "1" else "0").append('\n')
                append("hasS=").append(if (record.secondaryBitmap != null) "1" else "0").append('\n')
            }
            writeTextAtomically(File(dir, "$stem.meta"), metaContent)
        }
    }

    fun readProcessedIcon(
        context: Context,
        app: AppInfo,
    ): ProcessedAppIcon? {
        val dir = cacheDirectory(context)
        if (!dir.isDirectory) return null

        val stem = entryStem(app.packageName, app.componentKey, "processed")
        val metaFile = File(dir, "$stem.meta")
        if (!metaFile.isFile) return null

        val meta = readMetaMap(metaFile) ?: run {
            deleteStemFiles(dir, stem)
            return null
        }

        val version = meta["v"]?.toIntOrNull()
        val expectedPkgVer = getPackageVersionStamp(context, app.packageName)
        if (version != FORMAT_VERSION || meta["pkgVer"] != expectedPkgVer) {
            deleteStemFiles(dir, stem)
            return null
        }

        val iconType = meta["iconType"]?.let { raw ->
            IconType.entries.firstOrNull { it.name == raw }
        } ?: run {
            deleteStemFiles(dir, stem)
            return null
        }

        val bitmap = decodeBitmapSafe(File(dir, "${stem}_p.png")) ?: run {
            deleteStemFiles(dir, stem)
            return null
        }
        val avgColor = meta["avgColor"]?.toIntOrNull()?.let { Color(it) }
        val persistedDomColor = meta["domColor"]?.toIntOrNull()?.let { Color(it) }
        val hasWhiteBorderMeta = meta.containsKey("whiteBorder")
        val resolvedDomColor = persistedDomColor
            ?: com.example.ui.util.UnclippedAppIconLoader.extractDominantColor(bitmap)

        val resolvedIsWhiteBorder: Boolean
        val resolvedWhiteGlyphColor: Color?
        if (hasWhiteBorderMeta) {
            resolvedIsWhiteBorder = meta["whiteBorder"] == "1"
            resolvedWhiteGlyphColor = meta["whiteGlyphColor"]?.toIntOrNull()?.let { Color(it) }
        } else {
            val analysis = if (iconType == IconType.LEGACY_TRANSPARENT) {
                com.example.ui.util.UnclippedAppIconLoader.WhiteBorderBevelAnalysis(false, null)
            } else {
                com.example.ui.util.UnclippedAppIconLoader.analyzeBitmapWhiteBorder(bitmap)
            }
            resolvedIsWhiteBorder = analysis.isWhiteBorder
            resolvedWhiteGlyphColor = analysis.glyphColor
        }

        if (persistedDomColor == null || !hasWhiteBorderMeta) {
            val upgradedMeta = buildString {
                append("v=").append(FORMAT_VERSION).append('\n')
                append("pkgVer=").append(expectedPkgVer).append('\n')
                append("iconType=").append(iconType.name).append('\n')
                if (avgColor != null) {
                    append("avgColor=").append(avgColor.toArgb()).append('\n')
                }
                append("domColor=").append(resolvedDomColor.toArgb()).append('\n')
                append("whiteBorder=").append(if (resolvedIsWhiteBorder) "1" else "0").append('\n')
                if (resolvedWhiteGlyphColor != null) {
                    append("whiteGlyphColor=").append(resolvedWhiteGlyphColor.toArgb()).append('\n')
                }
            }
            writeTextAtomically(metaFile, upgradedMeta)
        }

        return ProcessedAppIcon(
            bitmap = bitmap.asImageBitmap(),
            iconType = iconType,
            averageColor = avgColor,
            dominantColor = resolvedDomColor,
            isWhiteBorder = resolvedIsWhiteBorder,
            whiteBorderGlyphColor = resolvedWhiteGlyphColor,
        )
    }

    fun writeProcessedIcon(
        context: Context,
        app: AppInfo,
        bitmap: Bitmap,
        iconType: IconType,
        averageColor: Color?,
        dominantColor: Color? = averageColor,
        isWhiteBorder: Boolean = false,
        whiteBorderGlyphColor: Color? = null,
    ) {
        runCatching {
            val dir = ensureCacheDir(context) ?: return
            val stem = entryStem(app.packageName, app.componentKey, "processed")
            val pkgVer = getPackageVersionStamp(context, app.packageName)

            val bitmapFile = File(dir, "${stem}_p.png")
            if (!writeBitmapAtomically(bitmapFile, bitmap)) {
                deleteStemFiles(dir, stem)
                return
            }

            val metaContent = buildString {
                append("v=").append(FORMAT_VERSION).append('\n')
                append("pkgVer=").append(pkgVer).append('\n')
                append("iconType=").append(iconType.name).append('\n')
                if (averageColor != null) {
                    append("avgColor=").append(averageColor.toArgb()).append('\n')
                }
                if (dominantColor != null) {
                    append("domColor=").append(dominantColor.toArgb()).append('\n')
                }
                append("whiteBorder=").append(if (isWhiteBorder) "1" else "0").append('\n')
                if (whiteBorderGlyphColor != null) {
                    append("whiteGlyphColor=").append(whiteBorderGlyphColor.toArgb()).append('\n')
                }
            }
            writeTextAtomically(File(dir, "$stem.meta"), metaContent)
        }
    }

    private fun computePackageVersionStamp(context: Context, packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            "${versionCode}_${info.lastUpdateTime}"
        }.getOrDefault("unknown")
    }

    private fun ensureCacheDir(context: Context): File? {
        val dir = cacheDirectory(context)
        if (!dir.exists() && !dir.mkdirs() && !dir.isDirectory) {
            return null
        }
        return dir
    }

    private fun entryStem(packageName: String, componentKey: String, variant: String): String {
        val pkgHash = hashPrefix(packageName, 12)
        val entryHash = hashPrefix("$componentKey|$variant", 16)
        return "${pkgHash}_${entryHash}"
    }

    private fun hashPrefix(value: String, hexChars: Int): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(hexChars)
        for (byte in digest) {
            if (sb.length >= hexChars) break
            val unsigned = byte.toInt() and 0xFF
            sb.append(HEX_DIGITS[unsigned ushr 4])
            if (sb.length < hexChars) {
                sb.append(HEX_DIGITS[unsigned and 0x0F])
            }
        }
        return sb.toString()
    }

    private fun readMetaMap(file: File): Map<String, String>? {
        return runCatching {
            val map = HashMap<String, String>(8)
            file.forEachLine(Charsets.UTF_8) { line ->
                val sep = line.indexOf('=')
                if (sep > 0) {
                    map[line.substring(0, sep)] = line.substring(sep + 1)
                }
            }
            map
        }.getOrNull()
    }

    private fun decodeBitmapSafe(file: File): Bitmap? {
        if (!file.isFile) return null
        return runCatching {
            val options = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, options)
        }.getOrNull()
    }

    private fun writeBitmapAtomically(target: File, bitmap: Bitmap): Boolean {
        val parent = target.parentFile ?: return false
        val temp = File(parent, "${target.name}.${System.nanoTime()}.tmp")
        return try {
            BufferedOutputStream(FileOutputStream(temp)).use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                if (!ok) return false
                out.flush()
            }
            replaceAtomically(temp, target)
        } catch (_: Throwable) {
            runCatching { temp.delete() }
            false
        }
    }

    private fun writeTextAtomically(target: File, content: String): Boolean {
        val parent = target.parentFile ?: return false
        val temp = File(parent, "${target.name}.${System.nanoTime()}.tmp")
        return try {
            temp.writeText(content, Charsets.UTF_8)
            replaceAtomically(temp, target)
        } catch (_: Throwable) {
            runCatching { temp.delete() }
            false
        }
    }

    private fun replaceAtomically(temp: File, target: File): Boolean {
        if (temp.renameTo(target)) return true
        if (target.exists() && target.delete() && temp.renameTo(target)) return true
        runCatching { temp.delete() }
        return false
    }

    private fun deleteStemFiles(dir: File, stem: String) {
        runCatching { File(dir, "$stem.meta").delete() }
        runCatching { File(dir, "${stem}_p.png").delete() }
        runCatching { File(dir, "${stem}_s.png").delete() }
    }

    private const val HEX_DIGITS = "0123456789abcdef"
}
