package br.app.lingo.feature.engagement

import android.database.sqlite.SQLiteDatabase
import br.app.lingo.core.canonicalDay
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

const val CHEST_BONUS_XP = 15

internal fun chestDay(key: String): LocalDate? =
    if (key.startsWith("chest:")) canonicalDay(key.removePrefix("chest:")) else null

internal fun openedChestXp(keys: Sequence<String>): Int = CHEST_BONUS_XP * keys.count { chestDay(it) != null }

internal data class StudyStreak(val days: Set<LocalDate>, val result: StreakResult)

/** Use one history snapshot for both the calendar and the freeze decision. */
internal fun settleStudyDays(
    transaction: (() -> StudyStreak) -> StudyStreak,
    readDays: () -> Set<LocalDate>,
    settle: (Set<LocalDate>) -> StreakResult
): StudyStreak = transaction {
    val days = readDays()
    StudyStreak(days, settle(days))
}

fun parseFreezes(raw: String?): Int = raw?.toIntOrNull()?.coerceIn(0, MAX_FREEZES) ?: 0

fun parseTime(raw: String?, default: LocalTime): LocalTime =
    raw?.let { runCatching { LocalTime.parse(it, DateTimeFormatter.ofPattern("HH:mm")) }.getOrNull() } ?: default

enum class ReminderKind(val key: String, val default: LocalTime) {
    STUDY("study", LocalTime.of(19, 0)),
    MEAL("meal", LocalTime.of(12, 0)),
    REVIEW("review", LocalTime.of(17, 0)),
    PLAN("plan", LocalTime.of(16, 0))
}

data class ReminderPref(val on: Boolean, val time: LocalTime)

/**
 * Missions, chest, streak freezes and reminder settings. Reads the existing history tables and
 * writes only to `learn_pref`, so the database schema and backup format stay unchanged.
 */
class EngagementStore(private val db: SQLiteDatabase) {
    private fun pref(name: String): String? =
        db.rawQuery("SELECT value FROM learn_pref WHERE name=?", arrayOf(name)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun savePref(name: String, value: String) {
        db.execSQL("INSERT OR REPLACE INTO learn_pref(name,value) VALUES (?,?)", arrayOf(name, value))
    }

    private fun count(sql: String, vararg args: String): Int =
        db.rawQuery(sql, args).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    /** XP from lessons only: 5 per accepted answer and 10 per finished lesson. */
    fun lessonXpOn(day: LocalDate): Int {
        val key = day.toString()
        return 5 * count("SELECT coalesce(sum(correct),0) FROM learn_attempt WHERE local_day=?", key) +
            10 * count("SELECT count(*) FROM learn_finish WHERE local_day=?", key)
    }

    fun activity(day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): DayActivity {
        val key = day.toString()
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli().toString()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli().toString()
        val lessons = count("SELECT count(*) FROM learn_finish WHERE local_day=?", key)
        var correct = 0
        var run = 0
        var bestRun = 0
        db.rawQuery("SELECT correct FROM learn_attempt WHERE local_day=? ORDER BY id", arrayOf(key)).use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getInt(0) == 1) {
                    correct++
                    run++
                    bestRun = maxOf(run, bestRun)
                } else run = 0
            }
        }
        fun completed(kind: String) = count(
            "SELECT count(*) FROM immersion_progress WHERE kind=? AND completed_count>0 AND last_stamp>=? AND last_stamp<?",
            kind, start, end
        )
        return DayActivity(
            lessons = lessons,
            xp = 5 * correct + 10 * lessons,
            correct = correct,
            bestRun = bestRun,
            cards = count("SELECT count(DISTINCT card_id) FROM memory_review WHERE stamp>=? AND stamp<?", start, end),
            stories = completed("story"),
            listening = completed("listening")
        )
    }

    fun missionsDone(day: LocalDate): Int {
        if (chestOpened(day)) return 3
        val activity = activity(day)
        return missionsFor(day).count { it.done(activity) }
    }

    fun chestOpened(day: LocalDate): Boolean = pref("chest:$day") == "opened"

    /**
     * Opens today's chest once: +[CHEST_BONUS_XP] XP and one freeze while below [MAX_FREEZES].
     * Returns true only for the call that actually opened it.
     */
    fun openChest(day: LocalDate): Boolean {
        db.beginTransaction()
        try {
            if (chestOpened(day) || missionsDone(day) < 3) return false
            val inserted = db.compileStatement("INSERT OR IGNORE INTO learn_pref(name,value) VALUES (?, 'opened')").use {
                it.bindString(1, "chest:$day")
                it.executeInsert() != -1L
            }
            if (!inserted) return false
            val current = freezes()
            if (current < MAX_FREEZES) savePref("freezes", (current + 1).toString())
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun bonusXpOn(day: LocalDate): Int = if (chestOpened(day)) CHEST_BONUS_XP else 0

    fun totalBonusXp(): Int =
        db.rawQuery("SELECT name FROM learn_pref WHERE name GLOB 'chest:*' AND value='opened'", null).use { cursor ->
            openedChestXp(generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null })
        }

    fun freezes(): Int = parseFreezes(pref("freezes"))

    fun frozenDays(): Set<LocalDate> =
        db.rawQuery("SELECT name FROM learn_pref WHERE name GLOB 'freeze:*' AND value='used'", null).use {
            buildSet {
                while (it.moveToNext()) canonicalDay(it.getString(0).removePrefix("freeze:"))?.let(::add)
            }
        }

    /** First day the 1.4 rules applied; freezes never cover days before it. */
    fun since(today: LocalDate = LocalDate.now()): LocalDate {
        pref("engagement_since")?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull()?.let { return it } }
        savePref("engagement_since", today.toString())
        return today
    }

    /** Last missed day already judged for freezes; later freezes never reach back past it. */
    fun judgedThrough(): LocalDate? = pref("freeze_checked_through")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** Same result as [settleStreak] without writing anything; for screens reading on the main thread. */
    fun peekStreak(today: LocalDate, studied: Set<LocalDate>): StreakResult {
        val since = pref("engagement_since")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
        return computeStreak(today, studied, frozenDays(), freezes(), since, judgedThrough())
    }

    fun settleStreak(today: LocalDate, studied: Set<LocalDate>): StreakResult =
        settleStreak(today) { studied }.result

    private fun <T> transaction(block: () -> T): T {
        db.beginTransaction()
        try {
            return block().also { db.setTransactionSuccessful() }
        } finally {
            db.endTransaction()
        }
    }

    internal fun settleStreak(today: LocalDate, studyDays: () -> Set<LocalDate>): StudyStreak =
        settleStudyDays(::transaction, studyDays) { studied ->
            val judged = judgedThrough()
            val result = computeStreak(today, studied, frozenDays(), freezes(), since(today), judged)
            result.newlyFrozen.forEach { savePref("freeze:$it", "used") }
            if (result.newlyFrozen.isNotEmpty()) savePref("freezes", result.freezesLeft.toString())
            // Re-entering yesterday after travelling west must not reopen previously settled gaps.
            val yesterday = today.minusDays(1)
            if (judged == null || yesterday > judged) savePref("freeze_checked_through", yesterday.toString())
            result
        }

    fun reminder(kind: ReminderKind): ReminderPref = ReminderPref(
        on = pref("reminder_${kind.key}") == "on",
        time = parseTime(pref("reminder_${kind.key}_time"), kind.default)
    )

    fun setReminder(kind: ReminderKind, value: ReminderPref) = transaction {
        savePref("reminder_${kind.key}", if (value.on) "on" else "off")
        savePref("reminder_${kind.key}_time", value.time.format(DateTimeFormatter.ofPattern("HH:mm")))
    }

    fun quietHours() = QuietHours(
        parseTime(pref("quiet_start"), LocalTime.of(22, 0)),
        parseTime(pref("quiet_end"), LocalTime.of(7, 0))
    )

    fun setQuietHours(hours: QuietHours) = transaction {
        savePref("quiet_start", hours.start.toString())
        savePref("quiet_end", hours.end.toString())
    }

    fun showMealsOnWidget() = pref("widget_meals") == "show"

    fun setShowMealsOnWidget(show: Boolean) {
        savePref("widget_meals", if (show) "show" else "hide")
    }
}
