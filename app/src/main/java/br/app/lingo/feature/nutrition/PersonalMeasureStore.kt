package br.app.lingo.feature.nutrition

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.nutrition.Nutrition
import java.util.UUID

data class PersonalMeasure(
    val id: String,
    val foodId: String,
    val label: String,
    val unit: String,
    val gramsPerUnit: Double,
    val note: String = ""
) {
    init {
        require(id.isNotBlank() && foodId.isNotBlank())
        require(label.isNotBlank() && unit.isNotBlank())
        require(gramsPerUnit.isFinite() && gramsPerUnit > 0.0)
    }

    fun gramsFor(quantity: Double): Double {
        require(quantity.isFinite() && quantity >= 0.0)
        return (quantity * gramsPerUnit).also { require(it.isFinite()) }
    }
}

/**
 * CRUD store for user-calibrated kitchen measures (`personal_measure`).
 *
 * Kept strictly separate from official [br.app.lingo.domain.nutrition.HouseholdMeasures]
 * and empty by default so no personal utensil weight is ever invented.
 */
class PersonalMeasureStore(private val db: SQLiteDatabase) {
    fun forFood(foodId: String): List<PersonalMeasure> =
        queryMeasures("food_id=?", arrayOf(foodId), "rowid DESC")

    fun all(): List<PersonalMeasure> =
        queryMeasures(null, null, "food_id ASC, rowid DESC")

    private fun queryMeasures(selection: String?, args: Array<String>?, orderBy: String): List<PersonalMeasure> =
        db.query(
            "personal_measure",
            arrayOf("id", "food_id", "label", "unit", "grams_per_unit", "note"),
            selection,
            args,
            null,
            null,
            orderBy
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        PersonalMeasure(
                            id = cursor.getString(0),
                            foodId = cursor.getString(1),
                            label = cursor.getString(2),
                            unit = cursor.getString(3),
                            gramsPerUnit = cursor.getDouble(4),
                            note = cursor.getString(5)
                        )
                    )
                }
            }
        }

    fun save(
        foodId: String,
        label: String,
        unit: String,
        gramsPerUnit: Double,
        note: String = "",
        id: String = "pm-" + UUID.randomUUID()
    ): PersonalMeasure = db.nutritionTransaction {
        val measure = PersonalMeasure(
            id = id.trim(),
            foodId = foodId.trim(),
            label = label.trim(),
            unit = unit.trim(),
            gramsPerUnit = gramsPerUnit,
            note = note.trim()
        )
        val values = ContentValues().apply {
            put("id", measure.id)
            put("food_id", measure.foodId)
            put("label", measure.label)
            put("unit", measure.unit)
            put("grams_per_unit", measure.gramsPerUnit)
            put("note", measure.note)
        }
        check(db.insertWithOnConflict("personal_measure", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
        measure
    }

    fun delete(id: String): Boolean = db.nutritionTransaction {
        db.delete("personal_measure", "id=?", arrayOf(id)) > 0
    }
}
