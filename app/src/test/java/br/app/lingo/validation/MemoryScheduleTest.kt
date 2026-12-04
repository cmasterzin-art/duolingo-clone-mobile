package br.app.lingo.validation

import br.app.lingo.domain.memory.MemorySchedule
import br.app.lingo.domain.memory.MemoryStage
import br.app.lingo.domain.memory.MemoryState
import br.app.lingo.domain.memory.ReviewGrade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class MemoryScheduleTest {
    private val day = Instant.parse("2026-04-01T09:00:00Z")

    @Test
    fun newRatingsFollowShortStepsOrGraduateDirectly() {
        val state = MemoryState()
        val again = MemorySchedule.review(state, ReviewGrade.AGAIN, day)
        val hard = MemorySchedule.review(state, ReviewGrade.HARD, day)
        val good = MemorySchedule.review(state, ReviewGrade.GOOD, day)
        val easy = MemorySchedule.review(state, ReviewGrade.EASY, day)

        assertEquals(MemoryStage.LEARNING, again.stage)
        assertEquals(day.plusSeconds(60), again.due)
        assertEquals(day.plusSeconds(330), hard.due)
        assertEquals(day.plusSeconds(600), good.due)
        assertEquals(1, good.step)
        assertEquals(MemoryStage.REVIEW, easy.stage)
        assertEquals(day.plus(Duration.ofDays(8)), easy.due)
        assertEquals(8.2956, requireNotNull(easy.stability), 1e-9)
        assertEquals(1, easy.reviews)
        assertEquals(0, easy.lapses)
    }

    @Test
    fun earlyReviewIsAllowedAndGraduatesWhenTheCurrentStepFinishes() {
        val first = MemorySchedule.review(MemoryState(), ReviewGrade.GOOD, day)
        val now = day.plusSeconds(37)
        val early = MemorySchedule.review(first, ReviewGrade.GOOD, now)

        assertTrue(now < first.due)
        assertEquals(MemoryStage.REVIEW, early.stage)
        assertEquals(now, early.lastReview)
        assertEquals(2, early.reviews)
        assertTrue(early.due!! >= now.plus(Duration.ofDays(1)))
    }

    @Test
    fun forgettingAMatureCardCountsOneLapseAndRelearns() {
        val mature = MemorySchedule.review(MemoryState(), ReviewGrade.EASY, day)
        val reviewTime = day.plus(Duration.ofDays(30))
        val forgotten = MemorySchedule.review(mature, ReviewGrade.AGAIN, reviewTime)
        val stillForgotten = MemorySchedule.review(forgotten, ReviewGrade.AGAIN, reviewTime.plusSeconds(300))
        val recalled = MemorySchedule.review(stillForgotten, ReviewGrade.GOOD, reviewTime.plusSeconds(420))

        assertEquals(MemoryStage.RELEARNING, forgotten.stage)
        assertTrue(forgotten.stability!! < mature.stability!!)
        assertEquals(reviewTime.plusSeconds(600), forgotten.due)
        assertEquals(1, stillForgotten.lapses)
        assertEquals(1, recalled.lapses)
        assertEquals(MemoryStage.REVIEW, recalled.stage)
        assertEquals(4, recalled.reviews)
    }

    @Test
    fun deviceClockRollbackDoesNotMoveTheReviewChronologyBackward() {
        val mature = MemorySchedule.review(MemoryState(), ReviewGrade.EASY, day)
        val recorded = MemorySchedule.review(mature, ReviewGrade.HARD, day.minusSeconds(120))

        assertEquals(day, recorded.lastReview)
        assertTrue(recorded.due!! >= day)
        assertEquals(2, recorded.reviews)
    }
}
