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

internal fun validNutrientToken(token: String): Boolean {
    if (token == "Tr" || token == "NA" || token == "?") return true
    val start = if (token.startsWith('~')) 1 else 0
    val len = token.length - start
    if (len in 1..15) {
        var seenDot = false
        var hasDigit = false
        var simple = true
        for (i in start until token.length) {
            val ch = token[i]
            if (ch in '0'..'9') {
                hasDigit = true
            } else if (ch == '.' && !seenDot) {
                seenDot = true
            } else {
                simple = false
                break
            }
        }
        if (simple && hasDigit) return true
    }
    return nutrientNumber(token) != null
}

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
    val synonyms: List<String> = emptyList(),
    val extendedValues: Map<ExtendedNutrient, String> = emptyMap(),
    val extendedProvenance: Map<ExtendedNutrient, String> = emptyMap()
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(referenceGrams.isFinite() && referenceGrams > 0)
        require(values.size == 5 && values.all(::validNutrientToken))
        require(carbMethod == "total" || carbMethod == "available" || carbMethod == "unknown")
        require(extendedValues.values.all(::validNutrientToken))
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
    private val zeroAmount = Amount(0.0, false, false, false, false)
    private val zeroTotals = List(5) { zeroAmount }
    private val zeroExtendedTotals = ExtendedNutrient.entries.associateWith { zeroAmount }
    private fun decimal(value: Double) = BigDecimal.valueOf(value)

    /** kcal, protein, total carbohydrate, fat, fibre. Each index has its own coverage. */
    fun totals(ingredients: List<Ingredient>): List<Amount> {
        var hasPositive = false
        for (i in ingredients.indices) {
            if (ingredients[i].grams > 0) {
                hasPositive = true
                break
            }
        }
        if (!hasPositive) return zeroTotals
        val sums = Array(5) { BigDecimal.ZERO }
        val numeric = BooleanArray(5)
        val unknown = BooleanArray(5)
        val trace = BooleanArray(5)
        val estimated = BooleanArray(5)
        val na = BooleanArray(5)
        for (ingredient in ingredients) {
            val grams = ingredient.grams
            if (grams <= 0.0) continue
            val food = ingredient.food
            val gramsDec = decimal(grams)
            val refDec = decimal(food.referenceGrams)
            for (index in 0..4) {
                val value = if (index == 2 && food.carbMethod != "total") "?" else food.values[index]
                when (value) {
                    "?" -> unknown[index] = true
                    "NA" -> na[index] = true
                    "Tr" -> trace[index] = true
                    else -> {
                        val isEst = value.startsWith('~')
                        val nutrient = BigDecimal(if (isEst) value.substring(1) else value)
                        sums[index] = sums[index].add(nutrient.multiply(gramsDec).divide(refDec, precision))
                        numeric[index] = true
                        if (isEst) estimated[index] = true
                    }
                }
            }
        }
        return List(5) { index ->
            buildAmount(sums[index], numeric[index], unknown[index], trace[index], estimated[index], na[index])
        }
    }

    /** Exposes the available-carbohydrate subtotal separately when labels use that method. */
    fun availableCarbs(ingredients: List<Ingredient>): Amount = total(ingredients, 2, "available")

    /**
     * Computes subtotals for all 10 extended nutrients using exact [BigDecimal] arithmetic.
     * Missing entries in [Food.extendedValues] are treated as unknown ("?") and never derived.
     */
    fun extendedTotals(ingredients: List<Ingredient>): Map<ExtendedNutrient, Amount> {
        var hasPositive = false
        for (i in ingredients.indices) {
            if (ingredients[i].grams > 0) {
                hasPositive = true
                break
            }
        }
        if (!hasPositive) return zeroExtendedTotals
        val nutrients = ExtendedNutrient.entries
        val count = nutrients.size
        val sums = Array(count) { BigDecimal.ZERO }
        val numeric = BooleanArray(count)
        val unknown = BooleanArray(count)
        val trace = BooleanArray(count)
        val estimated = BooleanArray(count)
        val na = BooleanArray(count)
        for (ingredient in ingredients) {
            val grams = ingredient.grams
            if (grams <= 0.0) continue
            val food = ingredient.food
            val ext = food.extendedValues
            if (ext.isEmpty()) {
                for (i in 0 until count) unknown[i] = true
                continue
            }
            val gramsDec = decimal(grams)
            val refDec = decimal(food.referenceGrams)
            for (i in 0 until count) {
                val value = ext[nutrients[i]] ?: "?"
                when (value) {
                    "?" -> unknown[i] = true
                    "NA" -> na[i] = true
                    "Tr" -> trace[i] = true
                    else -> {
                        val isEst = value.startsWith('~')
                        val nutrient = BigDecimal(if (isEst) value.substring(1) else value)
                        sums[i] = sums[i].add(nutrient.multiply(gramsDec).divide(refDec, precision))
                        numeric[i] = true
                        if (isEst) estimated[i] = true
                    }
                }
            }
        }
        return LinkedHashMap<ExtendedNutrient, Amount>(count * 2).apply {
            for (i in 0 until count) {
                put(nutrients[i], buildAmount(sums[i], numeric[i], unknown[i], trace[i], estimated[i], na[i]))
            }
        }
    }

    private fun total(ingredients: List<Ingredient>, index: Int, carbMethod: String): Amount {
        val included = ingredients.filter { it.grams > 0 }
        if (included.isEmpty()) return zeroAmount
        return sumTokens(included) { food ->
            if (index == 2 && food.carbMethod != carbMethod) "?" else food.values[index]
        }
    }

    private fun buildAmount(
        sum: BigDecimal,
        numeric: Boolean,
        unknown: Boolean,
        trace: Boolean,
        estimated: Boolean,
        na: Boolean
    ): Amount {
        val result = sum.toDouble()
        // The public snapshot API stores doubles. Signal an out-of-range total as unavailable.
        if (numeric && (!result.isFinite() || (result == 0.0 && sum.signum() > 0))) {
            return Amount(null, true, trace, estimated, na)
        }
        return Amount(if (numeric) result else null, unknown, trace, estimated, na)
    }

    private fun sumTokens(included: List<Ingredient>, tokenSelector: (Food) -> String): Amount {
        var sum = BigDecimal.ZERO
        var numeric = false
        var unknown = false
        var trace = false
        var estimated = false
        var na = false
        for ((food, grams) in included) {
            val value = tokenSelector(food)
            when (value) {
                "?" -> unknown = true
                "NA" -> na = true
                "Tr" -> trace = true
                else -> {
                    val isEst = value.startsWith('~')
                    val nutrient = BigDecimal(if (isEst) value.substring(1) else value)
                    sum = sum.add(nutrient.multiply(decimal(grams)).divide(decimal(food.referenceGrams), precision))
                    numeric = true
                    estimated = estimated || isEst
                }
            }
        }
        return buildAmount(sum, numeric, unknown, trace, estimated, na)
    }

    fun format(a: Amount, index: Int): String {
        require(index in 0..4)
        return formatAmount(a, if (index == 0) 0 else 1, unit = null)
    }

    /** Formats an extended nutrient [Amount] preserving its fixed unit (`mg`, `g`, or `µg`). */
    fun formatExtended(amount: Amount, nutrient: ExtendedNutrient): String =
        formatAmount(amount, nutrient.scale, nutrient.unit)

    private fun formatAmount(a: Amount, scale: Int, unit: String?): String {
        val known = a.known
        if (known == null) {
            if (a.trace) return if (a.partial) "traços · parcial" else "traços"
            return if (a.notApplicable && !a.partial) "n/a" else "indisponível"
        }
        val value = decimal(known).setScale(scale, RoundingMode.HALF_UP).toPlainString().replace('.', ',')
        return buildString {
            if (a.estimated) append("≈ ")
            append(value)
            if (unit != null) {
                append(' ')
                append(unit)
            }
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
        val name = unit.trim().lowercase(Locale.ROOT)
        require(name.isNotEmpty())
        val factor = when (name) {
            "g" -> 1.0
            "kg" -> 1000.0
            "mg" -> 0.001
            else -> requireNotNull(gramsPerUnit) { "Informe os gramas de uma medida deste alimento." }
        }
        return measureGrams(quantity, factor)
    }

    internal fun measureGrams(quantity: Double, factor: Double): Double {
        require(quantity.isFinite() && quantity >= 0)
        require(factor.isFinite() && factor > 0)
        return BigDecimal.valueOf(quantity).multiply(BigDecimal.valueOf(factor)).toDouble()
            .also { require(it.isFinite()) }
    }
}
