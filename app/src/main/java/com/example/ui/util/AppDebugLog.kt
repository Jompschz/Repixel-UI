package com.example.ui.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight in-memory circular ring-buffer logger (max [MAX_ENTRIES] lines) so diagnostic
 * logs can be inspected and copied directly from Settings without Logcat.
 */
object AppDebugLog {

    const val MAX_ENTRIES = 300

    private val lock = Any()
    private val buffer = ArrayDeque<String>(MAX_ENTRIES + 1)
    private val _entries = MutableStateFlow<List<String>>(emptyList())
    val entries: StateFlow<List<String>> = _entries.asStateFlow()

    private val timeFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat {
            return SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        }
    }

    fun log(tag: String, message: String) {
        val timestamp = timeFormatter.get()?.format(Date()).orEmpty()
        val line = "$timestamp [$tag] $message"
        val snapshot: List<String> = synchronized(lock) {
            if (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(line)
            buffer.toList()
        }
        _entries.value = snapshot
    }

    fun exportText(): String = synchronized(lock) {
        buffer.joinToString(separator = "\n")
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
        }
        _entries.value = emptyList()
    }
}
