package com.example.service

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.AuraSignalStore
import com.example.model.AppAuraRecord
import java.lang.ref.WeakReference

/**
 * Listens to active system notifications and media playback sessions to drive Aura icon halos,
 * priority highlights, background media breathing, and quick-preview actions.
 */
class AuraNotificationListenerService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private val trackedControllers = mutableListOf<Pair<MediaController, MediaController.Callback>>()

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        updateTrackedMediaControllers(controllers.orEmpty())
        refreshAllSignals()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = WeakReference(this)
        isServiceConnected = true
        registerMediaSessionMonitoring()
        refreshAllSignals()
    }

    override fun onListenerDisconnected() {
        unregisterMediaSessionMonitoring()
        isServiceConnected = false
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        AuraSignalStore.clearAll()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        unregisterMediaSessionMonitoring()
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        isServiceConnected = false
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshAllSignals()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshAllSignals()
    }

    private fun registerMediaSessionMonitoring() {
        unregisterMediaSessionMonitoring()
        val msm = getSystemService(MediaSessionManager::class.java) ?: return
        mediaSessionManager = msm
        val componentName = listenerComponentName(this)
        runCatching {
            msm.addOnActiveSessionsChangedListener(activeSessionsListener, componentName)
            val initialControllers = msm.getActiveSessions(componentName)
            updateTrackedMediaControllers(initialControllers)
        }.onFailure { err ->
            Log.w(TAG, "Unable to attach MediaSessionManager listener", err)
        }
    }

    private fun unregisterMediaSessionMonitoring() {
        val msm = mediaSessionManager
        if (msm != null) {
            runCatching { msm.removeOnActiveSessionsChangedListener(activeSessionsListener) }
        }
        mediaSessionManager = null
        clearTrackedControllers()
    }

    private fun clearTrackedControllers() {
        trackedControllers.forEach { (controller, callback) ->
            runCatching { controller.unregisterCallback(callback) }
        }
        trackedControllers.clear()
    }

    private fun updateTrackedMediaControllers(controllers: List<MediaController>) {
        clearTrackedControllers()
        controllers.forEach { controller ->
            val callback = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    refreshAllSignals()
                }
            }
            runCatching {
                controller.registerCallback(callback)
                trackedControllers.add(controller to callback)
            }
        }
    }

    private fun refreshAllSignals() {
        val notifications = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val activePlaybackStatesByPackage = mutableMapOf<String, Int>()
        trackedControllers.forEach { (controller, _) ->
            val pkg = controller.packageName
            if (!pkg.isNullOrBlank() && pkg != packageName) {
                val state = controller.playbackState?.state ?: PlaybackState.STATE_NONE
                val existing = activePlaybackStatesByPackage[pkg]
                if (existing != PlaybackState.STATE_PLAYING) {
                    activePlaybackStatesByPackage[pkg] = state
                }
            }
        }

        val updatedMap = computeAuraRecords(
            selfPackageName = packageName,
            notifications = notifications,
            mediaControllerStatesByPackage = activePlaybackStatesByPackage,
        )
        AuraSignalStore.replaceAll(updatedMap)
    }

    private fun dismissPackageNotifications(targetPackageName: String) {
        if (targetPackageName.isBlank()) return
        val currentNotifications = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        currentNotifications
            .filter { sbn ->
                sbn.packageName == targetPackageName &&
                    sbn.isClearable &&
                    !isMediaNotification(sbn.notification)
            }
            .forEach { sbn ->
                runCatching { cancelNotification(sbn.key) }
            }
        refreshAllSignals()
    }

    companion object {
        private const val TAG = "AuraNotificationSvc"

        @Volatile
        private var isServiceConnected: Boolean = false

        @Volatile
        private var activeInstance: WeakReference<AuraNotificationListenerService>? = null

        fun listenerComponentName(context: Context): ComponentName =
            ComponentName(context, AuraNotificationListenerService::class.java)

        fun isNotificationAccessEnabled(context: Context): Boolean {
            if (isServiceConnected) return true
            val component = listenerComponentName(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val nm = context.getSystemService(NotificationManager::class.java)
                val granted = runCatching { nm?.isNotificationListenerAccessGranted(component) }.getOrNull()
                if (granted != null) return granted
            }
            val flatEnabled = runCatching {
                Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            }.getOrNull().orEmpty()
            if (flatEnabled.isBlank()) return false
            return flatEnabled.split(":").any { entry ->
                ComponentName.unflattenFromString(entry) == component
            }
        }

        fun openNotificationAccessSettings(context: Context): Boolean {
            val listenerIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val openedListenerSettings = runCatching {
                context.startActivity(listenerIntent)
                true
            }.getOrDefault(false)
            if (openedListenerSettings) return true

            val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(fallbackIntent)
                true
            }.getOrDefault(false)
        }

        fun cancelNotificationsForPackage(packageName: String) {
            activeInstance?.get()?.dismissPackageNotifications(packageName)
        }

        internal fun computeAuraRecords(
            selfPackageName: String,
            notifications: List<StatusBarNotification>,
            mediaControllerStatesByPackage: Map<String, Int>,
        ): Map<String, AppAuraRecord> {
            val groupedByPkg = notifications
                .filter { it.packageName.isNotBlank() && it.packageName != selfPackageName }
                .groupBy { it.packageName }

            val allPackages = (groupedByPkg.keys + mediaControllerStatesByPackage.keys).distinct()
            val result = mutableMapOf<String, AppAuraRecord>()

            for (pkg in allPackages) {
                val pkgNotifications = groupedByPkg[pkg].orEmpty()
                val mediaNotifications = pkgNotifications.filter { isMediaNotification(it.notification) }
                val regularRaw = pkgNotifications.filterNot { isMediaNotification(it.notification) }

                val nonSummaryRegular = regularRaw.filter {
                    (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
                }
                val countableRegular = if (nonSummaryRegular.isNotEmpty()) {
                    nonSummaryRegular
                } else {
                    regularRaw
                }

                val notificationCount = countableRegular.size
                val isPriority = regularRaw.any { isPriorityNotification(it.notification) }

                val controllerState = mediaControllerStatesByPackage[pkg]
                val isMediaPlaying = when {
                    controllerState != null -> controllerState == PlaybackState.STATE_PLAYING
                    else -> mediaNotifications.isNotEmpty()
                }

                if (notificationCount <= 0 && !isMediaPlaying) continue

                val latestSbn = countableRegular.maxByOrNull { it.postTime }
                val extras = latestSbn?.notification?.extras
                val latestTitle = (
                    extras?.getCharSequence(Notification.EXTRA_TITLE)
                        ?: extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
                    )?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                val latestText = (
                    extras?.getCharSequence(Notification.EXTRA_TEXT)
                        ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    )?.toString()?.trim()?.takeIf { it.isNotEmpty() }

                result[pkg] = AppAuraRecord(
                    notificationCount = notificationCount,
                    isPriority = isPriority,
                    isMediaPlaying = isMediaPlaying,
                    latestTitle = latestTitle,
                    latestText = latestText,
                )
            }

            return result
        }

        internal fun isPriorityNotification(notification: Notification): Boolean {
            if (notification.category == Notification.CATEGORY_MESSAGE ||
                notification.category == Notification.CATEGORY_CALL
            ) {
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !notification.shortcutId.isNullOrBlank()) {
                return true
            }
            val extras = notification.extras ?: return false
            if (!extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE).isNullOrBlank()) {
                return true
            }
            val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
            return template.contains("MessagingStyle", ignoreCase = true)
        }

        internal fun isMediaNotification(notification: Notification): Boolean {
            if (notification.category == Notification.CATEGORY_TRANSPORT) return true
            val extras = notification.extras ?: return false
            if (extras.containsKey(Notification.EXTRA_MEDIA_SESSION)) return true
            val template = extras.getString(Notification.EXTRA_TEMPLATE).orEmpty()
            return template.contains("MediaStyle", ignoreCase = true)
        }
    }
}
