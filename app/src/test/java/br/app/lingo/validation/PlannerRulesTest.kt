package br.app.lingo.validation

import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.nutrition.Ingredient
import br.app.lingo.feature.nutrition.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class PlannerRulesTest {
    @Test
    fun rejectsExplicitExclusionsAndUnavailableIngredients() {
        val dinner = Catalog.options("dinner")
        val allowed = dinner.last()
        val unavailable = dinner.first().ingredients.first().food.id
        val preferences = PlannerPreferences(
            ingredients = mapOf(unavailable to Availability.UNAVAILABLE),
            recipes = mapOf(dinner[1].id to RecipePreference.EXCLUDED)
        )
        assertEquals(allowed, PlannerRules.candidate(dinner, preferences, emptyList(), Random(42)))
        val allBlocked = preferences.copy(recipes = preferences.recipes + (allowed.id to RecipePreference.EXCLUDED))
        assertNull(PlannerRules.candidate(dinner, allBlocked, emptyList(), Random(42)))
    }

    @Test
    fun repeatsOnlyWhenNoFreshOptionExistsAndMaintainsDeterministicSelections() {
        val dinner = Catalog.options("dinner")
        val settings = PlannerPreferences(PlannerSettings(preferVariety = true, avoidRecent = true))
        val first = PlannerRules.candidate(dinner, settings, dinner.dropLast(1), Random(12))
        assertEquals(dinner.last(), first)
        assertEquals(first, PlannerRules.candidate(dinner, settings, dinner.dropLast(1), Random(12)))
        assertEquals(dinner.first(), PlannerRules.candidate(dinner.take(1), settings, dinner, Random(12)))
    }

    @Test
    fun shoppingGroupsGramsByFoodIdentityAndPreparation() {
        val lunch = Catalog.options("lunch").first()
        val cookedRice = lunch.ingredients.first { it.food.id == "T3" }
        val dryRice = cookedRice.copy(food = cookedRice.food.copy(preparation = "Cru"))
        val a = lunch.copy(ingredients = listOf(cookedRice.copy(grams = 100.0), dryRice.copy(grams = 50.0)))
        val b = lunch.copy(ingredients = listOf(cookedRice.copy(grams = 25.2), Ingredient(dryRice.food, 0.0)))
        val list = ingredientsForShopping(listOf(a, b))
        assertEquals(2, list.size)
        assertEquals(125.2, list.single { it.preparation == cookedRice.food.preparation }.amount, 1e-8)
        assertEquals(50.0, list.single { it.preparation == "Cru" }.amount, 1e-8)
        assertEquals(setOf("g"), list.map { it.unit }.toSet())
    }

    @Test
    fun weekStartsOnMondayAcrossCalendarBoundary() {
        assertEquals(LocalDate.of(2025, 12, 29), weekStart(LocalDate.of(2026, 1, 1)))
        assertEquals(LocalDate.of(2026, 1, 5), weekStart(LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun historyDoesNotTreatAnUnrecordedDateAsZero() {
        val blank = HistoryDay(LocalDate.of(2026, 1, 1), emptyList(), false)
        val summary = historySummary(listOf(blank))
        assertEquals(0, summary.recordedDays)
        assertNull(summary.consumed)
        assertNull(summary.averageRecorded)
        assertNull(summary.planned)
    }
}
