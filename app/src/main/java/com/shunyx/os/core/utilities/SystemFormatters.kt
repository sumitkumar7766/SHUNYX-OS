package com.shunyx.os.core.utilities

import com.shunyx.os.domain.model.ClockFormatMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object SystemFormatters {
    private val time24WithSeconds = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ENGLISH)
    private val time24NoSeconds = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val time12WithSeconds = DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.ENGLISH)
    private val time12NoSeconds = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
    private val dateFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)

    fun resolveUse24Hour(mode: ClockFormatMode, systemIs24Hour: Boolean): Boolean =
        when (mode) {
            ClockFormatMode.SYSTEM -> systemIs24Hour
            ClockFormatMode.HOUR_24 -> true
            ClockFormatMode.HOUR_12 -> false
        }

    fun formatClockTime(
        time: LocalTime,
        use24Hour: Boolean,
        includeSeconds: Boolean = true
    ): String {
        val formatter = when {
            use24Hour && includeSeconds -> time24WithSeconds
            use24Hour -> time24NoSeconds
            includeSeconds -> time12WithSeconds
            else -> time12NoSeconds
        }
        return time.format(formatter).uppercase(Locale.ENGLISH)
    }

    fun formatClockDate(date: LocalDate): String =
        date.format(dateFormatter)

    fun formatBytes(bytes: Long?): String {
        if (bytes == null || bytes < 0L) return "UNAVAILABLE"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = -1
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return String.format(Locale.ENGLISH, "%.1f %s", value, units[unitIndex])
    }

    fun formatPercent(used: Long?, total: Long?): Int? {
        if (used == null || total == null || total <= 0L || used < 0L) return null
        val pct = ((used.toDouble() / total.toDouble()) * 100.0).toInt()
        return pct.coerceIn(0, 100)
    }

    fun formatUptime(elapsedMillis: Long?): String {
        if (elapsedMillis == null || elapsedMillis < 0L) return "UNAVAILABLE"
        val totalSeconds = elapsedMillis / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return if (days > 0) {
            String.format(Locale.ENGLISH, "%dd %02d:%02d:%02d", days, hours, minutes, seconds)
        } else {
            String.format(Locale.ENGLISH, "%02d:%02d:%02d", hours, minutes, seconds)
        }
    }
}
