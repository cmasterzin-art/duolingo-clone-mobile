package br.app.lingo.feature.engagement

import java.time.LocalDate

const val MAX_FREEZES = 2

data class StreakResult(val streak: Int, val newlyFrozen: List<LocalDate>, val freezesLeft: Int)

/**
 * Counts consecutive study days ending today (or yesterday, when today is still open).
 * A missed day counts when it was already frozen. A run of missed days is newly frozen — one
 * freeze per day — only when every day in it is eligible (not today, on or after [since], after
 * [judgedThrough]) and a studied or frozen day lies beyond it; otherwise nothing is spent and the
 * streak stops before the run.
 */
fun computeStreak(
    today: LocalDate,
    studied: Set<LocalDate>,
    frozen: Set<LocalDate>,
    freezes: Int,
    since: LocalDate,
    judgedThrough: LocalDate? = null
): StreakResult {
    val budget = freezes.coerceIn(0, MAX_FREEZES)
    val first = studied.minOrNull() ?: return StreakResult(0, emptyList(), budget)
    val newly = mutableListOf<LocalDate>()
    val pending = mutableListOf<LocalDate>()
    var streak = 0
    var day = if (today in studied) today else today.minusDays(1)
    while (!day.isBefore(first)) {
        if (day in studied || day in frozen) {
            newly += pending
            streak += pending.size + 1
            pending.clear()
        } else {
            val eligible = day != today && !day.isBefore(since) &&
                (judgedThrough == null || day.isAfter(judgedThrough)) &&
                newly.size + pending.size < budget
            if (!eligible) break
            pending += day
        }
        day = day.minusDays(1)
    }
    return StreakResult(streak, newly, budget - newly.size)
}
