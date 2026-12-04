package br.app.lingo.domain.nutrition

import java.util.Locale

data class RecipeComponent(
    val id: String,
    val ingredient: Ingredient,
    val optional: Boolean = false,
    val includedByDefault: Boolean = true,
    val alternativeGroup: String = ""
)

data class CustomRecipe(
    val id: String,
    val name: String,
    val category: String,
    val preparation: String,
    val yieldGrams: Double,
    val servings: Int?,
    val components: List<RecipeComponent>,
    val note: String = "",
    val drinkId: String? = null
) {
    init {
        require(id.matches(Regex("recipe-[0-9a-f-]{36}")))
        require(category in setOf("breakfast", "lunch", "snack", "dinner", "drink"))
        require(name.isNotBlank() && preparation.isNotBlank())
        require(yieldGrams.isFinite() && yieldGrams > 0)
        require(servings == null || servings > 0)
        require(components.isNotEmpty() && components.size <= 70)
        require(components.map { it.id }.distinct().size == components.size)
        require(components.all { row ->
            row.id.matches(Regex("[0-9a-f]{12}")) && row.ingredient.grams > 0 &&
                (row.alternativeGroup.isBlank() || !row.optional)
        })
        require(groups.values.all { it.size >= 2 })
        require(variantCount <= 128) { "Reduza as opções para no máximo 128 combinações." }
        require(components.any { !it.optional }) { "Inclua ao menos um ingrediente fixo ou grupo de alternativas." }
    }

    private val groups: Map<String, List<RecipeComponent>>
        get() = components.filter { it.alternativeGroup.isNotBlank() }
            .groupBy { it.alternativeGroup.trim().lowercase(Locale.ROOT) }

    private val variantCount: Long
        get() = groups.values.fold(components.count { it.optional }.let { n ->
            if (n >= 8) 129L else 1L shl n
        }) { total, group -> (total * group.size).coerceAtMost(129L) }

    fun defaultMeal(): Meal {
        val selected = components.filter { row ->
            if (row.alternativeGroup.isBlank()) !row.optional || row.includedByDefault
            else groups.getValue(row.alternativeGroup.trim().lowercase(Locale.ROOT)).first().id == row.id
        }
        return meal(selected, id, name)
    }

    fun variants(): List<Meal> {
        val alternatives = groups.values.map { rows -> rows.map(::listOf) } +
            components.filter { it.optional }.map { row -> listOf(emptyList(), listOf(row)) }
        val combinations = alternatives.fold(listOf(emptyList<RecipeComponent>())) { variants, set ->
            variants.flatMap { variant -> set.map { choice -> variant + choice } }
        }
        val mandatory = components.filter { !it.optional && it.alternativeGroup.isBlank() }
        val defaultIds = defaultMeal().ingredients
        val default = defaultMeal()
        return listOf(default) + combinations.mapNotNull { variant ->
            val selected = components.filter { row -> row in mandatory || row in variant }
            if (selected.map { it.ingredient } == defaultIds) return@mapNotNull null
            val choices = variant.joinToString(", ") { it.ingredient.food.name }
            val variantName = if (choices.isBlank()) "$name • base" else "$name • $choices"
            val variantId = variant.map { it.id }.sorted().joinToString("_").ifBlank { "base" }
            meal(selected, "$id/$variantId", variantName)
        }.distinctBy { it.ingredients }
    }

    fun servingMass() = servings?.let { yieldGrams / it }

    private fun meal(components: List<RecipeComponent>, mealId: String, displayName: String): Meal =
        Meal(mealId, category, displayName, preparation, yieldGrams, components.map { it.ingredient },
            note, drinkId)
}
