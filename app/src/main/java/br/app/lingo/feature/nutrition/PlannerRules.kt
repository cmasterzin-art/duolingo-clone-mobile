package br.app.lingo.feature.nutrition

import br.app.lingo.domain.nutrition.Amount
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.nutrition.Nutrition
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random

internal fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

internal object PlannerRules {
    fun candidate(options: List<Meal>, preferences: PlannerPreferences, recent: List<Meal>, random: Random): Meal? {
        var suitable = options.filter { meal ->
            preferences.recipes[meal.id] != RecipePreference.EXCLUDED &&
                meal.ingredients.none { it.grams > 0 && preferences.ingredients[it.food.id] == Availability.UNAVAILABLE }
        }
        if (suitable.isEmpty()) return null

        if (preferences.settings.avoidRecent) {
            val recentIds = recent.mapTo(mutableSetOf()) { it.id }
            val fresh = suitable.filterNot { it.id in recentIds }
            if (fresh.isNotEmpty()) suitable = fresh
        }
        if (preferences.settings.preferVariety) {
            val recentFamilies = recent.groupingBy(::family).eachCount()
            val leastRecent = suitable.minOf { recentFamilies[family(it)] ?: 0 }
            suitable = suitable.filter { (recentFamilies[family(it)] ?: 0) == leastRecent }
        }

        val known = preferences.ingredients.filterValues { it == Availability.AVAILABLE }.keys
        val weights = suitable.map { meal ->
            val marked = meal.ingredients.filter { it.grams > 0 && it.food.id in known }.map { it.food.id }.distinct().size
            1 + marked.coerceAtMost(10) + (if (preferences.recipes[meal.id] == RecipePreference.FAVORITE) 4 else 0)
        }
        var draw = random.nextInt(weights.sum())
        return suitable[weights.indexOfFirst { weight -> draw -= weight; draw < 0 }]
    }

    private fun family(meal: Meal): String = when {
        meal.id.startsWith("AL00-") -> meal.id.substringAfterLast('-')
        meal.id.startsWith("recipe-") -> meal.id.take(43)
        else -> meal.id.substringBefore('-')
    }
}

internal data class ShoppingLine(
    val id: String,
    val label: String,
    val category: String,
    val amount: Double,
    val unit: String,
    val preparation: String,
    val manual: Boolean = false,
    val checked: Boolean = false,
    val adjusted: Boolean = false
)

internal fun ingredientsForShopping(meals: List<Meal>): List<ShoppingLine> =
    meals.flatMap { it.ingredients }
        .filter { it.grams > 0 }
        .groupBy { listOf(it.food.id, it.food.category, it.food.preparation) }
        .mapNotNull { (key, ingredients) ->
            val food = ingredients.first().food
            val mass = ingredients.sumOf { it.grams }
            if (!mass.isFinite()) null
            else ShoppingLine(ingredientKey(key), food.name, food.category, mass, "g", food.preparation)
        }
        .sortedWith(compareBy(ShoppingLine::category, ShoppingLine::label))

private fun ingredientKey(parts: List<String>): String {
    val key = parts.joinToString("") { "${it.length}:$it" }
    return MessageDigest.getInstance("SHA-256").digest(key.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

data class HistoryDay(val date: LocalDate, val meals: List<DayMeal>, val complete: Boolean) {
    val recorded: Boolean get() = meals.any { it.consumed != null }
}

internal data class HistorySummary(
    val recordedDays: Int,
    val confirmedDays: Int,
    val planned: List<Amount>?,
    val consumed: List<Amount>?,
    val averageRecorded: List<Amount>?,
    val knownDays: List<Int>,
    val frequency: List<Pair<String, Int>>
)

internal fun historySummary(days: List<HistoryDay>): HistorySummary {
    val recorded = days.filter { it.recorded }
    val rows = days.flatMap { it.meals }
    val consumed = if (recorded.isEmpty()) null else consumedTotals(rows)
    val knownDays = List(5) { index ->
        recorded.count { day -> consumedTotals(day.meals)[index].known != null }
    }
    val averages = consumed?.mapIndexed { index, total ->
        val count = knownDays[index]
        total.copy(known = total.known?.takeIf { count > 0 }?.div(count),
            partial = total.partial || count < recorded.size)
    }
    val frequency = rows.mapNotNull { it.consumed }.groupBy { it.id }
        .values.map { meals -> meals.last().name to meals.size }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
    return HistorySummary(recorded.size, recorded.count { it.complete },
        if (rows.isEmpty()) null else Nutrition.totals(rows.flatMap { it.planned.ingredients }),
        consumed, averages, knownDays, frequency)
}
