package br.app.lingo.validation

import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.LingoDb
import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.nutrition.ExtendedNutrient
import br.app.lingo.domain.nutrition.HouseholdMeasures
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.NutritionCsvExport
import br.app.lingo.feature.nutrition.PersonalMeasureStore
import br.app.lingo.feature.nutrition.QuickPortionStore
import br.app.lingo.feature.nutrition.consumedExtendedTotals
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class Nutrition12StoreTest {
    private val files = SyntheticDatabase()
    private val date = LocalDate.of(2026, 5, 14)

    @After
    fun cleanUp() = files.close()

    @Test
    fun personalMeasuresQuickPortionsAndInlineAdjustmentDoNotDuplicateOrAutoConsume() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val measureStore = PersonalMeasureStore(db)
            val quickStore = QuickPortionStore(db)
            val diary = MealDiary(db)

            // Personal measures start empty and stay separate from official IBGE measures
            assertTrue(measureStore.all().isEmpty())
            assertTrue(HouseholdMeasures.forFood("T3").isNotEmpty())
            val spoon = measureStore.save("T3", "Minha colher de servir", "colher", 52.0)
            assertEquals(104.0, spoon.gramsFor(2.0), 1e-9)

            // Inline mass adjustment updates planned slot without duplicating ingredients or consuming
            val initialDay = diary.day(date)
            val lunch = initialDay.single { it.category == "lunch" }
            assertNull(lunch.consumed)
            val initialCount = lunch.planned.ingredients.size
            val updatedLunch = diary.adjustIngredientMass(date, "lunch", "T3", 210.0)
            assertEquals(initialCount, updatedLunch.ingredients.size)
            assertEquals(1, updatedLunch.ingredients.count { it.food.id == "T3" })
            assertEquals(210.0, updatedLunch.ingredients.single { it.food.id == "T3" }.grams, 1e-9)
            assertNull(diary.day(date).single { it.category == "lunch" }.consumed)

            // Recent quick portion recorded
            assertTrue(quickStore.recent().any { it.foodId == "T3" && it.grams == 210.0 })

            // Repeat meal onto next day stays strictly planned (consumed stays null)
            val tomorrow = date.plusDays(1)
            val repeated = diary.repeatMeal(date, tomorrow, "lunch")
            assertEquals(210.0, repeated.ingredients.single { it.food.id == "T3" }.grams, 1e-9)
            assertNull(diary.day(tomorrow).single { it.category == "lunch" }.consumed)

            // Manual confirmation still required and preserves extended nutrients in snapshot
            diary.record(date, updatedLunch)
            val recorded = diary.day(date).single { it.category == "lunch" }
            assertNotNull(recorded.consumed)
            val ext = consumedExtendedTotals(diary.day(date))
            assertNotNull(ext[ExtendedNutrient.POTASSIUM]?.known)
            assertNull(ext[ExtendedNutrient.ADDED_SUGARS]?.known)
            assertTrue(ext[ExtendedNutrient.ADDED_SUGARS]?.partial == true)
        }
    }

    @Test
    fun weeklyTemplatesAndCsvExportPreservePinnedAndConsumedData() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val diary = MealDiary(db)
            val week1Start = LocalDate.of(2026, 5, 11)
            val week2Start = LocalDate.of(2026, 5, 18)

            val monLunch = diary.day(week1Start).single { it.category == "lunch" }.planned
            val altLunch = Catalog.options("lunch").first { it.id != monLunch.id }
            diary.choose(week1Start, altLunch)
            diary.record(week1Start, altLunch)
            val template = diary.saveWeekAsTemplate(week1Start, "Semana leve")
            assertEquals(1, diary.weekTemplates().size)

            // Pinning a slot in week 2 protects it when template is applied
            val week2Monday = diary.day(week2Start).single { it.category == "lunch" }.planned
            diary.setPinned(week2Start, "lunch", true)
            diary.applyWeekTemplate(template.id, week2Start)
            assertEquals(week2Monday.id, diary.day(week2Start).single { it.category == "lunch" }.planned.id)

            // CSV export formats valid header and rows offline
            val days = diary.history(week1Start, week1Start)
            val csv = NutritionCsvExport.buildCsv(days)
            assertTrue(csv.startsWith("data,categoria,status,refeicao,energia_kcal"))
            assertTrue(csv.contains("planejado"))
            assertTrue(csv.contains("consumido"))
            assertTrue(csv.contains(altLunch.name))
            assertFalse(diary.deleteWeekTemplate("missing"))
            assertTrue(diary.deleteWeekTemplate(template.id))
        }
    }
}
