package br.app.lingo.validation

import android.database.Cursor
import br.app.lingo.domain.nutrition.*
import br.app.lingo.feature.nutrition.*
import java.lang.reflect.Proxy
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class NutritionIntegrityTest {
    private val rice = Food(
        "rice", "Arroz", "Cereal", "Cozido", "Tabela", "123", "1", "",
        100.0, listOf("130", "2", "28", "0", "1")
    )
    private val meal = Meal("meal", "lunch", "Almoço", "Cozido", 100.0, listOf(Ingredient(rice, 100.0)))

    @Test fun decimalConversionIsExactForStandardAndCalibratedUnits() {
        val measure = PersonalMeasure("m", rice.id, "Minha xícara", "xícara", 100.0)
        assertEquals(29.0, Nutrition.convert(0.29, "xícara", 100.0), 0.0)
        assertEquals(29.0, measure.gramsFor(0.29), 0.0)
        assertEquals(0.029, Nutrition.convert(29.0, "mg"), 0.0)
        assertEquals(0.0, measure.gramsFor(0.0), 0.0)
        for (value in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { measure.gramsFor(value) }
            assertThrows(IllegalArgumentException::class.java) { Nutrition.convert(value, "kg") }
        }
    }

    @Test fun quickAddKeepsOldCompositionAndMergesOnlyMatchingRows() {
        val revised = rice.copy(values = listOf("200", "3", "42", "0", "2"))
        val added = meal.withQuickPortion(revised, 30.0).withQuickPortion(revised.copy(), 20.0)
        assertEquals(listOf(Ingredient(rice, 100.0), Ingredient(revised, 50.0)), added.ingredients)
        assertEquals(230.0, Nutrition.totals(added.ingredients).first().known!!, 0.0)
        assertEquals(150.0, added.yieldGrams, 0.0)
        for (changed in listOf(
            rice.copy(referenceGrams = 50.0), rice.copy(carbMethod = "available"),
            rice.copy(extendedValues = mapOf(ExtendedNutrient.SODIUM to "2")),
            rice.copy(extendedProvenance = mapOf(ExtendedNutrient.SODIUM to "Fonte"))
        )) assertEquals(2, meal.withQuickPortion(changed, 1.0).ingredients.size)
    }

    @Test fun adjustIngredientMassZeroDoesNotRegisterAQuickPortion() {
        val other = rice.copy(id = "other")
        val plan = meal.withQuickPortion(other, 12.0)
        val uses = mutableListOf<Pair<Food, Double>>()
        val adjusted = plan.adjustIngredientMass(rice.id, 0.0) { f, grams -> uses += f to grams }
        assertTrue(uses.isEmpty())
        assertEquals(0.0, adjusted.ingredients.first().grams, 0.0)
        assertEquals(12.0, adjusted.yieldGrams, 0.0)
        adjusted.adjustIngredientMass(rice.id, 23.0) { f, grams -> uses += f to grams }
        assertEquals(listOf(rice to 23.0), uses)
        assertThrows(IllegalArgumentException::class.java) {
            meal.adjustIngredientMass(rice.id, 0.0) { _, _ -> fail() }
        }
    }

    @Test fun automaticYieldUsesOneAlternativeAndOnlyEnabledOptionals() {
        fun row(n: Int, mass: Double, group: String = "", optional: Boolean = false, enabled: Boolean = true) =
            RecipeComponent(n.toString().padStart(12, '0'), Ingredient(rice, mass), optional, enabled, group)
        val recipe = CustomRecipe(
            "recipe-00000000-0000-0000-0000-000000000001", "Prato", "lunch", "Cozinhar", 1.0, null,
            listOf(row(1, 10.0), row(2, 20.0, "Base"), row(3, 80.0, " base "),
                row(4, 30.0, optional = true), row(5, 40.0, optional = true, enabled = false))
        )
        assertEquals(60.0, recipe.automaticYield(), 0.0)
    }

    @Test fun favoritesDistinguishSameLabelByMassAndOrigin() {
        fun key(food: Food, grams: Double) = QuickPortionStore.portionId(food, "Uma colher", grams)
        val id = key(rice, 25.0)
        assertEquals(id, key(rice.copy(), 25.0))
        assertNotEquals(id, key(rice, 25.1))
        assertNotEquals(id, key(rice.copy(id = "other"), 25.0))
        assertNotEquals(id, key(rice.copy(source = "Rótulo"), 25.0))
    }

    @Test fun existingDayReadsAnUnplannedDateOnceWithoutSeeding() {
        val date = LocalDate.of(2026, 12, 10)
        var queries = 0
        var closed = false
        val rows = readExistingDay(date) { sql, args ->
            queries++
            assertTrue(sql.startsWith("SELECT "))
            assertTrue(sql.contains("FROM meal_plan"))
            assertFalse(sql.contains("planner_seed"))
            assertArrayEquals(arrayOf(date.toString()), args)
            Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Cursor::class.java)) { _, method, _ ->
                when (method.name) {
                    "moveToNext" -> false
                    "close" -> { closed = true; null }
                    else -> error(method.name)
                }
            } as Cursor
        }
        assertTrue(rows.isEmpty())
        assertEquals(1, queries)
        assertTrue(closed)
    }
}
