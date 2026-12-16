package br.app.lingo.validation

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.core.LingoDb
import br.app.lingo.core.References
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.nutrition.MealDiary
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class Migration11Test {
    private val files = SyntheticDatabase()
    private val name = files.name()
    private val context = files.context

    @After
    fun cleanUp() = files.close()

    @Test
    fun actualV1SchemaPreservesProgressSnapshotsGoalsAndThemeAfterUpdateAndReopen() {
        context.getSharedPreferences("interface", Context.MODE_PRIVATE).edit().putString("theme", "dark").commit()
        LegacyV1Fixture.install(context, name)

        LingoDb(context, name).use { helper ->
            val database = helper.writableDatabase
            assertEquals(7, database.version)
            assertTrue(checkNoForeignKeyProblems(database))
            val learning = LearningStore(database)
            assertEquals("es", learning.selectedCourse())
            assertEquals(1, learning.completionCount("en-01"))
            assertEquals(0, learning.completionCount("es-01"))
            assertEquals(2, learning.stats("en", LegacyV1Fixture.date).attempts)
            assertEquals(1, learning.stats("es", LegacyV1Fixture.date).attempts)
            assertEquals(listOf("en-01-choice"), learning.reviewIds("en"))
            assertEquals(emptyList<String>(), learning.reviewIds("es"))
            val session = requireNotNull(learning.session("en"))
            assertEquals("migration-fixture-v1", session.token)
            assertEquals(listOf("en-01-choice", "en-01-type"), session.ids)
            assertEquals(0, session.position)
            assertEquals(false, session.feedback)
            assertEquals("en-01-choice", session.exercise?.id)
            learning.advance(session)
            assertEquals(1, learning.session("en")?.position)

            val preserved = MealDiary(database).day(LegacyV1Fixture.date).single { it.category == "breakfast" }
            assertEquals("CF01-SU01", preserved.planned.id)
            assertEquals(90.0, preserved.planned.ingredients.single().grams, 0.0)
            assertEquals(40.0, preserved.consumed?.ingredients?.single()?.grams ?: -1.0, 0.0)
            assertEquals(49.6, preserved.savedTotals?.first()?.known ?: -1.0, 0.000001)
            assertEquals(LegacyV1Fixture.recordedAt, preserved.recordedAt)
            assertEquals(LegacyV1Fixture.consumed, consumptionJson(database))
            assertEquals(LegacyV1Fixture.label, database.readString(
                "SELECT snapshot FROM food_label WHERE id = ?", arrayOf(LegacyV1Fixture.foodId)
            ))
            assertEquals(listOf(2100.0, 90.0, null, 60.0, 25.0, 2300.0), References.read(database).values)
            assertEquals("dark", database.readString("SELECT value FROM app_preference WHERE name = 'theme'"))
            database.execSQL("UPDATE app_preference SET value = 'light' WHERE name = 'theme'")
        }

        LingoDb(context, name).use { helper ->
            val reopened = helper.writableDatabase
            assertEquals(7, reopened.version)
            assertEquals(1, LearningStore(reopened).session("en")?.position)
            assertEquals("light", reopened.readString("SELECT value FROM app_preference WHERE name = 'theme'"))
            assertEquals(LegacyV1Fixture.consumed, consumptionJson(reopened))
            assertTrue(checkNoForeignKeyProblems(reopened))
        }
    }

    @Test
    fun installedPackageKeepsOriginalIdAndDisablesAutomaticCloudBackupAndInternet() {
        val installed = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertEquals("br.app.lingo.mobile", installed.packageName)
        assertEquals("1.5.3", installed.versionName)
        @Suppress("DEPRECATION")
        assertTrue(installed.versionCode == 12)
        assertEquals(26, context.applicationInfo.minSdkVersion)
        assertFalse("android.permission.INTERNET" in installed.requestedPermissions.orEmpty())
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }
}

/** Isolates fixture preferences and database names from the application's real state. */
internal class SyntheticDatabase {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix = "test-lingo-11-" + UUID.randomUUID()
    private val databaseNames = mutableListOf<String>()
    private val preferences = mutableSetOf<String>()
    val context: Context = object : ContextWrapper(target) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val isolatedName = prefix + "-" + name
            preferences.add(isolatedName)
            return baseContext.getSharedPreferences(isolatedName, mode)
        }
        override fun deleteSharedPreferences(name: String): Boolean =
            baseContext.deleteSharedPreferences(prefix + "-" + name)
    }

    fun name(): String = (prefix + "-" + databaseNames.size + ".db").also { databaseNames.add(it) }

    fun close() {
        databaseNames.forEach(target::deleteDatabase)
        preferences.forEach(target::deleteSharedPreferences)
    }
}

internal fun SQLiteDatabase.readString(sql: String, args: Array<String>? = null): String? =
    rawQuery(sql, args).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

internal fun checkNoForeignKeyProblems(database: SQLiteDatabase): Boolean =
    database.rawQuery("PRAGMA foreign_key_check", null).use { !it.moveToFirst() }

internal fun consumptionJson(database: SQLiteDatabase): String? = database.readString(
    "SELECT snapshot FROM meal_consumption WHERE day = ? AND category = 'breakfast'",
    arrayOf(LegacyV1Fixture.date.toString())
)

/** Canonical version 1 DDL copied into the fixture independently of current production schema helpers. */
internal object LegacyV1Fixture {
    val date: LocalDate = LocalDate.of(2025, 6, 1)
    const val recordedAt = "2025-06-01T08:33:00-03:00[America/Sao_Paulo]"
    const val foodId = "label-f02724b4-38dd-4fce-bc85-8ca4118a9f05"

    val label = """
        {"id":"$foodId","name":"RÃ³tulo sintÃ©tico","category":"Personalizado","preparation":"Preparado","source":"RÃ³tulo de teste","code":"QA-198","version":"1","url":"","referenceGrams":100.0,"values":["124","?","32","0","0"],"note":"Fonte local","carbMethod":"total","synonyms":["Exemplo"]}
    """.trimIndent()

    val consumed = """
        {"schema":1,"id":"CF01-SU01","name":"CafÃ© personalizado v1","category":"breakfast","preparation":"Preparado","yieldGrams":40.0,"note":"Snapshot congelado","drinkId":"SU01","ingredients":[{"food":$label,"grams":40.0,"totals":${amounts(49.6, 12.8)}}],"totals":${amounts(49.6, 12.8)}}
    """.trimIndent()

    private fun amounts(energy: Double, carbs: Double): String = listOf(energy, null, carbs, 0.0, 0.0)
        .joinToString(prefix = "[", postfix = "]") { known ->
            """{"known":$known,"partial":${known == null},"trace":false,"estimated":false,"notApplicable":false}"""
        }

    private val planned = """
        {"schema":1,"id":"CF01-SU01","name":"CafÃ© personalizado v1","category":"breakfast","preparation":"Preparado","yieldGrams":90.0,"note":"PorÃ§Ã£o do plano","drinkId":"SU01","ingredients":[{"food":$label,"grams":90.0,"totals":${amounts(111.6, 28.8)}}],"totals":${amounts(111.6, 28.8)}}
    """.trimIndent()

    private val schema = listOf(
        """CREATE TABLE learn_attempt(id INTEGER PRIMARY KEY, course TEXT NOT NULL, exercise TEXT NOT NULL,
            correct INTEGER NOT NULL CHECK(correct IN (0,1)), stamp INTEGER NOT NULL, local_day TEXT NOT NULL)""",
        "CREATE INDEX learn_attempt_course ON learn_attempt(course, stamp)",
        "CREATE TABLE learn_review(course TEXT NOT NULL, exercise TEXT PRIMARY KEY, stamp INTEGER NOT NULL)",
        """CREATE TABLE learn_finish(id INTEGER PRIMARY KEY, course TEXT NOT NULL, lesson TEXT NOT NULL,
            stamp INTEGER NOT NULL, local_day TEXT NOT NULL)""",
        "CREATE INDEX learn_finish_lesson ON learn_finish(lesson)",
        """CREATE TABLE learn_session(course TEXT PRIMARY KEY, mode TEXT NOT NULL, lesson TEXT, sequence TEXT NOT NULL,
            position INTEGER NOT NULL DEFAULT 0, feedback INTEGER, hits INTEGER NOT NULL DEFAULT 0, token TEXT NOT NULL)""",
        "CREATE TABLE learn_pref(name TEXT PRIMARY KEY, value TEXT NOT NULL)",
        """CREATE TABLE meal_plan (
            day TEXT NOT NULL, category TEXT NOT NULL, snapshot TEXT NOT NULL,
            customized INTEGER NOT NULL CHECK(customized IN (0,1)), PRIMARY KEY(day, category))""",
        """CREATE TABLE meal_consumption (
            day TEXT NOT NULL, category TEXT NOT NULL, snapshot TEXT NOT NULL, recorded_at TEXT NOT NULL,
            PRIMARY KEY(day, category), FOREIGN KEY(day,category) REFERENCES meal_plan(day,category))""",
        "CREATE TABLE food_label (id TEXT PRIMARY KEY NOT NULL, snapshot TEXT NOT NULL)",
        """CREATE TABLE nutrition_reference(
            id INTEGER PRIMARY KEY CHECK(id=1), energy REAL, protein REAL,
            carbohydrate REAL, fat REAL, fiber REAL, maintenance REAL
        )"""
    )

    fun install(context: Context, name: String) {
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.setForeignKeyConstraintsEnabled(true)
            db.beginTransaction()
            try {
                schema.forEach { db.execSQL(it) }
                db.execSQL("INSERT INTO learn_attempt VALUES(1,'en','en-01-choice',0,1748777580000,'2025-06-01')")
                db.execSQL("INSERT INTO learn_attempt VALUES(2,'en','en-01-type',1,1748777581000,'2025-06-01')")
                db.execSQL("INSERT INTO learn_attempt VALUES(3,'es','es-01-choice',1,1748777582000,'2025-06-01')")
                db.execSQL("INSERT INTO learn_review VALUES('en','en-01-choice',1748777580000)")
                db.execSQL("INSERT INTO learn_finish VALUES(1,'en','en-01',1748777581000,'2025-06-01')")
                db.execSQL("INSERT INTO learn_session VALUES('en','lesson','en-01','en-01-choice|en-01-type',0,0,0,'migration-fixture-v1')")
                db.execSQL("INSERT INTO learn_pref VALUES('course','es')")
                db.execSQL("INSERT INTO food_label VALUES(?, ?)", arrayOf(foodId, label))
                db.execSQL("INSERT INTO meal_plan VALUES(?,'breakfast',?,1)", arrayOf(date.toString(), planned))
                db.execSQL("INSERT INTO meal_consumption VALUES(?,'breakfast',?,?)", arrayOf(date.toString(), consumed, recordedAt))
                db.execSQL("INSERT INTO nutrition_reference VALUES(1, 2100.0, 90.0, NULL, 60.0, 25.0, 2300.0)")
                db.version = 1
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }
}
