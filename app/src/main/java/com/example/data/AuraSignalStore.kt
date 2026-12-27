package com.example.data

import com.example.model.AppAuraRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory store for per-package Aura signals (notification counts, priority flags,
 * media playback state, and quick-preview snippets) populated by [com.example.service.AuraNotificationListenerService].
 */
object AuraSignalStore {

    private val _records = MutableStateFlow<Map<String, AppAuraRecord>>(emptyMap())
    val records: StateFlow<Map<String, AppAuraRecord>> = _records.asStateFlow()

    fun replaceAll(recordsByPackage: Map<String, AppAuraRecord>) {
        _records.value = recordsByPackage.filterValues { record ->
            record.notificationCount > 0 || record.isMediaPlaying
        }
    }

    fun updateRecord(packageName: String, record: AppAuraRecord) {
        if (packageName.isBlank()) return
        _records.update { current ->
            val updated = current.toMutableMap()
            if (record.notificationCount <= 0 && !record.isMediaPlaying) {
                updated.remove(packageName)
            } else {
                updated[packageName] = record.copy(
                    notificationCount = record.notificationCount.coerceAtLeast(0),
                )
            }
            updated
        }
    }

    fun clearNotifications(packageName: String) {
        if (packageName.isBlank()) return
        _records.update { current ->
            val existing = current[packageName] ?: return@update current
            val updated = current.toMutableMap()
            if (existing.isMediaPlaying) {
                updated[packageName] = existing.copy(
                    notificationCount = 0,
                    isPriority = false,
                    latestTitle = null,
                    latestText = null,
                )
            } else {
                updated.remove(packageName)
            }
            updated
        }
    }

    fun clearAppAura(packageName: String) {
        if (packageName.isBlank()) return
        _records.update { current ->
            if (!current.containsKey(packageName)) return@update current
            current.toMutableMap().apply { remove(packageName) }
        }
    }

    fun clearAll() {
        _records.value = emptyMap()
    }
}
