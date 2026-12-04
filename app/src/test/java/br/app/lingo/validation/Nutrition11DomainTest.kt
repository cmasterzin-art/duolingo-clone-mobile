package br.app.lingo.validation

import br.app.lingo.domain.nutrition.*
import org.junit.Assert.*
import org.junit.Test

class Nutrition11DomainTest {
    private val food = Catalog.foods.associateBy { it.id }
    private val meals = Catalog.meals.associateBy { it.id }

    @Test fun validatesProvenanceAndAlternativesWithoutInsertingMissingValues() {
        val audit = NutritionCatalogValidator.audit(Catalog.foods, Catalog.meals)
        assertEquals(emptyList<NutritionFinding>(), audit.errors)
        assertEquals(setOf("TAPIOCA", "COADO", "GOMA-GUACIRA"), audit.limited.map { it.item }.toSet())
        val lunch = meals.getValue("AL00-AC01-PR04")
        val invalid = lunch.copy(ingredients = lunch.ingredients + listOf(
            Ingredient(food.getValue("T272"), 5.0), Ingredient(food.getValue("T260"), 5.0)
        ))
        val findings = NutritionCatalogValidator.audit(Catalog.foods, listOf(invalid)).errors
        assertTrue(findings.any { it.reason.contains("duas vezes") })
        assertTrue(findings.any { it.reason.contains("empanado") })
    }

    @Test fun weightsOfHydratedGumAndCookedDiskStaySeparate() {
        val breakfast = meals.getValue("CF03-SU01")
        val raw = Ingredient(food.getValue("GOMA-GUACIRA"), 70.0)
        val adjusted = replacePreparation(breakfast, setOf(0), listOf(raw), 56.0)
        assertEquals(breakfast.yieldGrams - 4.0, adjusted.yieldGrams, 1e-9)
        assertEquals(70.0, adjusted.ingredients.first().grams, 1e-9)
        assertEquals(breakfast.ingredients.drop(1), adjusted.ingredients.drop(1))
        val total = Nutrition.totals(listOf(raw))
        assertEquals(165.9, total[0].known!!, 1e-9)
        assertNull(total[2].known)
        assertTrue(total[2].partial)
        assertEquals(41.3, Nutrition.availableCarbs(listOf(raw)).known!!, 1e-9)
    }

    @Test fun strainingFinishedDrinkRemovesOriginalFruitAndAdditions() {
        val breakfast = meals.getValue("CF01-SU03")
        val fruitAndWater = setOf(breakfast.ingredients.size - 2, breakfast.ingredients.size - 1)
        val measured = Ingredient(food.getValue("COADO"), 178.0)
        val adjusted = replacePreparation(breakfast, fruitAndWater, listOf(measured), 178.0)
        assertEquals(adjusted.ingredients.last(), measured)
        assertFalse(adjusted.ingredients.any { it.food.id == "T200" })
        assertEquals(468.0, adjusted.yieldGrams, 1e-9)
        assertTrue(Nutrition.totals(adjusted.ingredients)[4].partial)
        assertNull(Nutrition.totals(listOf(measured))[4].known)
    }

    @Test fun optionalIngredientsAndExclusiveGroupsUseStableVariantsAndMeasuredYield() {
        val recipe = CustomRecipe("recipe-00000000-0000-0000-0000-000000000001", "Iogurte com fruta", "snack",
            "Misture", 300.0, 3, listOf(
                RecipeComponent("000000000001", Ingredient(food.getValue("T448"), 170.0)),
                RecipeComponent("000000000002", Ingredient(food.getValue("T182"), 100.0), alternativeGroup = "Fruta"),
                RecipeComponent("000000000003", Ingredient(food.getValue("T200"), 100.0), alternativeGroup = "fruta"),
                RecipeComponent("000000000004", Ingredient(food.getValue("T7"), 30.0), optional = true, includedByDefault = false)
            ))
        val variants = recipe.variants()
        assertEquals(4, variants.size)
        assertEquals(4, variants.map { it.id }.distinct().size)
        assertTrue(variants.all { variant -> variant.ingredients.count { it.food.id in setOf("T182", "T200") } == 1 })
        assertFalse(variants.first().ingredients.any { it.food.id == "T7" })
        assertEquals(100.0, recipe.servingMass()!!, 1e-9)
        val whole = Nutrition.totals(variants.first().ingredients)[0].known!!
        val portion = Nutrition.serving(variants.first(), recipe.servingMass()!!)
        assertEquals(whole / 3.0, Nutrition.totals(portion)[0].known!!, 1e-9)
    }

    @Test fun quantitiesRequireExplicitEquivalenceWhereNeeded() {
        assertEquals(62.5, Nutrition.convert(125.0, "mL", 0.5), 1e-9)
        assertThrows(IllegalArgumentException::class.java) { Nutrition.convert(125.0, "mL") }
        assertThrows(IllegalArgumentException::class.java) { Ingredient(food.getValue("T3"), -0.5) }
        assertThrows(IllegalArgumentException::class.java) { meals.getValue("JT01").copy(yieldGrams = 0.0) }
    }
}
