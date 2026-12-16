package br.app.lingo.feature.languages

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.core.LocalBackup
import br.app.lingo.domain.learning.stories
import br.app.lingo.domain.learning.passages
import br.app.lingo.domain.radio.RadioCatalog
import br.app.lingo.domain.radio.RadioEpisode
import br.app.lingo.domain.radio.track
import br.app.lingo.domain.learning.Story
import br.app.lingo.domain.writing.WritingCatalog
import br.app.lingo.domain.writing.WritingModality

data class RadioProgress(
    val episodeId: String,
    val courseId: String,
    val positionSegment: Int = 0,
    val completed: Boolean = false,
    val favorite: Boolean = false,
    val lastPlayedMs: Long = System.currentTimeMillis(),
    val positionMs: Int? = null,
    val heard: String? = null
) {
    val inProgress: Boolean get() = !completed &&
        (positionSegment > 0 || (positionMs ?: 0) > 0 || heard?.contains('1') == true)

    fun resumeAt(episode: RadioEpisode) = episode.track.resumeAt(positionMs, positionSegment, heard, completed)
}

data class WritingDraft(
    val activityId: String,
    val courseId: String,
    val modality: WritingModality,
    val draftText: String,
    val revisionCount: Int = 0,
    val completed: Boolean = false,
    val updatedMs: Long = System.currentTimeMillis()
)

data class DraftRevision(val number: Int, val text: String, val savedMs: Long)

data class ReaderProgress(
    val storyId: String,
    val courseId: String,
    val positionIndex: Int = 0,
    val favorite: Boolean = false,
    val completed: Boolean = false,
    val updatedMs: Long = System.currentTimeMillis()
)

/** Merge independent events against the latest row, never a snapshot captured by a player callback. */
class ImmersionDataStore(private val db: SQLiteDatabase) {
    private inline fun <T> atomic(action: () -> T): T {
        db.beginTransaction()
        try {
            val value = action()
            db.setTransactionSuccessful()
            return value
        } finally {
            db.endTransaction()
        }
    }

    fun updateRadio(
        episode: RadioEpisode, position: Int? = null, coverage: String? = null,
        toggleFavorite: Boolean = false, passedQuiz: Boolean = false
    ): RadioProgress = atomic {
        val old = radioProgress(episode.id) ?: RadioProgress(episode.id, episode.courseId, lastPlayedMs = 0)
        val track = episode.track
        val known = old.heard ?: track.emptyCoverage
        val heard = if (coverage == null) known else {
            require(track.validCoverage(coverage))
            String(CharArray(known.length) { if (coverage[it] == '1') '1' else known[it] })
        }
        val complete = old.completed || track.heardProgramme(heard) || (passedQuiz && track.heardSegment(heard))
        val next = old.copy(
            positionMs = position ?: old.positionMs,
            positionSegment = position?.let(track::segmentAt) ?: old.positionSegment,
            heard = if (old.heard != null || position != null) heard else null,
            completed = complete,
            favorite = if (toggleFavorite) !old.favorite else old.favorite,
            lastPlayedMs = if (position != null) System.currentTimeMillis() else old.lastPlayedMs
        )
        saveRadioProgress(next)
        if (complete && !old.completed) {
            LearningStore(db).recordImmersion(episode.id, episode.courseId, "radio", null)
        }
        next
    }

    fun saveProduction(draft: WritingDraft, previousText: String? = null): WritingDraft = atomic {
        val old = writingDraft(draft.activityId)
        val next = draft.copy(
            completed = old?.completed == true || draft.completed,
            revisionCount = maxOf(old?.revisionCount ?: 0, draft.revisionCount)
        )
        saveWritingDraft(next)
        if (previousText != null && previousText.isNotBlank() && draft.revisionCount > (old?.revisionCount ?: 0)) {
            db.execSQL("""INSERT INTO writing_revision(activity_id,revision,draft_text,saved_ms)
                VALUES(?,?,?,?)""", arrayOf(draft.activityId, draft.revisionCount,
                LocalBackup.checkedText(previousText), draft.updatedMs))
            db.execSQL("DELETE FROM writing_revision WHERE activity_id=? AND revision<=?",
                arrayOf(draft.activityId, draft.revisionCount - 5))
        }
        if (next.completed && old?.completed != true) {
            LearningStore(db).recordImmersion(draft.activityId, draft.courseId, "writing", null)
        }
        next
    }

    fun revisions(id: String): List<DraftRevision> =
        read("SELECT revision,draft_text,saved_ms FROM writing_revision WHERE activity_id=? ORDER BY revision DESC", id) {
            DraftRevision(it.getInt(0), it.getString(1), it.getLong(2))
        }

    fun updateReader(story: Story, position: Int? = null, toggleFavorite: Boolean = false, score: Int? = null) = atomic {
        val old = readerProgress(story.id) ?: ReaderProgress(story.id, story.courseId)
        val next = old.copy(
            positionIndex = position ?: old.positionIndex,
            favorite = if (toggleFavorite) !old.favorite else old.favorite,
            completed = score != null || old.completed,
            updatedMs = System.currentTimeMillis()
        )
        saveReaderProgress(next)
        if (score != null) LearningStore(db).recordImmersion(story.id, story.courseId, "story", score)
        next
    }

    fun radioProgress(episodeId: String): RadioProgress? =
        read("$radioQuery WHERE r.episode_id=?", episodeId, ::radio).singleOrNull()

    fun radioProgressByCourse(courseId: String): List<RadioProgress> =
        read("$radioQuery WHERE course_id=? ORDER BY last_played_ms DESC, r.episode_id", courseId, ::radio)

    fun saveRadioProgress(progress: RadioProgress) = atomic { with(progress) {
        val episode = requireNotNull(RadioCatalog.byId(episodeId))
        require(episode.courseId == courseId)
        require(positionSegment in episode.segments.indices && lastPlayedMs >= 0)
        require((positionMs == null) == (heard == null))
        db.execSQL(
            """INSERT OR REPLACE INTO radio_progress
               (episode_id,course_id,position_segment,completed,favorite,last_played_ms) VALUES(?,?,?,?,?,?)""",
            arrayOf(episodeId, courseId, positionSegment, completed, favorite, lastPlayedMs)
        )
        if (positionMs != null && heard != null) {
            require(positionMs in 0..episode.track.durationMs && episode.track.validCoverage(heard))
            require(episode.track.segmentAt(positionMs) == positionSegment)
            db.execSQL("INSERT INTO radio_timeline(episode_id,position_ms,heard) VALUES(?,?,?)",
                arrayOf(episodeId, positionMs, heard))
        }
    } }

    fun writingDraft(activityId: String): WritingDraft? =
        read("$draftQuery WHERE activity_id=?", activityId, ::draft).singleOrNull()

    fun writingDraftsByCourse(courseId: String): List<WritingDraft> =
        read("$draftQuery WHERE course_id=? ORDER BY updated_ms DESC, activity_id", courseId, ::draft)

    fun saveWritingDraft(draft: WritingDraft) = atomic { with(draft) {
        require(WritingCatalog.byId(activityId)?.courseId == courseId)
        require(revisionCount >= 0 && updatedMs >= 0)
        // REPLACE would cascade-delete the revision history.
        val values = android.content.ContentValues().apply {
            put("activity_id", activityId)
            put("course_id", courseId)
            put("modality", modality.name)
            put("draft_text", LocalBackup.checkedText(draftText))
            put("revision_count", revisionCount)
            put("completed", completed)
            put("updated_ms", updatedMs)
        }
        if (db.update("writing_draft", values, "activity_id=?", arrayOf(activityId)) == 0) {
            db.insertOrThrow("writing_draft", null, values)
        }
    } }

    fun readerProgress(storyId: String): ReaderProgress? =
        read("$readerQuery WHERE story_id=?", storyId, ::reader).singleOrNull()

    fun readerProgressByCourse(courseId: String): List<ReaderProgress> =
        read("$readerQuery WHERE course_id=? ORDER BY updated_ms DESC, story_id", courseId, ::reader)

    fun saveReaderProgress(progress: ReaderProgress) = with(progress) {
        val story = requireNotNull(stories.firstOrNull { it.id == storyId && it.courseId == courseId })
        require(positionIndex in story.passages().indices && updatedMs >= 0)
        db.execSQL(
            """INSERT OR REPLACE INTO reader_progress
               (story_id,course_id,position_index,favorite,completed,updated_ms) VALUES(?,?,?,?,?,?)""",
            arrayOf(storyId, courseId, positionIndex, favorite, completed, updatedMs)
        )
    }

    private fun <T> read(sql: String, key: String, decode: (Cursor) -> T): List<T> =
        db.rawQuery(sql, arrayOf(key)).use { cursor ->
            buildList { while (cursor.moveToNext()) add(decode(cursor)) }
        }

    private companion object {
        const val radioQuery =
            "SELECT r.episode_id,course_id,position_segment,completed,favorite,last_played_ms,t.position_ms,t.heard " +
                "FROM radio_progress r LEFT JOIN radio_timeline t ON t.episode_id=r.episode_id"
        const val draftQuery =
            "SELECT activity_id,course_id,modality,draft_text,revision_count,completed,updated_ms FROM writing_draft"
        const val readerQuery =
            "SELECT story_id,course_id,position_index,favorite,completed,updated_ms FROM reader_progress"

        fun radio(c: Cursor) = RadioProgress(
            c.getString(0), c.getString(1), c.getInt(2), c.getInt(3) == 1, c.getInt(4) == 1, c.getLong(5),
            if (c.isNull(6)) null else c.getInt(6), c.getString(7)
        )

        fun draft(c: Cursor) = WritingDraft(
            c.getString(0), c.getString(1), WritingModality.valueOf(c.getString(2)), c.getString(3),
            c.getInt(4), c.getInt(5) == 1, c.getLong(6)
        )

        fun reader(c: Cursor) = ReaderProgress(
            c.getString(0), c.getString(1), c.getInt(2), c.getInt(3) == 1, c.getInt(4) == 1, c.getLong(5)
        )
    }
}
