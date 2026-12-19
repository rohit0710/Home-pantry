package com.homepantry.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

class WeekStartTest {

    @Test
    fun `with no argument weekStart returns the current week's Monday`() {
        assertEquals(DayOfWeek.MONDAY, weekStart().dayOfWeek)
    }

    @Test
    fun `a mid-week day rolls back to that week's Monday`() {
        // 2026-12-17 is a Thursday; the Monday of that week is 2026-12-14.
        assertEquals(LocalDate.of(2026, 12, 14), weekStart(LocalDate.of(2026, 12, 17)))
    }

    @Test
    fun `Monday itself is returned unchanged`() {
        assertEquals(LocalDate.of(2026, 12, 14), weekStart(LocalDate.of(2026, 12, 14)))
    }

    @Test
    fun `Sunday rolls back to the previous Monday`() {
        // 2026-12-13 is a Sunday; its week started Monday 2026-12-07.
        assertEquals(LocalDate.of(2026, 12, 7), weekStart(LocalDate.of(2026, 12, 13)))
    }

    @Test
    fun `every day of a week maps to the same Monday`() {
        val week = (0..6).map { LocalDate.of(2026, 12, 7).plusDays(it.toLong()) }
        week.forEach { day ->
            assertEquals(LocalDate.of(2026, 12, 7), weekStart(day))
        }
    }
}

class LongLabelTest {

    @Test
    fun `label shows weekday name and short date`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            assertEquals("Monday, Dec 14", LocalDate.of(2026, 12, 14).longLabel())
            assertEquals("Thursday, Dec 17", LocalDate.of(2026, 12, 17).longLabel())
        } finally {
            Locale.setDefault(previous)
        }
    }
}
