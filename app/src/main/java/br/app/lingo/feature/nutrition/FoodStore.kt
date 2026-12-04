package br.app.lingo.feature.nutrition

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.Nutrition
import kotlin.math.abs

fun createNutrition2Schema(db: SQLiteDatabase) {
    db.execSQL("""
        CREATE TABLE food_metadata (
            id TEXT PRIMARY KEY NOT NULL REFERENCES food_label(id) ON DELETE CASCADE,
            brand TEXT NOT NULL,
            portion REAL NOT NULL CHECK(portion > 0),
            unit TEXT NOT NULL,
            grams_per_unit REAL,
            favorite INTEGER NOT NULL CHECK(favorite IN (0,1)),
            CHECK(grams_per_unit IS NULL OR grams_per_unit > 0)
        )
    """.trimIndent())
    db.execSQL("CREATE TABLE custom_recipe (id TEXT PRIMARY KEY NOT NULL, snapshot TEXT NOT NULL)")
}

internal inline fun <T> SQLiteDatabase.nutritionTransaction(block: () -> T): T {
    beginTransaction()
    try {
        return block().also { setTransactionSuccessful() }
    } finally {
        endTransaction()
    }
}

data class FoodMetadata(
    val brand: String,
    val portion: Double,
    val unit: String,
    val gramsPerUnit: Double?,
    val favorite: Boolean = false
) {
    fun referenceGrams(): Double =
        Nutrition.convert(portion, unit, gramsPerUnit).also { require(it > 0.0) }
}

class FoodStore(private val db: SQLiteDatabase) {
    fun metadata(food: Food): FoodMetadata =
        db.query("food_metadata", arrayOf("brand", "portion", "unit", "grams_per_unit", "favorite"),
            "id=?", arrayOf(food.id), null, null, null).use { cursor ->
            if (!cursor.moveToFirst()) FoodMetadata("", food.referenceGrams, "g", null)
            else FoodMetadata(cursor.getString(0), cursor.getDouble(1), cursor.getString(2),
                if (cursor.isNull(3)) null else cursor.getDouble(3), cursor.getInt(4) != 0)
        }

    fun allMetadata(): Map<String, FoodMetadata> =
        db.query("food_metadata", arrayOf("id", "brand", "portion", "unit", "grams_per_unit", "favorite"),
            null, null, null, null, null).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    put(cursor.getString(0), FoodMetadata(cursor.getString(1), cursor.getDouble(2), cursor.getString(3),
                        if (cursor.isNull(4)) null else cursor.getDouble(4), cursor.getInt(5) != 0))
                }
            }
        }

    fun save(food: Food, metadata: FoodMetadata, editing: Boolean) = db.nutritionTransaction {
        require(food.id.startsWith("label-"))
        require(food.category.isNotBlank() && food.preparation.isNotBlank() && food.source.isNotBlank())
        require(abs(metadata.referenceGrams() / food.referenceGrams - 1.0) < 1e-10)
        val values = ContentValues().apply {
            put("id", food.id)
            put("snapshot", Snapshot.food(food).toString())
        }
        if (editing) check(db.update("food_label", values, "id=?", arrayOf(food.id)) == 1)
        else db.insertOrThrow("food_label", null, values)
        saveMetadata(food.id, metadata)
    }

    fun favorite(food: Food, favorite: Boolean) = db.nutritionTransaction {
        require(food.id.startsWith("label-"))
        saveMetadata(food.id, metadata(food).copy(favorite = favorite))
    }

    private fun saveMetadata(id: String, metadata: FoodMetadata) {
        val values = ContentValues().apply {
            put("id", id)
            put("brand", metadata.brand)
            put("portion", metadata.portion)
            put("unit", metadata.unit)
            if (metadata.gramsPerUnit == null) putNull("grams_per_unit") else put("grams_per_unit", metadata.gramsPerUnit)
            put("favorite", if (metadata.favorite) 1 else 0)
        }
        val updated = db.update("food_metadata", values, "id=?", arrayOf(id))
        if (updated == 0) db.insertOrThrow("food_metadata", null, values)
    }
}
