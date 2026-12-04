package br.app.lingo.feature.nutrition

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.nutrition.*
import org.json.JSONObject
import java.time.Clock
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.random.Random

internal val mainCategories = listOf("breakfast", "lunch", "snack", "dinner")
internal val categoryNames = mapOf(
    "breakfast" to "Café da manhã", "lunch" to "Almoço", "snack" to "Lanche",
    "dinner" to "Jantar", "drink" to "Bebida avulsa"
)

fun createNutritionSchema(db: SQLiteDatabase) {
    db.execSQL("""CREATE TABLE meal_plan (
        day TEXT NOT NULL, category TEXT NOT NULL, snapshot TEXT NOT NULL,
        customized INTEGER NOT NULL CHECK(customized IN (0,1)),
        PRIMARY KEY(day, category))""")
    db.execSQL("""CREATE TABLE meal_consumption (
        day TEXT NOT NULL, category TEXT NOT NULL, snapshot TEXT NOT NULL, recorded_at TEXT NOT NULL,
        PRIMARY KEY(day, category), FOREIGN KEY(day,category) REFERENCES meal_plan(day,category))""")
    db.execSQL("CREATE TABLE food_label (id TEXT PRIMARY KEY NOT NULL, snapshot TEXT NOT NULL)")
}

data class DayMeal(
    val category: String,
    val planned: Meal,
    val customized: Boolean,
    val consumed: Meal?,
    val recordedAt: String?,
    val savedTotals: List<Amount>? = null
)

fun consumedTotals(rows: List<DayMeal>): List<Amount> {
    val snapshots = rows.mapNotNull { it.savedTotals }
    if (snapshots.isEmpty()) return List(5) { Amount(0.0, false, false, false, false) }
    return (0 until 5).map { i ->
        val parts = snapshots.map { it[i] }
        val known = parts.mapNotNull { it.known }
        val sum = known.takeIf { it.isNotEmpty() }?.sum()
        Amount(sum?.takeIf { it.isFinite() }, parts.any { it.partial } || sum?.isFinite() == false,
            parts.any { it.trace }, parts.any { it.estimated }, parts.any { it.notApplicable })
    }
}

class MealDiary(
    private val db: SQLiteDatabase,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val random: Random = Random.Default
) {
    fun today(): LocalDate = LocalDate.now(clock)

    private inline fun <T> transaction(work: () -> T): T {
        db.beginTransaction()
        try {
            val result = work()
            db.setTransactionSuccessful()
            return result
        } finally { db.endTransaction() }
    }

    private fun storePlan(date: LocalDate, meal: Meal, customized: Boolean) {
        val values = ContentValues().apply {
            put("day", date.toString()); put("category", meal.category)
            put("snapshot", Snapshot.meal(meal).toString()); put("customized", if (customized) 1 else 0)
        }
        val n = db.update("meal_plan", values, "day=? AND category=?", arrayOf(date.toString(), meal.category))
        if (n == 0) db.insertOrThrow("meal_plan", null, values)
    }

    private fun ensureDate(date: LocalDate) {
        val existing = mutableSetOf<String>()
        db.rawQuery("SELECT category FROM meal_plan WHERE day=?", arrayOf(date.toString())).use { c ->
            while (c.moveToNext()) existing += c.getString(0)
        }
        mainCategories.filterNot(existing::contains).forEach { category ->
            storePlan(date, Catalog.options(category).random(random), false)
        }
    }

    private fun rows(date: LocalDate): List<DayMeal> {
        val items = mutableListOf<DayMeal>()
        db.rawQuery("""SELECT p.category, p.snapshot, p.customized, c.snapshot, c.recorded_at
            FROM meal_plan p LEFT JOIN meal_consumption c ON c.day=p.day AND c.category=p.category
            WHERE p.day=? ORDER BY CASE p.category WHEN 'breakfast' THEN 0 WHEN 'lunch' THEN 1
            WHEN 'snack' THEN 2 WHEN 'dinner' THEN 3 ELSE 4 END""", arrayOf(date.toString())).use { c ->
            while (c.moveToNext()) {
                val snapshot = if (c.isNull(3)) null else JSONObject(c.getString(3))
                items += DayMeal(c.getString(0), Snapshot.readMeal(JSONObject(c.getString(1))),
                    c.getInt(2) != 0, snapshot?.let(Snapshot::readMeal), c.getString(4), snapshot?.let(Snapshot::readTotals))
            }
        }
        return items
    }

    fun day(date: LocalDate): List<DayMeal> = transaction { ensureDate(date); rows(date) }

    private fun validate(meal: Meal) {
        require(meal.category in categoryNames && Catalog.options(meal.category).any { it.id == meal.id }) {
            "Opção de refeição desconhecida."
        }
        require(meal.ingredients.isNotEmpty() && meal.yieldGrams.isFinite() && meal.yieldGrams > 0 &&
            meal.ingredients.all { it.grams.isFinite() && it.grams >= 0 } && meal.ingredients.any { it.grams > 0 }) {
            "Informe os pesos em gramas."
        }
    }

    private fun allowed(meal: Meal, day: List<DayMeal>, consumed: Boolean): Boolean =
        day.filterNot { it.category == meal.category }.none {
            val other = if (consumed) it.consumed else it.planned
            other != null && ((meal.category == "drink" && meal.id == other.drinkId) ||
                (other.category == "drink" && other.id == meal.drinkId))
        }

    fun choose(date: LocalDate, meal: Meal) = transaction {
        validate(meal)
        ensureDate(date)
        require(allowed(meal, rows(date), false)) { "Esta bebida já faz parte do planejamento." }
        storePlan(date, meal, true)
    }

    fun shuffle(date: LocalDate, category: String) = transaction {
        ensureDate(date)
        val day = rows(date)
        val current = day.firstOrNull { it.category == category }?.planned
        val options = Catalog.options(category).filter { it.id != current?.id && allowed(it, day, false) }
        require(options.isNotEmpty()) { "Nenhuma outra opção disponível." }
        storePlan(date, options.random(random), true)
    }

    fun record(date: LocalDate, meal: Meal): Unit = transaction {
        validate(meal)
        ensureDate(date)
        val day = rows(date)
        require(day.any { it.category == meal.category }) { "Selecione a bebida antes de registrá-la." }
        require(allowed(meal, day, true)) { "Esta bebida já consta no consumo registrado." }
        val content = ContentValues().apply { put("snapshot", Snapshot.meal(meal).toString()) }
        if (db.update("meal_consumption", content, "day=? AND category=?", arrayOf(date.toString(), meal.category)) == 0) {
            content.put("day", date.toString()); content.put("category", meal.category)
            content.put("recorded_at", ZonedDateTime.now(clock).toString())
            db.insertOrThrow("meal_consumption", null, content)
        }
    }

    fun unmark(date: LocalDate, category: String) {
        db.delete("meal_consumption", "day=? AND category=?", arrayOf(date.toString(), category))
    }

    fun addDrink(date: LocalDate, meal: Meal) {
        require(meal.category == "drink")
        choose(date, meal)
    }

    fun removeDrink(date: LocalDate) = transaction {
        require(rows(date).none { it.category == "drink" && it.consumed != null }) {
            "Desmarque a bebida consumida antes de removê-la."
        }
        db.delete("meal_plan", "day=? AND category='drink'", arrayOf(date.toString()))
        Unit
    }

    fun foods(): List<Food> {
        val result = Catalog.foods.toMutableList()
        db.rawQuery("SELECT snapshot FROM food_label ORDER BY rowid", null).use { c ->
            while (c.moveToNext()) result += Snapshot.readFood(JSONObject(c.getString(0)))
        }
        return result
    }

    fun saveLabel(food: Food) {
        require(food.id.startsWith("label-") && food.name.isNotBlank() && food.referenceGrams.isFinite() &&
            food.referenceGrams > 0 && food.values.size == 5) { "Informe nome, porção e composição do alimento." }
        db.insertOrThrow("food_label", null, ContentValues().apply {
            put("id", food.id); put("snapshot", Snapshot.food(food).toString())
        })
    }
}

fun nutritionSummary(db: SQLiteDatabase, today: LocalDate): String {
    val rows = MealDiary(db).day(today)
    val n = rows.count { it.category != "drink" && it.consumed != null }
    val first = rows.firstOrNull { it.category != "drink" && it.consumed == null }
    return if (first != null) "$n de 4 refeições registradas · ${categoryNames[first.category]}: ${first.planned.name}"
        else "4 de 4 refeições registradas"
}
