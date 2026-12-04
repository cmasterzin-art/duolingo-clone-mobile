package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.learning.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun createLearningSchema(db: SQLiteDatabase) {
    listOf(
        """CREATE TABLE learn_attempt(id INTEGER PRIMARY KEY, course TEXT NOT NULL, exercise TEXT NOT NULL,
            correct INTEGER NOT NULL CHECK(correct IN (0,1)), stamp INTEGER NOT NULL, local_day TEXT NOT NULL)""",
        "CREATE INDEX learn_attempt_course ON learn_attempt(course, stamp)",
        "CREATE TABLE learn_review(course TEXT NOT NULL, exercise TEXT PRIMARY KEY, stamp INTEGER NOT NULL)",
        """CREATE TABLE learn_finish(id INTEGER PRIMARY KEY, course TEXT NOT NULL, lesson TEXT NOT NULL,
            stamp INTEGER NOT NULL, local_day TEXT NOT NULL)""",
        "CREATE INDEX learn_finish_lesson ON learn_finish(lesson)",
        """CREATE TABLE learn_session(course TEXT PRIMARY KEY, mode TEXT NOT NULL, lesson TEXT, sequence TEXT NOT NULL,
            position INTEGER NOT NULL DEFAULT 0, feedback INTEGER, hits INTEGER NOT NULL DEFAULT 0, token TEXT NOT NULL)""",
        "CREATE TABLE learn_pref(name TEXT PRIMARY KEY, value TEXT NOT NULL)"
    ).forEach { db.execSQL(it) }
}

data class CourseStats(val completedLessons: Int, val attempts: Int, val correct: Int, val xp: Int,
    val level: Int, val streak: Int)

data class ActivityRow(val isLesson: Boolean, val key: String, val correct: Boolean, val time: Long)

data class StudySession(val course: String, val mode: String, val lessonId: String?, val ids: List<String>,
    val position: Int, val feedback: Boolean?, val hits: Int, val token: String) {
    val exercise get() = ids.getOrNull(position)?.let(exercisesById::get)
    val finished get() = position >= ids.size
}

class LearningStore(private val db: SQLiteDatabase) {
    private fun <T> transaction(block: () -> T): T {
        db.beginTransaction()
        try {
            val value = block()
            db.setTransactionSuccessful()
            return value
        } finally { db.endTransaction() }
    }

    private fun count(sql: String, arg: String): Int = db.rawQuery(sql, arrayOf(arg)).use {
        if (it.moveToFirst()) it.getInt(0) else 0
    }
    private fun localDay(stamp: Long) = Instant.ofEpochMilli(stamp).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    private fun validateCourse(courseId: String) = require(courseNames.containsKey(courseId))

    fun selectedCourse(): String = db.rawQuery("SELECT value FROM learn_pref WHERE name='course'", null).use {
        if (it.moveToFirst() && it.getString(0) in courseNames) it.getString(0) else "en"
    }

    fun selectCourse(courseId: String) {
        validateCourse(courseId)
        db.execSQL("INSERT OR REPLACE INTO learn_pref(name,value) VALUES ('course',?)", arrayOf(courseId))
    }

    private fun insertAttempt(exerciseId: String, correct: Boolean, now: Long) {
        require(exerciseId in exercisesById)
        val course = exerciseId.substringBefore('-')
        db.execSQL("INSERT INTO learn_attempt(course,exercise,correct,stamp,local_day) VALUES(?,?,?,?,?)",
            arrayOf(course, exerciseId, if (correct) 1 else 0, now, localDay(now)))
        if (correct) db.execSQL("DELETE FROM learn_review WHERE exercise=?", arrayOf(exerciseId))
        else db.execSQL("INSERT OR REPLACE INTO learn_review(course,exercise,stamp) VALUES(?,?,?)",
            arrayOf(course, exerciseId, now))
    }

    fun recordAttempt(exerciseId: String, correct: Boolean, now: Long = System.currentTimeMillis()) =
        transaction { insertAttempt(exerciseId, correct, now) }

    fun finishLesson(lessonId: String, now: Long = System.currentTimeMillis()) {
        val lesson = requireNotNull(lessonsById[lessonId])
        db.execSQL("INSERT INTO learn_finish(course,lesson,stamp,local_day) VALUES(?,?,?,?)",
            arrayOf(lesson.courseId, lessonId, now, localDay(now)))
    }

    fun completionCount(lessonId: String) = count("SELECT COUNT(*) FROM learn_finish WHERE lesson=?", lessonId)

    fun completionCounts(course: String): Map<String,Int> =
        db.rawQuery("SELECT lesson,COUNT(*) FROM learn_finish WHERE course=? GROUP BY lesson", arrayOf(course)).use {
            buildMap { while (it.moveToNext()) put(it.getString(0), it.getInt(1)) }
        }

    fun reviewIds(courseId: String): List<String> = db.rawQuery(
        "SELECT exercise FROM learn_review WHERE course=? ORDER BY stamp,exercise", arrayOf(courseId)
    ).use { buildList { while (it.moveToNext()) if (it.getString(0) in exercisesById) add(it.getString(0)) } }

    fun stats(courseId: String, today: LocalDate = LocalDate.now()): CourseStats {
        val (attempts, correct) = db.rawQuery("SELECT count(*),coalesce(sum(correct),0) FROM learn_attempt WHERE course=?",
            arrayOf(courseId)).use { it.moveToFirst(); it.getInt(0) to it.getInt(1) }
        val (completed, finishes) = db.rawQuery("SELECT count(DISTINCT lesson),count(*) FROM learn_finish WHERE course=?",
            arrayOf(courseId)).use { it.moveToFirst(); it.getInt(0) to it.getInt(1) }
        val dates = db.rawQuery("SELECT local_day FROM learn_attempt WHERE course=? UNION SELECT local_day FROM learn_finish WHERE course=? ORDER BY local_day DESC",
            arrayOf(courseId, courseId)).use { buildSet { while (it.moveToNext()) add(it.getString(0)) } }
        var day = if (today.toString() in dates) today else today.minusDays(1)
        var streak = 0
        while (day.toString() in dates) { streak++; day = day.minusDays(1) }
        val xp = 5 * correct + 10 * finishes
        return CourseStats(completed, attempts, correct, xp, 1 + xp / 100, streak)
    }

    fun history(course: String, limit: Int = 80): List<ActivityRow> {
        val sql = """SELECT 1 is_lesson,lesson key_name,1 result,stamp FROM learn_finish WHERE course=?
            UNION ALL SELECT 0,exercise,correct,stamp FROM learn_attempt WHERE course=?
            ORDER BY stamp DESC,is_lesson DESC LIMIT ?"""
        return db.rawQuery(sql, arrayOf(course, course,limit.toString())).use {
            buildList { while (it.moveToNext()) add(ActivityRow(it.getInt(0)==1, it.getString(1),it.getInt(2)==1,it.getLong(3))) }
        }
    }

    fun session(course: String): StudySession? = db.rawQuery(
        "SELECT mode,lesson,sequence,position,feedback,hits,token FROM learn_session WHERE course=?", arrayOf(course)).use {
        if (!it.moveToFirst()) null else StudySession(course, it.getString(0),it.getString(1),
            it.getString(2).split('|'), it.getInt(3), if (it.isNull(4)) null else it.getInt(4) == 1, it.getInt(5),it.getString(6))
    }

    fun start(course: String, mode: String, lessonId: String? = null) {
        validateCourse(course)
        val ids = when (mode) {
            "lesson" -> requireNotNull(lessonsById[lessonId]).also { require(it.courseId == course) }.exercises.map { it.id }
            "review" -> reviewIds(course)
            "practice" -> learningLessons.filter { it.courseId == course }.flatMap { it.exercises }.shuffled().take(6).map { it.id }
            else -> error("Modo de estudo desconhecido")
        }
        if (ids.isEmpty()) return
        db.execSQL("""INSERT OR REPLACE INTO learn_session(course,mode,lesson,sequence,position,feedback,hits,token)
            VALUES(?,?,?,?,0,NULL,0,?)""", arrayOf(course,mode,lessonId,ids.joinToString("|"),java.util.UUID.randomUUID().toString()))
    }

    // Repeated taps and stale UI events cannot grade or finish the next exercise.
    fun grade(expected: StudySession, correct: Boolean, now: Long = System.currentTimeMillis()) = transaction {
        val current = session(expected.course)
        if (current == expected && current.feedback == null && !current.finished) {
            insertAttempt(current.ids[current.position], correct, now)
            db.execSQL("UPDATE learn_session SET feedback=?,hits=hits+? WHERE course=?",
                arrayOf(if (correct) 1 else 0, if (correct) 1 else 0, current.course))
        }
    }

    fun advance(expected: StudySession, now: Long = System.currentTimeMillis()) = transaction {
        val current = session(expected.course)
        if (current == expected && current.feedback != null && !current.finished) {
            val next = current.position + 1
            db.execSQL("UPDATE learn_session SET position=?,feedback=NULL WHERE course=?",arrayOf(next,current.course))
            if (next == current.ids.size && current.mode == "lesson") finishLesson(requireNotNull(current.lessonId),now)
        }
    }
}

fun learningSummary(db: SQLiteDatabase): String {
    val store = LearningStore(db)
    return courseNames.entries.joinToString("  ·  ") { (id, name) ->
        val stats = store.stats(id)
        "$name ${stats.completedLessons}/${learningLessons.count { it.courseId == id }} lições · ${stats.xp} XP"
    }
}
