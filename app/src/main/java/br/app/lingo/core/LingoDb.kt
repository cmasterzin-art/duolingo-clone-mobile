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

internal const val LINGO_SCHEMA = 7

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

internal fun createLingoSchemaV4(db: SQLiteDatabase) {
    db.execSQL("""CREATE TABLE lexical_word(
        course TEXT NOT NULL CHECK(course IN ('en','es')), id TEXT NOT NULL,
        form TEXT NOT NULL, lemma TEXT NOT NULL, translation TEXT, grammar TEXT NOT NULL,
        first_seen INTEGER NOT NULL CHECK(first_seen >= 0), last_seen INTEGER NOT NULL CHECK(last_seen >= first_seen),
        exposures INTEGER NOT NULL CHECK(exposures > 0), lookups INTEGER NOT NULL DEFAULT 0 CHECK(lookups >= 0),
        card_id TEXT, exercise TEXT, concept_id TEXT, unit TEXT NOT NULL,
        PRIMARY KEY(course,id)
    )""")
    db.execSQL("CREATE INDEX lexical_recent ON lexical_word(course,last_seen DESC)")
    db.execSQL("""CREATE TRIGGER detach_lexical_card AFTER UPDATE OF term,translation ON memory_vocab
        WHEN NEW.term<>OLD.term OR NEW.translation<>OLD.translation BEGIN
        UPDATE lexical_word SET card_id=NULL WHERE course=OLD.course AND card_id=OLD.id;
        END""")
    db.execSQL("CREATE INDEX lexical_first ON lexical_word(first_seen)")
    db.execSQL("""CREATE TABLE lexical_view(
        course TEXT NOT NULL, activity TEXT NOT NULL, id TEXT NOT NULL,
        was_new INTEGER NOT NULL CHECK(was_new IN (0,1)),
        PRIMARY KEY(course,activity,id), FOREIGN KEY(course,id) REFERENCES lexical_word(course,id) ON DELETE CASCADE
    )""")
    db.execSQL("""CREATE TRIGGER release_study_view AFTER UPDATE OF position ON learn_session
        WHEN NEW.position <> OLD.position BEGIN
        DELETE FROM lexical_view WHERE course=OLD.course AND activity='study:'||OLD.token||':'||OLD.position;
        END""")
    db.execSQL("""CREATE TRIGGER replace_study_view AFTER INSERT ON learn_session BEGIN
        DELETE FROM lexical_view WHERE course=NEW.course AND activity LIKE 'study:%';
        END""")
    db.execSQL("""CREATE TABLE lexical_unit(
        course TEXT NOT NULL, unit TEXT NOT NULL, id TEXT NOT NULL,
        PRIMARY KEY(course,unit,id), FOREIGN KEY(course,id) REFERENCES lexical_word(course,id) ON DELETE CASCADE
    )""")
    db.execSQL("""CREATE TABLE study_time(
        course TEXT NOT NULL CHECK(course IN ('en','es')), local_day TEXT NOT NULL,
        seconds INTEGER NOT NULL CHECK(seconds >= 0), PRIMARY KEY(course,local_day)
    )""")
}

internal fun createLingoSchemaV5(db: SQLiteDatabase) {
    db.execSQL("""CREATE TABLE IF NOT EXISTS adventure_progress(
        adventure_id TEXT PRIMARY KEY NOT NULL,
        course_id TEXT NOT NULL CHECK(course_id IN ('en','es')),
        completions INTEGER NOT NULL DEFAULT 1 CHECK(completions >= 1),
        last_completed_ms INTEGER NOT NULL CHECK(last_completed_ms >= 0)
    )""")
    db.execSQL("""CREATE TABLE IF NOT EXISTS adventure_session(
        adventure_id TEXT PRIMARY KEY NOT NULL,
        course_id TEXT NOT NULL CHECK(course_id IN ('en','es')),
        current_node_id TEXT NOT NULL,
        history_json TEXT NOT NULL,
        updated_ms INTEGER NOT NULL CHECK(updated_ms >= 0)
    )""")
}

internal fun createLingoSchemaV6(db: SQLiteDatabase) {
    db.execSQL("""CREATE TABLE IF NOT EXISTS radio_progress(
        episode_id TEXT PRIMARY KEY NOT NULL,
        course_id TEXT NOT NULL CHECK(course_id IN ('en','es')),
        position_segment INTEGER NOT NULL DEFAULT 0 CHECK(position_segment >= 0),
        completed INTEGER NOT NULL DEFAULT 0 CHECK(completed IN (0,1)),
        favorite INTEGER NOT NULL DEFAULT 0 CHECK(favorite IN (0,1)),
        last_played_ms INTEGER NOT NULL CHECK(last_played_ms >= 0)
    )""")
    db.execSQL("""CREATE TABLE IF NOT EXISTS writing_draft(
        activity_id TEXT PRIMARY KEY NOT NULL,
        course_id TEXT NOT NULL CHECK(course_id IN ('en','es')),
        modality TEXT NOT NULL CHECK(modality IN ('GUIDED','SEMI_GUIDED','FREE','REWRITE')),
        draft_text TEXT NOT NULL,
        revision_count INTEGER NOT NULL DEFAULT 0 CHECK(revision_count >= 0),
        completed INTEGER NOT NULL DEFAULT 0 CHECK(completed IN (0,1)),
        updated_ms INTEGER NOT NULL CHECK(updated_ms >= 0)
    )""")
    db.execSQL("""CREATE TABLE IF NOT EXISTS reader_progress(
        story_id TEXT PRIMARY KEY NOT NULL,
        course_id TEXT NOT NULL CHECK(course_id IN ('en','es')),
        position_index INTEGER NOT NULL DEFAULT 0 CHECK(position_index >= 0),
        favorite INTEGER NOT NULL DEFAULT 0 CHECK(favorite IN (0,1)),
        completed INTEGER NOT NULL DEFAULT 0 CHECK(completed IN (0,1)),
        updated_ms INTEGER NOT NULL CHECK(updated_ms >= 0)
    )""")
}

// In 1.5.2 a completed module row could be committed before the shared counter rejected its kind.
// Recover just that one confirmed completion. An old score or amount of listening cannot be inferred.
internal fun recoverImmersionCompletions(db: SQLiteDatabase) {
    db.execSQL("""INSERT OR IGNORE INTO immersion_progress(item_id,course,kind,completed_count,best_score,last_stamp)
        SELECT episode_id,course_id,'radio',1,NULL,last_played_ms FROM radio_progress WHERE completed=1""")
    db.execSQL("""INSERT OR IGNORE INTO immersion_progress(item_id,course,kind,completed_count,best_score,last_stamp)
        SELECT activity_id,course_id,'writing',1,NULL,updated_ms FROM writing_draft WHERE completed=1""")
}

internal fun createLingoSchemaV7(db: SQLiteDatabase) {
    // SQLite cannot extend an existing CHECK in place. SQLiteOpenHelper wraps this in a transaction.
    db.execSQL("""CREATE TABLE immersion_progress_new(
        item_id TEXT PRIMARY KEY NOT NULL,
        course TEXT NOT NULL CHECK(course IN ('en','es')),
        kind TEXT NOT NULL CHECK(kind IN ('story','dialogue','listening','speaking','grammar','radio','writing')),
        completed_count INTEGER NOT NULL DEFAULT 0 CHECK(completed_count >= 0),
        best_score INTEGER CHECK(best_score IS NULL OR best_score >= 0),
        last_stamp INTEGER NOT NULL CHECK(last_stamp >= 0)
    )""")
    db.execSQL("""INSERT INTO immersion_progress_new(item_id,course,kind,completed_count,best_score,last_stamp)
        SELECT item_id,course,kind,completed_count,best_score,last_stamp FROM immersion_progress""")
    db.execSQL("DROP TABLE immersion_progress")
    db.execSQL("ALTER TABLE immersion_progress_new RENAME TO immersion_progress")
    db.execSQL("CREATE INDEX immersion_by_kind ON immersion_progress(kind,last_stamp)")
    recoverImmersionCompletions(db)
    db.execSQL("""CREATE TABLE radio_timeline(
        episode_id TEXT PRIMARY KEY NOT NULL REFERENCES radio_progress(episode_id) ON DELETE CASCADE,
        position_ms INTEGER NOT NULL CHECK(position_ms >= 0),
        heard TEXT NOT NULL CHECK(heard NOT GLOB '*[^01]*')
    )""")
    db.execSQL("""CREATE TABLE writing_revision(
        activity_id TEXT NOT NULL REFERENCES writing_draft(activity_id) ON DELETE CASCADE,
        revision INTEGER NOT NULL CHECK(revision >= 1),
        draft_text TEXT NOT NULL,
        saved_ms INTEGER NOT NULL CHECK(saved_ms >= 0),
        PRIMARY KEY(activity_id,revision)
    )""")
}

internal fun ensureLearningIndexes(execute: (String) -> Unit) {
    execute("CREATE INDEX IF NOT EXISTS learn_attempt_day_correct ON learn_attempt(local_day, correct)")
    execute("CREATE INDEX IF NOT EXISTS learn_finish_day ON learn_finish(local_day)")
    execute("CREATE INDEX IF NOT EXISTS learn_finish_course_day_lesson ON learn_finish(course, local_day, lesson)")
    execute("CREATE INDEX IF NOT EXISTS learn_error_course_stamp ON learn_error_log(course, stamp DESC)")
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
        createLingoSchemaV4(db)
        createLingoSchemaV5(db)
        createLingoSchemaV6(db)
        createLingoSchemaV7(db)
        ensureLearningIndexes(db::execSQL)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        require(oldVersion in 1 until newVersion && newVersion == LINGO_SCHEMA) {
            "Migração de esquema ausente: $oldVersion → $newVersion"
        }
        if (oldVersion < 2) createLingoSchemaV2(db)
        if (oldVersion < 3) createLingoSchemaV3(db)
        if (oldVersion < 4) {
            createLingoSchemaV4(db)
            br.app.lingo.feature.languages.LexicalStore(db).importPrompts()
        }
        if (oldVersion < 5) createLingoSchemaV5(db)
        if (oldVersion < 6) createLingoSchemaV6(db)
        if (oldVersion < 7) createLingoSchemaV7(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if (db.isReadOnly) return
        ensureLearningIndexes(db::execSQL)
        if (storedTheme(db) == null) {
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
