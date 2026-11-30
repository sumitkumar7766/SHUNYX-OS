package com.shunyx.os.core.utilities

import com.shunyx.os.domain.model.ClockFormatMode
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemFormattersTest {

    @Test
    fun formatBytes_handlesNullNegativeAndUnits() {
        assertEquals("UNAVAILABLE", SystemFormatters.formatBytes(null))
        assertEquals("UNAVAILABLE", SystemFormatters.formatBytes(-1L))
        assertEquals("512 B", SystemFormatters.formatBytes(512L))
        assertEquals("2.0 KB", SystemFormatters.formatBytes(2048L))
        assertEquals("4.0 GB", SystemFormatters.formatBytes(4L * 1024L * 1024L * 1024L))
    }

    @Test
    fun formatPercent_guardsInvalidInputs() {
        assertNull(SystemFormatters.formatPercent(null, 100L))
        assertNull(SystemFormatters.formatPercent(10L, 0L))
        assertNull(SystemFormatters.formatPercent(-1L, 100L))
        assertEquals(50, SystemFormatters.formatPercent(50L, 100L))
        assertEquals(100, SystemFormatters.formatPercent(150L, 100L))
    }

    @Test
    fun formatUptime_formatsHoursAndDays() {
        assertEquals("UNAVAILABLE", SystemFormatters.formatUptime(null))
        assertEquals("UNAVAILABLE", SystemFormatters.formatUptime(-5L))
        assertEquals("03:26:18", SystemFormatters.formatUptime(((3 * 3600) + (26 * 60) + 18) * 1000L))
        assertEquals("1d 02:03:04", SystemFormatters.formatUptime(((26 * 3600) + (3 * 60) + 4) * 1000L))
    }

    @Test
    fun resolveUse24Hour_respectsAllModes() {
        assertTrue(SystemFormatters.resolveUse24Hour(ClockFormatMode.SYSTEM, systemIs24Hour = true))
        assertFalse(SystemFormatters.resolveUse24Hour(ClockFormatMode.SYSTEM, systemIs24Hour = false))
        assertTrue(SystemFormatters.resolveUse24Hour(ClockFormatMode.HOUR_24, systemIs24Hour = false))
        assertFalse(SystemFormatters.resolveUse24Hour(ClockFormatMode.HOUR_12, systemIs24Hour = true))
    }

    @Test
    fun formatClockTimeAndDate_formatsDeterministically() {
        val time = LocalTime.of(20, 27, 46)
        assertEquals("20:27:46", SystemFormatters.formatClockTime(time, use24Hour = true, includeSeconds = true))
        assertEquals("20:27", SystemFormatters.formatClockTime(time, use24Hour = true, includeSeconds = false))
        assertEquals("08:27:46 PM", SystemFormatters.formatClockTime(time, use24Hour = false, includeSeconds = true))
        assertEquals("Mon, 30 Nov 2026", SystemFormatters.formatClockDate(LocalDate.of(2026, 11, 30)))
    }
}
