package br.app.lingo.core

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.learning.courseNames
import br.app.lingo.domain.learning.exercisesById
import br.app.lingo.domain.learning.lessonsById
import br.app.lingo.domain.memory.MemoryVocabulary
import br.app.lingo.feature.nutrition.FoodMetadata
import br.app.lingo.feature.nutrition.Snapshot
import br.app.lingo.feature.nutrition.readRecipe
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZonedDateTime

object LocalBackup {
    private const val format = "lingo.local.backup"
    private const val version = 2
    private const val maxBytes = 32 * 1024 * 1024
    private const val maxRows = 250_000
    private val categories = setOf("breakfast", "lunch", "snack", "dinner", "drink")
    private val identifier = Regex("[a-z][a-z_0-9]*")
    private val v3OnlyTables = setOf(
        "learn_diagnostic", "learn_error_log", "immersion_progress",
        "personal_measure", "nutrition_quick_portion", "planner_week_template", "speaking_pref"
    )

    class Document internal constructor(
        internal val payload: String,
        internal val schemaVersion: Int = LINGO_SCHEMA
    )

    fun export(db: SQLiteDatabase, output: OutputStream) {
        val payload = transaction(db) {
            val tables = JSONObject()
            var rowCount = 0
            schema(db).forEach { table ->
                val entries = JSONArray()
                db.rawQuery("SELECT * FROM ${table.name}", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        require(++rowCount <= maxRows) { "O histórico excede a capacidade deste formato." }
                        val row = JSONObject()
                        table.columns.forEachIndexed { index, column ->
                            val value = when(cursor.getType(index)) {
                                Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(index)
                                Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(index)
                                Cursor.FIELD_TYPE_STRING -> cursor.getString(index)
                                else -> error("Tipo de dado sem suporte no backup.")
                            }
                            row.put(column.name, value)
                        }
                        entries.put(row)
                    }
                }
                tables.put(table.name, entries)
            }
            JSONObject().put("tables", tables).toString()
        }
        val envelope = JSONObject().put("format", format).put("version", version)
            .put("schema", LINGO_SCHEMA).put("payload", payload).put("sha256", checksum(payload))
        val bytes = envelope.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= maxBytes) { "O backup excede 32 MB." }
        output.write(bytes)
        output.flush()
    }

    fun read(input: InputStream): Document {
        val data = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(data.size() + count <= maxBytes) { "O backup excede 32 MB." }
            data.write(buffer, 0, count)
        }
        val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data.toByteArray())).toString()
        val envelope = json(text)
        require(envelope.keys().asSequence().toSet() == setOf("format", "version", "schema", "payload", "sha256"))
        val docVersion = envelope.opt("version")
        val docSchema = envelope.opt("schema")
        val compatible = (docVersion == 1 && docSchema == 2) || (docVersion == version && docSchema == LINGO_SCHEMA)
        require(envelope.opt("format") == format && compatible) { "Formato ou versão de backup incompatível." }
        val payload = envelope.get("payload") as? String ?: error("Conteúdo inválido.")
        require(envelope.opt("sha256") == checksum(payload)) { "O backup está incompleto ou corrompido." }
        return Document(payload, docSchema as Int)
    }

    fun validate(document: Document) {
        SQLiteDatabase.create(null).use { temporary ->
            temporary.setForeignKeyConstraintsEnabled(true)
            createLingoSchemaV1(temporary)
            createLingoSchemaV2(temporary)
            createLingoSchemaV3(temporary)
            importRows(temporary, document)
        }
    }

    fun restore(db: SQLiteDatabase, document: Document) {
        validate(document)
        transaction(db) {
            schema(db).asReversed().forEach { db.delete(it.name, null, null) }
            importRows(db, document)
        }
    }

    private data class Column(val name: String, val type: String)
    private data class Table(val name: String, val columns: List<Column>)

    private fun schema(db: SQLiteDatabase): List<Table> {
        val names = db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' " +
                "AND name!='android_metadata' ORDER BY rowid", null
        ).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getString(0)) } }
        return names.map { name ->
            require(identifier.matches(name))
            val columns = db.rawQuery("PRAGMA table_info($name)", null).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val column = cursor.getString(1)
                        require(identifier.matches(column))
                        add(Column(column, cursor.getString(2).uppercase(java.util.Locale.ROOT)))
                    }
                }
            }
            Table(name, columns)
        }
    }

    private fun importRows(db: SQLiteDatabase, document: Document) {
        val payload = json(document.payload)
        require(payload.keys().asSequence().toSet() == setOf("tables"))
        val allRows = payload.getJSONObject("tables")
        val allDefinitions = schema(db)
        val definitions = if (document.schemaVersion == 2) {
            allDefinitions.filter { it.name !in v3OnlyTables }
        } else {
            allDefinitions
        }
        require(allRows.keys().asSequence().toSet() == definitions.mapTo(mutableSetOf()) { it.name }) { "Tabelas incompatíveis." }
        require(allRows.getJSONArray("app_preference").length() == 1)
        var count = 0
        definitions.forEach { table ->
            val rows = allRows.getJSONArray(table.name)
            val columns = table.columns.mapTo(mutableSetOf()) { it.name }
            for (index in 0 until rows.length()) {
                require(++count <= maxRows)
                val row = rows.getJSONObject(index)
                require(row.keys().asSequence().toSet() == columns)
                val values = ContentValues()
                table.columns.forEach { column -> putCell(values, column, row.opt(column.name)) }
                validateRow(db, table.name, row)
                db.insertOrThrow(table.name, null, values)
            }
        }
        db.rawQuery("PRAGMA foreign_key_check", null).use { require(!it.moveToFirst()) }
        db.rawQuery("PRAGMA quick_check", null).use { require(it.moveToFirst() && it.getString(0) == "ok") }
    }

    private fun putCell(values: ContentValues, column: Column, value: Any?) {
        when {
            value == JSONObject.NULL -> values.putNull(column.name)
            column.type == "TEXT" && value is String && value.length <= 1_048_576 && '\u0000' !in value ->
                values.put(column.name, value)
            column.type == "INTEGER" && (value is Int || value is Long) ->
                values.put(column.name, (value as Number).toLong())
            column.type in setOf("REAL", "NUMERIC", "DOUBLE", "FLOAT") &&
                value is Number && value.toDouble().isFinite() -> values.put(column.name, value.toDouble())
            else -> throw IllegalArgumentException("Tipo de campo incompatível.")
        }
    }

    private fun validateRow(db: SQLiteDatabase, table: String, row: JSONObject) {
        fun course() = row.getString("course").also { require(it in courseNames) }
        fun exercise(id: String, language: String) {
            require(id in exercisesById && id.startsWith("$language-"))
        }
        fun date(column: String) { require(LocalDate.parse(row.getString(column)).toString() == row.getString(column)) }
        when (table) {
            "learn_attempt", "learn_review" -> {
                exercise(row.getString("exercise"), course())
                if (table == "learn_attempt") date("local_day")
            }
            "learn_finish" -> {
                require(lessonsById[row.getString("lesson")]?.courseId == course())
                date("local_day")
            }
            "learn_session" -> {
                val language = course()
                val ids = row.getString("sequence").split('|')
                ids.forEach { exercise(it, language) }
                require(row.getLong("position") in 0L..ids.size.toLong())
                require(row.getLong("hits") in 0L..ids.size.toLong())
                require(row.isNull("feedback") || row.getLong("feedback") in 0L..1L)
                val mode = row.getString("mode")
                require(mode in setOf("lesson", "review", "practice", "mixed", "unit", "concept"))
                if (mode == "lesson") {
                    val lesson = requireNotNull(lessonsById[row.getString("lesson")])
                    require(lesson.courseId == language && ids.all { id -> lesson.exercises.any { it.id == id } })
                } else require(row.isNull("lesson"))
                require(row.getString("token").isNotBlank())
            }
            "meal_plan", "meal_consumption" -> {
                date("day")
                val snapshot = json(row.getString("snapshot"))
                val meal = Snapshot.readMeal(snapshot)
                require(meal.category == row.getString("category") && meal.category in categories)
                require(meal.id.isNotBlank() && meal.name.isNotBlank() && meal.ingredients.any { it.grams > 0 })
                val totals = Snapshot.readTotals(snapshot)
                require(totals.size == 5 && totals.all { amount ->
                    amount.known?.let { it.isFinite() && it >= 0 } != false
                })
                if (table == "meal_consumption") ZonedDateTime.parse(row.getString("recorded_at"))
            }
            "food_label" -> require(Snapshot.readFood(json(row.getString("snapshot"))).id == row.getString("id"))
            "food_metadata" -> {
                val equivalence = if (row.isNull("grams_per_unit")) null else row.getDouble("grams_per_unit")
                val metadata = FoodMetadata(row.getString("brand"), row.getDouble("portion"), row.getString("unit"),
                    equivalence, row.getLong("favorite") == 1L)
                val actual = db.rawQuery("SELECT snapshot FROM food_label WHERE id=?", arrayOf(row.getString("id"))).use {
                    require(it.moveToFirst())
                    Snapshot.readFood(json(it.getString(0))).referenceGrams
                }
                require(abs(metadata.referenceGrams() / actual - 1.0) < 1e-10)
            }
            "custom_recipe" -> {
                val recipe = readRecipe(json(row.getString("snapshot")))
                require(recipe.id == row.getString("id") && recipe.variants().isNotEmpty())
            }
            "memory_vocab" -> {
                require(row.getString("id").startsWith("personal:"))
                require(row.getString("term").isNotBlank() && row.getString("translation").isNotBlank())
                require(row.getString("grammar").length <= 100 && row.getString("example").length <= 280 &&
                    row.getString("example_pt").length <= 280)
            }
            "memory_card" -> {
                val id = row.getString("id")
                val language = course()
                if (id.startsWith("personal:")) {
                    db.rawQuery("SELECT 1 FROM memory_vocab WHERE id=? AND course=?", arrayOf(id, language)).use {
                        require(it.moveToFirst())
                    }
                } else require(MemoryVocabulary.byId[id]?.course == language)
                require(row.getLong("reviews") in 0L..Int.MAX_VALUE.toLong())
                require(row.getLong("lapses") in 0L..Int.MAX_VALUE.toLong())
            }
            "nutrition_reference" -> References(listOf("energy", "protein", "carbohydrate", "fat", "fiber", "maintenance")
                .map { if (row.isNull(it)) null else row.getDouble(it) })
            "planner_seed", "planner_pin", "planner_complete" -> date("day")
            "planner_shop" -> date("week_start")
            "learn_diagnostic" -> {
                course()
                require(row.getString("suggested_unit").isNotBlank())
                require(row.getLong("total") > 0L && row.getLong("score") in 0L..row.getLong("total"))
            }
            "learn_error_log" -> {
                val language = course()
                exercise(row.getString("exercise"), language)
                require(row.getString("category").isNotBlank())
            }
            "immersion_progress" -> {
                course()
                require(row.getString("item_id").isNotBlank())
                require(row.getString("kind") in setOf("story", "dialogue", "listening", "speaking", "grammar"))
                require(row.getLong("completed_count") >= 0L)
            }
            "personal_measure" -> {
                require(row.getString("id").isNotBlank() && row.getString("food_id").isNotBlank())
                require(row.getString("label").isNotBlank() && row.getString("unit").isNotBlank())
                require(row.getDouble("grams_per_unit").let { it.isFinite() && it > 0.0 })
            }
            "nutrition_quick_portion" -> {
                require(row.getString("id").isNotBlank() && row.getString("food_id").isNotBlank())
                require(row.getString("label").isNotBlank())
                require(row.getDouble("grams").let { it.isFinite() && it > 0.0 })
            }
            "planner_week_template" -> {
                require(row.getString("id").isNotBlank() && row.getString("name").isNotBlank())
                json(row.getString("snapshot"))
            }
            "speaking_pref" -> {
                require(row.getString("name").isNotBlank())
            }
        }
    }

    private fun json(text: String): JSONObject {
        var depth = 0
        var quoted = false
        var escaped = false
        for (character in text) {
            if (quoted) {
                if (escaped) escaped = false
                else if (character == '\\') escaped = true
                else if (character == '"') quoted = false
            } else when (character) {
                '"' -> quoted = true
                '{', '[' -> require(++depth <= 32)
                '}', ']' -> require(--depth >= 0)
            }
        }
        require(!quoted && depth == 0)
        val tokenizer = JSONTokener(text)
        val value = tokenizer.nextValue() as? JSONObject ?: error("JSON inválido.")
        require(tokenizer.nextClean() == '\u0000') { "Há conteúdo extra depois dos dados." }
        return value
    }

    private fun checksum(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private inline fun <T> transaction(db: SQLiteDatabase, block: () -> T): T {
        db.beginTransactionNonExclusive()
        try {
            return block().also { db.setTransactionSuccessful() }
        } finally {
            db.endTransaction()
        }
    }
}
