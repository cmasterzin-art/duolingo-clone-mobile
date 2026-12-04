package br.app.lingo.feature.nutrition

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import java.time.LocalDate
import java.util.UUID

internal class PlannerShopping(private val db: SQLiteDatabase, private val diary: MealDiary) {
    fun list(date: LocalDate): List<ShoppingLine> {
        val start = weekStart(date)
        val plans = diary.history(start, start.plusDays(6)).flatMap { it.meals.map(DayMeal::planned) }
        val generated = ingredientsForShopping(plans).associateBy { it.id }.toMutableMap()
        val manual = mutableListOf<ShoppingLine>()
        db.rawQuery("SELECT item_id,kind,label,category,unit,quantity,checked FROM planner_shop WHERE week_start=?",
            arrayOf(start.toString())).use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val checked = cursor.getInt(6) != 0
                if (cursor.getString(1) == "manual") {
                    manual += ShoppingLine(id, cursor.getString(2), cursor.getString(3), cursor.getDouble(5),
                        cursor.getString(4), "", manual = true, checked = checked)
                } else {
                    val line = generated[id] ?: continue
                    val adjusted = !cursor.isNull(5)
                    generated[id] = line.copy(amount = if (adjusted) cursor.getDouble(5) else line.amount,
                        checked = checked, adjusted = adjusted)
                }
            }
        }
        return (generated.values + manual).sortedWith(compareBy(ShoppingLine::category, ShoppingLine::label))
    }

    fun add(date: LocalDate, label: String, category: String, amount: Double, unit: String) {
        val id = "manual-" + UUID.randomUUID()
        save(date, ShoppingLine(id, label, category, amount, unit, "", manual = true))
    }

    fun adjust(date: LocalDate, item: ShoppingLine, amount: Double) =
        save(date, item.copy(amount = amount, adjusted = !item.manual))

    fun toggle(date: LocalDate, item: ShoppingLine) = save(date, item.copy(checked = !item.checked))

    fun reset(date: LocalDate, item: ShoppingLine) {
        require(!item.manual)
        save(date, item.copy(adjusted = false))
    }

    fun remove(date: LocalDate, item: ShoppingLine) {
        require(item.manual)
        db.delete("planner_shop", "week_start=? AND item_id=?", arrayOf(weekStart(date).toString(), item.id))
    }

    private fun save(date: LocalDate, item: ShoppingLine) {
        require(item.amount.isFinite() && item.amount > 0) { "Informe uma quantidade maior que zero." }
        require(item.label.isNotBlank() && item.category.isNotBlank() && item.unit.isNotBlank()) { "Preencha o item, categoria e unidade." }
        val values = ContentValues().apply {
            put("week_start", weekStart(date).toString())
            put("item_id", item.id)
            put("kind", if (item.manual) "manual" else "generated")
            if (item.manual) {
                put("label", item.label.trim())
                put("category", item.category.trim())
                put("unit", item.unit.trim())
            }
            if (item.manual || item.adjusted) put("quantity", item.amount)
            put("checked", if (item.checked) 1 else 0)
        }
        check(db.insertWithOnConflict("planner_shop", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }
}
