package br.app.lingo.validation

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.LingoDb
import br.app.lingo.core.References
import br.app.lingo.core.createLingoSchemaV1
import br.app.lingo.core.createLingoSchemaV2
import br.app.lingo.domain.learning.ErrorCategory
import br.app.lingo.domain.memory.ReviewGrade
import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.nutrition.CustomRecipe
import br.app.lingo.domain.nutrition.Ingredient
import br.app.lingo.domain.nutrition.RecipeComponent
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.memory.MemoryStore
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.PersonalMeasureStore
import br.app.lingo.feature.nutrition.RecipeBook
import br.app.lingo.feature.speaking.SpeakingPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class Migration12Test {
    private val files = SyntheticDatabase()
    private val name = files.name()
    private val context = files.context

    @After
    fun cleanUp() = files.close()

    @Test
    fun v2DatabaseUpgradesToV3WithoutLosingFsrsRecipesPlannerOrSnapshots() {
        val personalVocabId: String
        val customRecipe = CustomRecipe(
            id = "recipe-11111111-2222-3333-4444-555555555555",
            name = "Arroz e feijÃ£o 1.1",
            category = "lunch",
            preparation = "Cozidos",
            yieldGrams = 330.0,
            servings = 1,
            components = listOf(
                RecipeComponent("000000000001", Ingredient(Catalog.foods.single { it.id == "T3" }, 180.0)),
                RecipeComponent("000000000002", Ingredient(Catalog.foods.single { it.id == "T561" }, 150.0))
            )
        )
        val ratingTime = Instant.parse("2025-07-10T10:15:00Z")

        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.setForeignKeyConstraintsEnabled(true)
            db.beginTransaction()
            try {
                createLingoSchemaV1(db)
                createLingoSchemaV2(db)
                db.execSQL("INSERT INTO app_preference VALUES('theme', 'dark')")
                db.execSQL("INSERT INTO learn_pref VALUES('course', 'en')")
                db.execSQL("INSERT INTO learn_attempt VALUES(1,'en','en-10-ex-1',1,1752142500000,'2025-07-10')")
                db.execSQL("INSERT INTO learn_finish VALUES(1,'en','en-10',1752142500000,'2025-07-10')")
                db.execSQL("INSERT INTO food_label VALUES(?, ?)", arrayOf(LegacyV1Fixture.foodId, LegacyV1Fixture.label))
                db.execSQL(
                    "INSERT INTO food_metadata VALUES(?, 'Marca 1.1', 100.0, 'g', NULL, 1)",
                    arrayOf(LegacyV1Fixture.foodId)
                )
                db.execSQL(
                    "INSERT INTO meal_plan VALUES(?,'breakfast',?,1)",
                    arrayOf(LegacyV1Fixture.date.toString(), LegacyV1Fixture.consumed)
                )
                db.execSQL(
                    "INSERT INTO meal_consumption VALUES(?,'breakfast',?,?)",
                    arrayOf(LegacyV1Fixture.date.toString(), LegacyV1Fixture.consumed, LegacyV1Fixture.recordedAt)
                )
                db.execSQL("INSERT INTO nutrition_reference VALUES(1, 2000.0, 100.0, 250.0, 60.0, 28.0, 2200.0)")
                db.execSQL("INSERT INTO planner_seed VALUES(?)", arrayOf(LegacyV1Fixture.date.toString()))
                db.execSQL("INSERT INTO planner_pin VALUES(?,'breakfast')", arrayOf(LegacyV1Fixture.date.toString()))

                val memory = MemoryStore(db)
                val entry = memory.newPersonal("en").copy(term = "notebook", translation = "caderno")
                personalVocabId = entry.id
                memory.savePersonal(entry)
                memory.setFavorite(entry, true)
                memory.rate(entry, ReviewGrade.GOOD, at = ratingTime)

                RecipeBook(db).save(customRecipe, editing = false)
                db.version = 2
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }

        LingoDb(context, name).use { helper ->
            val db = helper.writableDatabase
            assertEquals(7, db.version)
            assertTrue(checkNoForeignKeyProblems(db))

            val learning = LearningStore(db)
            assertEquals("en", learning.selectedCourse())
            assertEquals(1, learning.completionCount("en-10"))

            val memory = MemoryStore(db)
            val restoredCard = memory.cards("en").single { it.entry.id == personalVocabId }
            assertEquals("notebook", restoredCard.entry.term)
            assertTrue(restoredCard.favorite)
            assertEquals(1, restoredCard.state.reviews)
            assertEquals(ratingTime, memory.history(restoredCard.entry).single().at)

            val meal = MealDiary(db).day(LegacyV1Fixture.date).single { it.category == "breakfast" }
            assertTrue(meal.pinned)
            assertEquals(LegacyV1Fixture.consumed, consumptionJson(db))
            assertEquals(listOf(customRecipe), RecipeBook(db).all())
            assertEquals(listOf(2000.0, 100.0, 250.0, 60.0, 28.0, 2200.0), References.read(db).values)
            assertEquals("dark", db.readString("SELECT value FROM app_preference WHERE name='theme'"))

            // New v3 tables must exist, start empty, and persist writes cleanly
            assertTrue(PersonalMeasureStore(db).all().isEmpty())
            assertFalse(SpeakingPreferences.keepRecordings(db))
            learning.saveDiagnostic("en", "A1 Â· AlimentaÃ§Ã£o e compras", 8, 12)
            learning.recordErrorLog("en", "en-10-ex-1", ErrorCategory.SUBJECT_VERB_AGREEMENT, "grammar-en-do")
            learning.recordImmersion("story-en-park", "en", "story", 2)
            PersonalMeasureStore(db).save("T561", "Minha concha", "concha", 135.0)
            SpeakingPreferences.setKeepRecordings(db, true)
        }

        LingoDb(context, name).use { helper ->
            val reopened = helper.writableDatabase
            assertEquals(7, reopened.version)
            assertEquals("A1 Â· AlimentaÃ§Ã£o e compras", LearningStore(reopened).getDiagnostic("en")?.suggestedUnit)
            assertEquals(1, LearningStore(reopened).errorSummary("en")[ErrorCategory.SUBJECT_VERB_AGREEMENT])
            assertEquals(1, LearningStore(reopened).immersionProgress("en")["story-en-park"]?.completedCount)
            assertEquals(135.0, PersonalMeasureStore(reopened).forFood("T561").single().gramsPerUnit, 0.0)
            assertTrue(SpeakingPreferences.keepRecordings(reopened))
            assertTrue(checkNoForeignKeyProblems(reopened))
        }
    }
}
