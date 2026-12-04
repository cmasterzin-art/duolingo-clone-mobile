package br.app.lingo.validation

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.LingoDb
import br.app.lingo.core.LocalBackup
import br.app.lingo.core.References
import br.app.lingo.domain.memory.ReviewGrade
import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.nutrition.CustomRecipe
import br.app.lingo.domain.nutrition.Ingredient
import br.app.lingo.domain.nutrition.RecipeComponent
import br.app.lingo.feature.memory.MemoryStore
import br.app.lingo.feature.nutrition.RecipeBook
import br.app.lingo.feature.languages.LearningStore
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class Backup11Test {
    private val files = SyntheticDatabase()

    @After
    fun cleanUp() = files.close()

    @Test
    fun validatedBackupRestoresMigratedRowsAndPreferencesAfterReopen() {
        val targetName = files.name()
        withMigrated { _, source ->
            source.execSQL("UPDATE app_preference SET value='dark' WHERE name='theme'")
            val vocabulary = MemoryStore(source).newPersonal("es").copy(term = "desayuno", translation = "café da manhã")
            val ratingAt = Instant.parse("2025-06-01T11:00:00Z")
            val memory = MemoryStore(source).run {
                savePersonal(vocabulary)
                setFavorite(vocabulary, true)
                rate(vocabulary, ReviewGrade.GOOD, at = ratingAt)
            }
            val rice = Catalog.foods.first { it.id == "T3" }
            val recipe = CustomRecipe("recipe-f02724b4-38dd-4fce-bc85-8ca4118a9f05", "Almoço sintético",
                "lunch", "Cozido", 160.0, 2,
                listOf(RecipeComponent("0123456789ab", Ingredient(rice, 160.0))))
            RecipeBook(source).save(recipe, editing = false)
            source.execSQL("INSERT INTO planner_seed VALUES(?)", arrayOf(LegacyV1Fixture.date.toString()))
            source.execSQL("INSERT INTO planner_pin VALUES(?,'breakfast')", arrayOf(LegacyV1Fixture.date.toString()))

            val backup = export(source)
            val document = LocalBackup.read(backup.inputStream())
            LocalBackup.validate(document)

            LingoDb(files.context, targetName).use { target ->
                val database = target.writableDatabase
                LearningStore(database).finishLesson("es-01")
                assertEquals(1, LearningStore(database).completionCount("es-01"))
                LocalBackup.restore(database, document)
            }

            LingoDb(files.context, targetName).use { target ->
                val database = target.writableDatabase
                val learning = LearningStore(database)
                assertEquals(1, learning.completionCount("en-01"))
                assertEquals(0, learning.completionCount("es-01"))
                assertEquals(listOf("en-01-choice"), learning.reviewIds("en"))
                assertEquals("migration-fixture-v1", learning.session("en")?.token)
                assertEquals("dark", database.readString("SELECT value FROM app_preference WHERE name = 'theme'"))
                assertEquals(LegacyV1Fixture.consumed, consumptionJson(database))
                assertEquals(2300.0, requireNotNull(References.read(database).values[5]), 0.0)
                assertTrue(checkNoForeignKeyProblems(database))
                assertEquals(
                    LegacyV1Fixture.label,
                    database.readString("SELECT snapshot FROM food_label WHERE id=?", arrayOf(LegacyV1Fixture.foodId))
                )
                val saved = MemoryStore(database).cards("es").single { it.entry.id == vocabulary.id }
                assertEquals(vocabulary, saved.entry)
                assertEquals(memory, saved.state)
                assertTrue(saved.favorite)
                assertEquals(ratingAt, MemoryStore(database).history(vocabulary).single().at)
                assertEquals(listOf(recipe), RecipeBook(database).all())
                assertEquals("breakfast", database.readString("SELECT category FROM planner_pin"))
                assertEquivalentTables(backup, export(database))
            }
        }
    }

    @Test
    fun truncatedGarbageTamperedAndFutureVersionBackupsAreRejectedAtRead() {
        withMigrated { backup, database ->
            val unsupported = JSONObject(backup.decodeToString()).put("version", 99).toString().encodeToByteArray()
            val wrongChecksum = JSONObject(backup.decodeToString()).put("sha256", "0".repeat(64))
                .toString().encodeToByteArray()
            val corruptUtf8 = byteArrayOf(0xC3.toByte(), 0x28)
            val trailingData = backup + byteArrayOf(0x20, 0x5B, 0x5D)
            val deep = ("{\"nested\":" + "[".repeat(2048) + "0" + "]".repeat(2048) + "}").encodeToByteArray()
            listOf(unsupported, wrongChecksum, corruptUtf8, trailingData, deep, backup.copyOf(backup.size / 2)).forEach { bytes ->
                rejected { LocalBackup.read(bytes.inputStream()) }
            }
            assertEquivalentTables(backup, export(database))
        }
    }

    @Test
    fun checksumValidFilesWithConflictingIdsOrOrphanedRowsAreRejected() {
        withMigrated { backup, database ->
            val duplicate = readEdited(backup) { tables ->
                val attempts = tables.getJSONArray("learn_attempt")
                attempts.put(attempts.getJSONObject(0))
            }
            rejected { LocalBackup.validate(duplicate) }
            rejected { LocalBackup.restore(database, duplicate) }

            val orphan = readEdited(backup) { tables ->
                tables.put("meal_plan", JSONArray())
            }
            rejected { LocalBackup.validate(orphan) }
            rejected { LocalBackup.restore(database, orphan) }
            assertEquivalentTables(backup, export(database))
        }
    }

    @Test
    fun checksumValidFilesWithInvalidSnapshotsOrLearningReferencesAreRejected() {
        withMigrated { backup, database ->
            val corruptedSnapshot = readEdited(backup) { tables ->
                val row = tables.getJSONArray("meal_consumption").getJSONObject(0)
                val snapshot = JSONObject(row.getString("snapshot")).put("totals", JSONArray())
                row.put("snapshot", snapshot.toString())
            }
            rejected { LocalBackup.validate(corruptedSnapshot) }

            val foreignExercise = readEdited(backup) { tables ->
                tables.getJSONArray("learn_session").getJSONObject(0).put("sequence", "es-01-choice")
            }
            rejected { LocalBackup.validate(foreignExercise) }

            val incompatibleNutrition = readEdited(backup) { tables ->
                tables.getJSONArray("nutrition_reference").getJSONObject(0).put("maintenance", -1)
            }
            rejected { LocalBackup.validate(incompatibleNutrition) }
            assertEquivalentTables(backup, export(database))
        }
    }

    @Test
    fun backupValidationRejectsOrphanedLessonModeBeforeReplacingLiveData() {
        withMigrated { backup, database ->
            val missingLesson = readEdited(backup) { tables ->
                val row = tables.getJSONArray("learn_session").getJSONObject(0)
                row.put("mode", "lesson")
                row.put("lesson", JSONObject.NULL)
            }
            rejected { LocalBackup.validate(missingLesson) }
            rejected { LocalBackup.restore(database, missingLesson) }

            val invalidPosition = readEdited(backup) { tables ->
                tables.getJSONArray("learn_session").getJSONObject(0).put("position", 4_294_967_296L)
            }
            rejected { LocalBackup.validate(invalidPosition) }
            assertEquivalentTables(backup, export(database))
        }
    }

    @Test
    fun brokenCustomRecipeAndUnsupportedUnitNeverEnterLiveDatabase() {
        withMigrated { backup, database ->
            val badRecipe = readEdited(backup) { tables ->
                tables.getJSONArray("custom_recipe").put(JSONObject()
                    .put("id", "recipe-f02724b4-38dd-4fce-bc85-8ca4118a9f05").put("snapshot", "{}"))
            }
            rejected { LocalBackup.validate(badRecipe) }
            rejected { LocalBackup.restore(database, badRecipe) }

            val unknownConversion = readEdited(backup) { tables ->
                tables.getJSONArray("food_metadata").put(JSONObject().put("id", LegacyV1Fixture.foodId)
                    .put("brand", "Rótulo sintético").put("portion", 100.0).put("unit", "ml")
                    .put("grams_per_unit", JSONObject.NULL).put("favorite", 0))
            }
            rejected { LocalBackup.validate(unknownConversion) }
            assertEquivalentTables(backup, export(database))
        }
    }

    @Test
    fun failureDuringWriteRollsBackExistingDatabaseIncludingRowsDeletedBeforeFailure() {
        withMigrated { backup, source ->
            val document = LocalBackup.read(backup.inputStream())
            LocalBackup.validate(document)
            val name = files.name()
            LingoDb(files.context, name).use { destination ->
                val database = destination.writableDatabase
                LearningStore(database).recordAttempt("es-01-choice", false)
                LearningStore(database).finishLesson("es-01")
                database.execSQL("UPDATE app_preference SET value='light' WHERE name='theme'")
                References(listOf(1800.0, null, null, null, null, null)).save(database)
                val before = export(database)
                database.execSQL(
                    """CREATE TRIGGER restore_failure BEFORE INSERT ON learn_finish
                        BEGIN SELECT RAISE(ABORT, 'Synthetic interrupted restore'); END"""
                )

                rejected { LocalBackup.restore(database, document) }

                assertEquivalentTables(before, export(database))
                assertEquals(1, LearningStore(database).completionCount("es-01"))
                assertEquals("light", database.readString("SELECT value FROM app_preference WHERE name='theme'"))
                assertNotNull(consumptionJson(source))
                assertTrue(checkNoForeignKeyProblems(database))
            }
        }
    }

    private fun withMigrated(test: (ByteArray, SQLiteDatabase) -> Unit) {
        val name = files.name()
        LegacyV1Fixture.install(files.context, name)
        LingoDb(files.context, name).use { helper ->
            val database = helper.writableDatabase
            test(export(database), database)
        }
    }

    private fun export(database: SQLiteDatabase): ByteArray = ByteArrayOutputStream().use { stream ->
        LocalBackup.export(database, stream)
        stream.toByteArray()
    }

    private fun readEdited(backup: ByteArray, mutate: (JSONObject) -> Unit): LocalBackup.Document {
        val envelope = JSONObject(backup.decodeToString())
        val payload = JSONObject(envelope.getString("payload"))
        mutate(payload.getJSONObject("tables"))
        val serialized = payload.toString()
        val sha = MessageDigest.getInstance("SHA-256").digest(serialized.encodeToByteArray())
            .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
        envelope.put("payload", serialized).put("sha256", sha)
        return LocalBackup.read(envelope.toString().byteInputStream())
    }

    private fun assertEquivalentTables(expected: ByteArray, actual: ByteArray) {
        fun tables(bytes: ByteArray): JSONObject =
            JSONObject(JSONObject(bytes.decodeToString()).getString("payload")).getJSONObject("tables")
        fun rows(array: JSONArray): List<String> =
            List(array.length()) { index -> array.getJSONObject(index).toString() }.sorted()
        val before = tables(expected)
        val after = tables(actual)
        assertEquals(before.keys().asSequence().toSet(), after.keys().asSequence().toSet())
        before.keys().asSequence().toSet().forEach { name -> assertEquals(name, rows(before.getJSONArray(name)), rows(after.getJSONArray(name))) }
    }

    private fun rejected(action: () -> Unit) {
        try {
            action()
            fail("Arquivo inválido ou restauração interrompida foram aceitos.")
        } catch (_: Exception) {
            // AssertionError remains uncaught if action unexpectedly succeeds.
        }
    }
}
