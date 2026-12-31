package com.example.data

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.AppInfo
import com.example.model.AppShapeCategory
import com.example.model.DynamicIconType
import com.example.model.IconType
import com.example.model.ProcessedAppIcon
import com.example.ui.util.UnclippedAppIconLoader
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

data class PackageChangeEvent(
    val packageName: String?,
    val action: String?,
)

class InstalledAppsRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    // Thread-safe LRU cache large enough to hold all installed app icons without scroll eviction
    private val iconCache = object : LruCache<String, ProcessedAppIcon>(512) {}

    // Deduplicates concurrent loads of the same componentKey and bounds PackageManager IPC
    private val inFlightIcons = ConcurrentHashMap<String, Deferred<ProcessedAppIcon?>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val iconDecodeDispatcher = Dispatchers.IO.limitedParallelism(4)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val iconPreloadDispatcher = Dispatchers.IO.limitedParallelism(2)

    suspend fun loadLaunchableApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }

        val selfPackage = context.packageName
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }

        resolveInfos
            .asSequence()
            .mapNotNull { info ->
                val activityInfo = info.activityInfo ?: return@mapNotNull null
                val pkg = activityInfo.packageName ?: return@mapNotNull null
                val cls = activityInfo.name ?: return@mapNotNull null
                if (pkg == selfPackage) return@mapNotNull null

                val label = info.loadLabel(packageManager).toString().trim()
                    .takeIf { it.isNotEmpty() } ?: pkg

                AppInfo(
                    label = label,
                    packageName = pkg,
                    activityName = cls,
                    shapeCategory = classifyAppShapeCategory(
                        applicationInfo = activityInfo.applicationInfo,
                        packageName = pkg,
                    ),
                    dynamicIconType = DynamicIconType.fromPackageName(pkg),
                )
            }
            .distinctBy { it.componentKey }
            .sortedWith { a, b ->
                val primary = collator.compare(a.label, b.label)
                if (primary != 0) primary else a.packageName.compareTo(b.packageName)
            }
            .toList()
    }

    suspend fun loadAppIcon(app: AppInfo): ProcessedAppIcon? {
        val key = app.componentKey
        iconCache.get(key)?.let { return it }

        inFlightIcons[key]?.let { return it.await() }

        val deferred = CompletableDeferred<ProcessedAppIcon?>()
        val raced = inFlightIcons.putIfAbsent(key, deferred)
        if (raced != null) {
            return raced.await()
        }

        return try {
            val result = withContext(iconDecodeDispatcher) {
                iconCache.get(key)?.let { return@withContext it }
                decodeAndCacheIcon(app)
            }
            deferred.complete(result)
            result
        } catch (t: Throwable) {
            deferred.complete(null)
            throw t
        } finally {
            inFlightIcons.remove(key, deferred)
        }
    }

    suspend fun preloadIcons(apps: List<AppInfo>) = withContext(iconPreloadDispatcher) {
        for (app in apps) {
            yield()
            if (iconCache.get(app.componentKey) != null) continue
            runCatching {
                loadAppIcon(app)
            }
        }
    }

    private fun decodeAndCacheIcon(app: AppInfo): ProcessedAppIcon? {
        // 2. Persistent disk cache under context.cacheDir (validated by app version)
        IconDiskCache.readProcessedIcon(context, app)?.let { fromDisk ->
            iconCache.put(app.componentKey, fromDisk)
            return fromDisk
        }

        // 3. Cold miss: read PackageManager, rasterize, analyze, and persist to disk
        val drawable = runCatching {
            val component = ComponentName(app.packageName, app.activityName)
            packageManager.getActivityIcon(component)
        }.getOrElse {
            runCatching { packageManager.getApplicationIcon(app.packageName) }.getOrNull()
        } ?: return null

        val processedWithBitmap = processDrawableIconWithBitmap(drawable)
        IconDiskCache.writeProcessedIcon(
            context = context,
            app = app,
            bitmap = processedWithBitmap.rawBitmap,
            iconType = processedWithBitmap.processed.iconType,
            averageColor = processedWithBitmap.processed.averageColor,
            dominantColor = processedWithBitmap.processed.dominantColor,
            isWhiteBorder = processedWithBitmap.processed.isWhiteBorder,
            whiteBorderGlyphColor = processedWithBitmap.processed.whiteBorderGlyphColor,
        )
        iconCache.put(app.componentKey, processedWithBitmap.processed)
        return processedWithBitmap.processed
    }

    fun getCachedIcon(componentKey: String): ProcessedAppIcon? = iconCache.get(componentKey)

    fun evictPackageIcons(packageName: String?) {
        if (packageName.isNullOrBlank()) return
        val prefix = "$packageName/"
        val keys = iconCache.snapshot().keys
        for (key in keys) {
            if (key.startsWith(prefix)) {
                iconCache.remove(key)
            }
        }
        UnclippedAppIconLoader.evictPackage(packageName = packageName, context = context)
        IconDiskCache.evictPackage(context, packageName)
    }

    fun clearIconCache() {
        iconCache.evictAll()
    }

    fun observePackageChanges(): Flow<Unit> = callbackFlow {
        observePackageChangeEvents().collect {
            trySend(Unit)
        }
    }

    fun observePackageChangeEvents(): Flow<PackageChangeEvent> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val changedPkg = intent?.data?.schemeSpecificPart
                if (!changedPkg.isNullOrBlank()) {
                    evictPackageIcons(changedPkg)
                }
                trySend(
                    PackageChangeEvent(
                        packageName = changedPkg,
                        action = intent?.action,
                    )
                )
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun isDefaultLauncher(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfo?.activityInfo?.packageName == context.packageName
    }

    fun launchApp(app: AppInfo): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openDefaultHomeSettings(): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(packageManager) != null) {
                return runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
            }
        }
        return false
    }

    fun openAppInfo(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun uninstallApp(packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openSystemWebSearch(): Boolean {
        return try {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://")).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            val resolveInfo = resolveDefaultActivitySafe(browserIntent)
            val pkg = resolveInfo?.activityInfo?.packageName

            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (!pkg.isNullOrEmpty() && pkg != context.packageName && pkg != "android") {
                    setPackage(pkg)
                }
            }
            context.startActivity(intent)
            true
        } catch (e: android.content.ActivityNotFoundException) {
            runCatching {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                true
            }.getOrDefault(false)
        } catch (e: Exception) {
            false
        }
    }

    suspend fun resolveDefaultDockApps(allApps: List<AppInfo>): List<AppInfo> =
        withContext(Dispatchers.IO) {
            if (allApps.isEmpty()) return@withContext emptyList()

            val slotDefinitions = listOf(
                // 1. Llamadas (Dialer)
                DockSlotQuery(
                    intents = listOf(
                        Intent(Intent.ACTION_DIAL),
                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
                    ),
                    fallbackKeywords = listOf("dialer", "phone", "telecom", "telefono"),
                ),
                // 2. Mensajes (Messaging)
                DockSlotQuery(
                    intents = listOf(
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
                        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                    ),
                    fallbackKeywords = listOf("messaging", "messages", "mms", "sms", "mensajes"),
                ),
                // 3. Navegador (Browser)
                DockSlotQuery(
                    intents = listOf(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://")).apply {
                            addCategory(Intent.CATEGORY_BROWSABLE)
                        },
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://")),
                    ),
                    fallbackKeywords = listOf("chrome", "browser", "firefox", "brave", "opera", "navegador"),
                ),
                // 4. Cámara (Camera)
                DockSlotQuery(
                    intents = listOf(
                        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                        Intent(MediaStore.ACTION_IMAGE_CAPTURE),
                    ),
                    fallbackKeywords = listOf("camera", "camara"),
                ),
            )

            val picked = mutableListOf<AppInfo>()
            val pickedKeys = HashSet<String>()

            for (slot in slotDefinitions) {
                val resolved = resolveSlotApp(slot, allApps, pickedKeys)
                if (resolved != null && pickedKeys.add(resolved.componentKey)) {
                    picked += resolved
                }
            }

            if (picked.size < LauncherPreferencesRepository.MAX_DOCK_APPS) {
                for (app in allApps) {
                    if (pickedKeys.add(app.componentKey)) {
                        picked += app
                        if (picked.size >= LauncherPreferencesRepository.MAX_DOCK_APPS) break
                    }
                }
            }

            picked.take(LauncherPreferencesRepository.MAX_DOCK_APPS)
        }

    private fun resolveSlotApp(
        slot: DockSlotQuery,
        allApps: List<AppInfo>,
        alreadyPicked: Set<String>,
    ): AppInfo? {
        // 1. Try default system handler via resolveActivity
        for (intent in slot.intents) {
            val defaultInfo = resolveDefaultActivitySafe(intent)
            val match = findMatchingApp(defaultInfo, allApps, alreadyPicked)
            if (match != null) return match
        }

        // 2. Fallback to queryIntentActivities when no unique default is configured
        for (intent in slot.intents) {
            val candidates = queryActivitiesSafe(intent)
            for (candidate in candidates) {
                val match = findMatchingApp(candidate, allApps, alreadyPicked)
                if (match != null) return match
            }
        }

        // 3. Safe keyword fallback inside launchable apps
        return allApps.firstOrNull { app ->
            app.componentKey !in alreadyPicked && slot.fallbackKeywords.any { keyword ->
                app.packageName.contains(keyword, ignoreCase = true) ||
                    app.label.contains(keyword, ignoreCase = true)
            }
        }
    }

    private fun resolveDefaultActivitySafe(intent: Intent): ResolveInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }.getOrNull()

    private fun queryActivitiesSafe(intent: Intent): List<ResolveInfo> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }.getOrDefault(emptyList())

    private fun findMatchingApp(
        resolveInfo: ResolveInfo?,
        allApps: List<AppInfo>,
        alreadyPicked: Set<String>,
    ): AppInfo? {
        val activityInfo = resolveInfo?.activityInfo ?: return null
        val pkg = activityInfo.packageName ?: return null
        val cls = activityInfo.name ?: return null

        // Ignore Android system disambiguation resolver or our own package
        if (pkg == "android" || pkg == context.packageName || cls.endsWith("ResolverActivity")) {
            return null
        }

        val exactKey = "$pkg/$cls"
        return allApps.firstOrNull {
            it.componentKey == exactKey && it.componentKey !in alreadyPicked
        } ?: allApps.firstOrNull {
            it.packageName == pkg && it.componentKey !in alreadyPicked
        }
    }

    private data class DockSlotQuery(
        val intents: List<Intent>,
        val fallbackKeywords: List<String>,
    )

    private data class ProcessedIconWithBitmap(
        val processed: ProcessedAppIcon,
        val rawBitmap: Bitmap,
    )

    internal fun processDrawableIcon(drawable: Drawable): ProcessedAppIcon =
        processDrawableIconWithBitmap(drawable).processed

    private fun processDrawableIconWithBitmap(drawable: Drawable): ProcessedIconWithBitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            val bitmap = Bitmap.createBitmap(
                ICON_RENDER_SIZE_PX,
                ICON_RENDER_SIZE_PX,
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, ICON_RENDER_SIZE_PX, ICON_RENDER_SIZE_PX)
            drawable.draw(canvas)
            val bgLayer = drawable.background
            val fgLayer = drawable.foreground
            val bgSample = bgLayer?.let { layer ->
                Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).also { sample ->
                    val bgCanvas = Canvas(sample)
                    val freshBg = layer.constantState?.newDrawable()?.mutate() ?: layer
                    freshBg.setBounds(0, 0, 48, 48)
                    freshBg.draw(bgCanvas)
                }
            }
            val fgSample = fgLayer?.let { layer ->
                Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).also { sample ->
                    val fgCanvas = Canvas(sample)
                    val freshFg = layer.constantState?.newDrawable()?.mutate() ?: layer
                    freshFg.setBounds(0, 0, 48, 48)
                    freshFg.draw(fgCanvas)
                }
            }
            val dominantColor = if (bgSample != null) {
                UnclippedAppIconLoader.extractDominantColor(bgSample)
            } else {
                UnclippedAppIconLoader.extractDominantColor(bitmap)
            }
            val whiteBorderAnalysis = if (bgSample != null || fgSample != null) {
                UnclippedAppIconLoader.analyzeAdaptiveWhiteBorder(
                    bgBitmap = bgSample,
                    fgBitmap = fgSample,
                    fallbackBg = dominantColor,
                )
            } else {
                UnclippedAppIconLoader.analyzeBitmapWhiteBorder(bitmap)
            }
            bgSample?.recycle()
            fgSample?.recycle()
            return ProcessedIconWithBitmap(
                processed = ProcessedAppIcon(
                    bitmap = bitmap.asImageBitmap(),
                    iconType = IconType.ADAPTIVE,
                    dominantColor = dominantColor,
                    isWhiteBorder = whiteBorderAnalysis.isWhiteBorder,
                    whiteBorderGlyphColor = whiteBorderAnalysis.glyphColor,
                ),
                rawBitmap = bitmap,
            )
        }

        val bitmap = drawableToBitmap(drawable, ICON_RENDER_SIZE_PX)
        val analysis = analyzeLegacyIconBitmap(bitmap)
        val dominantColor = UnclippedAppIconLoader.extractDominantColor(bitmap)
        val whiteBorderAnalysis = if (analysis.iconType == IconType.LEGACY_SOLID) {
            UnclippedAppIconLoader.analyzeBitmapWhiteBorder(bitmap)
        } else {
            UnclippedAppIconLoader.WhiteBorderBevelAnalysis(isWhiteBorder = false, glyphColor = null)
        }
        return ProcessedIconWithBitmap(
            processed = ProcessedAppIcon(
                bitmap = bitmap.asImageBitmap(),
                iconType = analysis.iconType,
                averageColor = analysis.averageColor,
                dominantColor = dominantColor,
                isWhiteBorder = whiteBorderAnalysis.isWhiteBorder,
                whiteBorderGlyphColor = whiteBorderAnalysis.glyphColor,
            ),
            rawBitmap = bitmap,
        )
    }

    private fun drawableToBitmap(drawable: Drawable, targetSizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            val argbBmp = if (bmp.config == Bitmap.Config.ARGB_8888) {
                bmp
            } else {
                bmp.copy(Bitmap.Config.ARGB_8888, false) ?: bmp
            }
            if (argbBmp.width <= targetSizePx && argbBmp.height <= targetSizePx) {
                return argbBmp
            }
            return Bitmap.createScaledBitmap(argbBmp, targetSizePx, targetSizePx, true)
        }

        val bitmap = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val ICON_RENDER_SIZE_PX = 144
        private const val CORNER_ALPHA_THRESHOLD = 200

        private val KNOWN_MESSAGING_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "org.thunderdog.challegram",
            "org.thoughtcrime.securesms",
            "com.facebook.orca",
            "com.facebook.mlite",
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.samsung.android.messaging",
            "com.sonyericsson.conversations",
            "com.oneplus.mms",
            "com.miui.mms",
            "com.motorola.messaging",
            "com.discord",
            "com.viber.voip",
            "jp.naver.line.android",
            "com.tencent.mm",
            "com.kakao.talk",
            "com.Slack",
            "com.microsoft.teams",
            "com.google.android.apps.dynamite",
            "com.skype.raider",
            "com.snapchat.android",
            "ch.threema.app",
            "im.vector.app",
            "com.wire",
        )

        internal fun classifyAppShapeCategory(
            applicationInfo: ApplicationInfo?,
            packageName: String? = applicationInfo?.packageName,
        ): AppShapeCategory {
            if (applicationInfo == null) return AppShapeCategory.DEFAULT
            @Suppress("DEPRECATION")
            val isLegacyGame = (applicationInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val isApi26Game = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                applicationInfo.category == ApplicationInfo.CATEGORY_GAME
            if (isApi26Game || isLegacyGame) {
                return AppShapeCategory.GAME
            }

            val resolvedPackage = packageName ?: applicationInfo.packageName
            if (!resolvedPackage.isNullOrBlank() && resolvedPackage in KNOWN_MESSAGING_PACKAGES) {
                return AppShapeCategory.MESSAGING
            }

            val systemFlags = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
            val isSystemFlag = (applicationInfo.flags and systemFlags) != 0
            val isSystemUtilityCategory = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                applicationInfo.category == ApplicationInfo.CATEGORY_ACCESSIBILITY
            if (isSystemFlag || isSystemUtilityCategory) {
                return AppShapeCategory.SYSTEM
            }

            val isApi26Social = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                applicationInfo.category == ApplicationInfo.CATEGORY_SOCIAL
            if (isApi26Social) {
                return AppShapeCategory.MESSAGING
            }

            return AppShapeCategory.DEFAULT
        }

        internal data class LegacyIconAnalysis(
            val iconType: IconType,
            val averageColor: Color? = null,
        )

        internal fun analyzeLegacyIconBitmap(bitmap: Bitmap): LegacyIconAnalysis {
            val w = bitmap.width
            val h = bitmap.height
            if (w <= 4 || h <= 4) {
                return LegacyIconAnalysis(IconType.LEGACY_TRANSPARENT)
            }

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

            val cornersOpaque =
                cornerOpaque(inset1X, inset2X, inset1Y, inset2Y) &&
                    cornerOpaque(w - 1 - inset1X, w - 1 - inset2X, inset1Y, inset2Y) &&
                    cornerOpaque(inset1X, inset2X, h - 1 - inset1Y, h - 1 - inset2Y) &&
                    cornerOpaque(w - 1 - inset1X, w - 1 - inset2X, h - 1 - inset1Y, h - 1 - inset2Y)

            if (cornersOpaque) {
                return LegacyIconAnalysis(iconType = IconType.LEGACY_SOLID)
            }

            val avgColor = computeAverageOpaqueColor(pixels, w, h)
            return LegacyIconAnalysis(
                iconType = IconType.LEGACY_TRANSPARENT,
                averageColor = avgColor,
            )
        }

        private fun computeAverageOpaqueColor(pixels: IntArray, w: Int, h: Int): Color? {
            val stepX = (w / 24).coerceAtLeast(1)
            val stepY = (h / 24).coerceAtLeast(1)

            var totalR = 0L
            var totalG = 0L
            var totalB = 0L
            var count = 0L

            var y = 0
            while (y < h) {
                val rowOffset = y * w
                var x = 0
                while (x < w) {
                    val pixel = pixels[rowOffset + x]
                    val alpha = (pixel ushr 24) and 0xFF
                    if (alpha > 140) {
                        totalR += (pixel ushr 16) and 0xFF
                        totalG += (pixel ushr 8) and 0xFF
                        totalB += pixel and 0xFF
                        count++
                    }
                    x += stepX
                }
                y += stepY
            }

            if (count == 0L) return null
            return Color(
                red = (totalR / count).toInt(),
                green = (totalG / count).toInt(),
                blue = (totalB / count).toInt(),
            )
        }
    }
}
