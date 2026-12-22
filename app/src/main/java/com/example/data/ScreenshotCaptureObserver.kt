package com.example.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/**
 * Registers a [ContentObserver] on [MediaStore.Images.Media.EXTERNAL_CONTENT_URI] while the
 * "Capturar fondo" screen is active and invokes [onScreenshotDetected] as soon as a fresh,
 * finalized screenshot image is saved by the system.
 */
class ScreenshotCaptureObserver(
    private val context: Context,
    private val scope: CoroutineScope,
    private val sessionStartTimeMs: Long = System.currentTimeMillis(),
    private val onScreenshotDetected: suspend (Uri) -> Boolean,
) {
    private val contentResolver: ContentResolver =
        (context.applicationContext ?: context).contentResolver
    private val completed = AtomicBoolean(false)
    private var pendingRetryJob: Job? = null
    private var isRegistered = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            onChange(selfChange, null)
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            if (completed.get()) return
            handleMediaChange(uri)
        }
    }

    fun register() {
        if (isRegistered) return
        isRegistered = true
        runCatching {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                observer,
            )
        }
    }

    fun unregister() {
        pendingRetryJob?.cancel()
        pendingRetryJob = null
        if (!isRegistered) return
        isRegistered = false
        runCatching {
            contentResolver.unregisterContentObserver(observer)
        }
    }

    private fun handleMediaChange(changedUri: Uri?) {
        scope.launch(Dispatchers.IO) {
            if (completed.get()) return@launch
            val resolution = resolveLatestScreenshot(
                contentResolver = contentResolver,
                changedUri = changedUri,
                sessionStartTimeMs = sessionStartTimeMs,
            )
            when (resolution) {
                is ScreenshotQueryResult.Found -> {
                    if (completed.compareAndSet(false, true)) {
                        val handled = onScreenshotDetected(resolution.uri)
                        if (!handled) {
                            completed.set(false)
                            scheduleRetry(changedUri)
                        }
                    }
                }

                ScreenshotQueryResult.Pending -> {
                    scheduleRetry(changedUri)
                }

                ScreenshotQueryResult.None -> Unit
            }
        }
    }

    private fun scheduleRetry(changedUri: Uri?) {
        if (completed.get()) return
        pendingRetryJob?.cancel()
        pendingRetryJob = scope.launch(Dispatchers.IO) {
            delay(PENDING_RETRY_DELAY_MS)
            if (completed.get()) return@launch
            val resolution = resolveLatestScreenshot(
                contentResolver = contentResolver,
                changedUri = changedUri,
                sessionStartTimeMs = sessionStartTimeMs,
            )
            if (resolution is ScreenshotQueryResult.Found && completed.compareAndSet(false, true)) {
                val handled = onScreenshotDetected(resolution.uri)
                if (!handled) {
                    completed.set(false)
                }
            }
        }
    }

    sealed interface ScreenshotQueryResult {
        data class Found(val uri: Uri) : ScreenshotQueryResult
        data object Pending : ScreenshotQueryResult
        data object None : ScreenshotQueryResult
    }

    companion object {
        private const val RECENT_TOLERANCE_MS = 5_000L
        private const val PENDING_RETRY_DELAY_MS = 350L

        internal fun matchesScreenshotMetadata(
            displayName: String?,
            relativePath: String?,
            dataPath: String?,
            dateAddedSec: Long,
            dateModifiedSec: Long,
            isPending: Int,
            sessionStartTimeMs: Long,
        ): Boolean {
            if (isPending != 0) return false
            val eventTimeMs = max(dateAddedSec * 1_000L, dateModifiedSec * 1_000L)
            if (eventTimeMs < sessionStartTimeMs - RECENT_TOLERANCE_MS) return false

            val nameMatch = displayName?.contains("Screenshot", ignoreCase = true) == true
            val relativeMatch = relativePath?.contains("Screenshot", ignoreCase = true) == true
            val legacyPathMatch = dataPath?.contains("Screenshot", ignoreCase = true) == true
            return nameMatch || relativeMatch || legacyPathMatch
        }

        internal suspend fun resolveLatestScreenshot(
            contentResolver: ContentResolver,
            changedUri: Uri?,
            sessionStartTimeMs: Long,
        ): ScreenshotQueryResult = withContext(Dispatchers.IO) {
            if (changedUri != null &&
                changedUri != MediaStore.Images.Media.EXTERNAL_CONTENT_URI &&
                changedUri.toString().startsWith(MediaStore.Images.Media.EXTERNAL_CONTENT_URI.toString())
            ) {
                queryCursorForScreenshot(
                    contentResolver = contentResolver,
                    queryUri = changedUri,
                    sortOrder = null,
                    sessionStartTimeMs = sessionStartTimeMs,
                ).let { specificResult ->
                    if (specificResult !is ScreenshotQueryResult.None) {
                        return@withContext specificResult
                    }
                }
            }

            queryCursorForScreenshot(
                contentResolver = contentResolver,
                queryUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC",
                sessionStartTimeMs = sessionStartTimeMs,
            )
        }

        @Suppress("DEPRECATION")
        private fun queryCursorForScreenshot(
            contentResolver: ContentResolver,
            queryUri: Uri,
            sortOrder: String?,
            sessionStartTimeMs: Long,
        ): ScreenshotQueryResult {
            val projection = buildList {
                add(MediaStore.Images.Media._ID)
                add(MediaStore.Images.Media.DISPLAY_NAME)
                add(MediaStore.Images.Media.DATE_ADDED)
                add(MediaStore.Images.Media.DATE_MODIFIED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Images.Media.RELATIVE_PATH)
                    add(MediaStore.Images.Media.IS_PENDING)
                } else {
                    add(MediaStore.Images.Media.DATA)
                }
            }.toTypedArray()

            return runCatching {
                contentResolver.query(queryUri, projection, null, null, sortOrder)?.use { cursor ->
                    inspectCursor(cursor, sessionStartTimeMs)
                } ?: ScreenshotQueryResult.None
            }.getOrDefault(ScreenshotQueryResult.None)
        }

        @Suppress("DEPRECATION")
        private fun inspectCursor(
            cursor: Cursor,
            sessionStartTimeMs: Long,
        ): ScreenshotQueryResult {
            val idIdx = cursor.getColumnIndex(MediaStore.Images.Media._ID)
            val nameIdx = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
            val addedIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
            val modifiedIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
            val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            } else {
                -1
            }
            val pendingIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Images.Media.IS_PENDING)
            } else {
                -1
            }
            val dataIdx = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Images.Media.DATA)
            } else {
                -1
            }

            var sawPendingCandidate = false
            var checked = 0
            while (cursor.moveToNext() && checked < 15) {
                checked++
                val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                val displayName = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                val relativePath = if (relPathIdx >= 0) cursor.getString(relPathIdx) else null
                val dataPath = if (dataIdx >= 0) cursor.getString(dataIdx) else null
                val dateAdded = if (addedIdx >= 0) cursor.getLong(addedIdx) else 0L
                val dateModified = if (modifiedIdx >= 0) cursor.getLong(modifiedIdx) else 0L
                val isPending = if (pendingIdx >= 0) cursor.getInt(pendingIdx) else 0

                val looksLikeScreenshot =
                    displayName?.contains("Screenshot", ignoreCase = true) == true ||
                        relativePath?.contains("Screenshot", ignoreCase = true) == true ||
                        dataPath?.contains("Screenshot", ignoreCase = true) == true
                val eventTimeMs = max(dateAdded * 1_000L, dateModified * 1_000L)
                if (looksLikeScreenshot && isPending != 0 && eventTimeMs >= sessionStartTimeMs - RECENT_TOLERANCE_MS) {
                    sawPendingCandidate = true
                    continue
                }

                if (matchesScreenshotMetadata(
                        displayName = displayName,
                        relativePath = relativePath,
                        dataPath = dataPath,
                        dateAddedSec = dateAdded,
                        dateModifiedSec = dateModified,
                        isPending = isPending,
                        sessionStartTimeMs = sessionStartTimeMs,
                    )
                ) {
                    val itemUri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    return ScreenshotQueryResult.Found(itemUri)
                }
            }

            return if (sawPendingCandidate) {
                ScreenshotQueryResult.Pending
            } else {
                ScreenshotQueryResult.None
            }
        }
    }
}
