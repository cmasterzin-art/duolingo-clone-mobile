package br.app.lingo.validation

import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.nutrition.Nutrition
import org.junit.Assert.*
import org.junit.Test

class CatalogAcceptanceTest {
    private fun meal(id: String): Meal = Catalog.meals.single { it.id == id }
    private fun Meal.gramsOf(id: String) = ingredients.filter { it.food.id == id }.sumOf { it.grams }

    @Test fun breakfastUsesExactlyOneOfFiveDrinksAndRetainsWorkbookPrecision() {
        val baseWeights = mapOf("T53" to 60.0, "T488" to 100.0, "T468" to 30.0, "T182" to 100.0)
        val ingredients = baseWeights.map { (id, grams) ->
            br.app.lingo.domain.nutrition.Ingredient(Catalog.foods.single { it.id == id }, grams)
        }
        val exact = requireNotNull(Nutrition.totals(ingredients)[0].known)
        assertEquals(500.8094070347827, exact, 0.000001)
        val roundedSourceFixture = mapOf("T53" to "300", "T488" to "146", "T468" to "257", "T182" to "98")
        val fixture = ingredients.map { line ->
            val printed = roundedSourceFixture.getValue(line.food.id)
            line.copy(food = line.food.copy(source = "Fixture com kcal inteiras da edição impressa",
                values = listOf(printed) + line.food.values.drop(1)))
        }
        assertEquals(501.1, requireNotNull(Nutrition.totals(fixture)[0].known), 0.000001)
        for (drinkId in listOf("SU01", "SU02", "SU03", "SU04", "BE01")) {
            val drink = meal(drinkId)
            val breakfast = meal("CF01-" + drinkId)
            assertEquals(drinkId, breakfast.drinkId)
            assertEquals(baseWeights.keys + drink.ingredients.map { it.food.id },
                breakfast.ingredients.map { it.food.id }.toSet())
            val expected = exact + requireNotNull(Nutrition.totals(drink.ingredients)[0].known)
            assertEquals(drinkId, expected, requireNotNull(Nutrition.totals(breakfast.ingredients)[0].known), 0.000001)
        }
    }

    @Test fun everyVariantReferencesExistingFoodAndHasAStableUniqueId() {
        val expected = mapOf("breakfast" to 14, "lunch" to 8, "snack" to 8, "dinner" to 3, "drink" to 9)
        val foodIds = Catalog.foods.map { it.id }.toSet()
        assertEquals(Catalog.foods.size, foodIds.size)
        assertEquals(Catalog.meals.size, Catalog.meals.map { it.id }.distinct().size)
        expected.forEach { (category, count) ->
            val entries = Catalog.options(category)
            assertEquals(category, count, entries.size)
            entries.forEach { item ->
                assertTrue(item.id, item.yieldGrams > 0)
                assertTrue(item.id, item.ingredients.isNotEmpty())
                assertTrue(item.id, item.ingredients.all { it.food.id in foodIds && it.grams >= 0 })
            }
        }
    }

    @Test fun breakfastAndLunchUseExactlyOneValidCombination() {
        Catalog.options("breakfast").forEach { entry ->
            val drinks = if (entry.id.startsWith("CF03")) listOf("SU01","SU02","SU03","SU04")
                         else listOf("SU01","SU02","SU03","SU04","BE01")
            assertTrue(entry.id, entry.drinkId in drinks)
            val drink = meal(requireNotNull(entry.drinkId))
            drink.ingredients.forEach { line ->
                assertEquals(entry.id + " / " + line.food.id, line.grams, entry.gramsOf(line.food.id), 0.00001)
            }
            assertEquals(100.0, entry.gramsOf("T182"), 0.00001)
        }
        for (carb in listOf("AC01", "AC02")) {
            for (protein in listOf("PR01", "PR02", "PR03", "PR04")) {
                val lunch = meal("AL00-" + carb + "-" + protein)
                assertEquals(180.0, lunch.gramsOf("T3"), 0.00001)
                assertEquals(150.0, lunch.gramsOf("T561"), 0.00001)
                assertEquals(5.0, lunch.gramsOf("T260"), 0.00001)
                assertEquals(0.0, lunch.gramsOf("T272"), 0.00001)
                assertEquals(if (carb == "AC01") 120.0 else 100.0, lunch.gramsOf("T91"), 0.00001)
                assertEquals(if (carb == "AC02") 5.0 else 0.0, lunch.gramsOf("T261"), 0.00001)
            }
        }
    }

    @Test fun servingsOfFruitSugarOilAndOptionalFillingsMatchRecipes() {
        for ((id, sugar) in mapOf("SU01" to 0.0, "SU02" to 10.0, "SU03" to 0.0, "SU04" to 10.0,
            "CH04" to 12.0, "BE01" to 0.0)) {
            assertEquals(id, sugar, meal(id).gramsOf("T492"), 0.00001)
        }
        listOf("SU01", "SU02", "SU03", "SU04").forEach {
            assertEquals(240.0, meal(it).ingredients.sumOf { ingredient -> ingredient.grams }, 0.00001)
        }
        Catalog.options("snack").filter { it.id.startsWith("LN02") }.forEach {
            assertEquals(100.0, listOf("T229", "T182", "T256").sumOf { fruit -> it.gramsOf(fruit) }, 0.00001)
            assertEquals(15.0, it.gramsOf("T453"), 0.00001)
        }
        assertEquals(0.0, meal("JT01").gramsOf("T524"), 0.00001)
        assertEquals(5.0, meal("JT02").gramsOf("T272"), 0.00001)
        assertEquals(405.0, meal("JT02").ingredients.sumOf { it.grams }, 0.00001)
        assertEquals(400.0, meal("JT02").yieldGrams, 0.00001)
    }

    @Test fun originalTacoSamplesMatchPublishedEditionAtItsDisplayPrecision() {
        val rice = Catalog.foods.single { it.id == "T3" }
        val actual = Nutrition.totals(listOf(br.app.lingo.domain.nutrition.Ingredient(rice,100.0)))
        val expected = listOf(128.0,2.5,28.1,0.2,1.6)
        expected.forEachIndexed { index, amount ->
            assertEquals("Arroz cozido, T3, índice " + index, amount, requireNotNull(actual[index].known),
                if (index == 0) 0.5 else 0.051)
        }
        assertTrue(Catalog.foods.single { it.id == "T170" }.values[3].equals("Tr", ignoreCase = true))
        for (id in listOf("T326","T475")) {
            assertTrue(id, Catalog.foods.single { it.id == id }.values[4].equals("NA", ignoreCase = true))
        }
    }
}
