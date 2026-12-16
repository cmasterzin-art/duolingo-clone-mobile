package br.app.lingo.validation

import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.*
import br.app.lingo.domain.learning.stories
import br.app.lingo.domain.radio.RadioCatalog
import br.app.lingo.domain.radio.track
import br.app.lingo.domain.writing.WritingCatalog
import br.app.lingo.feature.languages.ImmersionDataStore
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.RadioProgress
import br.app.lingo.feature.languages.WritingDraft
import br.app.lingo.feature.nutrition.MealDiary
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class Lingo153PersistenceTest {
    private val files = SyntheticDatabase()
    private val episode = RadioCatalog.forCourse("es").first()
    private val track = episode.track
    private val firstPart = track.heardBetween(track.emptyCoverage, 0, track.starts[1])
    private val activity = WritingCatalog.byCourse("en").first()
    private val draft = WritingDraft(activity.id, activity.courseId, activity.defaultModality, "My first draft.")
    private val story = stories.first()

    @After fun cleanUp() = files.close()

    @Test fun genuineSchemaSixMigratesOnceAndRecoversOnlyCompletedModules() {
        val name = files.name()
        val newerEpisode = RadioCatalog.forCourse("es")[1]
        files.context.openOrCreateDatabase(name, android.content.Context.MODE_PRIVATE, null).use { db ->
            createLingoSchemaV1(db)
            createLingoSchemaV2(db)
            createLingoSchemaV3(db)
            createLingoSchemaV4(db)
            createLingoSchemaV5(db)
            createLingoSchemaV6(db)
            val data = ImmersionDataStore(db)
            data.saveRadioProgress(RadioProgress(episode.id, "es", 2, completed = true, favorite = true, lastPlayedMs = 567))
            data.saveRadioProgress(RadioProgress(newerEpisode.id, "es", 1, favorite = true, lastPlayedMs = 456))
            data.saveWritingDraft(draft.copy(completed = true, revisionCount = 3))
            LearningStore(db).recordImmersion(story.id, story.courseId, "story", 2, now = 123)
            db.version = 6
        }
        repeat(2) {
            LingoDb(files.context, name).use { helper ->
                val db = helper.writableDatabase
                assertEquals(7, db.version)
                val store = LearningStore(db)
                val data = ImmersionDataStore(db)
                val completed = store.immersionProgress("es").getValue(episode.id)
                assertEquals(1, completed.completedCount)
                assertNull(completed.bestScore)
                assertFalse(store.immersionProgress("es").containsKey(newerEpisode.id))
                assertTrue(data.radioProgress(episode.id)!!.favorite)
                assertNull(data.radioProgress(episode.id)!!.heard)
                assertEquals(1, store.immersionProgress("en").getValue(activity.id).completedCount)
                assertEquals(2, store.immersionProgress(story.courseId).getValue(story.id).bestScore)
                assertEquals(draft.draftText, data.writingDraft(activity.id)!!.draftText)
                assertEquals(3, data.writingDraft(activity.id)!!.revisionCount)
                LocalBackup.export(db, ByteArrayOutputStream())
            }
        }
    }

    @Test fun radioMergesTapsAndListeningWithoutCountingASeekOrDuplicatingCompletions() {
        val name = files.name()
        LingoDb(files.context, name).use { helper ->
            val store = ImmersionDataStore(helper.writableDatabase)
            store.saveRadioProgress(RadioProgress(episode.id, "es", positionSegment = 1))
            store.updateRadio(episode, toggleFavorite = true)
            val skipped = store.updateRadio(episode, track.durationMs, track.emptyCoverage, passedQuiz = true)
            assertFalse(skipped.completed)
            assertTrue(skipped.favorite)
            val listened = store.updateRadio(episode, track.starts[1], firstPart)
            assertFalse(listened.completed)
            assertTrue(listened.favorite)
            val passed = store.updateRadio(episode, passedQuiz = true)
            assertTrue(passed.completed)
            assertEquals(firstPart, passed.heard)
            store.updateRadio(episode, position = 1350, coverage = track.emptyCoverage, passedQuiz = true)
        }
        LingoDb(files.context, name).use { helper ->
            val db = helper.writableDatabase
            val store = ImmersionDataStore(db)
            val latest = store.radioProgress(episode.id)!!
            assertTrue(latest.completed && latest.favorite)
            assertEquals(1350, latest.positionMs)
            assertEquals(0, latest.positionSegment)
            assertEquals(firstPart, latest.heard)
            assertEquals(1, LearningStore(db).immersionProgress("es").getValue(episode.id).completedCount)
            val next = RadioCatalog.forCourse("es")[1]
            val complete = store.updateRadio(next, next.track.durationMs,
                next.track.heardBetween(next.track.emptyCoverage, 0, next.track.durationMs))
            assertTrue(complete.completed)
            val failed = runCatching { store.saveRadioProgress(latest.copy(positionMs = track.durationMs + 1)) }
            assertTrue(failed.isFailure)
            assertEquals(latest, store.radioProgress(episode.id))
        }
    }

    @Test fun readerBookmarksAndFiveMostRecentRewritesSurviveReopenAndRestore() {
        val name = files.name()
        val output = ByteArrayOutputStream()
        LingoDb(files.context, name).use { helper ->
            val db = helper.writableDatabase
            val store = ImmersionDataStore(db)
            store.updateReader(story, toggleFavorite = true)
            store.updateReader(story, position = 1)
            store.updateReader(story, score = 2)
            var last = store.saveProduction(draft)
            for (n in 1..7) {
                last = store.saveProduction(draft.copy(draftText = "Version $n.", revisionCount = n,
                    completed = n == 5), previousText = last.draftText)
            }
            store.saveProduction(last.copy(draftText = "Final.", completed = false))
            store.updateRadio(episode, track.starts[1] + 134, firstPart)
            LocalBackup.export(db, output)
        }
        for (target in listOf(name, files.name())) {
            LingoDb(files.context, target).use { helper ->
                val db = helper.writableDatabase
                if (target != name) LocalBackup.restore(db, LocalBackup.read(output.toByteArray().inputStream()))
                val store = ImmersionDataStore(db)
                val reader = store.readerProgress(story.id)!!
                assertTrue(reader.completed && reader.favorite)
                assertEquals(1, reader.positionIndex)
                val result = store.writingDraft(activity.id)!!
                assertTrue(result.completed)
                assertEquals("Final.", result.draftText)
                assertEquals((6 downTo 2).map { "Version $it." }, store.revisions(activity.id).map { it.text })
                assertEquals(1, LearningStore(db).immersionProgress("en").getValue(activity.id).completedCount)
                assertEquals(firstPart, store.radioProgress(episode.id)?.heard)
                assertEquals(track.starts[1] + 134, store.radioProgress(episode.id)?.positionMs)
            }
        }
    }

    @Test fun backupsRejectInconsistentTimelinesAndRevisionsAndAcceptLastRelease() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val store = ImmersionDataStore(db)
            val checkpoint = store.updateRadio(episode, track.starts[1] + 120, firstPart, toggleFavorite = true)
            val latest = store.saveProduction(draft.copy(revisionCount = 1), "Old draft.")
            val output = ByteArrayOutputStream()
            LocalBackup.export(db, output)
            fun edited(version: Int, change: (JSONObject) -> Unit): LocalBackup.Document {
                val envelope = JSONObject(output.toString("UTF-8"))
                val data = JSONObject(envelope.getString("payload"))
                change(data.getJSONObject("tables"))
                val payload = data.toString()
                val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray())
                    .joinToString("") { "%02x".format(it.toInt() and 255) }
                envelope.put("version", version).put("schema", version + 1)
                    .put("payload", payload).put("sha256", digest)
                return LocalBackup.read(envelope.toString().byteInputStream())
            }
            for ((table, field, value) in listOf(
                Triple("radio_progress", "position_segment", episode.segments.size),
                Triple("radio_timeline", "position_ms", 0),
                Triple("radio_timeline", "position_ms", track.durationMs + 1),
                Triple("radio_timeline", "heard", "0"),
                Triple("writing_revision", "revision", 2),
                Triple("writing_revision", "draft_text", " ")
            )) {
                val bad = edited(6) { it.getJSONArray(table).getJSONObject(0).put(field, value) }
                assertTrue("$table.$field", runCatching { LocalBackup.restore(db, bad) }.isFailure)
                assertEquals(checkpoint, store.radioProgress(episode.id))
                assertEquals("Old draft.", store.revisions(activity.id).single().text)
            }
            val legacy = edited(5) {
                it.remove("radio_timeline")
                it.remove("writing_revision")
            }
            LocalBackup.restore(db, legacy)
            assertEquals(checkpoint.copy(positionMs = null, heard = null), store.radioProgress(episode.id))
            assertEquals(latest, store.writingDraft(activity.id))
            assertTrue(store.revisions(activity.id).isEmpty())
            val legacyFinished = edited(5) {
                it.remove("radio_timeline")
                it.remove("writing_revision")
                it.getJSONArray("radio_progress").getJSONObject(0).put("completed", 1)
                it.getJSONArray("writing_draft").getJSONObject(0).put("completed", 1)
            }
            LocalBackup.restore(db, legacyFinished)
            assertEquals(1, LearningStore(db).immersionProgress("es").getValue(episode.id).completedCount)
            assertEquals(1, LearningStore(db).immersionProgress("en").getValue(activity.id).completedCount)
        }
    }

    @Test fun previewComparesVerifiedCountsWithoutApplyingTheBackup() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val diary = MealDiary(db)
            val day = LocalDate.of(2026, 5, 21)
            diary.record(day, diary.day(day).first().planned)
            val store = ImmersionDataStore(db)
            store.updateRadio(episode, track.starts[1], firstPart)
            store.saveProduction(draft.copy(revisionCount = 1), "Before.")
            val output = ByteArrayOutputStream()
            LocalBackup.export(db, output)
            val file = LocalBackup.read(output.toByteArray().inputStream())
            diary.unmark(day, diary.day(day).first().category)
            val changed = store.saveProduction(draft.copy(draftText = "Changed.", revisionCount = 2), draft.draftText)
            val preview = LocalBackup.preview(db, file)
            assertEquals(LocalBackup.Summary(0, 1, 1, 1, 1), preview.file)
            assertEquals(LocalBackup.Summary(0, 0, 1, 1, 2), preview.device)
            assertEquals(changed, store.writingDraft(activity.id))
            assertTrue(diary.day(day).all { it.consumed == null })
            LocalBackup.restore(db, preview.document)
            assertEquals(draft.draftText, store.writingDraft(activity.id)?.draftText)
            assertEquals(1, diary.day(day).count { it.consumed != null })
            assertEquals(preview.file, LocalBackup.preview(db, file).device)
        }
    }

    @Test fun undoRestoresOriginalTimeSnapshotAndDayStatusWithoutErasingLaterChanges() {
        LingoDb(files.context, files.name()).use { helper ->
            val diary = MealDiary(helper.writableDatabase)
            val day = LocalDate.of(2026, 2, 3)
            val meal = diary.day(day).first()
            val undoFirst = diary.changeConsumption(day, meal.category, meal.planned)
            undoFirst()
            assertTrue(diary.day(day).all { it.consumed == null })
            diary.record(day, meal.planned)
            diary.markDayComplete(day, true)
            val original = diary.day(day)
            val replacement = diary.options(meal.category).first { it != meal.planned }
            val undoEdit = diary.changeConsumption(day, meal.category, replacement)
            assertFalse(diary.isDayComplete(day))
            undoEdit()
            assertEquals(original, diary.day(day))
            assertTrue(diary.isDayComplete(day))
            val undoRemoval = diary.changeConsumption(day, meal.category, null)
            undoRemoval()
            assertEquals(original, diary.day(day))
            assertTrue(diary.isDayComplete(day))
            val stale = diary.changeConsumption(day, meal.category, null)
            diary.record(day, replacement)
            val latest = diary.day(day)
            assertTrue(runCatching { stale() }.isFailure)
            assertEquals(latest, diary.day(day))
        }
    }
}
