package br.app.lingo.core

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import br.app.lingo.feature.languages.createLearningSchema
import br.app.lingo.feature.memory.createMemorySchema
import br.app.lingo.feature.nutrition.createNutrition2Schema
import br.app.lingo.feature.nutrition.createNutritionSchema
import br.app.lingo.feature.nutrition.createPlannerSchema

internal const val LINGO_SCHEMA = 3

internal fun createLingoSchemaV1(db: SQLiteDatabase) {
    createLearningSchema(db)
    createNutritionSchema(db)
    db.execSQL("""CREATE TABLE nutrition_reference(
        id INTEGER PRIMARY KEY CHECK(id=1), energy REAL, protein REAL,
        carbohydrate REAL, fat REAL, fiber REAL, maintenance REAL
    )""")
}

internal fun createLingoSchemaV2(db: SQLiteDatabase) {
    createMemorySchema(db)
    createNutrition2Schema(db)
    createPlannerSchema(db)
    db.execSQL("""CREATE TABLE app_preference(
        name TEXT PRIMARY KEY CHECK(name='theme'),
        value TEXT NOT NULL CHECK(value IN ('system','light','dark'))
    )""")
}

internal fun createLingoSchemaV3(db: SQLiteDatabase) {
    db.execSQL("""CREATE TABLE learn_diagnostic(
        course TEXT PRIMARY KEY CHECK(course IN ('en','es')),
        suggested_unit TEXT NOT NULL,
        score INTEGER NOT NULL CHECK(score >= 0),
        total INTEGER NOT NULL CHECK(total > 0),
        completed_at INTEGER NOT NULL CHECK(completed_at >= 0)
    )""")
    db.execSQL("""CREATE TABLE learn_error_log(
        id INTEGER PRIMARY KEY,
        course TEXT NOT NULL CHECK(course IN ('en','es')),
        exercise TEXT NOT NULL,
        category TEXT NOT NULL,
        concept_id TEXT,
        stamp INTEGER NOT NULL CHECK(stamp >= 0)
    )""")
    db.execSQL("CREATE INDEX learn_error_log_course ON learn_error_log(course, category, stamp DESC)")
    db.execSQL("""CREATE TABLE immersion_progress(
        item_id TEXT PRIMARY KEY NOT NULL,
        course TEXT NOT NULL CHECK(course IN ('en','es')),
        kind TEXT NOT NULL CHECK(kind IN ('story','dialogue','listening','speaking','grammar')),
        completed_count INTEGER NOT NULL DEFAULT 0 CHECK(completed_count >= 0),
        best_score INTEGER CHECK(best_score IS NULL OR best_score >= 0),
        last_stamp INTEGER NOT NULL CHECK(last_stamp >= 0)
    )""")
    db.execSQL("""CREATE TABLE personal_measure(
        id TEXT PRIMARY KEY NOT NULL,
        food_id TEXT NOT NULL,
        label TEXT NOT NULL,
        unit TEXT NOT NULL,
        grams_per_unit REAL NOT NULL CHECK(grams_per_unit > 0),
        note TEXT NOT NULL DEFAULT ''
    )""")
    db.execSQL("CREATE INDEX personal_measure_food ON personal_measure(food_id)")
    db.execSQL("""CREATE TABLE nutrition_quick_portion(
        id TEXT PRIMARY KEY NOT NULL,
        food_id TEXT NOT NULL,
        label TEXT NOT NULL,
        grams REAL NOT NULL CHECK(grams > 0),
        favorite INTEGER NOT NULL DEFAULT 0 CHECK(favorite IN (0,1)),
        last_used INTEGER NOT NULL CHECK(last_used >= 0)
    )""")
    db.execSQL("CREATE INDEX nutrition_quick_food ON nutrition_quick_portion(food_id, last_used DESC)")
    db.execSQL("""CREATE TABLE planner_week_template(
        id TEXT PRIMARY KEY NOT NULL,
        name TEXT NOT NULL,
        snapshot TEXT NOT NULL,
        created_at INTEGER NOT NULL CHECK(created_at >= 0)
    )""")
    db.execSQL("""CREATE TABLE speaking_pref(
        name TEXT PRIMARY KEY NOT NULL,
        value TEXT NOT NULL
    )""")
}

class LingoDb(context: Context, name: String = "lingo-local.db") :
    SQLiteOpenHelper(context.applicationContext, name, null, LINGO_SCHEMA) {
    private val legacy = context.applicationContext.getSharedPreferences("interface", Context.MODE_PRIVATE)

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        createLingoSchemaV1(db)
        createLingoSchemaV2(db)
        createLingoSchemaV3(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        require(oldVersion in 1 until newVersion && newVersion == LINGO_SCHEMA) {
            "Migração de esquema ausente: $oldVersion → $newVersion"
        }
        if (oldVersion < 2) createLingoSchemaV2(db)
        if (oldVersion < 3) createLingoSchemaV3(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if (!db.isReadOnly && storedTheme(db) == null) {
            val previous = legacy.getString("theme", "system").takeIf { it in themes } ?: "system"
            val settings = ContentValues().apply { put("name", "theme"); put("value", previous) }
            db.insertWithOnConflict("app_preference", null, settings, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }
}

private val themes = setOf("system", "light", "dark")
private fun storedTheme(db: SQLiteDatabase): String? =
    db.rawQuery("SELECT value FROM app_preference WHERE name='theme'", null).use {
        if (it.moveToFirst()) it.getString(0) else null
    }

fun appTheme(db: SQLiteDatabase): String = storedTheme(db) ?: "system"

fun saveAppTheme(db: SQLiteDatabase, theme: String) {
    require(theme in themes)
    db.execSQL("INSERT OR REPLACE INTO app_preference(name,value) VALUES('theme',?)", arrayOf(theme))
}
