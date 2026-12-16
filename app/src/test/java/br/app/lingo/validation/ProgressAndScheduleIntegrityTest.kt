package br.app.lingo.validation

import androidx.work.ExistingWorkPolicy
import br.app.lingo.core.LINGO_SCHEMA
import br.app.lingo.core.ensureLearningIndexes
import br.app.lingo.feature.engagement.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ProgressAndScheduleIntegrityTest {
    @Test fun onlyCanonicalChestDaysEarnXp() {
        val names = listOf(
            "chest:2024-02-29", "chest:2026-01-01", "Chest:2026-01-01", "chest:2025-02-29",
            "chest:2026-1-01", "chest:2026-01-01 ", "chest:+10000-01-01", "chest:", "freeze:2026-01-01"
        )
        assertEquals(listOf(LocalDate.of(2024, 2, 29), LocalDate.of(2026, 1, 1)), names.mapNotNull(::chestDay))
        assertEquals(30, openedChestXp(names.asSequence()))
    }

    @Test fun studyCommittedBeforeTransactionStartsDoesNotSpendAFreeze() {
        val today = LocalDate.of(2026, 12, 10)
        val yesterday = today.minusDays(1)
        val first = today.minusDays(2)
        var history = setOf(first, today)
        val events = mutableListOf<String>()
        val snapshot = settleStudyDays(
            transaction = { block ->
                history = history + yesterday
                events += "begin"
                block().also { events += "commit" }
            },
            readDays = { events += "read"; history }
        ) { days ->
            events += "settle"
            computeStreak(today, days, emptySet(), 1, first)
        }
        assertEquals(listOf("begin", "read", "settle", "commit"), events)
        assertTrue(yesterday in snapshot.days)
        assertEquals(StreakResult(3, emptyList(), 1), snapshot.result)
    }

    @Test fun pendingWorkSurvivesRecreationEvenAfterTheScheduledMinute() {
        val time = LocalTime.of(19, 0)
        val zone = ZoneId.of("America/Sao_Paulo")
        val now = LocalDate.of(2026, 12, 10).atTime(19, 1)
        val pending = reminderTag(ReminderKind.STUDY, time, zone)
        assertEquals(now.toLocalDate().plusDays(1), nextTrigger(now, time).toLocalDate())
        fun policy(kind: ReminderKind, at: LocalTime, tz: ZoneId) =
            reminderPolicy(false, pending == reminderTag(kind, at, tz))
        assertEquals(ExistingWorkPolicy.KEEP, policy(ReminderKind.STUDY, time, zone))
        assertEquals(ExistingWorkPolicy.REPLACE, policy(ReminderKind.STUDY, time.plusMinutes(1), zone))
        assertEquals(ExistingWorkPolicy.REPLACE, policy(ReminderKind.STUDY, time, ZoneId.of("UTC")))
        assertEquals(ExistingWorkPolicy.REPLACE, policy(ReminderKind.MEAL, time, zone))
        assertEquals(ExistingWorkPolicy.APPEND_OR_REPLACE, reminderPolicy(true, true))
    }

    @Test fun learningIndexesAreRepeatableOnSchemaSeven() {
        assertEquals(7, LINGO_SCHEMA)
        val statements = mutableListOf<String>()
        repeat(2) { ensureLearningIndexes { statements += it } }
        val expected = listOf(
            "learn_attempt_day_correct ON learn_attempt(local_day, correct)",
            "learn_finish_day ON learn_finish(local_day)",
            "learn_finish_course_day_lesson ON learn_finish(course, local_day, lesson)",
            "learn_error_course_stamp ON learn_error_log(course, stamp DESC)"
        ).map { "CREATE INDEX IF NOT EXISTS $it" }
        assertEquals(expected + expected, statements)
    }
}
