package com.example.data

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import com.example.model.IconType
import com.example.model.ProcessedAppIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import kotlin.math.roundToInt

class InstalledAppsRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    // Thread-safe LRU cache holding processed 144x144 app icons for 120 FPS scrolling
    private val iconCache = object : LruCache<String, ProcessedAppIcon>(180) {}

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
        iconCache.get(app.componentKey)?.let { return it }

        return withContext(Dispatchers.IO) {
            iconCache.get(app.componentKey)?.let { return@withContext it }

            val drawable = runCatching {
                val component = ComponentName(app.packageName, app.activityName)
                packageManager.getActivityIcon(component)
            }.getOrElse {
                runCatching { packageManager.getApplicationIcon(app.packageName) }.getOrNull()
            } ?: return@withContext null

            val processed = processDrawableIcon(drawable)
            iconCache.put(app.componentKey, processed)
            processed
        }
    }

    fun getCachedIcon(componentKey: String): ProcessedAppIcon? = iconCache.get(componentKey)

    fun clearIconCache() {
        iconCache.evictAll()
    }

    fun observePackageChanges(): Flow<Unit> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                clearIconCache()
                trySend(Unit)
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
        return launchAppWithOutcome(
            app = app,
            freeformEnabled = false,
            selectedFreeformPackages = emptySet(),
            fallbackToNormal = true,
            forceNormal = false,
            reorderToFront = false,
        ) != AppLaunchOutcome.FAILED
    }

    fun launchAppWithOutcome(
        app: AppInfo,
        freeformEnabled: Boolean,
        selectedFreeformPackages: Set<String>,
        fallbackToNormal: Boolean = true,
        forceNormal: Boolean = false,
        reorderToFront: Boolean = false,
    ): AppLaunchOutcome {
        return FreeformLaunchHelper.launchApp(
            context = context,
            app = app,
            freeformEnabled = freeformEnabled,
            selectedPackages = selectedFreeformPackages,
            fallbackToNormal = fallbackToNormal,
            forceNormal = forceNormal,
            reorderToFront = reorderToFront,
        )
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

    internal fun processDrawableIcon(drawable: Drawable): ProcessedAppIcon {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            val bitmap = Bitmap.createBitmap(
                ICON_RENDER_SIZE_PX,
                ICON_RENDER_SIZE_PX,
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, ICON_RENDER_SIZE_PX, ICON_RENDER_SIZE_PX)
            drawable.draw(canvas)
            return ProcessedAppIcon(
                bitmap = bitmap.asImageBitmap(),
                iconType = IconType.ADAPTIVE,
            )
        }

        val bitmap = drawableToBitmap(drawable, ICON_RENDER_SIZE_PX)
        val analysis = analyzeLegacyIconBitmap(bitmap)
        return ProcessedAppIcon(
            bitmap = bitmap.asImageBitmap(),
            iconType = analysis.iconType,
            averageColor = analysis.averageColor,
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

            val inset1X = (w * 0.08f).roundToInt().coerceIn(1, (w / 4).coerceAtLeast(1))
            val inset2X = (w * 0.14f).roundToInt().coerceIn(inset1X, (w / 3).coerceAtLeast(inset1X))
            val inset1Y = (h * 0.08f).roundToInt().coerceIn(1, (h / 4).coerceAtLeast(1))
            val inset2Y = (h * 0.14f).roundToInt().coerceIn(inset1Y, (h / 3).coerceAtLeast(inset1Y))

            val cornersOpaque = listOf(
                // Top-left region
                listOf(inset1X to inset1Y, inset2X to inset2Y, inset1X to inset2Y, inset2X to inset1Y),
                // Top-right region
                listOf(
                    (w - 1 - inset1X) to inset1Y,
                    (w - 1 - inset2X) to inset2Y,
                    (w - 1 - inset1X) to inset2Y,
                    (w - 1 - inset2X) to inset1Y,
                ),
                // Bottom-left region
                listOf(
                    inset1X to (h - 1 - inset1Y),
                    inset2X to (h - 1 - inset2Y),
                    inset1X to (h - 1 - inset2Y),
                    inset2X to (h - 1 - inset1Y),
                ),
                // Bottom-right region
                listOf(
                    (w - 1 - inset1X) to (h - 1 - inset1Y),
                    (w - 1 - inset2X) to (h - 1 - inset2Y),
                    (w - 1 - inset1X) to (h - 1 - inset2Y),
                    (w - 1 - inset2X) to (h - 1 - inset1Y),
                ),
            ).all { samples ->
                val opaqueCount = samples.count { (x, y) ->
                    android.graphics.Color.alpha(bitmap.getPixel(x, y)) > CORNER_ALPHA_THRESHOLD
                }
                opaqueCount >= 3
            }

            if (cornersOpaque) {
                return LegacyIconAnalysis(iconType = IconType.LEGACY_SOLID)
            }

            val avgColor = computeAverageOpaqueColor(bitmap)
            return LegacyIconAnalysis(
                iconType = IconType.LEGACY_TRANSPARENT,
                averageColor = avgColor,
            )
        }

        private fun computeAverageOpaqueColor(bitmap: Bitmap): Color? {
            val w = bitmap.width
            val h = bitmap.height
            val stepX = (w / 24).coerceAtLeast(1)
            val stepY = (h / 24).coerceAtLeast(1)

            var totalR = 0L
            var totalG = 0L
            var totalB = 0L
            var count = 0L

            var y = 0
            while (y < h) {
                var x = 0
                while (x < w) {
                    val pixel = bitmap.getPixel(x, y)
                    val alpha = android.graphics.Color.alpha(pixel)
                    if (alpha > 140) {
                        totalR += android.graphics.Color.red(pixel)
                        totalG += android.graphics.Color.green(pixel)
                        totalB += android.graphics.Color.blue(pixel)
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
