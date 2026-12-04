package br.app.lingo.domain.nutrition

import java.math.BigDecimal
import java.math.MathContext

sealed class ComparisonBasis {
    data object ReferencePortion : ComparisonBasis()
    data class EnergyEquivalence(val targetKcal: Double = 100.0) : ComparisonBasis() {
        init { require(targetKcal.isFinite() && targetKcal > 0.0) }
    }
    data class ProteinEquivalence(val targetProteinGrams: Double = 10.0) : ComparisonBasis() {
        init { require(targetProteinGrams.isFinite() && targetProteinGrams > 0.0) }
    }
}

data class FoodComparisonColumn(
    val food: Food,
    val grams: Double?,
    val macros: List<Amount>,
    val availableCarbs: Amount?,
    val extended: Map<ExtendedNutrient, Amount>,
    val badges: List<String>,
    val unavailableReason: String? = null
) {
    val hasIncompleteData: Boolean
        get() = unavailableReason != null ||
            badges.isNotEmpty() ||
            macros.any { it.partial || it.trace || it.notApplicable } ||
            extended.values.any { it.partial || it.trace || it.notApplicable }
}

data class FoodComparisonResult(
    val basis: ComparisonBasis,
    val columns: List<FoodComparisonColumn>,
    val notice: String
)

object FoodComparison {
    const val EQUIVALENCE_NOTICE =
        "A equivalência energética ou proteica compara apenas um critério isolado e não representa equivalência nutricional completa."

    private val precision = MathContext.DECIMAL128

    fun compare(foods: List<Food>, basis: ComparisonBasis = ComparisonBasis.ReferencePortion): FoodComparisonResult {
        require(foods.size in 2..3) { "Selecione 2 ou 3 alimentos para comparar." }
        val columns = foods.map { food -> buildColumn(food, basis) }
        return FoodComparisonResult(basis, columns, EQUIVALENCE_NOTICE)
    }

    private fun buildColumn(food: Food, basis: ComparisonBasis): FoodComparisonColumn {
        val refIngredients = listOf(Ingredient(food, food.referenceGrams))
        val refMacros = Nutrition.totals(refIngredients)
        val grams: Double?
        var reason: String? = null

        when (basis) {
            is ComparisonBasis.ReferencePortion -> grams = food.referenceGrams
            is ComparisonBasis.EnergyEquivalence -> {
                val kcal = refMacros[0].known
                if (kcal == null || kcal <= 0.0) {
                    grams = null
                    reason = "Energia indisponível ou igual a zero para equivalência."
                } else {
                    grams = BigDecimal.valueOf(basis.targetKcal)
                        .multiply(BigDecimal.valueOf(food.referenceGrams))
                        .divide(BigDecimal.valueOf(kcal), precision)
                        .toDouble()
                        .takeIf { it.isFinite() && it > 0.0 }
                    if (grams == null) reason = "Porção equivalente fora da faixa numérica."
                }
            }
            is ComparisonBasis.ProteinEquivalence -> {
                val protein = refMacros[1].known
                if (protein == null || protein <= 0.0) {
                    grams = null
                    reason = "Proteína indisponível ou igual a zero para equivalência."
                } else {
                    grams = BigDecimal.valueOf(basis.targetProteinGrams)
                        .multiply(BigDecimal.valueOf(food.referenceGrams))
                        .divide(BigDecimal.valueOf(protein), precision)
                        .toDouble()
                        .takeIf { it.isFinite() && it > 0.0 }
                    if (grams == null) reason = "Porção equivalente fora da faixa numérica."
                }
            }
        }

        val badges = collectBadges(food)
        if (grams == null) {
            return FoodComparisonColumn(
                food = food,
                grams = null,
                macros = emptyList(),
                availableCarbs = null,
                extended = emptyMap(),
                badges = badges,
                unavailableReason = reason
            )
        }

        val scaled = listOf(Ingredient(food, grams))
        val macros = Nutrition.totals(scaled)
        val availCarbs = if (food.carbMethod == "available") Nutrition.availableCarbs(scaled) else null
        val extended = Nutrition.extendedTotals(scaled)
        return FoodComparisonColumn(food, grams, macros, availCarbs, extended, badges)
    }

    private fun collectBadges(food: Food): List<String> = buildList {
        val allTokens = food.values + ExtendedNutrient.entries.map { food.extendedValues[it] ?: "?" }
        if ("?" in allTokens) add("?")
        if ("Tr" in allTokens) add("Tr")
        if ("NA" in allTokens) add("NA")
        if (food.carbMethod == "available") add("carb. disp.")
        else if (food.carbMethod == "unknown") add("carb. ?")
    }
}
