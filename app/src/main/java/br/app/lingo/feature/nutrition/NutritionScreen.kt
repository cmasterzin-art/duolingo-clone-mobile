package br.app.lingo.feature.nutrition

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoEmptyState
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoStepper
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.domain.nutrition.Amount
import br.app.lingo.domain.nutrition.ExtendedNutrient
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.HouseholdMeasures
import br.app.lingo.domain.nutrition.Ingredient
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.nutrition.Nutrition
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val pt: Locale = Locale.forLanguageTag("pt-BR")
internal val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d 'de' MMMM", pt)
private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
internal val nutrientNames = listOf("Energia", "Proteína", "Carboidratos totais", "Gorduras", "Fibras")

internal fun grams(n: Double): String =
    java.text.DecimalFormat("0.###", java.text.DecimalFormatSymbols(pt)).format(n)

private val decimalMass = Regex("(?:[0-9]+(?:[.][0-9]*)?|[.][0-9]+)")
internal fun number(s: String): Double? = s.trim().replace(',', '.')
    .takeIf(decimalMass::matches)
    ?.toDoubleOrNull()
    ?.takeIf { it.isFinite() && it >= 0 }

internal fun validMass(s: String): Double? = number(s)?.takeIf { it > 0 }

internal fun summaryLine(amounts: List<Amount>): String = amounts.mapIndexed { index, amount ->
    val names = listOf("kcal", "g prot.", "g carb.", "g gord.", "g fibra")
    "${Nutrition.format(amount, index)} ${names[index]}"
}.joinToString("  ·  ")

private enum class Action {
    DETAILS, EDIT, RECORD, CHANGE, ADD_DRINK, CATALOG, FOODS, RECIPES, WEEK, PREFERENCES, SHOPPING, HISTORY, COMPARE, MEASURES
}

private data class MeasureOption(
    val id: String,
    val label: String,
    val unitLabel: String,
    val gramsPerUnit: Double,
    val sourceLabel: String
)

private data class NumericEditRequest(
    val category: String,
    val ingredient: Ingredient,
    val measure: MeasureOption?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NutritionScreen(db: SQLiteDatabase, today: LocalDate) {
    val diary = remember(db) { MealDiary(db) }
    val shop = remember(db) { PlannerShopping(db, diary) }
    val quickPortions = remember(db) { QuickPortionStore(db) }
    val personalMeasures = remember(db) { PersonalMeasureStore(db) }

    var savedDate by rememberSaveable { mutableStateOf<String?>(null) }
    val date = savedDate?.let(LocalDate::parse) ?: today
    var revision by remember { mutableIntStateOf(0) }
    val rows = remember(diary, date, revision) { diary.day(date) }
    val foods = remember(diary, revision) { diary.foods() }
    val recipePreferences = remember(diary, revision) { diary.preferences().recipes }
    val allPersonalMeasures = remember(personalMeasures, revision) { personalMeasures.all() }

    var mode by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var category by rememberSaveable(date) { mutableStateOf("breakfast") }
    var selected by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var fromCatalog by rememberSaveable(date) { mutableStateOf(false) }
    var week by rememberSaveable(date) { mutableStateOf(weekStart(date).toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var clear by remember { mutableStateOf<String?>(null) }
    var quickAddCategory by remember { mutableStateOf<String?>(null) }
    var infoFood by remember { mutableStateOf<Food?>(null) }
    var numericEdit by remember { mutableStateOf<NumericEditRequest?>(null) }
    var compareSelection by remember { mutableStateOf<List<Food>>(emptyList()) }

    val item = rows.firstOrNull { it.category == category }
    val action = mode?.let(Action::valueOf)
    val context = LocalContext.current

    fun open(action: Action, target: String = category, id: String? = null, catalog: Boolean = false) {
        category = target
        selected = id
        fromCatalog = catalog
        mode = action.name
        error = null
    }

    fun showDay(selectedDate: LocalDate) {
        savedDate = selectedDate.takeUnless { it == today }?.toString()
        mode = null
        revision++
    }

    fun close() {
        mode = when {
            action == Action.DETAILS && fromCatalog -> Action.CATALOG.name
            action == Action.SHOPPING -> Action.WEEK.name
            else -> null
        }
        revision++
    }

    fun write(successMessage: String? = null, operation: () -> Unit): Boolean {
        return try {
            operation()
            revision++
            error = null
            if (!successMessage.isNullOrBlank()) {
                feedback = successMessage
            }
            true
        } catch (e: IllegalArgumentException) {
            error = e.message ?: "Confira os dados do cardápio."
            false
        }
    }

    BackHandler(enabled = action != null) { close() }

    if (error != null) {
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Confira o cardápio") },
            text = { Text(error.orEmpty()) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("Entendi") } }
        )
    }

    clear?.let { target ->
        AlertDialog(
            onDismissRequest = { clear = null },
            title = { Text("Desmarcar consumo?") },
            text = { Text("${categoryNames[target]} deixará de contar no consumo de ${date.format(dateFormat)}.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        write("Consumo desmarcado.") { diary.unmark(date, target) }
                        clear = null
                    }
                ) { Text("Desmarcar") }
            },
            dismissButton = { TextButton(onClick = { clear = null }) { Text("Voltar") } }
        )
    }

    infoFood?.let { food ->
        FoodInfoDialog(food = food, onBack = { infoFood = null })
    }

    numericEdit?.let { req ->
        NumericPortionDialog(
            request = req,
            onDismiss = { numericEdit = null },
            onApply = { newGrams ->
                write("Porção de ${req.ingredient.food.name} atualizada para ${grams(newGrams)} g.") {
                    diary.adjustIngredientMass(date, req.category, req.ingredient.food.id, newGrams)
                }
                numericEdit = null
            }
        )
    }

    quickAddCategory?.let { targetSlot ->
        QuickAddFoodDialog(
            slot = targetSlot,
            foods = foods,
            quickPortions = quickPortions,
            personalMeasures = personalMeasures,
            onDismiss = { quickAddCategory = null },
            onShowFoodInfo = { food -> infoFood = food },
            onAddFood = { food, gramsToAdd ->
                val ok = write("${food.name} (${grams(gramsToAdd)} g) adicionado a ${categoryNames[targetSlot]}.") {
                    diary.quickAddFoodToSlot(date, targetSlot, food, gramsToAdd)
                }
                if (ok) quickAddCategory = null
            }
        )
    }

    when (action) {
        Action.WEEK -> PlannerWeek(
            diary,
            LocalDate.parse(week),
            { week = it.toString() },
            ::close,
            ::showDay,
            { open(Action.SHOPPING) }
        )
        Action.SHOPPING -> ShoppingScreen(shop, LocalDate.parse(week), ::close)
        Action.PREFERENCES -> PlannerPreferenceScreen(diary, foods, ::close)
        Action.HISTORY -> HistoryScreen(diary, date, ::close, ::showDay)
        Action.FOODS -> FoodLibrary(db, foods, onBack = ::close, onChanged = { revision++ })
        Action.RECIPES -> RecipeLibrary(
            db,
            foods,
            onBack = ::close,
            onUse = { meal ->
                if (write("Receita selecionada para o planejamento.") { diary.choose(date, meal) }) mode = null
            }
        )
        Action.COMPARE -> FoodComparisonScreen(
            foods = foods,
            initialSelection = compareSelection,
            onBack = ::close
        )
        Action.MEASURES -> PersonalMeasuresScreen(
            foods = foods,
            measureStore = personalMeasures,
            onChanged = { revision++ },
            onBack = ::close
        )
        Action.CATALOG, Action.CHANGE, Action.ADD_DRINK -> VariantList(
            diary = diary,
            initialCategory = if (action == Action.ADD_DRINK) "drink" else category,
            allCategories = action == Action.CATALOG,
            title = when (action) {
                Action.CATALOG -> "Catálogo de refeições"
                Action.ADD_DRINK -> "Escolher bebida"
                else -> "Trocar refeição"
            },
            onBack = ::close,
            onSelect = { meal ->
                if (action == Action.CATALOG) open(Action.DETAILS, meal.category, meal.id, true)
                else if (write("Planejamento atualizado.") { diary.choose(date, meal) }) mode = null
            }
        )
        Action.DETAILS -> {
            val meal = selected?.let { id -> diary.options(category).find { it.id == id } } ?: item?.planned
            if (meal != null) {
                MealDetails(meal, ::close, choose = fromCatalog) {
                    if (fromCatalog) {
                        if (write("Refeição planejada.") { diary.choose(date, meal) }) mode = null
                    } else if (item?.pinned == true) {
                        error = "Desafixe a refeição no cardápio antes de editar."
                    } else {
                        open(Action.EDIT, meal.category)
                    }
                }
            } else {
                PageHeader("Ficha indisponível", ::close)
            }
        }
        Action.EDIT, Action.RECORD -> {
            val meal = selected?.let { id -> diary.options(category).find { it.id == id } }
                ?: (if (action == Action.RECORD) item?.consumed else null)
                ?: item?.planned
            if (meal != null) {
                MealEditor(
                    initial = meal,
                    foods = foods,
                    isRecord = action == Action.RECORD,
                    date = date,
                    onBack = ::close,
                    onSave = { edited ->
                        val msg = if (action == Action.RECORD) "Consumo registrado." else "Planejamento salvo."
                        if (write(msg) {
                                if (action == Action.RECORD) diary.record(date, edited)
                                else diary.choose(date, edited)
                            }
                        ) mode = null
                    },
                    options = diary.options(meal.category),
                    personalMeasures = personalMeasures
                )
            } else {
                PageHeader("Escolha uma refeição", ::close)
            }
        }
        null -> {
            val personalMeasuresByFood = remember(allPersonalMeasures) { allPersonalMeasures.groupBy { it.foodId } }
            val categories = remember(rows) {
                mainCategories + if (rows.any { it.category == "drink" }) listOf("drink") else emptyList()
            }
            val hasDrink = remember(rows) { rows.any { it.category == "drink" } }
            val hasConsumed = remember(rows) { rows.any { it.consumed != null } }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = LingoTokens.spacing.lg, vertical = LingoTokens.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(LingoTokens.spacing.md)
            ) {
                item(key = "header") {
                    NutritionDayHeader(
                        date = date,
                        isToday = savedDate == null,
                        onDate = { datePicker(context, date, ::showDay) },
                        onToday = { showDay(today) },
                        onWeek = { open(Action.WEEK) },
                        onHistory = { open(Action.HISTORY) },
                        tools = listOf(
                            NutritionShortcut("Catálogo", onClick = { open(Action.CATALOG) }),
                            NutritionShortcut("Biblioteca", onClick = { open(Action.FOODS) }),
                            NutritionShortcut("Minhas receitas", onClick = { open(Action.RECIPES) }),
                            NutritionShortcut("Comparar", enabled = foods.size >= 2, onClick = {
                                compareSelection = emptyList()
                                open(Action.COMPARE)
                            }),
                            NutritionShortcut("Medidas pessoais", onClick = { open(Action.MEASURES) }),
                            NutritionShortcut("Preferências", onClick = { open(Action.PREFERENCES) })
                        )
                    )
                }

                feedback?.let { msg ->
                    item(key = "feedback") {
                        LingoFeedbackBanner(
                            message = msg,
                            tone = LingoTone.Success,
                            actionLabel = "Fechar",
                            onAction = { feedback = null }
                        )
                    }
                }

                item(key = "totals") { DailyTotals(rows) }
                item(key = "checklist-heading") {
                    LingoSectionHeader(title = "Refeições do dia")
                }

                items(categories, key = { it }) { slot ->
                    val entry = rows.firstOrNull { it.category == slot }
                    if (entry == null) {
                        MissingMeal(
                            category = slot,
                            onChoose = { open(Action.CHANGE, slot) },
                            onShuffle = { write("Sugestão sorteada.") { diary.shuffle(date, slot) } },
                            onRepeatYesterday = {
                                write("${categoryNames[slot]} repetido de ontem (planejado).") {
                                    diary.repeatMeal(date.minusDays(1), date, slot)
                                }
                            }
                        )
                    } else {
                        DayEntry(
                            row = entry,
                            personalMeasuresByFood = personalMeasuresByFood,
                            onDetails = { open(Action.DETAILS, slot) },
                            onEdit = { open(Action.EDIT, slot) },
                            onChoose = { open(Action.CHANGE, slot) },
                            onShuffle = { write("Nova sugestão sorteada.") { diary.shuffle(date, slot) } },
                            onRecord = { open(Action.RECORD, slot) },
                            onClear = { clear = slot },
                            onRemoveDrink = { write("Bebida removida do planejamento.") { diary.removeDrink(date) } },
                            onPin = {
                                write(if (entry.pinned) "Refeição desafixada." else "Refeição fixada.") {
                                    diary.setPinned(date, slot, !entry.pinned)
                                }
                            },
                            onFavorite = {
                                val existing = recipePreferences[entry.planned.id]
                                val change = if (existing == RecipePreference.FAVORITE) null else RecipePreference.FAVORITE
                                write { diary.setRecipePreference(entry.planned, change) }
                            },
                            favorite = recipePreferences[entry.planned.id] == RecipePreference.FAVORITE,
                            onAdjustIngredientMass = { foodId, newGrams ->
                                write { diary.adjustIngredientMass(date, slot, foodId, newGrams) }
                            },
                            onRequestNumericEdit = { ing, measure ->
                                numericEdit = NumericEditRequest(slot, ing, measure)
                            },
                            onRepeatYesterday = {
                                write("${categoryNames[slot]} repetido de ontem (planejado — marque manualmente quando consumir).") {
                                    diary.repeatMeal(date.minusDays(1), date, slot)
                                }
                            },
                            onQuickAddFood = { quickAddCategory = slot },
                            onCompare = {
                                compareSelection = entry.planned.ingredients
                                    .map { it.food }
                                    .distinctBy { it.id }
                                    .take(3)
                                open(Action.COMPARE)
                            },
                            onInspectFood = { food -> infoFood = food }
                        )
                    }
                }

                if (!hasDrink) {
                    item(key = "quick-drink") {
                        QuickDrinkBar(
                            drinks = remember(diary) { diary.options("drink") },
                            onQuickPick = { drink ->
                                write("${drink.name} adicionada ao planejamento.") {
                                    diary.addDrink(date, drink)
                                }
                            },
                            onBrowseAll = { open(Action.ADD_DRINK, "drink") }
                        )
                    }
                }

                if (hasConsumed) {
                    item(key = "day-complete") {
                        val complete = remember(date, revision) { diary.isDayComplete(date) }
                        NutritionChecklist(
                            label = "Todos os consumos do dia foram registrados.",
                            checked = complete,
                            onCheckedChange = { checked ->
                                write(if (checked) "Dia marcado como completo." else "Dia desmarcado como completo.") {
                                    diary.markDayComplete(date, checked)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

private data class NutritionShortcut(
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NutritionDayHeader(
    date: LocalDate,
    isToday: Boolean,
    onDate: () -> Unit,
    onToday: () -> Unit,
    onWeek: () -> Unit,
    onHistory: () -> Unit,
    tools: List<NutritionShortcut>
) {
    var showTools by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Cardápio",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge
                )
            }
            NutritionMark(NutritionSymbol.PLATE, size = 54.dp)
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = onDate,
                modifier = Modifier
                    .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                    .semantics { onClick(label = "Selecionar data", action = null) }
            ) {
                NutritionMark(NutritionSymbol.CALENDAR, size = 28.dp)
                Spacer(Modifier.size(8.dp))
                Text(date.format(dateFormat).replaceFirstChar { it.uppercase(pt) })
            }
            if (!isToday) TextButton(onClick = onToday) { Text("Hoje") }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onWeek,
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) { Text("Semana") }
            OutlinedButton(
                onClick = onHistory,
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) { Text("Histórico") }
            Box {
                TextButton(
                    onClick = { showTools = true },
                    modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                ) {
                    Text("Mais")
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = showTools, onDismissRequest = { showTools = false }) {
                    tools.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.label) },
                            enabled = item.enabled,
                            onClick = {
                                showTools = false
                                item.onClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MissingMeal(
    category: String,
    onChoose: () -> Unit,
    onShuffle: () -> Unit,
    onRepeatYesterday: () -> Unit
) {
    LingoCard(containerColor = LingoTokens.colors.surfaceMuted) {
        LingoSectionHeader(
            title = categoryNames.getValue(category),
            subtitle = "Nenhuma sugestão disponível com as preferências atuais.",
            trailing = { NutritionMark(mealSymbol(category)) }
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onChoose,
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) { Text("Escolher manualmente") }
            TextButton(
                onClick = onShuffle,
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) { Text("Tentar sorteio") }
            TextButton(
                onClick = onRepeatYesterday,
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) { Text("Repetir de ontem") }
        }
    }
}

private data class FormattedMetric(
    val primaryText: String,
    val badges: List<Pair<String, LingoTone>>
)

private fun splitAmountFormatting(amount: Amount?, scale: Int, unit: String?): FormattedMetric {
    if (amount == null) return FormattedMetric("—", emptyList())
    val badges = buildList {
        if (amount.estimated) add("Estimado" to LingoTone.Info)
        if (amount.partial) add("Parcial" to LingoTone.Warning)
        if (amount.trace) add("Traços" to LingoTone.Neutral)
        if (amount.notApplicable) add("Itens n/a" to LingoTone.Neutral)
    }
    val known = amount.known
    val primary = if (known == null) {
        when {
            amount.trace -> "traços"
            amount.notApplicable && !amount.partial -> "n/a"
            else -> "indisponível"
        }
    } else {
        val numeric = BigDecimal.valueOf(known)
            .setScale(scale, RoundingMode.HALF_UP)
            .toPlainString()
            .replace('.', ',')
        val prefix = if (amount.estimated) "≈ " else ""
        val suffix = if (unit != null) " $unit" else ""
        "$prefix$numeric$suffix"
    }
    return FormattedMetric(primary, badges)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyTotals(rows: List<DayMeal>) {
    val planned = remember(rows) {
        if (rows.isNotEmpty()) Nutrition.totals(rows.flatMap { it.planned.ingredients }) else null
    }
    val consumed = remember(rows) {
        if (rows.any { it.consumed != null }) consumedTotals(rows) else null
    }
    val mealCount = remember(rows) { rows.count { it.category in mainCategories && it.consumed != null } }
    val totalMeals = mainCategories.size
    var showNutrients by rememberSaveable { mutableStateOf(false) }
    var showExtended by rememberSaveable { mutableStateOf(false) }
    val colors = LingoTokens.colors

    LingoCard(
        containerColor = colors.successContainer,
        contentColor = colors.onSuccessContainer,
        shape = RoundedCornerShape(LingoTokens.radius.lg)
    ) {
        Text("Resumo do dia", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text("$mealCount de $totalMeals refeições registradas", style = MaterialTheme.typography.bodyMedium)
        LingoProgress(
            progress = mealCount.toFloat() / totalMeals,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Refeições principais registradas" },
            color = colors.success,
            trackColor = colors.onSuccessContainer.copy(alpha = 0.25f)
        )
        NutrientComparisonBlock(
            title = "Energia do dia",
            planned = remember(planned) { splitAmountFormatting(planned?.firstOrNull(), 0, "kcal") },
            consumed = remember(consumed) { splitAmountFormatting(consumed?.firstOrNull(), 0, "kcal") }
        )
        NutritionDisclosure(
            label = if (showNutrients) "Ocultar nutrientes" else "Ver nutrientes",
            expanded = showNutrients,
            onClick = { showNutrients = !showNutrients }
        )
        AnimatedVisibility(visible = showNutrients) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                nutrientNames.drop(1).forEachIndexed { index, name ->
                    NutrientComparisonBlock(
                        title = name,
                        planned = remember(planned) { splitAmountFormatting(planned?.getOrNull(index + 1), 1, "g") },
                        consumed = remember(consumed) { splitAmountFormatting(consumed?.getOrNull(index + 1), 1, "g") }
                    )
                }
                NutritionDisclosure(
                    label = if (showExtended) "Ocultar nutrientes estendidos" else "Nutrientes estendidos (10)",
                    expanded = showExtended,
                    onClick = { showExtended = !showExtended }
                )
                if (showExtended) {
                    val plannedExtended = remember(rows) {
                        if (rows.isNotEmpty()) Nutrition.extendedTotals(rows.flatMap { it.planned.ingredients }) else null
                    }
                    val consumedExtended = remember(rows, consumed) {
                        if (consumed != null) consumedExtendedTotals(rows) else null
                    }
                    ExtendedNutrient.entries.forEach { nutrient ->
                        NutrientComparisonBlock(
                            title = nutrient.labelPt,
                            planned = splitAmountFormatting(plannedExtended?.get(nutrient), nutrient.scale, nutrient.unit),
                            consumed = splitAmountFormatting(consumedExtended?.get(nutrient), nutrient.scale, nutrient.unit)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NutritionDisclosure(label: String, expanded: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            .semantics { stateDescription = if (expanded) "Expandido" else "Recolhido" },
        colors = ButtonDefaults.textButtonColors(contentColor = LingoTokens.colors.success)
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NutrientComparisonBlock(
    title: String,
    planned: FormattedMetric,
    consumed: FormattedMetric
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricCell(
                caption = "Planejado",
                metric = planned,
                modifier = Modifier.weight(1f)
            )
            MetricCell(
                caption = "Consumido",
                metric = consumed,
                isConsumed = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricCell(
    caption: String,
    metric: FormattedMetric,
    modifier: Modifier = Modifier,
    isConsumed: Boolean = false
) {
    val colors = LingoTokens.colors
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        color = if (isConsumed) {
            lerp(scheme.surfaceContainerLowest, colors.successContainer, 0.36f)
        } else {
            lerp(scheme.surfaceContainerLowest, scheme.secondaryContainer, 0.28f)
        },
        shape = RoundedCornerShape(LingoTokens.radius.sm),
        border = BorderStroke(1.dp, if (isConsumed) colors.success.copy(alpha = 0.38f) else colors.notebookBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelMedium,
                color = if (isConsumed) colors.success else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = metric.primaryText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (metric.badges.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    metric.badges.forEach { (label, tone) ->
                        LingoBadge(text = label, tone = tone)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayEntry(
    row: DayMeal,
    personalMeasuresByFood: Map<String, List<PersonalMeasure>>,
    onDetails: () -> Unit,
    onEdit: () -> Unit,
    onChoose: () -> Unit,
    onShuffle: () -> Unit,
    onRecord: () -> Unit,
    onClear: () -> Unit,
    onRemoveDrink: () -> Unit,
    onPin: () -> Unit,
    onFavorite: () -> Unit,
    favorite: Boolean,
    onAdjustIngredientMass: (foodId: String, newGrams: Double) -> Unit,
    onRequestNumericEdit: (Ingredient, MeasureOption?) -> Unit,
    onRepeatYesterday: () -> Unit,
    onQuickAddFood: () -> Unit,
    onCompare: () -> Unit,
    onInspectFood: (Food) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    var portionsExpanded by rememberSaveable(row.category) { mutableStateOf(false) }
    val selectedMeasures = remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val planStateLabel = when {
        row.pinned -> "Fixada"
        row.customized -> "Planejada"
        else -> "Sugerida"
    }
    val planStateTone = when {
        row.pinned -> LingoTone.Info
        row.customized -> LingoTone.Accent
        else -> LingoTone.Neutral
    }

    LingoCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(LingoTokens.radius.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NutritionMark(mealSymbol(row.category))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = categoryNames.getValue(row.category),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.labelLarge,
                    color = LingoTokens.colors.success
                )
                Text(
                    text = row.planned.name,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LingoBadge(text = planStateLabel, tone = planStateTone)
            if (row.consumed != null) {
                LingoBadge(text = "Consumida", tone = LingoTone.Success, icon = Icons.Default.CheckCircle)
            }
        }

        val ingredientsSummary = remember(row.planned.ingredients) {
            row.planned.ingredients.filter { it.grams > 0 }.joinToString(" · ") {
                "${it.food.name} ${grams(it.grams)} g"
            }
        }
        Text(
            text = ingredientsSummary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val mealTotals = remember(row.planned) { Nutrition.totals(row.planned.ingredients) }
        val mealSummaryLine = remember(mealTotals) { summaryLine(mealTotals) }
        Text(
            text = mealSummaryLine,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (row.consumed == null) {
            NutritionAction(
                label = "Fiz esta refeição",
                onClick = onRecord,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            val time = remember(row.recordedAt) {
                row.recordedAt?.let { ZonedDateTime.parse(it).format(timeFormat) }
            }
            val consumedSummary = remember(row.savedTotals) { summaryLine(row.savedTotals.orEmpty()) }
            Surface(
                color = LingoTokens.colors.successContainer,
                contentColor = LingoTokens.colors.onSuccessContainer,
                shape = RoundedCornerShape(LingoTokens.radius.sm)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (time == null) "Consumido · ${row.consumed.name}"
                            else "Consumido às $time · ${row.consumed.name}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = consumedSummary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRecord,
                            modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                        ) { Text("Ver ou corrigir") }
                        TextButton(
                            onClick = onClear,
                            modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                        ) { Text("Desmarcar") }
                    }
                }
            }
        }

        HorizontalDivider()

        if (!row.pinned) {
            NutritionDisclosure(
                label = if (portionsExpanded) "Ocultar ajuste rápido de porções" else "Ajustar porções rapidamente",
                expanded = portionsExpanded,
                onClick = { portionsExpanded = !portionsExpanded }
            )

            if (portionsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.planned.ingredients.forEach { ing ->
                        val foodMeasures = remember(ing.food.id, personalMeasuresByFood) {
                            buildMeasureOptions(ing.food.id, personalMeasuresByFood[ing.food.id].orEmpty())
                        }
                        val activeMeasureId = selectedMeasures.value[ing.food.id]
                        val activeMeasure = foodMeasures.firstOrNull { it.id == activeMeasureId }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(LingoTokens.radius.sm),
                            border = BorderStroke(1.dp, LingoTokens.colors.notebookBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ing.food.name,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = if (activeMeasure == null) {
                                                "${grams(ing.grams)} g"
                                            } else {
                                                val unitsCount = ing.grams / activeMeasure.gramsPerUnit
                                                "${grams(unitsCount)} × ${activeMeasure.unitLabel} (${grams(ing.grams)} g)"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onInspectFood(ing.food) },
                                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = "Ver tabela nutricional de ${ing.food.name}"
                                        )
                                    }
                                }

                                if (foodMeasures.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = activeMeasure == null,
                                            onClick = {
                                                selectedMeasures.value = selectedMeasures.value - ing.food.id
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                            label = { Text("Gramas (g)") }
                                        )
                                        foodMeasures.forEach { option ->
                                            FilterChip(
                                                selected = activeMeasure?.id == option.id,
                                                onClick = {
                                                    selectedMeasures.value =
                                                        selectedMeasures.value + (ing.food.id to option.id)
                                                },
                                                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                                label = { Text("${option.label} (${grams(option.gramsPerUnit)} g)") }
                                            )
                                        }
                                    }
                                    if (activeMeasure != null) {
                                        Text(
                                            text = activeMeasure.sourceLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Sem medida caseira oficial verificada — ajuste em gramas ou cadastre em Medidas pessoais.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                val stepGrams = activeMeasure?.gramsPerUnit ?: 10.0
                                val decLabel = if (activeMeasure == null) "−10 g" else "−1"
                                val incLabel = if (activeMeasure == null) "+10 g" else "+1"
                                val valueDisplay = if (activeMeasure == null) {
                                    "${grams(ing.grams)} g"
                                } else {
                                    "${grams(ing.grams / activeMeasure.gramsPerUnit)} un."
                                }

                                LingoStepper(
                                    valueText = valueDisplay,
                                    onDecrement = {
                                        val next = QuickPortionStore.adjustMass(ing.grams, -stepGrams, minGrams = 1.0)
                                        onAdjustIngredientMass(ing.food.id, next)
                                    },
                                    onIncrement = {
                                        val next = QuickPortionStore.adjustMass(ing.grams, stepGrams, minGrams = 1.0)
                                        onAdjustIngredientMass(ing.food.id, next)
                                    },
                                    decrementDescription = "Diminuir ${ing.food.name}",
                                    incrementDescription = "Aumentar ${ing.food.name}",
                                    decrementLabel = decLabel,
                                    incrementLabel = incLabel,
                                    onValueClick = { onRequestNumericEdit(ing, activeMeasure) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!row.pinned) {
                OutlinedButton(
                    onClick = onQuickAddFood,
                    modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Adicionar alimento")
                }
                OutlinedButton(
                    onClick = onRepeatYesterday,
                    modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Repetir de ontem")
                }
            }
            TextButton(
                onClick = onCompare,
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) { Text("Comparar") }
            TextButton(
                onClick = onDetails,
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) { Text("Ficha") }
            Box {
                IconButton(
                    onClick = { menu = true },
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Mais opções para ${categoryNames[row.category]}"
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    fun done(fn: () -> Unit) {
                        menu = false
                        fn()
                    }
                    DropdownMenuItem(
                        text = { Text("Editar porções e ingredientes") },
                        enabled = !row.pinned,
                        onClick = { done(onEdit) }
                    )
                    DropdownMenuItem(
                        text = { Text("Trocar refeição") },
                        enabled = !row.pinned,
                        onClick = { done(onChoose) }
                    )
                    DropdownMenuItem(
                        text = { Text("Sortear outra") },
                        enabled = !row.pinned,
                        onClick = { done(onShuffle) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (row.pinned) "Desafixar" else "Fixar refeição") },
                        onClick = { done(onPin) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (favorite) "Remover dos favoritos" else "Favoritar receita") },
                        onClick = { done(onFavorite) }
                    )
                    if (row.category == "drink") {
                        DropdownMenuItem(
                            text = { Text("Retirar bebida") },
                            enabled = !row.pinned,
                            onClick = { done(onRemoveDrink) }
                        )
                    }
                }
            }
        }
    }
}

private fun buildMeasureOptions(foodId: String, personal: List<PersonalMeasure>): List<MeasureOption> {
    val official = HouseholdMeasures.forFood(foodId).mapIndexed { index, m ->
        MeasureOption(
            id = "ibge-$index-${m.unitLabel}",
            label = m.utensil,
            unitLabel = m.unitLabel,
            gramsPerUnit = m.gramsPerUnit,
            sourceLabel = "${m.preparation} · ${m.sourceCitation}"
        )
    }
    val userCalibrated = personal.map { m ->
        MeasureOption(
            id = "pm-${m.id}",
            label = m.label,
            unitLabel = m.unit,
            gramsPerUnit = m.gramsPerUnit,
            sourceLabel = if (m.note.isNotBlank()) "Medida pessoal: ${m.note}" else "Medida pessoal calibrada"
        )
    }
    return userCalibrated + official
}

@Composable
private fun NumericPortionDialog(
    request: NumericEditRequest,
    onDismiss: () -> Unit,
    onApply: (Double) -> Unit
) {
    val measure = request.measure
    val initialText = remember(request) {
        val value = if (measure == null) request.ingredient.grams else request.ingredient.grams / measure.gramsPerUnit
        BigDecimal.valueOf(value).setScale(if (measure == null) 1 else 2, RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString().replace('.', ',')
    }
    var text by remember(request) { mutableStateOf(initialText) }
    val parsed = validMass(text)
    val computedGrams = parsed?.let { v ->
        if (measure == null) v else v * measure.gramsPerUnit
    }?.takeIf { it.isFinite() && it > 0.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajustar ${request.ingredient.food.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(16) },
                    label = {
                        Text(
                            if (measure == null) "Massa (g)"
                            else "Quantidade (${measure.unitLabel})"
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                if (measure != null && computedGrams != null) {
                    Text(
                        text = "Equivale a ${grams(computedGrams)} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = computedGrams != null,
                onClick = { computedGrams?.let(onApply) }
            ) { Text("Aplicar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddFoodDialog(
    slot: String,
    foods: List<Food>,
    quickPortions: QuickPortionStore,
    personalMeasures: PersonalMeasureStore,
    onDismiss: () -> Unit,
    onShowFoodInfo: (Food) -> Unit,
    onAddFood: (Food, Double) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var portionRevision by remember { mutableIntStateOf(0) }
    val foodsById = remember(foods) { foods.associateBy { it.id } }
    val favorites = remember(quickPortions, portionRevision) { quickPortions.favorites() }
    val recent = remember(quickPortions, portionRevision) { quickPortions.recent(8) }
    val matches = remember(foods, query) { QuickPortionStore.searchFoods(foods, query) }

    var selectedFood by remember { mutableStateOf<Food?>(null) }
    var gramsInput by remember { mutableStateOf("100") }
    var selectedMeasure by remember { mutableStateOf<MeasureOption?>(null) }

    val availableMeasures = remember(selectedFood?.id) {
        selectedFood?.let { f ->
            buildMeasureOptions(f.id, personalMeasures.forFood(f.id))
        }.orEmpty()
    }

    val numericInput = validMass(gramsInput)
    val finalGrams = numericInput?.let { v ->
        selectedMeasure?.let { v * it.gramsPerUnit } ?: v
    }?.takeIf { it.isFinite() && it > 0.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar em ${categoryNames[slot]}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar alimento (nome, código, sinônimo)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedFood == null) {
                    if (query.isBlank() && (favorites.isNotEmpty() || recent.isNotEmpty())) {
                        if (favorites.isNotEmpty()) {
                            Text("Porções favoritas", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                favorites.take(6).forEach { qp ->
                                    val f = foodsById[qp.foodId]
                                    if (f != null) {
                                        FilterChip(
                                            selected = false,
                                            onClick = { onAddFood(f, qp.grams) },
                                            modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                            label = { Text("${f.name} · ${qp.label}") }
                                        )
                                    }
                                }
                            }
                        }
                        if (recent.isNotEmpty()) {
                            Text("Recentes", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                recent.take(6).forEach { qp ->
                                    val f = foodsById[qp.foodId]
                                    if (f != null) {
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                selectedFood = f
                                                selectedMeasure = null
                                                gramsInput = grams(qp.grams)
                                            },
                                            modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                            label = { Text("${f.name} · ${qp.label}") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(matches.take(40), key = { it.id }) { food ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        selectedFood = food
                                        selectedMeasure = null
                                        gramsInput = grams(food.referenceGrams)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                                ) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(food.name, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "${food.category} · ${food.preparation}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onShowFoodInfo(food) },
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = "Ver detalhes de ${food.name}"
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                        if (matches.isEmpty()) {
                            item { Text("Nenhum alimento encontrado.", style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                } else {
                    val chosen = selectedFood!!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(chosen.name, style = MaterialTheme.typography.titleMedium)
                            Text(chosen.preparation, style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { selectedFood = null }) { Text("Trocar") }
                    }

                    if (availableMeasures.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedMeasure == null,
                                onClick = {
                                    selectedMeasure = null
                                    gramsInput = grams(chosen.referenceGrams)
                                },
                                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                label = { Text("Gramas (g)") }
                            )
                            availableMeasures.forEach { m ->
                                FilterChip(
                                    selected = selectedMeasure?.id == m.id,
                                    onClick = {
                                        selectedMeasure = m
                                        gramsInput = "1"
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                                    label = { Text("${m.label} (${grams(m.gramsPerUnit)} g)") }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = gramsInput,
                        onValueChange = { gramsInput = it.take(12) },
                        label = {
                            Text(
                                selectedMeasure?.let { "Quantidade (${it.unitLabel})" } ?: "Porção (g)"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (finalGrams != null) {
                        val preview = remember(chosen, finalGrams) {
                            Nutrition.totals(listOf(Ingredient(chosen, finalGrams)))
                        }
                        Text(
                            text = "${grams(finalGrams)} g · ${summaryLine(preview)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    TextButton(
                        enabled = finalGrams != null,
                        onClick = {
                            finalGrams?.let { g ->
                                val saved = quickPortions.recordUse(
                                    food = chosen,
                                    grams = g,
                                    label = selectedMeasure?.let { "${gramsInput.trim()} ${it.unitLabel}" }
                                        ?: QuickPortionStore.defaultLabel(g),
                                    favorite = true
                                )
                                quickPortions.setFavorite(saved.id, true)
                                portionRevision++
                            }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Salvar porção favorita")
                    }
                }
            }
        },
        confirmButton = {
            if (selectedFood != null) {
                TextButton(
                    enabled = finalGrams != null,
                    onClick = {
                        val f = selectedFood
                        val g = finalGrams
                        if (f != null && g != null) onAddFood(f, g)
                    }
                ) { Text("Adicionar") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickDrinkBar(
    drinks: List<Meal>,
    onQuickPick: (Meal) -> Unit,
    onBrowseAll: () -> Unit
) {
    LingoCard {
        LingoSectionHeader(
            title = "Bebida avulsa",
            subtitle = "Adicione rapidamente uma bebida planejada ao dia ou escolha no catálogo."
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            drinks.take(4).forEach { drink ->
                FilterChip(
                    selected = false,
                    onClick = { onQuickPick(drink) },
                    modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                    label = { Text("+ ${drink.name}") }
                )
            }
        }
        OutlinedButton(
            onClick = onBrowseAll,
            modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
        ) {
            Text("Adicionar bebida avulsa")
        }
    }
}

@Composable
private fun PersonalMeasuresScreen(
    foods: List<Food>,
    measureStore: PersonalMeasureStore,
    onChanged: () -> Unit,
    onBack: () -> Unit
) {
    var revision by remember { mutableIntStateOf(0) }
    val measures = remember(measureStore, revision) { measureStore.all() }
    val foodsById = remember(foods) { foods.associateBy { it.id } }
    var adding by remember { mutableStateOf(false) }

    if (adding) {
        NewPersonalMeasureDialog(
            foods = foods,
            onDismiss = { adding = false },
            onSave = { foodId, label, unit, gramsPerUnit, note ->
                measureStore.save(foodId, label, unit, gramsPerUnit, note)
                revision++
                onChanged()
                adding = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(LingoTokens.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader("Medidas pessoais", onBack)
            Text(
                text = "Calibre utensílios reais da sua cozinha por alimento. Esta lista começa vazia por padrão e não altera as medidas oficiais IBGE.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(8.dp))
            Button(
                onClick = { adding = true },
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Nova medida pessoal")
            }
        }

        if (measures.isEmpty()) {
            item {
                LingoEmptyState(
                    title = "Nenhuma medida pessoal salva",
                    message = "Quando pesar um utensílio seu (como sua concha ou xícara para um alimento específico), cadastre aqui para reutilizar nas porções."
                )
            }
        } else {
            items(measures, key = { it.id }) { m ->
                LingoCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = foodsById[m.foodId]?.name ?: m.foodId,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${m.label} (${m.unit}) · ${grams(m.gramsPerUnit)} g",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (m.note.isNotBlank()) {
                                Text(
                                    text = m.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                measureStore.delete(m.id)
                                revision++
                                onChanged()
                            },
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Excluir medida ${m.label}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewPersonalMeasureDialog(
    foods: List<Food>,
    onDismiss: () -> Unit,
    onSave: (foodId: String, label: String, unit: String, gramsPerUnit: Double, note: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var chosenFood by remember { mutableStateOf<Food?>(null) }
    var label by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var gramsText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val filtered = remember(foods, query) { QuickPortionStore.searchFoods(foods, query) }
    val gramsValue = validMass(gramsText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova medida pessoal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (chosenFood == null) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Escolher alimento") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                        items(filtered.take(30), key = { it.id }) { food ->
                            TextButton(
                                onClick = { chosenFood = food },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                            ) {
                                Text(
                                    text = "${food.name} · ${food.preparation}",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(chosenFood!!.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { chosenFood = null }) { Text("Trocar") }
                    }
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it.take(80) },
                        label = { Text("Nome (ex.: Minha concha)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it.take(40) },
                        label = { Text("Unidade (ex.: concha)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gramsText,
                        onValueChange = { gramsText = it.take(12) },
                        label = { Text("Gramas por 1 unidade") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(120) },
                        label = { Text("Observação opcional") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = chosenFood != null && label.isNotBlank() && unit.isNotBlank() && gramsValue != null,
                onClick = {
                    val f = chosenFood
                    val g = gramsValue
                    if (f != null && g != null) {
                        onSave(f.id, label.trim(), unit.trim(), g, note.trim())
                    }
                }
            ) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
internal fun PageHeader(title: String, onBack: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(
            onClick = onBack,
            modifier = Modifier
                .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                .semantics { contentDescription = "Voltar" }
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.size(6.dp))
            Text("Voltar")
        }
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun VariantList(
    diary: MealDiary,
    initialCategory: String,
    allCategories: Boolean,
    title: String,
    onBack: () -> Unit,
    onSelect: (Meal) -> Unit
) {
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var categories by remember { mutableStateOf(false) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    val preferences = remember(diary) { diary.preferences().recipes }
    val options = remember(diary, category, favoritesOnly) {
        diary.options(category).filter { !favoritesOnly || preferences[it.id] == RecipePreference.FAVORITE }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            PageHeader(title, onBack)
            if (allCategories) {
                Box {
                    OutlinedButton(
                        onClick = { categories = true },
                        modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                    ) { Text(categoryNames.getValue(category)) }
                    DropdownMenu(categories, { categories = false }) {
                        categoryNames.forEach { (id, name) ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    category = id
                                    categories = false
                                }
                            )
                        }
                    }
                }
            } else {
                Text(categoryNames.getValue(category), style = MaterialTheme.typography.titleMedium)
            }
            FilterChip(
                selected = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly },
                modifier = Modifier.defaultMinSize(minHeight = LingoTokens.minTouchTarget),
                label = { Text("Favoritos") }
            )
            if (options.isEmpty()) Text("Nenhuma opção nesta lista.")
        }
        items(options, key = { it.id }) { meal ->
            LingoCard(onClick = { onSelect(meal) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = meal.name,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (preferences[meal.id] == RecipePreference.FAVORITE) {
                        LingoBadge(
                            text = "Favorita",
                            tone = LingoTone.Accent,
                            icon = Icons.Default.Star
                        )
                    }
                }
                Text(
                    text = meal.ingredients.filter { it.grams > 0 }.joinToString(", ") { it.food.name },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
