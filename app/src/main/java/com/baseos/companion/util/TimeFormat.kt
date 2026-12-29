package com.baseos.companion.util

import com.baseos.companion.data.api.QuietHoursConfig
import java.util.Calendar
import java.util.Locale

object TimeFormat {
    fun clockNow(): String {
        val cal = Calendar.getInstance()
        return String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }

    fun formatTime12h(hour24: Int, minute: Int): String {
        val suffix = if (hour24 >= 12) "PM" else "AM"
        val h = when (val mod = hour24 % 12) {
            0 -> 12
            else -> mod
        }
        return String.format(Locale.US, "%d:%02d %s", h, minute, suffix)
    }

    fun formatRelativeAgo(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diffSec = ((nowMs - timestampMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60 -> "just now"
            diffSec < 3600 -> "${diffSec / 60} min ago"
            diffSec < 86_400 -> "${diffSec / 3600}h ago"
            else -> "${diffSec / 86_400}d ago"
        }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    /**
     * Checks whether `(hour, minute)` falls inside [config], properly handling overnight spans
     * like 23:00 -> 07:00.
     */
    fun isInQuietHours(config: QuietHoursConfig, hour: Int, minute: Int): Boolean {
        if (!config.enabled) return false
        val nowMin = hour * 60 + minute
        val startMin = config.startHour * 60 + config.startMinute
        val endMin = config.endHour * 60 + config.endMinute
        return when {
            startMin == endMin -> false
            startMin < endMin -> nowMin in startMin until endMin
            else -> nowMin >= startMin || nowMin < endMin
        }
    }

    fun isInQuietHoursNow(config: QuietHoursConfig): Boolean {
        val cal = Calendar.getInstance()
        return isInQuietHours(config, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }
}
