package br.app.lingo.feature.nutrition

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import br.app.lingo.domain.nutrition.*
import org.json.JSONObject
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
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
    val savedTotals: List<Amount>? = null,
    val pinned: Boolean = false,
    val savedExtendedTotals: Map<ExtendedNutrient, Amount>? = null
)

fun consumedTotals(rows: List<DayMeal>): List<Amount> {
    val snapshots = rows.mapNotNull { it.savedTotals }
    if (snapshots.isEmpty()) return List(5) { Amount(0.0, false, false, false, false) }
    return (0 until 5).map { i ->
        val parts = snapshots.map { it[i] }
        aggregateAmounts(parts)
    }
}

fun consumedExtendedTotals(rows: List<DayMeal>): Map<ExtendedNutrient, Amount> {
    val snapshots = rows.mapNotNull { row ->
        row.savedExtendedTotals ?: row.consumed?.let { Nutrition.extendedTotals(it.ingredients) }
    }
    if (snapshots.isEmpty()) {
        return ExtendedNutrient.entries.associateWith { Amount(0.0, false, false, false, false) }
    }
    return ExtendedNutrient.entries.associateWith { nutrient ->
        val parts = snapshots.map { it[nutrient] ?: Amount(null, true, false, false, false) }
        aggregateAmounts(parts)
    }
}

private fun aggregateAmounts(parts: List<Amount>): Amount {
    val known = parts.mapNotNull { it.known }
    val sum = known.takeIf { it.isNotEmpty() }?.fold(BigDecimal.ZERO) { acc, v -> acc.add(BigDecimal.valueOf(v)) }?.toDouble()
    return Amount(
        sum?.takeIf { it.isFinite() },
        parts.any { it.partial } || sum?.isFinite() == false,
        parts.any { it.trace },
        parts.any { it.estimated },
        parts.any { it.notApplicable }
    )
}

internal fun Meal.adjustIngredientMass(foodId: String, newGrams: Double, recordUse: (Food, Double) -> Unit): Meal {
    require(newGrams.isFinite() && newGrams >= 0.0) { "Informe um peso válido." }
    val index = ingredients.indexOfFirst { it.food.id == foodId }
    require(index >= 0) { "Ingrediente não pertence a esta refeição." }
    val old = ingredients[index]
    val updated = ingredients.toMutableList()
    updated[index] = old.copy(grams = newGrams)
    require(updated.any { it.grams > 0.0 }) { "Mantenha ao menos um ingrediente com massa positiva." }
    val delta = BigDecimal.valueOf(newGrams).subtract(BigDecimal.valueOf(old.grams))
    val newYield = BigDecimal.valueOf(yieldGrams).add(delta).max(BigDecimal.ONE).toDouble()
    val meal = copy(yieldGrams = newYield, ingredients = updated)
    if (newGrams > 0.0) recordUse(old.food, newGrams)
    return meal
}

internal fun Meal.withQuickPortion(food: Food, grams: Double): Meal {
    // The same label ID can refer to a newer composition than the one saved in the plan.
    val updated = ingredients.toMutableList()
    val index = updated.indexOfFirst { it.food == food }
    val extra = BigDecimal.valueOf(grams)
    if (index < 0) updated += Ingredient(food, grams)
    else {
        val old = updated[index]
        updated[index] = old.copy(grams = BigDecimal.valueOf(old.grams).add(extra).toDouble())
    }
    return copy(yieldGrams = BigDecimal.valueOf(yieldGrams).add(extra).toDouble(), ingredients = updated)
}

internal fun readExistingDay(date: LocalDate, query: (String, Array<String>) -> Cursor): List<DayMeal> {
    val items = mutableListOf<DayMeal>()
    query("""SELECT p.category, p.snapshot, p.customized, c.snapshot, c.recorded_at, pin.category
        FROM meal_plan p LEFT JOIN meal_consumption c ON c.day=p.day AND c.category=p.category
        LEFT JOIN planner_pin pin ON pin.day=p.day AND pin.category=p.category
        WHERE p.day=? ORDER BY CASE p.category WHEN 'breakfast' THEN 0 WHEN 'lunch' THEN 1
        WHEN 'snack' THEN 2 WHEN 'dinner' THEN 3 ELSE 4 END""", arrayOf(date.toString())).use { cursor ->
        while (cursor.moveToNext()) {
            val snapshot = if (cursor.isNull(3)) null else JSONObject(cursor.getString(3))
            items += DayMeal(
                cursor.getString(0), Snapshot.readMeal(JSONObject(cursor.getString(1))),
                cursor.getInt(2) != 0, snapshot?.let(Snapshot::readMeal), cursor.getString(4),
                snapshot?.let(Snapshot::readTotals), pinned = !cursor.isNull(5),
                savedExtendedTotals = snapshot?.let(Snapshot::readExtendedTotals)
            )
        }
    }
    return items
}

class MealDiary(
    private val db: SQLiteDatabase,
    private val clock: Clock? = null,
    private val random: Random = Random.Default
) {
    private val planner = PlannerState(db)
    private val recipes = RecipeBook(db)

    fun today(): LocalDate = LocalDate.now(clock ?: Clock.systemDefaultZone())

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
            put("day", date.toString())
            put("category", meal.category)
            put("snapshot", Snapshot.meal(meal).toString())
            put("customized", if (customized) 1 else 0)
        }
        val count = db.update("meal_plan", values, "day=? AND category=?", arrayOf(date.toString(), meal.category))
        if (count == 0) db.insertOrThrow("meal_plan", null, values)
    }

    private fun ensureDate(date: LocalDate) {
        if (!planner.initialized(date)) {
            fillMissing(date, planner.preferences())
            planner.markInitialized(date)
        }
    }

    private fun fillMissing(date: LocalDate, preferences: PlannerPreferences): Int {
        val existing = existingDay(date).toMutableList()
        val missing = mainCategories.filterNot { category -> existing.any { it.category == category } }
        return missing.count { category ->
            val possibilities = options(category).filter { allowed(it, existing, false) }
            val meal = PlannerRules.candidate(possibilities, preferences, recent(date, category, preferences.settings), random)
            if (meal == null) false else {
                storePlan(date, meal, false)
                existing += DayMeal(category, meal, false, null, null)
                true
            }
        }
    }

    private fun recent(date: LocalDate, category: String, settings: PlannerSettings): List<Meal> {
        if (!(settings.avoidRecent || settings.preferVariety)) return emptyList()
        return db.rawQuery("""SELECT snapshot FROM meal_plan
            WHERE category=? AND day>=? AND day<? ORDER BY day DESC""",
            arrayOf(category, date.minusDays(7).toString(), date.toString())).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(Snapshot.readMeal(JSONObject(cursor.getString(0))))
            }
        }
    }

    /** Reads only persisted slots, including an empty list for a day never planned. */
    fun existingDay(date: LocalDate): List<DayMeal> = readExistingDay(date, db::rawQuery)

    fun day(date: LocalDate): List<DayMeal> = transaction { ensureDate(date); existingDay(date) }

    fun history(start: LocalDate, end: LocalDate): List<HistoryDay> = transaction {
        val count = ChronoUnit.DAYS.between(start, end) + 1
        require(count in 1..31) { "Selecione um período de até 31 dias." }
        List(count.toInt()) { offset ->
            val date = start.plusDays(offset.toLong())
            val meals = existingDay(date)
            HistoryDay(date, meals, meals.any { it.consumed != null } && planner.completed(date))
        }
    }

    fun generateWeek(date: LocalDate): Int = transaction {
        val start = weekStart(date)
        val preferences = planner.preferences()
        (0L..6L).sumOf { offset ->
            val day = start.plusDays(offset)
            fillMissing(day, preferences).also { planner.markInitialized(day) }
        }
    }


    fun isDayComplete(date: LocalDate): Boolean = transaction { planner.completed(date) }

    fun markDayComplete(date: LocalDate, complete: Boolean) = transaction {
        require(!complete || existingDay(date).any { it.consumed != null }) { "Registre pelo menos uma refeição." }
        planner.complete(date, complete)
    }

    fun setPinned(date: LocalDate, category: String, fixed: Boolean) = transaction {
        require(existingDay(date).any { it.category == category }) { "Escolha a refeição antes de fixá-la." }
        planner.pin(date, category, fixed)
    }

    fun preferences(): PlannerPreferences = transaction { planner.preferences() }
    fun savePlannerSettings(settings: PlannerSettings) = planner.saveSettings(settings)
    fun setAvailability(food: Food, status: Availability?) { planner.saveIngredient(food, status) }
    fun setRecipePreference(meal: Meal, status: RecipePreference?) { planner.saveRecipe(meal, status) }

    fun options(category: String): List<Meal> = Catalog.options(category) + recipes.options(category)

    private fun validate(meal: Meal, snapshots: List<DayMeal> = emptyList()) {
        val existing = snapshots.any { it.category == meal.category && (it.planned.id == meal.id || it.consumed?.id == meal.id) }
        require(meal.category in categoryNames &&
            (existing || Catalog.options(meal.category).any { it.id == meal.id } || recipes.contains(meal.id, meal.category))) {
            "Opção de refeição desconhecida."
        }
        require(meal.ingredients.isNotEmpty() && meal.yieldGrams.isFinite() && meal.yieldGrams > 0 &&
            meal.ingredients.all { it.grams.isFinite() && it.grams >= 0 } && meal.ingredients.any { it.grams > 0 }) {
            "Informe os pesos em gramas."
        }
    }

    private fun duplicateDrink(meal: Meal, other: Meal): Boolean =
        (meal.category == "drink" && meal.id == other.drinkId) || (other.category == "drink" && other.id == meal.drinkId)

    private fun allowed(meal: Meal, day: List<DayMeal>, consumed: Boolean): Boolean =
        day.filterNot { it.category == meal.category }.none {
            val other = if (consumed) it.consumed else it.planned
            other != null && duplicateDrink(meal, other)
        }

    fun choose(date: LocalDate, meal: Meal) = transaction {
        ensureDate(date)
        val day = existingDay(date)
        validate(meal, day)
        require(day.none { it.category == meal.category && it.pinned }) { "Desafixe a refeição antes de alterar o planejamento." }
        require(allowed(meal, day, false)) { "Esta bebida já faz parte do planejamento." }
        storePlan(date, meal, true)
    }

    fun copyPlan(source: LocalDate, target: LocalDate): Int = transaction {
        require(source != target) { "Escolha uma data de destino diferente." }
        val sourceRows = existingDay(source)
        require(sourceRows.isNotEmpty()) { "A data de origem ainda não tem refeições planejadas." }
        applyMealsToDay(
            target = target,
            sourceMeals = sourceRows.map { it.planned },
            preserveConsumed = false,
            clearUnmatchedDrink = true
        )
    }

    private fun applyMealsToDay(
        target: LocalDate,
        sourceMeals: List<Meal>,
        preserveConsumed: Boolean,
        clearUnmatchedDrink: Boolean
    ): Int {
        val targetRows = existingDay(target).associateBy { it.category }
        val proposed = targetRows.mapValues { it.value.planned }.toMutableMap()
        val replaced = sourceMeals.filter {
            val existing = targetRows[it.category]
            existing?.pinned != true && (!preserveConsumed || existing?.consumed == null)
        }.mapTo(linkedSetOf()) { meal ->
            proposed[meal.category] = meal
            meal.category
        }
        val drink = targetRows["drink"]
        if (clearUnmatchedDrink && drink != null && !drink.pinned && drink.consumed == null &&
            sourceMeals.none { it.category == "drink" }
        ) {
            proposed.remove("drink")
        }
        // Restore the previous value for any copied slot that conflicts with a kept beverage.
        // At least one changed slot is reverted per iteration, so at most five passes are possible.
        repeat(categoryNames.size) {
            val conflict = proposed.values.firstOrNull { a -> proposed.values.any { b -> a.category != b.category && duplicateDrink(a, b) } }
            if (conflict != null) {
                val other = proposed.values.first { it.category != conflict.category && duplicateDrink(conflict, it) }
                val revert = listOf(conflict.category, other.category).firstOrNull { it in replaced }
                    ?: error("Planejamento existente contém bebida duplicada.")
                replaced.remove(revert)
                val previous = targetRows[revert]?.planned
                if (previous == null) proposed.remove(revert) else proposed[revert] = previous
            }
        }
        if (drink != null && "drink" !in proposed) {
            db.delete("meal_plan", "day=? AND category='drink'", arrayOf(target.toString()))
        }
        replaced.forEach { category -> storePlan(target, proposed.getValue(category), true) }
        planner.markInitialized(target)
        return replaced.size
    }

    fun shuffle(date: LocalDate, category: String) = transaction {
        ensureDate(date)
        val day = existingDay(date)
        require(day.none { it.category == category && it.pinned }) { "Desafixe a refeição antes de sortear." }
        val current = day.firstOrNull { it.category == category }?.planned
        val options = options(category).filter { it.id != current?.id && allowed(it, day, false) }
        val preferences = planner.preferences()
        val selected = PlannerRules.candidate(options, preferences, recent(date, category, preferences.settings), random)
        requireNotNull(selected) {
            "Nenhuma outra opção atende aos filtros de ingredientes ou receitas. Ajuste as preferências ou escolha manualmente."
        }
        storePlan(date, selected, true)
    }

    fun record(date: LocalDate, meal: Meal): Unit = transaction {
        ensureDate(date)
        val day = existingDay(date)
        validate(meal, day)
        val current = day.firstOrNull { it.category == meal.category }
        require(current != null) { "Escolha uma opção para a categoria antes de registrá-la." }
        require(allowed(meal, day, true)) { "Esta bebida já consta no consumo registrado." }
        if (current.consumed != meal) planner.complete(date, false)
        val content = ContentValues().apply { put("snapshot", Snapshot.meal(meal).toString()) }
        if (db.update("meal_consumption", content, "day=? AND category=?", arrayOf(date.toString(), meal.category)) == 0) {
            content.put("day", date.toString())
            content.put("category", meal.category)
            content.put("recorded_at", ZonedDateTime.now(clock ?: Clock.systemDefaultZone()).toString())
            db.insertOrThrow("meal_consumption", null, content)
        }
    }

    private data class RecordedMeal(val snapshot: String, val recordedAt: String)

    private fun records(date: LocalDate): Map<String, RecordedMeal> =
        db.rawQuery("SELECT category,snapshot,recorded_at FROM meal_consumption WHERE day=?",
            arrayOf(date.toString())).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    put(cursor.getString(0), RecordedMeal(cursor.getString(1), cursor.getString(2)))
                }
            }
        }

    /** Short-lived action bound to this exact change. Never undo over a later edit to the day. */
    internal fun changeConsumption(date: LocalDate, category: String, meal: Meal?): () -> Unit = transaction {
        require(meal == null || meal.category == category)
        val previous = records(date)[category]
        val wasComplete = planner.completed(date)
        if (meal == null) unmark(date, category) else record(date, meal)
        val expected = records(date)
        val complete = planner.completed(date)
        val undo: () -> Unit = {
            transaction {
                require(records(date) == expected && planner.completed(date) == complete &&
                    existingDay(date).any { it.category == category }) {
                    "O diário mudou. Confira o registro antes de alterá-lo."
                }
                if (previous == null) {
                    unmark(date, category)
                } else {
                    db.execSQL("""INSERT OR REPLACE INTO meal_consumption(day,category,snapshot,recorded_at)
                        VALUES(?,?,?,?)""", arrayOf(date.toString(), category, previous.snapshot, previous.recordedAt))
                }
                planner.complete(date, wasComplete)
            }
        }
        undo
    }

    fun unmark(date: LocalDate, category: String) = transaction {
        if (db.delete("meal_consumption", "day=? AND category=?", arrayOf(date.toString(), category)) > 0) {
            planner.complete(date, false)
        }
    }

    fun addDrink(date: LocalDate, meal: Meal) {
        require(meal.category == "drink")
        choose(date, meal)
    }

    fun removeDrink(date: LocalDate) = transaction {
        val drink = existingDay(date).firstOrNull { it.category == "drink" }
        require(drink?.pinned != true) { "Desafixe a bebida antes de retirá-la." }
        require(drink?.consumed == null) { "Desmarque a bebida consumida antes de removê-la." }
        db.delete("meal_plan", "day=? AND category='drink'", arrayOf(date.toString()))
        Unit
    }

    fun foods(): List<Food> {
        val result = Catalog.foods.toMutableList()
        db.rawQuery("SELECT snapshot FROM food_label ORDER BY rowid", null).use { cursor ->
            while (cursor.moveToNext()) result += Snapshot.readFood(JSONObject(cursor.getString(0)))
        }
        return result
    }

    fun saveLabel(food: Food) {
        require(food.id.startsWith("label-") && food.name.isNotBlank() && food.referenceGrams.isFinite() &&
            food.referenceGrams > 0 && food.values.size == 5) { "Informe nome, porção e composição do alimento." }
        db.insertOrThrow("food_label", null, ContentValues().apply {
            put("id", food.id)
            put("snapshot", Snapshot.food(food).toString())
        })
    }

    /**
     * Adjusts a single ingredient's mass in place on a planned meal slot without duplicating
     * meals, drinks, or ingredient rows, and without auto-marking as consumed.
     */
    fun adjustIngredientMass(date: LocalDate, category: String, foodId: String, newGrams: Double): Meal = transaction {
        ensureDate(date)
        val day = existingDay(date)
        val current = day.firstOrNull { it.category == category }
        requireNotNull(current) { "Refeição não encontrada para ajuste." }
        require(!current.pinned) { "Desafixe a refeição antes de ajustar a porção." }
        val updated = current.planned.adjustIngredientMass(foodId, newGrams) { food, grams ->
            QuickPortionStore(db).recordUse(food, grams)
        }
        validate(updated, day)
        storePlan(date, updated, true)
        updated
    }

    /** Scales a planned meal slot proportionally to [newYieldGrams] without auto-consuming. */
    fun scalePlannedServing(date: LocalDate, category: String, newYieldGrams: Double): Meal = transaction {
        require(newYieldGrams.isFinite() && newYieldGrams > 0.0) { "Informe um rendimento positivo." }
        ensureDate(date)
        val day = existingDay(date)
        val current = day.firstOrNull { it.category == category }
        requireNotNull(current) { "Refeição não encontrada para ajuste." }
        require(!current.pinned) { "Desafixe a refeição antes de ajustar a porção." }
        val scaledIngredients = Nutrition.serving(current.planned, newYieldGrams)
        val updated = current.planned.copy(yieldGrams = newYieldGrams, ingredients = scaledIngredients)
        validate(updated, day)
        storePlan(date, updated, true)
        updated
    }

    /**
     * Copies a meal from [sourceDate] to [targetDate] for [category] as a planned entry.
     * Never auto-marks the target slot as consumed ("Fiz esta refeição" stays manual).
     */
    fun repeatMeal(sourceDate: LocalDate, targetDate: LocalDate, category: String): Meal = transaction {
        require(category in categoryNames) { "Categoria inválida." }
        val sourceRow = existingDay(sourceDate).firstOrNull { it.category == category }
        requireNotNull(sourceRow) { "Não há refeição registrada ou planejada na data de origem." }
        val meal = sourceRow.consumed ?: sourceRow.planned
        ensureDate(targetDate)
        val targetDay = existingDay(targetDate)
        val targetRow = targetDay.firstOrNull { it.category == category }
        require(targetRow?.pinned != true) { "Desafixe a refeição antes de repetir." }
        require(allowed(meal, targetDay, false)) { "Esta bebida já faz parte do planejamento." }
        validate(meal, targetDay + sourceRow)
        storePlan(targetDate, meal, true)
        meal
    }

    /** Combines portions only when the saved food snapshots match. */
    fun quickAddFoodToSlot(date: LocalDate, category: String, food: Food, grams: Double): Meal = transaction {
        require(grams.isFinite() && grams > 0.0) { "Informe um peso positivo em gramas." }
        ensureDate(date)
        val day = existingDay(date)
        val current = day.firstOrNull { it.category == category }
        requireNotNull(current) { "Escolha uma refeição antes de adicionar o alimento." }
        require(!current.pinned) { "Desafixe a refeição antes de alterar os ingredientes." }
        val updated = current.planned.withQuickPortion(food, grams)
        validate(updated, day)
        storePlan(date, updated, true)
        QuickPortionStore(db).recordUse(food, grams)
        updated
    }

    fun quickSearchFoods(query: String): List<Food> = QuickPortionStore.searchFoods(foods(), query)

    fun saveWeekAsTemplate(weekDate: LocalDate, name: String): WeekTemplate = transaction {
        val start = weekStart(weekDate)
        val days = (0..6).associateWith { offset ->
            existingDay(start.plusDays(offset.toLong())).map { it.planned }
        }.filterValues { it.isNotEmpty() }
        planner.saveTemplate(name, days)
    }

    fun weekTemplates(): List<WeekTemplate> = transaction { planner.templates() }

    fun applyWeekTemplate(templateId: String, targetWeekDate: LocalDate): Int = transaction {
        val template = planner.template(templateId) ?: throw IllegalArgumentException("Modelo semanal não encontrado.")
        val start = weekStart(targetWeekDate)
        (0..6).sumOf { offset ->
            val targetDay = start.plusDays(offset.toLong())
            val meals = template.days[offset].orEmpty()
            if (meals.isEmpty()) 0
            else applyMealsToDay(target = targetDay, sourceMeals = meals, preserveConsumed = true, clearUnmatchedDrink = false)
        }
    }

    fun deleteWeekTemplate(templateId: String): Boolean = transaction { planner.deleteTemplate(templateId) }
}

fun nutritionSummary(db: SQLiteDatabase, today: LocalDate): String {
    val rows = MealDiary(db).day(today)
    val count = rows.count { it.category != "drink" && it.consumed != null }
    val first = rows.firstOrNull { it.category != "drink" && it.consumed == null }
    val missing = mainCategories.count { category -> rows.none { it.category == category } }
    return when {
        first != null -> "$count de 4 refeições registradas · ${categoryNames[first.category]}: ${first.planned.name}"
        missing > 0 -> "$count de 4 refeições registradas · $missing sem sugestão para os filtros atuais."
        else -> "4 de 4 refeições registradas"
    }
}
