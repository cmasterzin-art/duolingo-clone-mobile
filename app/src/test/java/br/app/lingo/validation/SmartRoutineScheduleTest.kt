package br.app.lingo.validation

import br.app.lingo.feature.engagement.QuietHours
import br.app.lingo.feature.engagement.ReminderKind
import br.app.lingo.feature.engagement.reminderTrigger
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class SmartRoutineScheduleTest {
    @Test fun quietHoursAreHalfOpenAndMayCrossMidnight() {
        val night = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0))
        assertTrue(night.contains(LocalTime.of(22, 0)))
        assertTrue(night.contains(LocalTime.MIDNIGHT))
        assertFalse(night.contains(LocalTime.of(7, 0)))
        assertFalse(night.contains(LocalTime.NOON))
        assertTrue(QuietHours(LocalTime.of(11, 30), LocalTime.of(12, 30)).contains(LocalTime.NOON))
        assertFalse(QuietHours(LocalTime.NOON, LocalTime.NOON).contains(LocalTime.NOON))
    }

    @Test fun planningRunsOnceOnSundayAndReviewsRunDaily() {
        val friday = LocalDateTime.of(2026, 12, 11, 18, 30)
        val sunday = LocalDateTime.of(2026, 12, 13, 16, 0)
        val time = LocalTime.of(16, 0)
        assertEquals(sunday, reminderTrigger(friday, ReminderKind.PLAN, time))
        assertEquals(sunday.plusWeeks(1), reminderTrigger(sunday, ReminderKind.PLAN, time))
        assertEquals(sunday.plusDays(1), reminderTrigger(sunday, ReminderKind.REVIEW, time))
    }
}
