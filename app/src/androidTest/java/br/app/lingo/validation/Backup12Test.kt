package br.app.lingo.validation

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.LingoDb
import br.app.lingo.core.LocalBackup
import br.app.lingo.core.createLingoSchemaV1
import br.app.lingo.core.createLingoSchemaV2
import br.app.lingo.domain.learning.ErrorCategory
import br.app.lingo.domain.learning.stories
import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.radio.RadioCatalog
import br.app.lingo.domain.writing.WritingCatalog
import br.app.lingo.domain.writing.WritingModality
import br.app.lingo.feature.languages.ImmersionDataStore
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.RadioProgress
import br.app.lingo.feature.languages.ReaderProgress
import br.app.lingo.feature.languages.WritingDraft
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.PersonalMeasureStore
import br.app.lingo.feature.nutrition.QuickPortionStore
import br.app.lingo.feature.speaking.SpeakingPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class Backup12Test {
    private val files = SyntheticDatabase()

    @After
    fun cleanUp() = files.close()

    @Test
    fun schema7RoundTripsImmersionAndRejectsInvalidRowsBeforeRestore() {
        val episode = RadioCatalog.episodes.first()
        val activity = WritingCatalog.byCourse("es").first()
        val story = stories.first()
        val radio = RadioProgress(episode.id, episode.courseId, 1, favorite = true, lastPlayedMs = 123)
        val draft = WritingDraft(activity.id, activity.courseId, WritingModality.REWRITE, "¡Hola!\nSoy Ana.", 2, true, 456)
        val reader = ReaderProgress(story.id, story.courseId, 3, completed = true, updatedMs = 789)
        val output = ByteArrayOutputStream()
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val store = ImmersionDataStore(db)
            store.saveRadioProgress(radio)
            store.saveWritingDraft(draft.copy(draftText = "", revisionCount = 0, completed = false))
            store.saveWritingDraft(draft)
            store.saveReaderProgress(reader)
            LocalBackup.export(db, output)
        }
        val envelope = JSONObject(output.toString("UTF-8"))
        assertEquals(6, envelope.getInt("version"))
        assertEquals(7, envelope.getInt("schema"))

        fun edited(version: Int, edit: (JSONObject) -> Unit): LocalBackup.Document {
            val copy = JSONObject(envelope.toString())
            val data = JSONObject(copy.getString("payload"))
            edit(data.getJSONObject("tables"))
            val payload = data.toString()
            val checksum = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray())
                .joinToString("") { "%02x".format(it.toInt() and 255) }
            copy.put("version", version).put("schema", version + 1).put("payload", payload).put("sha256", checksum)
            return LocalBackup.read(copy.toString().byteInputStream())
        }

        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val store = ImmersionDataStore(db)
            val original = LocalBackup.read(output.toByteArray().inputStream())
            LocalBackup.restore(db, original)
            assertEquals(radio, store.radioProgress(episode.id))
            assertEquals(draft, store.writingDraft(activity.id))
            assertEquals(reader, store.readerProgress(story.id))
            for ((table, field, invalid) in listOf(
                Triple("radio_progress", "position_segment", -1),
                Triple("radio_progress", "favorite", 2),
                Triple("writing_draft", "modality", "OTHER"),
                Triple("writing_draft", "course_id", "en"),
                Triple("writing_draft", "revision_count", Long.MAX_VALUE),
                Triple("reader_progress", "updated_ms", -1),
                Triple("reader_progress", "story_id", "unknown")
            )) {
                val broken = edited(6) { it.getJSONArray(table).getJSONObject(0).put(field, invalid) }
                assertTrue("$table.$field", runCatching { LocalBackup.restore(db, broken) }.isFailure)
                assertEquals(draft, store.writingDraft(activity.id))
            }
            for (version in listOf(4, 3)) {
                val legacy = edited(version) { tables ->
                    tables.remove("radio_timeline")
                    tables.remove("writing_revision")
                    listOf("radio_progress", "writing_draft", "reader_progress").forEach { tables.remove(it) }
                    if (version == 3) listOf("adventure_progress", "adventure_session").forEach { tables.remove(it) }
                }
                LocalBackup.restore(db, legacy)
                assertTrue(store.radioProgressByCourse(episode.courseId).isEmpty())
                assertTrue(store.writingDraftsByCourse(activity.courseId).isEmpty())
                assertTrue(store.readerProgressByCourse(story.courseId).isEmpty())
            }
        }
    }

    @Test
    fun legacySchema2BackupFromVersion11RestoresCleanlyIntoSchema3Database() {
        val v2Name = files.name()
        val v3TargetName = files.name()

        // Create a real schema-2 database & export a v1-format (schema=2) backup payload
        files.context.openOrCreateDatabase(v2Name, Context.MODE_PRIVATE, null).use { db ->
            db.setForeignKeyConstraintsEnabled(true)
            createLingoSchemaV1(db)
            createLingoSchemaV2(db)
            db.execSQL("INSERT INTO app_preference VALUES('theme', 'dark')")
            db.execSQL("INSERT INTO learn_pref VALUES('course', 'es')")
            db.execSQL("INSERT INTO learn_finish VALUES(1,'en','en-01',1748777581000,'2025-06-01')")
            db.execSQL(
                "INSERT INTO meal_plan VALUES(?,'breakfast',?,1)",
                arrayOf(LegacyV1Fixture.date.toString(), LegacyV1Fixture.consumed)
            )
            db.execSQL(
                "INSERT INTO meal_consumption VALUES(?,'breakfast',?,?)",
                arrayOf(LegacyV1Fixture.date.toString(), LegacyV1Fixture.consumed, LegacyV1Fixture.recordedAt)
            )
            db.version = 2
        }

        val v1EnvelopeBytes = files.context.openOrCreateDatabase(v2Name, Context.MODE_PRIVATE, null).use { db ->
            val tables = JSONObject()
            val names = db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' " +
                    "AND name!='android_metadata' ORDER BY rowid",
                null
            ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
            names.forEach { table ->
                val cols = db.rawQuery("PRAGMA table_info($table)", null).use { c ->
                    buildList { while (c.moveToNext()) add(c.getString(1) to c.getString(2).uppercase()) }
                }
                val rows = JSONArray()
                db.rawQuery("SELECT * FROM $table", null).use { c ->
                    while (c.moveToNext()) {
                        val obj = JSONObject()
                        cols.forEachIndexed { idx, (col, _) ->
                            val v = when (c.getType(idx)) {
                                android.database.Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                android.database.Cursor.FIELD_TYPE_INTEGER -> c.getLong(idx)
                                android.database.Cursor.FIELD_TYPE_FLOAT -> c.getDouble(idx)
                                android.database.Cursor.FIELD_TYPE_STRING -> c.getString(idx)
                                else -> JSONObject.NULL
                            }
                            obj.put(col, v)
                        }
                        rows.put(obj)
                    }
                }
                tables.put(table, rows)
            }
            val payload = JSONObject().put("tables", tables).toString()
            val sha = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
            JSONObject().put("format", "lingo.local.backup").put("version", 1).put("schema", 2)
                .put("payload", payload).put("sha256", sha).toString().toByteArray(Charsets.UTF_8)
        }

        val document = LocalBackup.read(v1EnvelopeBytes.inputStream())
        LocalBackup.validate(document)

        LingoDb(files.context, v3TargetName).use { target ->
            val db = target.writableDatabase
            // Seed v3 rows that must be replaced by the restored v1 backup
            PersonalMeasureStore(db).save("T3", "Colher antiga", "colher", 45.0)
            LocalBackup.restore(db, document)
        }

        LingoDb(files.context, v3TargetName).use { target ->
            val db = target.writableDatabase
            assertEquals(7, db.version)
            assertEquals("es", LearningStore(db).selectedCourse())
            assertEquals(1, LearningStore(db).completionCount("en-01"))
            assertEquals("dark", db.readString("SELECT value FROM app_preference WHERE name='theme'"))
            assertEquals(LegacyV1Fixture.consumed, consumptionJson(db))
            assertTrue(PersonalMeasureStore(db).all().isEmpty())
            assertTrue(checkNoForeignKeyProblems(db))
        }
    }

    @Test
    fun schema3BackupRoundTripsAllV3TablesAndRejectsCorruptV3Rows() {
        val sourceName = files.name()
        val destName = files.name()

        val exportedBytes = LingoDb(files.context, sourceName).use { helper ->
            val db = helper.writableDatabase
            val learning = LearningStore(db)
            learning.selectCourse("es")
            learning.finishLesson("es-30")
            learning.saveDiagnostic("es", "A1 Â· Vida cotidiana", 9, 12)
            learning.recordErrorLog("es", "es-30-ex-1", ErrorCategory.ACCENTUATION, "grammar-es-preguntas")
            learning.recordImmersion("dialogue-es-hotel", "es", "dialogue", 3)

            val measure = PersonalMeasureStore(db).save("T3", "Minha colher de arroz", "colher", 48.0)
            val rice = Catalog.foods.single { it.id == "T3" }
            QuickPortionStore(db).recordUse(rice, 144.0, "3 colheres", favorite = true)
            val diary = MealDiary(db)
            diary.day(LegacyV1Fixture.date)
            diary.saveWeekAsTemplate(LegacyV1Fixture.date, "Semana padrÃ£o 1.2")
            SpeakingPreferences.setKeepRecordings(db, true)

            assertEquals("Minha colher de arroz", PersonalMeasureStore(db).forFood("T3").single().label)
            assertEquals(measure.id, PersonalMeasureStore(db).forFood("T3").single().id)

            ByteArrayOutputStream().use { out ->
                LocalBackup.export(db, out)
                out.toByteArray()
            }
        }

        val doc = LocalBackup.read(exportedBytes.inputStream())
        LocalBackup.validate(doc)

        LingoDb(files.context, destName).use { dest ->
            val db = dest.writableDatabase
            LocalBackup.restore(db, doc)
        }

        LingoDb(files.context, destName).use { dest ->
            val db = dest.writableDatabase
            val learning = LearningStore(db)
            assertEquals("es", learning.selectedCourse())
            assertEquals(1, learning.completionCount("es-30"))
            assertEquals("A1 Â· Vida cotidiana", learning.getDiagnostic("es")?.suggestedUnit)
            assertEquals(1, learning.errorSummary("es")[ErrorCategory.ACCENTUATION])
            assertEquals(3, learning.immersionProgress("es")["dialogue-es-hotel"]?.bestScore)
            assertEquals(48.0, PersonalMeasureStore(db).forFood("T3").single().gramsPerUnit, 0.0)
            assertTrue(QuickPortionStore(db).favorites().any { it.foodId == "T3" && it.grams == 144.0 })
            assertEquals("Semana padrÃ£o 1.2", MealDiary(db).weekTemplates().single().name)
            assertTrue(SpeakingPreferences.keepRecordings(db))
            assertTrue(checkNoForeignKeyProblems(db))
        }

        // Corrupt a v3 row (invalid personal measure weight <= 0) and confirm rejection
        val envelope = JSONObject(exportedBytes.decodeToString())
        val payload = JSONObject(envelope.getString("payload"))
        payload.getJSONObject("tables").getJSONArray("personal_measure").getJSONObject(0).put("grams_per_unit", -5.0)
        val serialized = payload.toString()
        val sha = MessageDigest.getInstance("SHA-256").digest(serialized.encodeToByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val badBytes = envelope.put("payload", serialized).put("sha256", sha).toString().encodeToByteArray()
        val badDoc = LocalBackup.read(badBytes.inputStream())
        try {
            LocalBackup.validate(badDoc)
            fail("Corrupted personal_measure must be rejected")
        } catch (_: Exception) {
            // Expected
        }
    }
}
