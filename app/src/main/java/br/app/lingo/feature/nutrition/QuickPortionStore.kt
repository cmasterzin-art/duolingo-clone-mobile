package br.app.lingo.feature.nutrition

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.nutrition.Food
import java.math.BigDecimal
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

data class QuickPortion(
    val id: String,
    val foodId: String,
    val label: String,
    val grams: Double,
    val favorite: Boolean,
    val lastUsed: Long
) {
    init {
        require(id.isNotBlank() && foodId.isNotBlank() && label.isNotBlank())
        require(grams.isFinite() && grams > 0.0)
        require(lastUsed >= 0L)
    }
}

/**
 * Manages `nutrition_quick_portion` (recent foods, favorite portions) and pure
 * quick-logging helpers (instant search, BigDecimal mass increment/decrement).
 */
class QuickPortionStore(private val db: SQLiteDatabase) {
    fun recent(limit: Int = 12): List<QuickPortion> {
        require(limit > 0)
        return query(null, null, "last_used DESC, rowid DESC", limit.toString())
    }

    fun favorites(): List<QuickPortion> =
        query("favorite=1", null, "last_used DESC, rowid DESC", null)

    fun forFood(foodId: String): List<QuickPortion> =
        query("food_id=?", arrayOf(foodId), "favorite DESC, last_used DESC, rowid DESC", null)

    fun recordUse(
        food: Food,
        grams: Double,
        label: String = defaultLabel(grams),
        favorite: Boolean? = null,
        stampMillis: Long = System.currentTimeMillis()
    ): QuickPortion = db.nutritionTransaction {
        require(grams.isFinite() && grams > 0.0)
        val cleanLabel = label.trim().ifEmpty { defaultLabel(grams) }
        val portionId = portionId(food, cleanLabel, grams)
        val existing = query(
            "food_id=? AND label=? AND grams=?",
            arrayOf(food.id, cleanLabel, grams.toString()),
            "favorite DESC, last_used DESC",
            null
        ).firstOrNull { it.grams == grams && (it.id == portionId || it.id.startsWith("qp-")) }
        val id = existing?.id ?: portionId
        val fav = favorite ?: existing?.favorite ?: false
        val item = QuickPortion(id, food.id, cleanLabel, grams, fav, stampMillis.coerceAtLeast(0L))
        upsert(item)
        item
    }

    fun setFavorite(id: String, favorite: Boolean): QuickPortion? = db.nutritionTransaction {
        val current = query("id=?", arrayOf(id), "rowid DESC", "1").firstOrNull() ?: return@nutritionTransaction null
        val updated = current.copy(favorite = favorite)
        upsert(updated)
        updated
    }

    fun delete(id: String): Boolean = db.nutritionTransaction {
        db.delete("nutrition_quick_portion", "id=?", arrayOf(id)) > 0
    }

    private fun upsert(item: QuickPortion) {
        val values = ContentValues().apply {
            put("id", item.id)
            put("food_id", item.foodId)
            put("label", item.label)
            put("grams", item.grams)
            put("favorite", if (item.favorite) 1 else 0)
            put("last_used", item.lastUsed)
        }
        check(db.insertWithOnConflict("nutrition_quick_portion", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }

    private fun query(
        selection: String?,
        args: Array<String>?,
        orderBy: String,
        limit: String?
    ): List<QuickPortion> =
        db.query(
            "nutrition_quick_portion",
            arrayOf("id", "food_id", "label", "grams", "favorite", "last_used"),
            selection,
            args,
            null,
            null,
            orderBy,
            limit
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        QuickPortion(
                            id = cursor.getString(0),
                            foodId = cursor.getString(1),
                            label = cursor.getString(2),
                            grams = cursor.getDouble(3),
                            favorite = cursor.getInt(4) != 0,
                            lastUsed = cursor.getLong(5)
                        )
                    )
                }
            }
        }

    companion object {
        // Version 4 has no source column. Keep the origin in the opaque ID and reuse legacy qp- rows.
        internal fun portionId(food: Food, label: String, grams: Double): String {
            val fields = listOf(food.id, food.source, food.code, food.version, label, grams.toString())
            val key = fields.joinToString("") { "${it.length}:$it" }
            return "qp2-" + UUID.nameUUIDFromBytes(key.toByteArray(Charsets.UTF_8))
        }

        private val combiningMarks = Regex("\\p{Mn}+")
        private val normalizedFoodCache = java.util.Collections.synchronizedMap(
            java.util.WeakHashMap<Food, Array<String>>()
        )

        fun defaultLabel(grams: Double): String =
            BigDecimal.valueOf(grams).stripTrailingZeros().toPlainString().replace('.', ',') + " g"

        /** Adjusts a mass in grams using exact BigDecimal arithmetic, clamped to [minGrams]. */
        fun adjustMass(currentGrams: Double, deltaGrams: Double, minGrams: Double = 1.0): Double {
            require(currentGrams.isFinite() && currentGrams >= 0.0)
            require(deltaGrams.isFinite())
            require(minGrams.isFinite() && minGrams > 0.0)
            val next = BigDecimal.valueOf(currentGrams).add(BigDecimal.valueOf(deltaGrams))
            val floor = BigDecimal.valueOf(minGrams)
            return next.max(floor).toDouble()
        }

        /** Accent- and case-insensitive search across food name, category, code, and synonyms. */
        fun searchFoods(foods: List<Food>, query: String): List<Food> {
            val needle = normalize(query)
            if (needle.isEmpty()) return foods
            return foods.filter { food ->
                val fields = normalizedFoodCache[food] ?: buildFoodFields(food).also {
                    normalizedFoodCache[food] = it
                }
                fields.any { it.contains(needle) }
            }
        }

        private fun buildFoodFields(food: Food): Array<String> {
            val synonyms = food.synonyms
            return Array(4 + synonyms.size) { idx ->
                when (idx) {
                    0 -> normalize(food.name)
                    1 -> normalize(food.category)
                    2 -> normalize(food.code)
                    3 -> normalize(food.preparation)
                    else -> normalize(synonyms[idx - 4])
                }
            }
        }

        private fun normalize(text: String): String {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return ""
            var asciiOnly = true
            for (i in trimmed.indices) {
                if (trimmed[i].code >= 128) {
                    asciiOnly = false
                    break
                }
            }
            if (asciiOnly) return trimmed.lowercase(Locale.ROOT)
            return combiningMarks.replace(Normalizer.normalize(trimmed, Normalizer.Form.NFD), "")
                .lowercase(Locale.ROOT)
        }
    }
}
