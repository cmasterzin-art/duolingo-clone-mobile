package br.app.lingo.domain.nutrition

/**
 * Replace measured removed components with their preparation's usable inputs.
 * The replacement ingredient weights and its finished yield can differ.
 */
fun replacePreparation(
    meal: Meal,
    removedIndices: Set<Int>,
    replacement: List<Ingredient>,
    readyWeight: Double
): Meal {
    require(removedIndices.isNotEmpty() && removedIndices.all { it in meal.ingredients.indices })
    require(replacement.isNotEmpty() && replacement.all { it.grams > 0.0 })
    require(readyWeight.isFinite() && readyWeight > 0.0)
    val moved = removedIndices.sumOf { meal.ingredients[it].grams }
    val remaining = meal.ingredients.filterIndexed { index, _ -> index !in removedIndices }
    val newYield = if (remaining.isEmpty()) readyWeight else meal.yieldGrams - moved + readyWeight
    require(newYield.isFinite() && newYield > 0)
    val insertionIndex = removedIndices.min()
    val adjusted = remaining.take(insertionIndex) + replacement + remaining.drop(insertionIndex)
    return meal.copy(ingredients = adjusted, yieldGrams = newYield)
}

data class JuiceTechnique(val sourceFruitId: String, val liquidIds: List<String>)

fun juiceTechnique(presetId: String): JuiceTechnique? = when (presetId) {
    "SU01" -> JuiceTechnique("T170", listOf("U171687"))
    "SU02" -> JuiceTechnique("T233", listOf("U169109", "U169110"))
    "SU03" -> JuiceTechnique("T200", emptyList())
    "SU04" -> JuiceTechnique("T218", listOf("T218"))
    else -> null
}
