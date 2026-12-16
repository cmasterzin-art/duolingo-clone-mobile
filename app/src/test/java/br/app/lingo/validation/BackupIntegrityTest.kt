package br.app.lingo.validation

import br.app.lingo.core.LocalBackup
import br.app.lingo.domain.nutrition.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class BackupIntegrityTest {
    // JVM Android stubs have no JSON implementation. Supply the fields read by Snapshot.
    private class Obj(val fields: Map<String, Any?>) : JSONObject() {
        constructor(vararg pairs: Pair<String, Any?>) : this(mapOf(*pairs))
        override fun has(name: String?) = fields.containsKey(name)
        override fun isNull(name: String?) = fields[name] == null
        override fun length() = fields.size
        override fun keys() = fields.keys.toMutableSet().iterator()
        override fun opt(name: String?) = fields[name]
        override fun optJSONObject(name: String?) = fields[name] as? JSONObject
        override fun getJSONObject(name: String) = requireNotNull(optJSONObject(name))
        override fun getJSONArray(name: String) = requireNotNull(fields[name] as? JSONArray)
        override fun getDouble(name: String) = requireNotNull(fields[name] as? Number).toDouble()
        override fun getString(name: String) = requireNotNull(fields[name] as? String)
        override fun getBoolean(name: String) = requireNotNull(fields[name] as? Boolean)
    }

    private class Arr(val items: List<JSONObject>) : JSONArray() {
        override fun length() = items.size
        override fun getJSONObject(index: Int) = items[index]
    }

    private val food = Food("a", "A", "Cereal", "Cozido", "Fonte", "", "1", "", 100.0,
        List(5) { "1" }, extendedValues = mapOf(ExtendedNutrient.SODIUM to "2"))
    private val meal = Meal("m", "lunch", "Prato", "Cozido", 50.0, listOf(Ingredient(food, 50.0)))
    private val amount = mapOf("known" to 1.0, "partial" to false, "trace" to false,
        "estimated" to false, "notApplicable" to false)
    private val totals = Arr(List(5) { Obj(amount) })
    private val extended = ExtendedNutrient.entries.associate { it.name to Obj(amount) }

    private fun invalid(block: () -> Unit) {
        assertThrows(IllegalArgumentException::class.java) { block() }
    }

    @Test fun extendedTotalsRejectMissingInvalidAndNonFiniteAmounts() {
        fun check(extendedTotals: Any?) = LocalBackup.validateMeal(
            Obj("totals" to totals, "extendedTotals" to extendedTotals), meal
        )
        fun sodium(fields: Map<String, Any?>) = check(Obj(extended + ("SODIUM" to Obj(fields))))
        check(Obj(extended))
        sodium(amount + ("known" to null))
        for (key in amount.keys) invalid { sodium(amount - key) }
        for (bad in listOf(-0.1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY)) {
            invalid { sodium(amount + ("known" to bad)) }
        }
        invalid { check(Obj(extended - "SODIUM")) }
        invalid { check(Obj()) }
        invalid { check(null) }
        invalid { check("inválido") }
        invalid { LocalBackup.validateMeal(Obj("totals" to totals), meal) }
        val legacy = meal.copy(ingredients = listOf(Ingredient(food.copy(extendedValues = emptyMap()), 50.0)))
        LocalBackup.validateMeal(Obj("totals" to totals), legacy)
    }

    @Test fun weeklyTemplateRequiresAValidSchemaDayAndUniqueMealCategories() {
        fun template(day: String, vararg slots: String) = Obj(
            "schema" to 1, "days" to Obj(day to Arr(slots.map { Obj("category" to it) }))
        )
        LocalBackup.validateTemplateStructure(template("6", "breakfast", "lunch", "drink"))
        for (bad in listOf(
            Obj(), Obj("schema" to 1), Obj("schema" to 1, "days" to Obj()),
            template("0"), template("1", "unknown"), template("2", "lunch", "lunch")
        )) invalid { LocalBackup.validateTemplateStructure(bad) }
        for (day in listOf("-1", "7", "00", "+1", "x")) {
            invalid { LocalBackup.validateTemplateStructure(template(day, "dinner")) }
        }
    }

    @Test fun textLimitIsInclusiveAndExcludesEmbeddedNul() {
        val text = "a".repeat(1_048_576)
        assertEquals(text, LocalBackup.checkedText(text))
        invalid { LocalBackup.checkedText(text + "a") }
        invalid { LocalBackup.checkedText("a\u0000b") }
    }

    @Test fun reservedPreferencesRequireCanonicalNamesAndValues() {
        LocalBackup.validatePreference("chest:2024-02-29", "opened")
        LocalBackup.validatePreference("freeze:2026-12-01", "used")
        LocalBackup.validatePreference("reminder_study_time", "09:30")
        LocalBackup.validatePreference("nutrition_today_metrics", "")
        LocalBackup.validatePreference("other_feature", "custom")
        for ((key, value) in listOf(
            "chest:2025-02-29" to "opened", "CHEST:2026-01-01" to "opened",
            "chest:2026-01-01" to "closed", "freeze:2026-2-03" to "used",
            "freeze:2026-02-03" to "opened", "engagement_since" to "tomorrow",
            "freezes" to "3", "daily_goal" to "0", "sounds" to "true",
            "reminder_study_time" to "24:00", "quiet_start" to "9:30", "widget_meals" to "yes"
        )) invalid { LocalBackup.validatePreference(key, value) }
    }
}
