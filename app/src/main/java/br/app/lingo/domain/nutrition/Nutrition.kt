package br.app.lingo.domain.nutrition

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale

// The storage grammar and arithmetic parser must accept exactly the same numbers.
private fun nutrientNumber(token: String): BigDecimal? {
    val number = token.removePrefix("~")
    if (number.length !in 1..128) return null
    val decimal = number.toBigDecimalOrNull() ?: return null
    if (decimal.signum() < 0 || decimal.scale() !in -325..450) return null
    val value = decimal.toDouble()
    return decimal.takeIf { value.isFinite() && (value > 0 || decimal.signum() == 0) }
}

internal fun validNutrientToken(token: String): Boolean =
    token == "Tr" || token == "NA" || token == "?" || nutrientNumber(token) != null

data class Food(
    val id: String,
    val name: String,
    val category: String,
    val preparation: String,
    val source: String,
    val code: String,
    val version: String,
    val url: String,
    val referenceGrams: Double,
    val values: List<String>,
    val note: String = "",
    val carbMethod: String = "total",
    val synonyms: List<String> = emptyList()
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(referenceGrams.isFinite() && referenceGrams > 0)
        require(values.size == 5 && values.all(::validNutrientToken))
        require(carbMethod in setOf("total", "available", "unknown"))
    }
}

data class Ingredient(val food: Food, val grams: Double) {
    init { require(grams.isFinite() && grams >= 0) }
}

data class Meal(
    val id: String,
    val category: String,
    val name: String,
    val preparation: String,
    val yieldGrams: Double,
    val ingredients: List<Ingredient>,
    val note: String = "",
    val drinkId: String? = null
) {
    init { require(yieldGrams.isFinite() && yieldGrams > 0) }
}

data class Amount(
    val known: Double?,
    val partial: Boolean,
    val trace: Boolean,
    val estimated: Boolean,
    val notApplicable: Boolean
)

object Nutrition {
    private val precision = MathContext.DECIMAL128
    private fun decimal(value: Double) = BigDecimal.valueOf(value)

    /** kcal, protein, total carbohydrate, fat, fibre. Each index has its own coverage. */
    fun totals(ingredients: List<Ingredient>): List<Amount> =
        (0..4).map { index -> total(ingredients, index, "total") }

    /** Exposes the available-carbohydrate subtotal separately when labels use that method. */
    fun availableCarbs(ingredients: List<Ingredient>): Amount = total(ingredients, 2, "available")

    private fun total(ingredients: List<Ingredient>, index: Int, carbMethod: String): Amount {
        var sum = BigDecimal.ZERO
        var numeric = false
        var unknown = false
        var trace = false
        var estimated = false
        var na = false
        val included = ingredients.filter { it.grams > 0 }
        if (included.isEmpty()) return Amount(0.0, false, false, false, false)
        for ((food, grams) in included) {
            if (index == 2 && food.carbMethod != carbMethod) {
                unknown = true
                continue
            }
            val value = food.values[index]
            when (value) {
                "?" -> unknown = true
                "NA" -> na = true
                "Tr" -> trace = true
                else -> {
                    val nutrient = BigDecimal(value.removePrefix("~"))
                    sum += nutrient.multiply(decimal(grams)).divide(decimal(food.referenceGrams), precision)
                    numeric = true
                    estimated = estimated || value.startsWith("~")
                }
            }
        }
        val result = sum.toDouble()
        // The public snapshot API stores doubles. Signal an out-of-range total as unavailable.
        if (numeric && (!result.isFinite() || (result == 0.0 && sum.signum() > 0))) {
            return Amount(null, true, trace, estimated, na)
        }
        return Amount(if (numeric) result else null, unknown, trace, estimated, na)
    }

    fun format(a: Amount, index: Int): String {
        require(index in 0..4)
        val known = a.known
        if (known == null) {
            if (a.trace) return if (a.partial) "traços · parcial" else "traços"
            return if (a.notApplicable && !a.partial) "n/a" else "indisponível"
        }
        val scale = if (index == 0) 0 else 1
        val value = decimal(known).setScale(scale, RoundingMode.HALF_UP).toPlainString().replace('.', ',')
        return buildString {
            if (a.estimated) append("≈ ")
            append(value)
            if (a.trace) append(" + traços")
            if (a.notApplicable) append(" · itens n/a")
            if (a.partial) append(" · parcial")
        }
    }

    /** The final weighed yield may differ from the ingredient mass after cooking. */
    fun serving(meal: Meal, grams: Double): List<Ingredient> {
        require(grams.isFinite() && grams >= 0)
        return meal.ingredients.map { ingredient ->
            ingredient.copy(grams = decimal(ingredient.grams).multiply(decimal(grams))
                .divide(decimal(meal.yieldGrams), precision).toDouble())
        }
    }

    /** For a named measure or volume, the caller must supply a food-specific equivalence. */
    fun convert(quantity: Double, unit: String, gramsPerUnit: Double? = null): Double {
        require(quantity.isFinite() && quantity >= 0)
        val name = unit.trim().lowercase(Locale.ROOT)
        require(name.isNotEmpty())
        val factor = when (name) {
            "g" -> 1.0
            "kg" -> 1000.0
            "mg" -> 0.001
            else -> requireNotNull(gramsPerUnit) { "Informe os gramas de uma medida deste alimento." }
        }
        require(factor.isFinite() && factor > 0)
        return (quantity * factor).also { require(it.isFinite()) }
    }
}
