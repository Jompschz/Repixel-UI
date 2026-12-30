package com.example.search

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import java.util.Locale

/**
 * Static definition for a searchable Android system settings shortcut backed by real system
 * activity labels (via [PackageManager.resolveActivity]) with localizable `@StringRes` fallbacks.
 */
data class SystemSettingEntry(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val icon: ImageVector,
    val intentAction: String,
    val fallbackAction: String? = null,
    val keywords: List<String>,
)

/**
 * Zero-permission local search provider for common Android system settings using `Settings.ACTION_*`
 * intents.
 *
 * Resolves each entry's primary title dynamically from the device's own Settings app via
 * [PackageManager.resolveActivity] + `ResolveInfo.loadLabel(packageManager)` (cached per active
 * locale), falling back to `@StringRes titleRes` when unresolved. Normalizes queries (lowercase,
 * diacritic-insensitive) and ranks title matches strictly above bilingual (English & Spanish)
 * keyword matches. Returns an empty list for blank queries.
 */
class SystemSettingsSearchProvider(
    private val stringResolver: (Int) -> String,
    private val systemTitleResolver: (intentAction: String, fallbackAction: String?) -> String? = { _, _ -> null },
    private val localeSignatureProvider: () -> String = { Locale.getDefault().toLanguageTag() },
    override val isEnabled: Boolean = true,
    private val maxResults: Int = DEFAULT_MAX_RESULTS,
    private val entries: List<SystemSettingEntry> = DEFAULT_ENTRIES,
) : LocalSearchProvider {

    constructor(
        context: Context,
        isEnabled: Boolean = true,
        maxResults: Int = DEFAULT_MAX_RESULTS,
    ) : this(
        stringResolver = { resId -> context.getString(resId) },
        systemTitleResolver = { action, fallbackAction ->
            resolveSystemSettingLabelFromPackageManager(
                context = context,
                intentAction = action,
                fallbackAction = fallbackAction,
            )
        },
        localeSignatureProvider = { currentLocaleSignature(context) },
        isEnabled = isEnabled,
        maxResults = maxResults,
    )

    override val source: LocalSearchSource = LocalSearchSource.SETTINGS
    override val requiresPermission: Boolean = false
    override val isAvailable: Boolean
        get() = isEnabled

    @Volatile
    private var cachedTitlesByLocale: Pair<String, Map<String, String>>? = null

    override suspend fun search(query: String): List<LocalSearchResult> = searchSync(query)

    fun searchSync(query: String): List<LocalSearchResult.Setting> {
        val normalizedQuery = normalizeSearchText(query)
        if (normalizedQuery.isEmpty()) return emptyList()
        val compactQuery = normalizedQuery.replace("-", "").replace(" ", "")
        val resolvedTitles = resolveAllTitlesForCurrentLocale()

        val scored = ArrayList<LocalSearchResult.Setting>(entries.size)
        for (entry in entries) {
            val resolvedTitle = resolvedTitles[entry.id].orEmpty()
            val resolvedSubtitle = resolveText(entry.subtitleRes)
            val score = scoreSettingMatch(
                title = resolvedTitle,
                subtitle = resolvedSubtitle,
                keywords = entry.keywords,
                normalizedQuery = normalizedQuery,
                compactQuery = compactQuery,
            )
            if (score > 0 && resolvedTitle.isNotBlank()) {
                scored.add(
                    LocalSearchResult.Setting(
                        action = entry.intentAction,
                        title = resolvedTitle,
                        subtitle = resolvedSubtitle.takeIf { it.isNotBlank() },
                        icon = entry.icon,
                        fallbackAction = entry.fallbackAction,
                        score = score,
                        id = "setting:${entry.id}",
                    ),
                )
            }
        }

        scored.sortWith(
            compareByDescending<LocalSearchResult.Setting> { it.score }
                .thenBy { it.title.lowercase(Locale.ROOT) },
        )
        return scored.take(maxResults.coerceAtLeast(1))
    }

    private fun resolveAllTitlesForCurrentLocale(): Map<String, String> {
        val localeSig = runCatching { localeSignatureProvider() }.getOrDefault("")
        val cached = cachedTitlesByLocale
        if (cached != null && cached.first == localeSig) {
            return cached.second
        }
        val resolved = LinkedHashMap<String, String>(entries.size)
        for (entry in entries) {
            val systemLabel = runCatching {
                systemTitleResolver(entry.intentAction, entry.fallbackAction)
            }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            resolved[entry.id] = systemLabel ?: resolveText(entry.titleRes)
        }
        cachedTitlesByLocale = localeSig to resolved
        return resolved
    }

    private fun resolveText(@StringRes resId: Int): String =
        runCatching { stringResolver(resId) }.getOrDefault("").trim()

    private fun scoreSettingMatch(
        title: String,
        subtitle: String,
        keywords: List<String>,
        normalizedQuery: String,
        compactQuery: String,
    ): Int {
        val normalizedTitle = normalizeSearchText(title)
        val compactTitle = normalizedTitle.replace("-", "").replace(" ", "")

        if (normalizedTitle == normalizedQuery || (compactQuery.isNotEmpty() && compactTitle == compactQuery)) {
            return SCORE_EXACT_TITLE
        }
        if (normalizedTitle.startsWith(normalizedQuery) || (compactQuery.isNotEmpty() && compactTitle.startsWith(compactQuery))) {
            return SCORE_PREFIX_TITLE
        }

        val titleWords = normalizedTitle.split(SEARCH_WORD_SPLIT_REGEX)
        if (titleWords.any { word -> word.isNotEmpty() && word.startsWith(normalizedQuery) }) {
            return SCORE_WORD_PREFIX_TITLE
        }
        if (normalizedTitle.contains(normalizedQuery) || (compactQuery.length >= 2 && compactTitle.contains(compactQuery))) {
            return SCORE_CONTAINS_TITLE
        }

        var bestKeywordScore = 0
        for (rawKeyword in keywords) {
            val normalizedKeyword = normalizeSearchText(rawKeyword)
            if (normalizedKeyword.isEmpty()) continue
            val compactKeyword = normalizedKeyword.replace("-", "").replace(" ", "")

            val candidateScore = when {
                normalizedKeyword == normalizedQuery || (compactQuery.isNotEmpty() && compactKeyword == compactQuery) ->
                    SCORE_EXACT_KEYWORD
                normalizedKeyword.startsWith(normalizedQuery) || (compactQuery.isNotEmpty() && compactKeyword.startsWith(compactQuery)) ->
                    SCORE_PREFIX_KEYWORD
                normalizedKeyword.split(SEARCH_WORD_SPLIT_REGEX).any { word ->
                    word.isNotEmpty() && word.startsWith(normalizedQuery)
                } -> SCORE_WORD_PREFIX_KEYWORD
                normalizedKeyword.contains(normalizedQuery) -> SCORE_CONTAINS_KEYWORD
                else -> 0
            }
            if (candidateScore > bestKeywordScore) {
                bestKeywordScore = candidateScore
            }
        }
        if (bestKeywordScore > 0) return bestKeywordScore

        val normalizedSubtitle = normalizeSearchText(subtitle)
        if (normalizedSubtitle.split(SEARCH_WORD_SPLIT_REGEX).any { word ->
                word.isNotEmpty() && word.startsWith(normalizedQuery)
            } || normalizedSubtitle.contains(normalizedQuery)
        ) {
            return SCORE_SUBTITLE_MATCH
        }

        return 0
    }

    companion object {
        const val DEFAULT_MAX_RESULTS = 4

        private const val SCORE_EXACT_TITLE = 120
        private const val SCORE_PREFIX_TITLE = 100
        private const val SCORE_WORD_PREFIX_TITLE = 85
        private const val SCORE_CONTAINS_TITLE = 70
        private const val SCORE_EXACT_KEYWORD = 60
        private const val SCORE_PREFIX_KEYWORD = 50
        private const val SCORE_WORD_PREFIX_KEYWORD = 40
        private const val SCORE_CONTAINS_KEYWORD = 30
        private const val SCORE_SUBTITLE_MATCH = 15

        val DEFAULT_ENTRIES: List<SystemSettingEntry> = listOf(
            SystemSettingEntry(
                id = "wifi",
                titleRes = R.string.search_setting_wifi_title,
                subtitleRes = R.string.search_setting_wifi_subtitle,
                icon = Icons.Rounded.Wifi,
                intentAction = Settings.ACTION_WIFI_SETTINGS,
                keywords = listOf(
                    "wifi", "wi-fi", "wlan", "wireless", "internet", "network",
                    "red", "inalambrico", "conexion",
                ),
            ),
            SystemSettingEntry(
                id = "bluetooth",
                titleRes = R.string.search_setting_bluetooth_title,
                subtitleRes = R.string.search_setting_bluetooth_subtitle,
                icon = Icons.Rounded.Bluetooth,
                intentAction = Settings.ACTION_BLUETOOTH_SETTINGS,
                keywords = listOf(
                    "bluetooth", "bt", "headphones", "earbuds", "speaker", "devices", "pair",
                    "audifonos", "auriculares", "dispositivos", "emparejar", "conectar", "bocina",
                ),
            ),
            SystemSettingEntry(
                id = "network_internet",
                titleRes = R.string.search_setting_network_title,
                subtitleRes = R.string.search_setting_network_subtitle,
                icon = Icons.Rounded.SignalCellularAlt,
                intentAction = Settings.ACTION_WIRELESS_SETTINGS,
                keywords = listOf(
                    "network", "internet", "mobile data", "cellular", "sim", "hotspot", "tethering",
                    "vpn", "airplane mode", "red e internet", "red", "redes", "datos moviles",
                    "zona wifi", "modo avion", "compartir internet",
                ),
            ),
            SystemSettingEntry(
                id = "display",
                titleRes = R.string.search_setting_display_title,
                subtitleRes = R.string.search_setting_display_subtitle,
                icon = Icons.Rounded.Brightness6,
                intentAction = Settings.ACTION_DISPLAY_SETTINGS,
                keywords = listOf(
                    "display", "screen", "brightness", "dark mode", "dark theme", "night light",
                    "font", "timeout", "refresh rate", "pantalla", "pantalla y brillo", "brillo",
                    "modo oscuro", "tema oscuro", "fuente", "texto",
                ),
            ),
            SystemSettingEntry(
                id = "sound",
                titleRes = R.string.search_setting_sound_title,
                subtitleRes = R.string.search_setting_sound_subtitle,
                icon = Icons.Rounded.VolumeUp,
                intentAction = Settings.ACTION_SOUND_SETTINGS,
                keywords = listOf(
                    "sound", "volume", "vibration", "ringtone", "audio", "mute", "silent",
                    "do not disturb", "haptics", "sonido", "sonido y vibracion", "volumen",
                    "vibracion", "tono", "silencio", "no molestar",
                ),
            ),
            SystemSettingEntry(
                id = "battery",
                titleRes = R.string.search_setting_battery_title,
                subtitleRes = R.string.search_setting_battery_subtitle,
                icon = Icons.Rounded.BatteryChargingFull,
                intentAction = Intent.ACTION_POWER_USAGE_SUMMARY,
                fallbackAction = Settings.ACTION_BATTERY_SAVER_SETTINGS,
                keywords = listOf(
                    "battery", "power", "battery saver", "charging", "energy", "percentage",
                    "bateria", "ahorro de bateria", "energia", "carga", "porcentaje",
                ),
            ),
            SystemSettingEntry(
                id = "storage",
                titleRes = R.string.search_setting_storage_title,
                subtitleRes = R.string.search_setting_storage_subtitle,
                icon = Icons.Rounded.Storage,
                intentAction = Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
                keywords = listOf(
                    "storage", "space", "memory", "disk", "cache", "clean", "free up",
                    "almacenamiento", "espacio", "memoria", "archivos", "limpiar",
                ),
            ),
            SystemSettingEntry(
                id = "apps",
                titleRes = R.string.search_setting_apps_title,
                subtitleRes = R.string.search_setting_apps_subtitle,
                icon = Icons.Rounded.Apps,
                intentAction = Settings.ACTION_APPLICATION_SETTINGS,
                keywords = listOf(
                    "apps", "applications", "permissions", "default apps", "uninstall", "notifications",
                    "aplicaciones", "permisos", "desinstalar", "predeterminadas", "notificaciones",
                ),
            ),
            SystemSettingEntry(
                id = "location",
                titleRes = R.string.search_setting_location_title,
                subtitleRes = R.string.search_setting_location_subtitle,
                icon = Icons.Rounded.LocationOn,
                intentAction = Settings.ACTION_LOCATION_SOURCE_SETTINGS,
                keywords = listOf(
                    "location", "gps", "maps", "position", "ubicacion", "localizacion", "posicion",
                ),
            ),
            SystemSettingEntry(
                id = "security_privacy",
                titleRes = R.string.search_setting_security_title,
                subtitleRes = R.string.search_setting_security_subtitle,
                icon = Icons.Rounded.Security,
                intentAction = Settings.ACTION_SECURITY_SETTINGS,
                keywords = listOf(
                    "security", "privacy", "lock", "pin", "password", "fingerprint", "biometrics",
                    "face unlock", "seguridad", "seguridad y privacidad", "privacidad", "bloqueo",
                    "huella", "contrasena", "clave",
                ),
            ),
            SystemSettingEntry(
                id = "date_time",
                titleRes = R.string.search_setting_date_title,
                subtitleRes = R.string.search_setting_date_subtitle,
                icon = Icons.Rounded.Schedule,
                intentAction = Settings.ACTION_DATE_SETTINGS,
                keywords = listOf(
                    "date", "time", "clock", "timezone", "24 hour", "fecha", "fecha y hora",
                    "hora", "reloj", "zona horaria", "horario",
                ),
            ),
            SystemSettingEntry(
                id = "language_keyboard",
                titleRes = R.string.search_setting_language_title,
                subtitleRes = R.string.search_setting_language_subtitle,
                icon = Icons.Rounded.Language,
                intentAction = Settings.ACTION_LOCALE_SETTINGS,
                keywords = listOf(
                    "language", "languages", "locale", "keyboard", "input", "region", "spanish",
                    "english", "idioma", "idioma y teclado", "idiomas", "teclado", "lenguaje",
                    "escritura",
                ),
            ),
            SystemSettingEntry(
                id = "accessibility",
                titleRes = R.string.search_setting_accessibility_title,
                subtitleRes = R.string.search_setting_accessibility_subtitle,
                icon = Icons.Rounded.AccessibilityNew,
                intentAction = Settings.ACTION_ACCESSIBILITY_SETTINGS,
                keywords = listOf(
                    "accessibility", "talkback", "captions", "magnification", "hearing", "vision",
                    "contrast", "accesibilidad", "subtitulos", "lupa", "contraste",
                ),
            ),
            SystemSettingEntry(
                id = "developer_options",
                titleRes = R.string.search_setting_developer_title,
                subtitleRes = R.string.search_setting_developer_subtitle,
                icon = Icons.Rounded.DeveloperMode,
                intentAction = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                keywords = listOf(
                    "developer", "developer options", "dev", "adb", "usb debugging", "debug",
                    "animations", "desarrollador", "opciones de desarrollador", "depuracion",
                    "programador",
                ),
            ),
            SystemSettingEntry(
                id = "about_phone",
                titleRes = R.string.search_setting_about_title,
                subtitleRes = R.string.search_setting_about_subtitle,
                icon = Icons.Rounded.Info,
                intentAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
                keywords = listOf(
                    "about", "about phone", "device info", "phone", "model", "android version",
                    "imei", "serial", "build", "informacion", "informacion del telefono",
                    "acerca del telefono", "dispositivo", "modelo", "version",
                ),
            ),
        )
    }
}

private fun currentLocaleSignature(context: Context): String =
    runCatching {
        context.resources.configuration.locales.toLanguageTags()
    }.getOrDefault(Locale.getDefault().toLanguageTag())

/**
 * Resolves the real localized label of a system Settings destination using
 * [PackageManager.resolveActivity] + `ResolveInfo.loadLabel(packageManager)`.
 * Returns `null` if no activity resolves or an error occurs so callers can fall back cleanly.
 */
fun resolveSystemSettingLabelFromPackageManager(
    context: Context,
    intentAction: String,
    fallbackAction: String? = null,
): String? {
    val pm = runCatching { context.packageManager }.getOrNull() ?: return null
    val candidates = buildList {
        if (intentAction.isNotBlank()) add(intentAction)
        if (!fallbackAction.isNullOrBlank() && fallbackAction != intentAction) add(fallbackAction)
    }
    for (candidateAction in candidates) {
        val label = runCatching {
            val intent = Intent(candidateAction)
            val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, 0)
            }
            resolveInfo?.loadLabel(pm)?.toString()?.trim()
        }.getOrNull()
        if (!label.isNullOrEmpty()) {
            return label
        }
    }
    return null
}

/**
 * Resolves the display title for a [SystemSettingEntry], preferring the real localized label from
 * the device's Settings app via [PackageManager] and falling back to `@StringRes titleRes`.
 */
fun resolveSystemSettingTitle(
    context: Context,
    entry: SystemSettingEntry,
): String = resolveSystemSettingLabelFromPackageManager(
    context = context,
    intentAction = entry.intentAction,
    fallbackAction = entry.fallbackAction,
) ?: runCatching { context.getString(entry.titleRes) }.getOrDefault("").trim()

/**
 * Safely launches an Android system settings screen using [action], falling back to
 * [fallbackAction] and finally [Settings.ACTION_SETTINGS] if the device does not support or
 * restricts the target screen.
 */
fun launchSystemSetting(
    context: Context,
    action: String,
    fallbackAction: String? = null,
): Boolean {
    val candidates = buildList {
        if (action.isNotBlank()) add(action)
        if (!fallbackAction.isNullOrBlank() && fallbackAction != action) add(fallbackAction)
        if (Settings.ACTION_SETTINGS != action && Settings.ACTION_SETTINGS != fallbackAction) {
            add(Settings.ACTION_SETTINGS)
        }
    }
    for (candidateAction in candidates) {
        try {
            val intent = Intent(candidateAction).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (_: ActivityNotFoundException) {
            // Try next fallback
        } catch (_: SecurityException) {
            // Some OEMs restrict specific settings actions; try fallback
        } catch (_: Exception) {
            // Never crash the launcher
        }
    }
    return false
}
