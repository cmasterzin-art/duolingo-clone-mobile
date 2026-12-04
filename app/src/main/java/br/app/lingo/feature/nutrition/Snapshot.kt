package br.app.lingo.feature.nutrition

import br.app.lingo.domain.nutrition.*
import org.json.JSONArray
import org.json.JSONObject

internal object Snapshot {
    fun food(f: Food) = JSONObject().apply {
        put("id", f.id); put("name", f.name); put("category", f.category); put("preparation", f.preparation)
        put("source", f.source); put("code", f.code); put("version", f.version); put("url", f.url)
        put("referenceGrams", f.referenceGrams); put("values", JSONArray(f.values)); put("note", f.note)
        put("carbMethod", f.carbMethod); put("synonyms", JSONArray(f.synonyms))
        if (f.extendedValues.isNotEmpty()) {
            put("extendedValues", JSONObject().apply {
                f.extendedValues.forEach { (nutrient, token) -> put(nutrient.name, token) }
            })
        }
        if (f.extendedProvenance.isNotEmpty()) {
            put("extendedProvenance", JSONObject().apply {
                f.extendedProvenance.forEach { (nutrient, citation) -> put(nutrient.name, citation) }
            })
        }
    }
    private fun strings(a: JSONArray) = (0 until a.length()).map { a.getString(it) }

    private fun readExtendedMap(obj: JSONObject?): Map<ExtendedNutrient, String> {
        if (obj == null) return emptyMap()
        return buildMap {
            obj.keys().forEach { key ->
                runCatching { ExtendedNutrient.valueOf(key) }.getOrNull()?.let { nutrient ->
                    put(nutrient, obj.getString(key))
                }
            }
        }
    }

    fun readFood(o: JSONObject) = Food(
        id = o.getString("id"), name = o.getString("name"), category = o.getString("category"),
        preparation = o.getString("preparation"), source = o.getString("source"), code = o.getString("code"),
        version = o.getString("version"), url = o.getString("url"), referenceGrams = o.getDouble("referenceGrams"),
        values = strings(o.getJSONArray("values")), note = o.optString("note"),
        carbMethod = o.getString("carbMethod"), synonyms = strings(o.getJSONArray("synonyms")),
        extendedValues = readExtendedMap(o.optJSONObject("extendedValues")),
        extendedProvenance = readExtendedMap(o.optJSONObject("extendedProvenance"))
    )

    private fun amountJson(a: Amount) = JSONObject().apply {
        put("known", a.known ?: JSONObject.NULL)
        put("partial", a.partial); put("trace", a.trace); put("estimated", a.estimated)
        put("notApplicable", a.notApplicable)
    }

    private fun readAmount(a: JSONObject) = Amount(
        if (a.isNull("known")) null else a.getDouble("known"),
        a.getBoolean("partial"), a.getBoolean("trace"),
        a.getBoolean("estimated"), a.getBoolean("notApplicable")
    )

    private fun amounts(values: List<Amount>) = JSONArray().apply {
        values.forEach { put(amountJson(it)) }
    }

    fun readTotals(o: JSONObject): List<Amount> {
        val data = o.getJSONArray("totals")
        return (0 until data.length()).map { i -> readAmount(data.getJSONObject(i)) }
    }

    fun readExtendedTotals(o: JSONObject): Map<ExtendedNutrient, Amount>? {
        val data = o.optJSONObject("extendedTotals") ?: return null
        return buildMap {
            data.keys().forEach { key ->
                runCatching { ExtendedNutrient.valueOf(key) }.getOrNull()?.let { nutrient ->
                    put(nutrient, readAmount(data.getJSONObject(key)))
                }
            }
        }
    }

    fun meal(m: Meal) = JSONObject().apply {
        put("schema", 1); put("id", m.id); put("name", m.name); put("category", m.category)
        put("preparation", m.preparation); put("yieldGrams", m.yieldGrams)
        put("note", m.note); m.drinkId?.let { put("drinkId", it) }
        put("ingredients", JSONArray().apply {
            m.ingredients.forEach { i -> put(JSONObject().apply {
                put("food", food(i.food)); put("grams", i.grams)
                put("totals", amounts(Nutrition.totals(listOf(i))))
            }) }
        })
        put("totals", amounts(Nutrition.totals(m.ingredients)))
        if (m.ingredients.any { it.food.extendedValues.isNotEmpty() }) {
            val ext = Nutrition.extendedTotals(m.ingredients)
            put("extendedTotals", JSONObject().apply {
                ext.forEach { (nutrient, amount) -> put(nutrient.name, amountJson(amount)) }
            })
        }
    }

    fun readMeal(o: JSONObject): Meal {
        require(o.getInt("schema") == 1) { "Versão de ficha desconhecida." }
        val items = o.getJSONArray("ingredients")
        return Meal(
            id = o.getString("id"), name = o.getString("name"), category = o.getString("category"),
            preparation = o.getString("preparation"), yieldGrams = o.getDouble("yieldGrams"),
            ingredients = (0 until items.length()).map { index ->
                val item = items.getJSONObject(index)
                Ingredient(readFood(item.getJSONObject("food")), item.getDouble("grams"))
            }, note = o.optString("note"), drinkId = if (o.has("drinkId")) o.getString("drinkId") else null
        )
    }
}
