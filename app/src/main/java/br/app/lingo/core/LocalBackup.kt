package br.app.lingo.core

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.learning.courseNames
import br.app.lingo.domain.learning.exercisesById
import br.app.lingo.domain.learning.lessonsById
import br.app.lingo.domain.learning.stories
import br.app.lingo.domain.learning.passages
import br.app.lingo.domain.memory.MemoryVocabulary
import br.app.lingo.domain.nutrition.Amount
import br.app.lingo.domain.nutrition.ExtendedNutrient
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.radio.RadioCatalog
import br.app.lingo.domain.radio.radioTracks
import br.app.lingo.domain.writing.WritingCatalog
import br.app.lingo.domain.writing.WritingModality
import br.app.lingo.feature.engagement.MAX_FREEZES
import br.app.lingo.feature.engagement.ReminderKind
import br.app.lingo.feature.engagement.chestDay
import br.app.lingo.feature.languages.dailyGoalOptions
import br.app.lingo.feature.nutrition.FoodMetadata
import br.app.lingo.feature.nutrition.PlannerState
import br.app.lingo.feature.nutrition.Snapshot
import br.app.lingo.feature.nutrition.TodayMetric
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
import java.time.LocalTime
import java.time.ZonedDateTime

object LocalBackup {
    private const val format = "lingo.local.backup"
    private const val version = 6
    private val v7OnlyTables = setOf("radio_timeline", "writing_revision")
    private val v4OnlyTables = setOf("lexical_word", "lexical_view", "lexical_unit", "study_time")
    private val v5OnlyTables = setOf("adventure_progress", "adventure_session")
    private val v6OnlyTables = setOf("radio_progress", "writing_draft", "reader_progress")
    private const val maxBytes = 32 * 1024 * 1024
    private const val maxRows = 250_000
    private const val maxTextLength = 1_048_576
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
                                Cursor.FIELD_TYPE_STRING -> checkedText(cursor.getString(index))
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
        // Check the serialized rows against the restore rules before publishing any bytes.
        validate(Document(payload))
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
        val compatible = (docVersion == 1 && docSchema == 2) ||
            (docVersion == 2 && docSchema == 3) ||
            (docVersion == 3 && docSchema == 4) ||
            (docVersion == 4 && docSchema == 5) ||
            (docVersion == 5 && docSchema == 6) ||
            (docVersion == version && docSchema == LINGO_SCHEMA)
        require(envelope.opt("format") == format && compatible) { "Formato ou versão de backup incompatível." }
        val payload = envelope.get("payload") as? String ?: error("Conteúdo inválido.")
        require(envelope.opt("sha256") == checksum(payload)) { "O backup está incompleto ou corrompido." }
        return Document(payload, docSchema as Int)
    }

    internal data class Summary(
        val lessons: Long, val meals: Long, val episodes: Long, val drafts: Long, val revisions: Long
    )

    internal data class Preview(val document: Document, val device: Summary, val file: Summary)

    // One snapshot per database. No personal text is needed to compare the two histories.
    private fun summary(db: SQLiteDatabase): Summary = db.rawQuery(
        """SELECT (SELECT COUNT(*) FROM learn_finish),
                  (SELECT COUNT(*) FROM meal_consumption),
                  (SELECT COUNT(*) FROM radio_progress),
                  (SELECT COUNT(*) FROM writing_draft WHERE trim(draft_text) <> ''),
                  (SELECT COUNT(*) FROM writing_revision)""", null
    ).use {
        check(it.moveToFirst())
        Summary(it.getLong(0), it.getLong(1), it.getLong(2), it.getLong(3), it.getLong(4))
    }

    internal fun preview(db: SQLiteDatabase, document: Document): Preview {
        val file = checkedSummary(document)
        return Preview(document, summary(db), file)
    }

    fun validate(document: Document) {
        checkedSummary(document)
    }

    private fun checkedSummary(document: Document): Summary =
        SQLiteDatabase.create(null).use { temporary ->
            temporary.setForeignKeyConstraintsEnabled(true)
            createLingoSchemaV1(temporary)
            createLingoSchemaV2(temporary)
            createLingoSchemaV3(temporary)
            createLingoSchemaV4(temporary)
            createLingoSchemaV5(temporary)
            createLingoSchemaV6(temporary)
            createLingoSchemaV7(temporary)
            importRows(temporary, document)
            summary(temporary)
        }

    fun restore(db: SQLiteDatabase, document: Document) {
        validate(document)
        transaction(db) {
            schema(db).asReversed().forEach { db.delete(it.name, null, null) }
            importRows(db, document)
            if (document.schemaVersion < 4) br.app.lingo.feature.languages.LexicalStore(db).importPrompts()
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
        val definitions = allDefinitions.filterNot {
            (document.schemaVersion < 3 && it.name in v3OnlyTables) ||
                (document.schemaVersion < 4 && it.name in v4OnlyTables) ||
                (document.schemaVersion < 5 && it.name in v5OnlyTables) ||
                (document.schemaVersion < 6 && it.name in v6OnlyTables) ||
                (document.schemaVersion < 7 && it.name in v7OnlyTables)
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
                if (table.name == "planner_week_template") validateTemplate(db, row)
            }
        }
        if (document.schemaVersion == 6) recoverImmersionCompletions(db)
        db.rawQuery("PRAGMA foreign_key_check", null).use { require(!it.moveToFirst()) }
        db.rawQuery("PRAGMA quick_check", null).use { require(it.moveToFirst() && it.getString(0) == "ok") }
    }

    internal fun checkedText(value: String): String {
        require(value.length <= maxTextLength && '\u0000' !in value) { "Campo de texto inválido ou muito longo." }
        return value
    }

    private fun putCell(values: ContentValues, column: Column, value: Any?) {
        when {
            value == JSONObject.NULL -> values.putNull(column.name)
            column.type == "TEXT" && value is String -> values.put(column.name, checkedText(value))
            column.type == "INTEGER" && (value is Int || value is Long) ->
                values.put(column.name, (value as Number).toLong())
            column.type in setOf("REAL", "NUMERIC", "DOUBLE", "FLOAT") &&
                value is Number && value.toDouble().isFinite() -> values.put(column.name, value.toDouble())
            else -> throw IllegalArgumentException("Tipo de campo incompatível.")
        }
    }

    internal fun validatePreference(name: String, value: String) {
        require(name.isNotBlank())
        when {
            name.startsWith("chest:", ignoreCase = true) ->
                require(chestDay(name) != null && value == "opened")
            name.startsWith("freeze:", ignoreCase = true) ->
                require(name.startsWith("freeze:") && canonicalDay(name.removePrefix("freeze:")) != null && value == "used")
            name == "engagement_since" || name == "freeze_checked_through" -> require(canonicalDay(value) != null)
            name == "freezes" -> require((0..MAX_FREEZES).any { it.toString() == value })
            name == "daily_goal" -> require(dailyGoalOptions.any { it.first.toString() == value })
            name == "course" -> require(value in courseNames)
            name == "sounds" || ReminderKind.entries.any { name == "reminder_${it.key}" } ->
                require(value == "on" || value == "off")
            name == "quiet_start" || name == "quiet_end" ||
                ReminderKind.entries.any { name == "reminder_${it.key}_time" } ->
                require(value.length == 5 && runCatching { LocalTime.parse(value).toString() }.getOrNull() == value)
            name.startsWith("reminder_") -> error("Lembrete desconhecido.")
            name == "widget_meals" -> require(value == "show" || value == "hide")
            name == "puppy_style" -> require(PuppyAccessory.entries.any { it.name == value })
            name == "nutrition_today_metrics" && value.isNotEmpty() ->
                require(value.split(',').all { key -> TodayMetric.entries.any { it.name == key } })
        }
    }

    internal fun validateMeal(snapshot: JSONObject, meal: Meal) {
        require(meal.category in categories && meal.id.isNotBlank() && meal.name.isNotBlank())
        require(meal.ingredients.any { it.grams > 0 })
        fun checkAmount(raw: JSONObject, amount: Amount) {
            require(raw.has("known") && amount.known?.let { it.isFinite() && it >= 0 } != false)
            require(raw.isNull("known") || raw.opt("known") is Number)
            for (flag in listOf("partial", "trace", "estimated", "notApplicable")) require(raw.opt(flag) is Boolean)
        }
        val totals = Snapshot.readTotals(snapshot)
        require(totals.size == 5)
        val rawTotals = snapshot.getJSONArray("totals")
        totals.forEachIndexed { index, amount -> checkAmount(rawTotals.getJSONObject(index), amount) }
        val extended = Snapshot.readExtendedTotals(snapshot)
        if (extended == null) {
            // Older snapshots without extended composition predate extendedTotals.
            require(!snapshot.has("extendedTotals") && meal.ingredients.none { it.food.extendedValues.isNotEmpty() })
        } else {
            val raw = snapshot.getJSONObject("extendedTotals")
            require(extended.size == ExtendedNutrient.entries.size && raw.length() == extended.size)
            extended.forEach { (key, amount) -> checkAmount(raw.getJSONObject(key.name), amount) }
        }
    }

    internal fun validateTemplateStructure(snapshot: JSONObject) {
        require(snapshot.opt("schema") == 1)
        val days = snapshot.getJSONObject("days")
        require(days.length() in 1..7)
        days.keys().forEach { offset ->
            require(offset.length == 1 && offset[0] in '0'..'6')
            val meals = days.getJSONArray(offset)
            require(meals.length() in 1..categories.size)
            val slots = mutableSetOf<String>()
            for (index in 0 until meals.length()) {
                val category = meals.getJSONObject(index).getString("category")
                require(category in categories && slots.add(category))
            }
        }
    }

    private fun validateTemplate(db: SQLiteDatabase, row: JSONObject) {
        val snapshot = json(row.getString("snapshot"))
        validateTemplateStructure(snapshot)
        val days = snapshot.getJSONObject("days")
        // template() delegates to PlannerState's private readTemplate on the just-inserted row.
        val template = requireNotNull(PlannerState(db).template(row.getString("id")))
        template.days.forEach { (offset, meals) ->
            val raw = days.getJSONArray(offset.toString())
            meals.forEachIndexed { index, meal -> validateMeal(raw.getJSONObject(index), meal) }
        }
    }

    private fun validateRow(db: SQLiteDatabase, table: String, row: JSONObject) {
        fun course() = row.getString("course").also { require(it in courseNames) }
        fun exercise(id: String, language: String) {
            require(id in exercisesById && id.startsWith("$language-"))
        }
        fun date(column: String) { require(LocalDate.parse(row.getString(column)).toString() == row.getString(column)) }
        when (table) {
            "learn_pref" -> {
                require(!row.isNull("name"))
                validatePreference(row.getString("name"), row.getString("value"))
            }
            "learn_attempt", "learn_review" -> {
                exercise(row.getString("exercise"), course())
                if (table == "learn_attempt") date("local_day")
            }
            "learn_finish" -> {
                require(lessonsById[row.getString("lesson")]?.courseId == course())
                date("local_day")
            }
            "radio_timeline" -> {
                val id = row.getString("episode_id")
                val track = requireNotNull(radioTracks[id])
                require(row.getLong("position_ms") in 0L..track.durationMs.toLong())
                val segment = db.rawQuery("SELECT position_segment FROM radio_progress WHERE episode_id=?", arrayOf(id))
                    .use { require(it.moveToFirst()); it.getInt(0) }
                require(track.segmentAt(row.getInt("position_ms")) == segment)
                require(track.validCoverage(row.getString("heard")))
            }
            "writing_revision" -> {
                val id = row.getString("activity_id")
                require(WritingCatalog.byId(id) != null && row.getString("draft_text").isNotBlank())
                val latest = db.rawQuery("SELECT revision_count FROM writing_draft WHERE activity_id=?", arrayOf(id))
                    .use { require(it.moveToFirst()); it.getLong(0) }
                require(row.getLong("revision") in maxOf(1L, latest - 4)..latest)
                require(row.getLong("saved_ms") >= 0)
            }
            "radio_progress", "reader_progress", "writing_draft" -> {
                val language = row.getString("course_id")
                require(language == "en" || language == "es")
                require(row.getLong("completed") in 0L..1L)
                require(row.getLong(if (table == "radio_progress") "last_played_ms" else "updated_ms") >= 0L)
                if (table != "writing_draft") require(row.getLong("favorite") in 0L..1L)
                when (table) {
                    "radio_progress" -> {
                        val episode = requireNotNull(RadioCatalog.byId(row.getString("episode_id")))
                        require(episode.courseId == language)
                        require(row.getLong("position_segment") in 0L..episode.segments.lastIndex.toLong())
                    }
                    "reader_progress" -> {
                        val id = row.getString("story_id")
                        val story = stories.first { it.id == id && it.courseId == language }
                        require(row.getLong("position_index") in 0L..story.passages().lastIndex.toLong())
                    }
                    "writing_draft" -> {
                        require(WritingCatalog.byId(row.getString("activity_id"))?.courseId == language)
                        require(WritingModality.entries.any { it.name == row.opt("modality") })
                        require(row.opt("draft_text") is String)
                        require(row.getLong("revision_count") in 0L..Int.MAX_VALUE.toLong())
                    }
                }
            }
            "adventure_progress" -> {
                val advId = row.getString("adventure_id")
                val scenario = requireNotNull(br.app.lingo.domain.adventures.AdventureCatalog.byId(advId))
                require(row.getString("course_id") == scenario.courseId)
                require(row.getLong("completions") >= 1L && row.getLong("last_completed_ms") >= 0L)
            }
            "adventure_session" -> {
                val advId = row.getString("adventure_id")
                val scenario = requireNotNull(br.app.lingo.domain.adventures.AdventureCatalog.byId(advId))
                require(row.getString("course_id") == scenario.courseId)
                require(scenario.nodeById(row.getString("current_node_id")) != null)
                require(row.getLong("updated_ms") >= 0L)
                JSONArray(row.getString("history_json"))
            }
            "learn_session" -> {
                val language = course()
                val ids = row.getString("sequence").split('|')
                ids.forEach { exercise(it, language) }
                require(row.getLong("position") in 0L..ids.size.toLong())
                require(row.getLong("hits") in 0L..ids.size.toLong())
                require(row.isNull("feedback") || row.getLong("feedback") in 0L..1L)
                val mode = row.getString("mode")
                require(mode in setOf("lesson", "review", "practice", "mixed", "unit", "concept", "adaptive", "difficulties"))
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
                require(meal.category == row.getString("category"))
                validateMeal(snapshot, meal)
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
                val id = row.getString("item_id")
                val language = course()
                require(id.isNotBlank())
                when (val kind = row.getString("kind")) {
                    "radio" -> require(RadioCatalog.byId(id)?.courseId == language)
                    "writing" -> require(WritingCatalog.byId(id)?.courseId == language)
                    else -> require(kind in setOf("story", "dialogue", "listening", "speaking", "grammar"))
                }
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
            "study_time" -> {
                course()
                date("local_day")
            }
            "lexical_word" -> {
                val language = course()
                require(row.getString("id").startsWith("$language:"))
                require(row.getString("form").isNotBlank() && row.getString("lemma").isNotBlank())
                if (!row.isNull("exercise")) exercise(row.getString("exercise"), language)
                if (!row.isNull("card_id")) {
                    val cardId = row.getString("card_id")
                    require(MemoryVocabulary.byId[cardId]?.course == language ||
                        db.rawQuery("SELECT 1 FROM memory_vocab WHERE id=? AND course=?", arrayOf(cardId, language))
                            .use { it.moveToFirst() })
                }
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
