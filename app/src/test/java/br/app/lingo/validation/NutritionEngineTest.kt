package br.app.lingo.validation

import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.Ingredient
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.nutrition.Nutrition
import org.junit.Assert.*
import org.junit.Test

class NutritionEngineTest {
    @Test fun defaultMassesAndDecimalInputCanBeSavedWithoutQuoting() {
        assertEquals(530.0, requireNotNull(br.app.lingo.feature.nutrition.validMass("530")), 0.0001)
        assertEquals(12.5, requireNotNull(br.app.lingo.feature.nutrition.validMass("12,5")), 0.0001)
        assertEquals(0.0, requireNotNull(br.app.lingo.feature.nutrition.number("0")), 0.0)
        assertNull(br.app.lingo.feature.nutrition.validMass("0"))
        assertNull(br.app.lingo.feature.nutrition.number("'530'"))
        assertNull(br.app.lingo.feature.nutrition.number("NaN"))
        assertNull(br.app.lingo.feature.nutrition.number("4e9"))
    }
    private val tolerance = 0.0000001

    private fun food(
        id: String = "fixture",
        values: List<String> = listOf("71.13", "3.37", "4.21", "1.53", "2.03"),
        reference: Double = 40.0,
        preparation: String = "cru",
        method: String = "total"
    ) = Food(id, id, "Teste", preparation, "Fixture sintética", id, "1", "", reference, values,
        carbMethod = method)

    private fun portions(vararg entries: Pair<Food, Double>) =
        entries.map { Ingredient(it.first, it.second) }

    @Test fun decimalPortionUsesLabelReferenceAndSourceEnergy() {
        val sums = Nutrition.totals(portions(food() to 12.5))
        val expected = listOf(22.228125, 1.053125, 1.315625, 0.478125, 0.634375)
        sums.zip(expected).forEach { (actual, value) ->
            assertEquals(value, requireNotNull(actual.known), tolerance)
            assertFalse(actual.partial)
        }
    }

    @Test fun zeroTraceEstimatedNotApplicableAndMissingRemainDistinguishable() {
        val input = food(values = listOf("0", "Tr", "~6.0", "NA", "?"))
        val amounts = Nutrition.totals(portions(input to 40.0))
        assertEquals(0.0, requireNotNull(amounts[0].known), tolerance)
        assertFalse(amounts[0].trace)
        assertTrue(amounts[1].trace)
        assertTrue(amounts[2].estimated)
        assertEquals(6.0, requireNotNull(amounts[2].known), tolerance)
        assertTrue(amounts[3].notApplicable)
        assertNull(amounts[4].known)
        assertTrue(amounts[4].partial)
    }

    @Test fun missingNutrientPreservesKnownSubtotalAndOtherCompleteNutrients() {
        val partial = food(id = "partial", values = listOf("?", "2", "3", "4", "5"))
        val totals = Nutrition.totals(portions(food() to 40.0, partial to 20.0))
        assertEquals(71.13, requireNotNull(totals[0].known), tolerance)
        assertTrue(totals[0].partial)
        assertEquals(4.37, requireNotNull(totals[1].known), tolerance)
        assertFalse(totals[1].partial)
    }

    @Test fun edibleYieldControlsFractionOfIngredientTotals() {
        val lines = portions(food() to 65.0, food(id = "outro") to 15.0)
        val meal = Meal("synthetic-meal","dinner","Teste","Cozido",64.0,lines)
        val portion = Nutrition.serving(meal, 16.0)
        assertEquals(2, portion.size)
        assertEquals(16.25, portion[0].grams, tolerance)
        assertEquals(3.75, portion[1].grams, tolerance)
        val halfServing = Nutrition.totals(portion)
        assertEquals(35.565, requireNotNull(halfServing[0].known), tolerance)
    }

    @Test fun changingPreparedIngredientOrPortionChangesDaySum() {
        val raw = food("raw", values = listOf("94", "1", "1", "1", "1"))
        val cooked = food("cooked", values = listOf("32", "1", "1", "1", "1"), preparation = "cozido")
        val snack = portions(raw to 20.0)
        val before = Nutrition.totals(snack + portions(cooked to 90.0))[0]
        val after = Nutrition.totals(snack + portions(raw to 25.0))[0]
        assertEquals(119.0, requireNotNull(before.known), tolerance)
        assertEquals(105.75, requireNotNull(after.known), tolerance)
    }

    @Test fun carbohydrateMethodsDoNotProduceFalselyCompleteSum() {
        val available = food("available", method = "available")
        val total = food("total", method = "total")
        val carbohydrate = Nutrition.totals(portions(available to 40.0, total to 40.0))[2]
        assertTrue(carbohydrate.partial)
        assertNotEquals(8.42, carbohydrate.known ?: Double.NaN, tolerance)
    }

    @Test fun householdAndVolumeMeasuresRequireAnExplicitConversion() {
        assertEquals(25.5, Nutrition.convert(25.5, "g"), tolerance)
        assertEquals(20.6, Nutrition.convert(20.0, "ml", 1.03), tolerance)
        listOf("ml", "colher", "unidade").forEach { unit ->
            try {
                Nutrition.convert(1.0, unit)
                fail("Unidade sem equivalência deveria ser rejeitada: " + unit)
            } catch (expected: IllegalArgumentException) {
                // Nenhuma densidade nem porção foi fornecida.
            }
        }
    }

    @Test fun presentationRoundsAfterAggregation() {
        val tiny = food(reference = 100.0, values = listOf("4", "0.4", "0", "0", "0"))
        val totals = Nutrition.totals(List(3) { Ingredient(tiny, 10.0) })
        assertEquals(1.2, requireNotNull(totals[0].known), tolerance)
        assertEquals(0.12, requireNotNull(totals[1].known), tolerance)
        assertTrue(Nutrition.format(totals[0], 0).contains("1"))
        assertTrue(Nutrition.format(totals[1], 1).replace(',', '.').contains("0.1"))
    }
}
