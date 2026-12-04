package br.app.lingo.domain.memory

import dev.bee.fsrs.FsrsEngine
import dev.bee.fsrs.FsrsMemoryState
import dev.bee.fsrs.FsrsRating
import dev.bee.fsrs.FsrsReviewInput
import java.time.Duration
import java.time.Instant

enum class ReviewGrade(val label: String, internal val fsrs: FsrsRating) {
    AGAIN("Errei", FsrsRating.AGAIN),
    HARD("Difícil", FsrsRating.HARD),
    GOOD("Bom", FsrsRating.GOOD),
    EASY("Fácil", FsrsRating.EASY)
}

enum class MemoryStage(val label: String) {
    NEW("Nova"),
    LEARNING("Em aprendizado"),
    REVIEW("Em revisão"),
    RELEARNING("Reaprendendo")
}

data class MemoryState(
    val stage: MemoryStage = MemoryStage.NEW,
    val step: Int = 0,
    val stability: Double? = null,
    val difficulty: Double? = null,
    val lastReview: Instant? = null,
    val due: Instant? = null,
    val reviews: Int = 0,
    val lapses: Int = 0
)

/** FSRS supplies the memory transition and day interval. Short steps follow py-fsrs defaults. */
object MemorySchedule {
    const val retention = 0.90
    const val maximumDays = 36_500

    private val engine = FsrsEngine.latestDefault()
    private val learningSteps = listOf(Duration.ofMinutes(1), Duration.ofMinutes(10))
    private val relearningSteps = listOf(Duration.ofMinutes(10))

    fun review(previous: MemoryState, grade: ReviewGrade, at: Instant): MemoryState {
        val reviewedAt = previous.lastReview?.let { maxOf(it, at) } ?: at
        val lastMemory = previous.stability?.let { stability ->
            FsrsMemoryState(stability, requireNotNull(previous.difficulty))
        }
        val elapsed = previous.lastReview?.let {
            Duration.between(it, reviewedAt).toDays().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        } ?: 0
        val calculation = lastMemory?.let {
            engine.review(FsrsReviewInput(it, grade.fsrs, elapsed, retention, maximumDays))
        }
        val memory = calculation?.nextState ?: engine.initialState(grade.fsrs)
        val days = calculation?.nextIntervalDays
            ?: engine.nextIntervalDays(memory.stability, retention, maximumDays)
        val pending = shortStep(previous, grade)
        val stage = pending?.stage ?: MemoryStage.REVIEW
        val interval = pending?.delay ?: Duration.ofDays(days.toLong())
        return MemoryState(
            stage = stage,
            step = pending?.index ?: 0,
            stability = memory.stability,
            difficulty = memory.difficulty,
            lastReview = reviewedAt,
            due = reviewedAt.plus(interval),
            reviews = previous.reviews + 1,
            lapses = previous.lapses + if (previous.stage == MemoryStage.REVIEW && grade == ReviewGrade.AGAIN) 1 else 0
        )
    }

    private data class ShortStep(val stage: MemoryStage, val index: Int, val delay: Duration)

    private fun shortStep(previous: MemoryState, grade: ReviewGrade): ShortStep? {
        if (grade == ReviewGrade.EASY) return null
        if (previous.stage == MemoryStage.REVIEW && grade != ReviewGrade.AGAIN) return null
        val stage = when (previous.stage) {
            MemoryStage.NEW, MemoryStage.LEARNING -> MemoryStage.LEARNING
            MemoryStage.REVIEW, MemoryStage.RELEARNING -> MemoryStage.RELEARNING
        }
        val steps = if (stage == MemoryStage.LEARNING) learningSteps else relearningSteps
        val current = previous.step.coerceIn(steps.indices)
        return when (grade) {
            ReviewGrade.AGAIN -> ShortStep(stage, 0, steps.first())
            ReviewGrade.HARD -> {
                val delay = when {
                    current != 0 -> steps[current]
                    steps.size == 1 -> steps.first().multipliedBy(3).dividedBy(2)
                    else -> steps[0].plus(steps[1]).dividedBy(2)
                }
                ShortStep(stage, current, delay)
            }
            ReviewGrade.GOOD -> steps.getOrNull(current + 1)?.let { ShortStep(stage, current + 1, it) }
            ReviewGrade.EASY -> null
        }
    }
}
