package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.learning.*
import br.app.lingo.feature.memory.recordMemoryExercise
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

data class DiagnosticResult(
    val course: String,
    val suggestedUnit: String,
    val score: Int,
    val total: Int,
    val completedAt: Long
)

data class ImmersionProgressRow(
    val itemId: String,
    val course: String,
    val kind: String,
    val completedCount: Int,
    val bestScore: Int?,
    val lastStamp: Long
)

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
    private fun hasTable(name: String): Boolean = db.rawQuery(
        "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", arrayOf(name)
    ).use { it.moveToFirst() }
    private fun localDay(stamp: Long) = Instant.ofEpochMilli(stamp).atZone(ZoneId.systemDefault()).toLocalDate().toString()
    private fun validateCourse(courseId: String) = require(courseNames.containsKey(courseId))

    fun selectedCourse(): String = db.rawQuery("SELECT value FROM learn_pref WHERE name='course'", null).use {
        if (it.moveToFirst() && it.getString(0) in courseNames) it.getString(0) else "en"
    }

    fun selectCourse(courseId: String) {
        validateCourse(courseId)
        db.execSQL("INSERT OR REPLACE INTO learn_pref(name,value) VALUES ('course',?)", arrayOf(courseId))
    }

    private fun insertAttempt(exerciseId: String, correct: Boolean, now: Long,
                              session: StudySession? = null, verdict: GradeVerdict? = null) {
        require(exerciseId in exercisesById)
        val course = exerciseId.substringBefore('-')
        db.execSQL("INSERT INTO learn_attempt(course,exercise,correct,stamp,local_day) VALUES(?,?,?,?,?)",
            arrayOf(course, exerciseId, if (correct) 1 else 0, now, localDay(now)))
        if (correct) db.execSQL("DELETE FROM learn_review WHERE exercise=?", arrayOf(exerciseId))
        else db.execSQL("INSERT OR REPLACE INTO learn_review(course,exercise,stamp) VALUES(?,?,?)",
            arrayOf(course, exerciseId, now))
        recordMemoryExercise(db, exerciseId, correct, now, verdict,
            session?.ids?.subList(0, session.position).orEmpty())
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
            "mixed", "unit" -> cumulative(course, if (mode == "unit") requireNotNull(lessonId) else null)
            "concept" -> conceptExercises(course, requireNotNull(lessonId))
            else -> error("Modo de estudo desconhecido")
        }
        if (ids.isNotEmpty()) saveSession(course, mode, lessonId.takeIf { mode == "lesson" }, ids)
    }

    private fun saveSession(course: String, mode: String, lesson: String?, ids: List<String>) {
        db.execSQL("""INSERT OR REPLACE INTO learn_session(course,mode,lesson,sequence,position,feedback,hits,token)
            VALUES(?,?,?,?,0,NULL,0,?)""", arrayOf(course, mode, lesson, ids.joinToString("|"), java.util.UUID.randomUUID().toString()))
    }

    internal fun startAdaptive(course: String, minutes: Int?, focusOnly: Boolean): Boolean {
        val ids = adaptivePlan(course).session(minutes, focusOnly)
        if (ids.isEmpty()) return false
        saveSession(course, if (focusOnly) "difficulties" else "adaptive", null, ids)
        return true
    }

    fun startConceptReview(course: String, conceptId: String) = start(course, "concept", conceptId)

    internal fun adaptivePlan(course: String, now: Long = System.currentTimeMillis()): AdaptivePlan {
        validateCourse(course)
        val weekAgo = now - java.time.Duration.ofDays(7).toMillis()
        val monthAgo = now - java.time.Duration.ofDays(30).toMillis()
        val attempts = db.rawQuery(
            """SELECT exercise,correct,stamp FROM learn_attempt
               WHERE course=? AND stamp<=? ORDER BY stamp,id""",
            arrayOf(course, now.toString())
        ).use { cursor ->
            buildMap<String, AttemptSummary> {
                val empty = AttemptSummary(0, 0, 0, 0, null)
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0)
                    put(id, (get(id) ?: empty).after(cursor.getInt(1) == 1, cursor.getLong(2), monthAgo))
                }
            }
        }
        val categories = mutableMapOf<ErrorCategory, Int>()
        val concepts = mutableMapOf<String, String>()
        db.rawQuery(
            """SELECT exercise,category,concept_id,stamp FROM learn_error_log
               WHERE course=? AND stamp BETWEEN ? AND ? ORDER BY stamp DESC,id DESC""",
            arrayOf(course, monthAgo.toString(), now.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                if (exercisesById[id]?.kind?.allowsDiagnosis != true) continue
                if (cursor.getLong(3) <= (attempts[id]?.lastHit ?: -1L)) continue
                val category = ErrorCategory.entries.firstOrNull { it.name == cursor.getString(1) } ?: continue
                categories[category] = categories.getOrDefault(category, 0) + 1
                if (!cursor.isNull(2)) concepts.putIfAbsent(cursor.getString(0), cursor.getString(2))
            }
        }
        val due = linkedSetOf<String>()
        val dueWordSources = mutableMapOf<String, String>()
        db.rawQuery(
            """SELECT c.id,w.exercise FROM memory_card c LEFT JOIN lexical_word w
               ON c.course=w.course AND c.id=w.card_id AND w.translation IS NOT NULL
               WHERE c.course=? AND c.due<=? ORDER BY c.due,c.id,w.last_seen DESC""",
            arrayOf(course, now.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val card = cursor.getString(0)
                due.add(card)
                if (!cursor.isNull(1)) dueWordSources.putIfAbsent(card, cursor.getString(1))
            }
        }
        val words = db.rawQuery(
            """SELECT exercise FROM lexical_word WHERE course=? AND first_seen BETWEEN ? AND ?
               AND exercise IS NOT NULL AND translation IS NOT NULL
               GROUP BY exercise ORDER BY MAX(lookups) DESC, MAX(first_seen) DESC LIMIT 60""",
            arrayOf(course, weekAgo.toString(), now.toString())
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
        return AdaptivePlan(course, AdaptiveHistory(
            attempts = attempts, outstanding = reviewIds(course).toSet(), dueCards = due.toList(),
            dueWordSources = dueWordSources,
            newWords = words, finishedLessons = completionCounts(course).keys,
            categories = categories, errorConcepts = concepts
        ))
    }

    private fun conceptExercises(course: String, conceptId: String): List<String> {
        val courseLessons = learningLessons.filter { it.courseId == course }
        val direct = courseLessons.flatMap { it.exercises }
            .filter { it.resolvedConceptId == conceptId }
            .map { it.id }
        if (direct.isNotEmpty()) return direct.shuffled().take(8)

        val grammarUnit = grammarNotes.firstOrNull { it.courseId == course && it.id == conceptId }?.unit
        val byUnit = if (grammarUnit != null) {
            courseLessons.filter { it.unit == grammarUnit }.flatMap { it.exercises }.map { it.id }
        } else {
            courseLessons.filter { it.id == conceptId || it.unit == conceptId || conceptId.startsWith("${it.id}-") }
                .flatMap { it.exercises }.map { it.id }
        }
        if (byUnit.isNotEmpty()) return byUnit.shuffled().take(8)

        val reviews = reviewIds(course)
        if (reviews.isNotEmpty()) return reviews.take(8)
        return courseLessons.flatMap { it.exercises }.shuffled().take(8).map { it.id }
    }

    private fun cumulative(course: String, throughUnit: String?): List<String> {
        val lessons = learningLessons.filter { it.courseId == course }
        val eligible = if (throughUnit == null) lessons else {
            val last = lessons.indexOfLast { it.unit == throughUnit }
            require(last >= 0)
            lessons.take(last + 1)
        }
        val finalUnit = eligible.last().unit
        val fromUnit = eligible.filter { it.unit == finalUnit }.flatMap { it.exercises }.map { it.id }.shuffled()
        val pool = eligible.flatMap { it.exercises }.map { it.id }
        val mistakes = reviewIds(course).filter(pool.toHashSet()::contains).take(4)
        return (mistakes + fromUnit.take(4) + pool.shuffled()).distinct().take(12)
    }

    // Repeated taps and stale UI events cannot grade or finish the next exercise.
    fun grade(expected: StudySession, correct: Boolean, now: Long = System.currentTimeMillis(), seconds: Int = 0) = transaction {
        val current = session(expected.course)
        if (current == expected && current.feedback == null && !current.finished) {
            insertAttempt(current.ids[current.position], correct, now, current)
            recordStudyTime(db, current.course, seconds, now)
            db.execSQL("UPDATE learn_session SET feedback=?,hits=hits+? WHERE course=?",
                arrayOf(if (correct) 1 else 0, if (correct) 1 else 0, current.course))
        }
    }

    fun gradeWithResult(expected: StudySession, result: GradeResult, now: Long = System.currentTimeMillis(), seconds: Int = 0) = transaction {
        val current = session(expected.course)
        if (current == expected && current.feedback == null && !current.finished) {
            val exerciseId = current.ids[current.position]
            insertAttempt(exerciseId, result.accepted, now, current, result.verdict)
            recordStudyTime(db, current.course, seconds, now)
            if (!result.accepted && result.errorCategory != null && current.exercise?.kind?.allowsDiagnosis == true) {
                insertErrorLog(current.course, exerciseId, result.errorCategory, result.conceptId, now)
            }
            db.execSQL("UPDATE learn_session SET feedback=?,hits=hits+? WHERE course=?",
                arrayOf(if (result.accepted) 1 else 0, if (result.accepted) 1 else 0, current.course))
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

    private fun insertErrorLog(
        course: String,
        exerciseId: String,
        category: ErrorCategory,
        conceptId: String?,
        now: Long
    ) {
        validateCourse(course)
        require(exerciseId in exercisesById && exerciseId.startsWith("$course-"))
        if (!hasTable("learn_error_log")) return
        val concept = conceptId?.takeIf { it.isNotBlank() }
        db.execSQL(
            "INSERT INTO learn_error_log(course,exercise,category,concept_id,stamp) VALUES(?,?,?,?,?)",
            arrayOf(course, exerciseId, category.name, concept, now)
        )
    }

    fun recordErrorLog(
        course: String,
        exerciseId: String,
        category: ErrorCategory,
        conceptId: String? = null,
        now: Long = System.currentTimeMillis()
    ) = transaction {
        insertErrorLog(course, exerciseId, category, conceptId, now)
    }

    fun errorSummary(course: String): Map<ErrorCategory, Int> {
        validateCourse(course)
        if (!hasTable("learn_error_log")) return emptyMap()
        return db.rawQuery(
            "SELECT category, COUNT(*) FROM learn_error_log WHERE course=? GROUP BY category",
            arrayOf(course)
        ).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    val raw = cursor.getString(0)
                    val category = ErrorCategory.entries.firstOrNull { it.name == raw }
                    if (category != null) put(category, cursor.getInt(1))
                }
            }
        }
    }

    fun weakConcepts(course: String, limit: Int = 10): List<String> {
        validateCourse(course)
        if (!hasTable("learn_error_log")) return emptyList()
        val cap = limit.coerceIn(1, 100)
        return db.rawQuery(
            """SELECT concept_id, COUNT(*) AS cnt, MAX(stamp) AS latest
               FROM learn_error_log e
               WHERE course=? AND concept_id IS NOT NULL AND concept_id <> ''
               AND NOT EXISTS (SELECT 1 FROM learn_attempt a WHERE a.course=e.course
                   AND a.exercise=e.exercise AND a.correct=1 AND a.stamp>=e.stamp)
               GROUP BY concept_id
               ORDER BY cnt DESC, latest DESC
               LIMIT ?""",
            arrayOf(course, cap.toString())
        ).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }
    }

    fun saveDiagnostic(
        course: String,
        suggestedUnit: String,
        score: Int,
        total: Int,
        now: Long = System.currentTimeMillis()
    ) = transaction {
        validateCourse(course)
        require(suggestedUnit.isNotBlank() && total > 0 && score in 0..total)
        if (!hasTable("learn_diagnostic")) return@transaction
        db.execSQL(
            """INSERT OR REPLACE INTO learn_diagnostic(course,suggested_unit,score,total,completed_at)
               VALUES(?,?,?,?,?)""",
            arrayOf(course, suggestedUnit, score, total, now)
        )
    }

    fun saveDiagnostic(assessment: DiagnosticAssessment, now: Long = System.currentTimeMillis()) =
        saveDiagnostic(assessment.courseId, assessment.suggestedUnit, assessment.score, assessment.total, now)

    fun getDiagnostic(course: String): DiagnosticResult? {
        validateCourse(course)
        if (!hasTable("learn_diagnostic")) return null
        return db.rawQuery(
            "SELECT suggested_unit,score,total,completed_at FROM learn_diagnostic WHERE course=?",
            arrayOf(course)
        ).use { cursor ->
            if (!cursor.moveToFirst()) null
            else DiagnosticResult(
                course = course,
                suggestedUnit = cursor.getString(0),
                score = cursor.getInt(1),
                total = cursor.getInt(2),
                completedAt = cursor.getLong(3)
            )
        }
    }

    fun diagnostic(course: String): DiagnosticResult? = getDiagnostic(course)

    fun recordImmersion(
        itemId: String,
        course: String,
        kind: String,
        score: Int? = null,
        now: Long = System.currentTimeMillis()
    ) = transaction {
        validateCourse(course)
        require(itemId.isNotBlank())
        when (kind) {
            "radio" -> require(br.app.lingo.domain.radio.RadioCatalog.byId(itemId)?.courseId == course)
            "writing" -> require(br.app.lingo.domain.writing.WritingCatalog.byId(itemId)?.courseId == course)
            else -> require(kind in setOf("story", "dialogue", "listening", "speaking", "grammar"))
        }
        require(score == null || score >= 0)
        if (!hasTable("immersion_progress")) return@transaction
        var prevCount = 0
        var prevBest: Int? = null
        db.rawQuery(
            "SELECT completed_count, best_score FROM immersion_progress WHERE item_id=?",
            arrayOf(itemId)
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                prevCount = cursor.getInt(0)
                prevBest = if (cursor.isNull(1)) null else cursor.getInt(1)
            }
        }
        val nextCount = prevCount + 1
        val nextBest = listOfNotNull(prevBest, score).maxOrNull()
        db.execSQL(
            """INSERT OR REPLACE INTO immersion_progress(item_id,course,kind,completed_count,best_score,last_stamp)
               VALUES(?,?,?,?,?,?)""",
            arrayOf(itemId, course, kind, nextCount, nextBest, now)
        )
    }

    fun immersionProgress(course: String): Map<String, ImmersionProgressRow> {
        validateCourse(course)
        if (!hasTable("immersion_progress")) return emptyMap()
        return db.rawQuery(
            "SELECT item_id,kind,completed_count,best_score,last_stamp FROM immersion_progress WHERE course=?",
            arrayOf(course)
        ).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    val row = ImmersionProgressRow(
                        itemId = cursor.getString(0),
                        course = course,
                        kind = cursor.getString(1),
                        completedCount = cursor.getInt(2),
                        bestScore = if (cursor.isNull(3)) null else cursor.getInt(3),
                        lastStamp = cursor.getLong(4)
                    )
                    put(row.itemId, row)
                }
            }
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
