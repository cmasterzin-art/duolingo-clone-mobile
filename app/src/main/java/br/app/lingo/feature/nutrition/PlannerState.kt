package br.app.lingo.feature.nutrition

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.Meal
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

fun createPlannerSchema(db: SQLiteDatabase) {
    db.execSQL("CREATE TABLE planner_seed(day TEXT PRIMARY KEY NOT NULL)")
    db.execSQL("""CREATE TABLE planner_pin(
        day TEXT NOT NULL, category TEXT NOT NULL, PRIMARY KEY(day,category),
        FOREIGN KEY(day,category) REFERENCES meal_plan(day,category) ON DELETE CASCADE)""")
    db.execSQL("""CREATE TABLE planner_settings(
        id INTEGER PRIMARY KEY CHECK(id=1), prefer_variety INTEGER NOT NULL CHECK(prefer_variety IN (0,1)),
        avoid_recent INTEGER NOT NULL CHECK(avoid_recent IN (0,1)))""")
    db.execSQL("""CREATE TABLE planner_ingredient(food_id TEXT PRIMARY KEY NOT NULL,
        status TEXT NOT NULL CHECK(status IN ('AVAILABLE','UNAVAILABLE')))""")
    db.execSQL("""CREATE TABLE planner_recipe(meal_id TEXT PRIMARY KEY NOT NULL,
        status TEXT NOT NULL CHECK(status IN ('FAVORITE','EXCLUDED')))""")
    db.execSQL("""CREATE TABLE planner_shop(
        week_start TEXT NOT NULL, item_id TEXT NOT NULL,
        kind TEXT NOT NULL CHECK(kind IN ('generated','manual')),
        label TEXT, category TEXT, unit TEXT, quantity REAL CHECK(quantity > 0),
        checked INTEGER NOT NULL CHECK(checked IN (0,1)), PRIMARY KEY(week_start,item_id),
        CHECK(kind='generated' OR (label IS NOT NULL AND category IS NOT NULL AND unit IS NOT NULL AND quantity IS NOT NULL)))""")
    db.execSQL("CREATE TABLE planner_complete(day TEXT PRIMARY KEY NOT NULL)")
}

enum class Availability { AVAILABLE, UNAVAILABLE }
enum class RecipePreference { FAVORITE, EXCLUDED }

data class PlannerSettings(val preferVariety: Boolean = false, val avoidRecent: Boolean = false)

data class PlannerPreferences(
    val settings: PlannerSettings = PlannerSettings(),
    val ingredients: Map<String, Availability> = emptyMap(),
    val recipes: Map<String, RecipePreference> = emptyMap()
)

data class WeekTemplate(
    val id: String,
    val name: String,
    val days: Map<Int, List<Meal>>,
    val createdAt: Long
) {
    init {
        require(id.isNotBlank() && name.isNotBlank())
        require(createdAt >= 0L)
        require(days.keys.all { it in 0..6 })
    }
}

internal class PlannerState(private val db: SQLiteDatabase) {
    fun preferences(): PlannerPreferences {
        val settings = db.rawQuery("SELECT prefer_variety,avoid_recent FROM planner_settings WHERE id=1", null).use {
            if (it.moveToFirst()) PlannerSettings(it.getInt(0) != 0, it.getInt(1) != 0) else PlannerSettings()
        }
        val ingredients = buildMap {
            db.rawQuery("SELECT food_id,status FROM planner_ingredient", null).use {
                while (it.moveToNext()) put(it.getString(0), Availability.valueOf(it.getString(1)))
            }
        }
        val recipes = buildMap {
            db.rawQuery("SELECT meal_id,status FROM planner_recipe", null).use {
                while (it.moveToNext()) put(it.getString(0), RecipePreference.valueOf(it.getString(1)))
            }
        }
        return PlannerPreferences(settings, ingredients, recipes)
    }

    fun saveSettings(settings: PlannerSettings) {
        db.execSQL("INSERT OR REPLACE INTO planner_settings(id,prefer_variety,avoid_recent) VALUES (1,?,?)",
            arrayOf(settings.preferVariety.toInt(), settings.avoidRecent.toInt()))
    }

    fun saveIngredient(food: Food, status: Availability?) = preference("planner_ingredient", "food_id", food.id, status?.name)
    fun saveRecipe(meal: Meal, status: RecipePreference?) = preference("planner_recipe", "meal_id", meal.id, status?.name)

    private fun preference(table: String, key: String, id: String, status: String?) {
        if (status == null) db.delete(table, "$key=?", arrayOf(id))
        else db.insertWithOnConflict(table, null, ContentValues().apply {
            put(key, id)
            put("status", status)
        }, SQLiteDatabase.CONFLICT_REPLACE).also { check(it != -1L) }
    }

    fun initialized(date: LocalDate): Boolean =
        db.rawQuery("SELECT 1 FROM planner_seed WHERE day=?", arrayOf(date.toString())).use { it.moveToFirst() }

    fun markInitialized(date: LocalDate) {
        db.execSQL("INSERT OR IGNORE INTO planner_seed(day) VALUES (?)", arrayOf(date.toString()))
    }

    fun pin(date: LocalDate, category: String, fixed: Boolean) {
        val args = arrayOf(date.toString(), category)
        if (fixed) db.execSQL("INSERT OR IGNORE INTO planner_pin(day,category) VALUES (?,?)", args)
        else db.delete("planner_pin", "day=? AND category=?", args)
    }

    fun completed(date: LocalDate): Boolean =
        db.rawQuery("SELECT 1 FROM planner_complete WHERE day=?", arrayOf(date.toString())).use { it.moveToFirst() }

    fun complete(date: LocalDate, complete: Boolean) {
        if (complete) db.execSQL("INSERT OR IGNORE INTO planner_complete(day) VALUES (?)", arrayOf(date.toString()))
        else db.delete("planner_complete", "day=?", arrayOf(date.toString()))
    }

    fun saveTemplate(name: String, days: Map<Int, List<Meal>>, createdAt: Long = System.currentTimeMillis()): WeekTemplate {
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "Informe um nome para o modelo semanal." }
        require(days.values.any { it.isNotEmpty() }) { "A semana não possui refeições planejadas para salvar." }
        val id = "tpl-" + UUID.randomUUID()
        val template = WeekTemplate(id, cleanName, days, createdAt.coerceAtLeast(0L))
        val snapshot = JSONObject().apply {
            put("schema", 1)
            put("days", JSONObject().apply {
                (0..6).forEach { offset ->
                    val meals = days[offset].orEmpty()
                    if (meals.isNotEmpty()) {
                        put(offset.toString(), JSONArray().apply {
                            meals.forEach { put(Snapshot.meal(it)) }
                        })
                    }
                }
            })
        }
        val values = ContentValues().apply {
            put("id", template.id)
            put("name", template.name)
            put("snapshot", snapshot.toString())
            put("created_at", template.createdAt)
        }
        check(db.insertOrThrow("planner_week_template", null, values) != -1L)
        return template
    }

    fun templates(): List<WeekTemplate> =
        db.query(
            "planner_week_template",
            arrayOf("id", "name", "snapshot", "created_at"),
            null,
            null,
            null,
            null,
            "created_at DESC, rowid DESC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        readTemplate(
                            id = cursor.getString(0),
                            name = cursor.getString(1),
                            json = JSONObject(cursor.getString(2)),
                            createdAt = cursor.getLong(3)
                        )
                    )
                }
            }
        }

    fun template(id: String): WeekTemplate? =
        db.query(
            "planner_week_template",
            arrayOf("id", "name", "snapshot", "created_at"),
            "id=?",
            arrayOf(id),
            null,
            null,
            null
        ).use { cursor ->
            if (!cursor.moveToFirst()) null
            else readTemplate(cursor.getString(0), cursor.getString(1), JSONObject(cursor.getString(2)), cursor.getLong(3))
        }

    fun deleteTemplate(id: String): Boolean =
        db.delete("planner_week_template", "id=?", arrayOf(id)) > 0

    private fun readTemplate(id: String, name: String, json: JSONObject, createdAt: Long): WeekTemplate {
        require(json.getInt("schema") == 1)
        val daysObj = json.getJSONObject("days")
        val days = buildMap<Int, List<Meal>> {
            daysObj.keys().forEach { key ->
                val offset = key.toInt()
                val arr = daysObj.getJSONArray(key)
                put(offset, (0 until arr.length()).map { Snapshot.readMeal(arr.getJSONObject(it)) })
            }
        }
        return WeekTemplate(id, name, days, createdAt)
    }

    private fun Boolean.toInt() = if (this) 1 else 0
}
