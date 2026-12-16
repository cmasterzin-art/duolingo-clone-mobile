package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import br.app.lingo.feature.engagement.EngagementStore
import br.app.lingo.feature.engagement.StudyStreak
import java.time.LocalDate

/** XP options for the daily goal, with the name shown in the profile. */
val dailyGoalOptions = listOf(10 to "Leve", 20 to "Regular", 30 to "Puxado", 50 to "Intenso")
const val DEFAULT_DAILY_GOAL = 20

data class DailySnapshot(
    val xpToday: Int,
    val goal: Int,
    val streak: Int,
    val studiedToday: Boolean,
    /** Last seven days, oldest first, paired with whether any study happened. */
    val week: List<Pair<LocalDate, Boolean>>,
    val freezes: Int = 0,
    /** Days covered by a streak freeze. */
    val frozen: Set<LocalDate> = emptySet()
) {
    val goalProgress get() = if (goal <= 0) 0f else (xpToday.toFloat() / goal).coerceIn(0f, 1f)
    val goalReached get() = xpToday >= goal
}

/**
 * Light motivation layer computed from the existing history tables. XP follows the same rule
 * as [LearningStore.stats]: 5 per accepted answer and 10 per finished lesson. Preferences live in
 * `learn_pref`, so no schema change is needed and backups carry them.
 */
class DailyProgress(private val db: SQLiteDatabase) {
    private fun pref(name: String): String? =
        db.rawQuery("SELECT value FROM learn_pref WHERE name=?", arrayOf(name)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun savePref(name: String, value: String) {
        db.execSQL("INSERT OR REPLACE INTO learn_pref(name,value) VALUES (?,?)", arrayOf(name, value))
    }

    fun dailyGoal(): Int = pref("daily_goal")?.toIntOrNull()?.takeIf { goal -> dailyGoalOptions.any { it.first == goal } }
        ?: DEFAULT_DAILY_GOAL

    fun setDailyGoal(goal: Int) {
        require(dailyGoalOptions.any { it.first == goal })
        savePref("daily_goal", goal.toString())
    }

    fun soundsEnabled(): Boolean = pref("sounds") != "off"

    fun setSoundsEnabled(enabled: Boolean) = savePref("sounds", if (enabled) "on" else "off")

    private val engagement = EngagementStore(db)

    /** Lesson XP plus the chest bonus of that day. */
    fun xpOn(day: LocalDate): Int = engagement.lessonXpOn(day) + engagement.bonusXpOn(day)

    private fun studyDays(): Set<LocalDate> = db.rawQuery(
        "SELECT local_day FROM learn_attempt UNION SELECT local_day FROM learn_finish", null
    ).use { buildSet { while (it.moveToNext()) runCatching { LocalDate.parse(it.getString(0)) }.getOrNull()?.let(::add) } }

    /**
     * [persist] = false computes the same snapshot without writing (safe on the main thread);
     * the default settles newly frozen days in the database.
     */
    fun snapshot(today: LocalDate = LocalDate.now(), persist: Boolean = true): DailySnapshot {
        val (days, result) = if (persist) engagement.settleStreak(today, ::studyDays)
        else studyDays().let { StudyStreak(it, engagement.peekStreak(today, it)) }
        val frozen = engagement.frozenDays() + result.newlyFrozen
        val week = (6 downTo 0).map { back -> today.minusDays(back.toLong()).let { it to (it in days) } }
        return DailySnapshot(xpOn(today), dailyGoal(), result.streak, today in days, week, result.freezesLeft, frozen)
    }
}
