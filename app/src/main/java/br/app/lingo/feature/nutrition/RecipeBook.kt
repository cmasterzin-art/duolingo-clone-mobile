package br.app.lingo.feature.nutrition

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.nutrition.CustomRecipe
import br.app.lingo.domain.nutrition.Ingredient
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.nutrition.RecipeComponent
import org.json.JSONArray
import org.json.JSONObject

class RecipeBook(private val db: SQLiteDatabase) {
    fun all(): List<CustomRecipe> =
        db.query("custom_recipe", arrayOf("snapshot"), null, null, null, null, "rowid DESC").use { cursor ->
            buildList { while (cursor.moveToNext()) add(readRecipe(JSONObject(cursor.getString(0)))) }
        }

    fun options(category: String): List<Meal> = all().filter { it.category == category }.flatMap { it.variants() }

    fun choices(id: String): List<Meal> = find(id.substringBefore('/'))?.variants().orEmpty()

    fun contains(id: String, category: String): Boolean =
        id.startsWith("recipe-") && find(id.substringBefore('/'))?.category == category

    private fun find(id: String): CustomRecipe? =
        db.query("custom_recipe", arrayOf("snapshot"), "id=?", arrayOf(id), null, null, null).use { cursor ->
            if (cursor.moveToFirst()) readRecipe(JSONObject(cursor.getString(0))) else null
        }

    fun save(recipe: CustomRecipe, editing: Boolean) = db.nutritionTransaction {
        val values = ContentValues().apply {
            put("id", recipe.id)
            put("snapshot", recipeSnapshot(recipe).toString())
        }
        if (editing) {
            require(find(recipe.id)?.category == recipe.category)
            check(db.update("custom_recipe", values, "id=?", arrayOf(recipe.id)) == 1)
        } else db.insertOrThrow("custom_recipe", null, values)
        Unit
    }
}

private fun recipeSnapshot(recipe: CustomRecipe) = JSONObject().apply {
    put("schema", 1)
    put("id", recipe.id)
    put("name", recipe.name)
    put("category", recipe.category)
    put("preparation", recipe.preparation)
    put("yieldGrams", recipe.yieldGrams)
    put("servings", recipe.servings ?: JSONObject.NULL)
    put("note", recipe.note)
    put("drinkId", recipe.drinkId ?: JSONObject.NULL)
    put("components", JSONArray().apply {
        recipe.components.forEach { row ->
            put(JSONObject().apply {
                put("id", row.id)
                put("food", Snapshot.food(row.ingredient.food))
                put("grams", row.ingredient.grams)
                put("optional", row.optional)
                put("included", row.includedByDefault)
                put("group", row.alternativeGroup)
            })
        }
    })
}

internal fun readRecipe(json: JSONObject): CustomRecipe {
    require(json.getInt("schema") == 1)
    val rows = json.getJSONArray("components")
    val components = (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        RecipeComponent(row.getString("id"), Ingredient(Snapshot.readFood(row.getJSONObject("food")), row.getDouble("grams")),
            row.getBoolean("optional"), row.getBoolean("included"), row.getString("group"))
    }
    return CustomRecipe(
        json.getString("id"), json.getString("name"), json.getString("category"), json.getString("preparation"),
        json.getDouble("yieldGrams"), if (json.isNull("servings")) null else json.getInt("servings"),
        components, json.getString("note"), if (json.isNull("drinkId")) null else json.getString("drinkId")
    )
}
