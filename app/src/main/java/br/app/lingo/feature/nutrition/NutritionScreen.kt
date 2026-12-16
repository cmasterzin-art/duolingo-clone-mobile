package br.app.lingo.feature.nutrition

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoTokens
import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.widget.LingoWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private enum class NutritionSection(val label: String) {
    TODAY("Hoje"), PLAN("Planejamento"), HISTORY("Histórico"), LIBRARY("Biblioteca")
}

private enum class NutritionRoute {
    SUMMARY, PLAN_DETAILS, CATALOG_DETAILS, PORTIONS, ADJUST_RECORD, CORRECT_RECORD, VIEW_RECORD,
    CHANGE, ADD_DRINK, SHOPPING, PREFERENCES, FOODS, RECIPES, COMPARE, MEASURES
}

@Composable
internal fun <T> nutritionQuery(vararg keys: Any?, revision: Int = 0, query: () -> T): T? = key(keys.toList()) {
    var result by remember { mutableStateOf<T?>(null) }
    LaunchedEffect(revision) { result = withContext(Dispatchers.IO) { query() } }
    result
}

@Composable
fun NutritionScreen(db: SQLiteDatabase, today: LocalDate) {
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        NutritionContent(db, today) { message, undo ->
            scope.launch {
                messages.currentSnackbarData?.dismiss()
                val result = messages.showSnackbar(
                    message, actionLabel = if (undo != null) "Desfazer" else null,
                    withDismissAction = true,
                    duration = if (undo == null) SnackbarDuration.Short else SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) undo?.invoke()
            }
        }
        SnackbarHost(messages, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun NutritionContent(db: SQLiteDatabase, today: LocalDate, message: (String, (() -> Unit)?) -> Unit) {
    val notify: (String) -> Unit = { message(it, null) }
    val diary = remember(db) { MealDiary(db) }
    val shop = remember(db, diary) { PlannerShopping(db, diary) }
    val quickPortions = remember(db) { QuickPortionStore(db) }
    val personalMeasures = remember(db) { PersonalMeasureStore(db) }
    val context = LocalContext.current
    val savedViews = rememberSaveableStateHolder()

    var savedDate by rememberSaveable { mutableStateOf<String?>(null) }
    val date = savedDate?.let(LocalDate::parse) ?: today
    var week by rememberSaveable { mutableStateOf(weekStart(date).toString()) }
    var sectionName by rememberSaveable { mutableStateOf(NutritionSection.TODAY.name) }
    val section = NutritionSection.valueOf(sectionName)
    var routes by rememberSaveable { mutableStateOf<List<String>>(arrayListOf()) }
    val route = routes.lastOrNull()?.let(NutritionRoute::valueOf)
    var category by rememberSaveable { mutableStateOf(mainCategories.first()) }
    var selectedMealId by rememberSaveable { mutableStateOf<String?>(null) }
    var recordFor by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var clearFor by remember { mutableStateOf<String?>(null) }
    var addFoodFor by remember { mutableStateOf<String?>(null) }
    var infoFood by remember { mutableStateOf<Food?>(null) }
    var compareInitial by remember { mutableStateOf<List<Food>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var choosingDate by rememberSaveable { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var metricsRevision by remember { mutableIntStateOf(0) }
    val metrics = nutritionQuery(db, revision = metricsRevision) { readTodayMetrics(db) }
    LaunchedEffect(revision) {
        if (revision > 0) {
            delay(350)
            withContext(Dispatchers.IO) { LingoWidgetUpdater.refresh(context) }
        }
    }

    val involvesDay = section == NutritionSection.TODAY || route == NutritionRoute.VIEW_RECORD ||
        route == NutritionRoute.CORRECT_RECORD
    val day = if (involvesDay) nutritionQuery(diary, date, revision = revision) {
        FoodDay(diary.day(date), diary.isDayComplete(date))
    } else null
    val item = day?.rows?.firstOrNull { it.category == category }
    val needsFoods = route in setOf(
        NutritionRoute.PORTIONS, NutritionRoute.ADJUST_RECORD, NutritionRoute.CORRECT_RECORD, NutritionRoute.FOODS,
        NutritionRoute.COMPARE, NutritionRoute.RECIPES, NutritionRoute.MEASURES, NutritionRoute.PREFERENCES
    ) || addFoodFor != null
    val foods = if (needsFoods) nutritionQuery(diary, revision = revision) { diary.foods() } else null
    val favorites = if (section == NutritionSection.TODAY) {
        nutritionQuery(diary, revision = revision) { diary.preferences().recipes }
    } else null

    val writeScope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    fun write(success: String? = null, after: () -> Unit = {}, operation: () -> Unit) {
        if (saving) return
        saving = true
        val origin = routes
        writeScope.launch {
            try {
                withContext(Dispatchers.IO) { operation() }
                revision++
                if (routes == origin) {
                    success?.let(notify)
                    after()
                }
            } catch (e: IllegalArgumentException) {
                error = e.message ?: "Confira os dados do cardápio."
            } catch (_: android.database.sqlite.SQLiteException) {
                error = "Não foi possível salvar. Confira o espaço disponível e tente novamente."
            } finally {
                saving = false
            }
        }
    }

    fun push(target: NutritionRoute) {
        routes = ArrayList(routes + target.name)
        error = null
    }

    fun back() {
        routes = ArrayList(routes.dropLast(1))
    }

    fun openDay(day: LocalDate) {
        savedDate = day.takeUnless { it == today }?.toString()
        sectionName = NutritionSection.TODAY.name
        routes = arrayListOf()
    }

    fun viewRecord(day: LocalDate, mealCategory: String) {
        savedDate = day.takeUnless { it == today }?.toString()
        category = mealCategory
        push(NutritionRoute.VIEW_RECORD)
    }

    fun changeRecord(target: String, meal: Meal?, after: () -> Unit) {
        var undo: (() -> Unit)? = null
        write(after = {
            after()
            val text = if (meal == null) "Consumo desmarcado." else "Consumo registrado."
            message(text) { write("Alteração desfeita.", operation = requireNotNull(undo)) }
        }) {
            undo = diary.changeConsumption(date, target, meal)
        }
    }

    fun removeConsumption(target: String) {
        changeRecord(target, null) { if (route == NutritionRoute.VIEW_RECORD) back() }
        clearFor = null
    }

    fun saveMeal(meal: Meal, recording: Boolean) {
        val finish = {
            if (route == NutritionRoute.ADJUST_RECORD || route == NutritionRoute.CORRECT_RECORD || route == NutritionRoute.PORTIONS) back()
            recordFor = null
        }
        if (recording) return changeRecord(meal.category, meal, finish)
        write("Planejamento salvo.", after = finish) {
            db.nutritionTransaction {
                val previousMasses = item?.planned?.ingredients.orEmpty().associate { it.food.id to it.grams }
                diary.choose(date, meal)
                meal.ingredients.filter { it.grams > 0.0 && previousMasses[it.food.id] != it.grams }
                    .forEach { quickPortions.recordUse(it.food, it.grams) }
            }
        }
    }

    fun handleMealAction(target: String, action: DailyMealAction) {
        category = target
        val meal = day?.rows?.firstOrNull { it.category == target }
        when (action) {
            DailyMealAction.CHANGE -> push(NutritionRoute.CHANGE)
            DailyMealAction.SHUFFLE -> write("Nova sugestão no cardápio.") { diary.shuffle(date, target) }
            DailyMealAction.PORTIONS -> push(NutritionRoute.PORTIONS)
            DailyMealAction.REPEAT -> write("Refeição de ontem incluída no planejamento.") { diary.repeatMeal(date.minusDays(1), date, target) }
            DailyMealAction.PIN -> if (meal != null) {
                write(if (meal.pinned) "Refeição desafixada." else "Refeição fixada.") { diary.setPinned(date, target, !meal.pinned) }
            }
            DailyMealAction.FAVORITE -> if (meal != null && favorites != null) {
                val favorite = favorites[meal.planned.id] == RecipePreference.FAVORITE
                write(if (favorite) "Receita removida dos favoritos." else "Receita favoritada.") {
                    diary.setRecipePreference(meal.planned, if (favorite) null else RecipePreference.FAVORITE)
                }
            }
            DailyMealAction.ADD_FOOD -> addFoodFor = target
            DailyMealAction.DETAILS -> push(NutritionRoute.PLAN_DETAILS)
            DailyMealAction.REMOVE_DRINK -> write("Bebida retirada do planejamento.") { diary.removeDrink(date) }
            DailyMealAction.CLEAR -> clearFor = target
        }
    }

    BackHandler(enabled = route != null || section != NutritionSection.TODAY) {
        if (route != null) back() else sectionName = NutritionSection.TODAY.name
    }

    if (choosingDate) NutritionDatePicker(date, onDismiss = { choosingDate = false }) {
        choosingDate = false
        openDay(it)
    }
    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Confira o cardápio") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("Entendi") } }
        )
    }
    clearFor?.let { target ->
        AlertDialog(
            onDismissRequest = { clearFor = null },
            title = { Text("Desmarcar consumo?") },
            text = { Text("${categoryNames[target]} deixará de contar no consumo de ${date.format(dateFormat)}.") },
            confirmButton = { TextButton(onClick = { removeConsumption(target) }) { Text("Desmarcar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { clearFor = null }) { Text("Voltar") } }
        )
    }
    addFoodFor?.let { target ->
        if (foods != null) QuickAddFoodDialog(
            slot = target,
            foods = foods,
            quickPortions = quickPortions,
            personalMeasures = personalMeasures,
            onDismiss = { addFoodFor = null },
            onShowFoodInfo = { infoFood = it },
            onAddFood = { food, gramsToAdd ->
                write("${food.name} adicionado ao planejamento.", after = { addFoodFor = null }) {
                    diary.quickAddFoodToSlot(date, target, food, gramsToAdd)
                }
            }
        )
    }
    infoFood?.let { FoodInfoDialog(it) { infoFood = null } }
    if (route == null) recordFor?.let { target ->
        day?.rows?.firstOrNull { it.category == target && it.consumed == null }?.let { row ->
            MealRecordSheet(
                meal = row.planned,
                date = date,
                onDismiss = { recordFor = null },
                onAdjust = {
                    category = target
                    recordFor = null
                    push(NutritionRoute.ADJUST_RECORD)
                },
                saving = saving,
                onConfirm = { saveMeal(row.planned, recording = true) }
            )
        }
    }

    if (route == null) {
        Column(Modifier.fillMaxSize()) {
            NutritionNavigation(section) {
                if (it != section) {
                    if (it == NutritionSection.PLAN) week = weekStart(date).toString()
                    sectionName = it.name
                }
            }
            Box(Modifier.weight(1f)) {
                savedViews.SaveableStateProvider(section.name) {
                    when (section) {
                        NutritionSection.TODAY -> if (day == null || favorites == null || metrics == null) NutritionLoading() else NutritionHomeScreen(
                            today = today,
                            date = date,
                            day = day,
                            favorites = favorites,
                            metrics = metrics,
                            onSaveMetrics = { selected ->
                                write("Preferências salvas.", after = { metricsRevision++ }) { saveTodayMetrics(db, selected) }
                            },
                            onSelectDate = { choosingDate = true },
                            onReturnToday = { openDay(today) },
                            onSummary = { push(NutritionRoute.SUMMARY) },
                            onRecord = { recordFor = it },
                            onViewRecord = { viewRecord(date, it) },
                            onAction = ::handleMealAction,
                            onAddDrink = {
                                category = "drink"
                                push(NutritionRoute.ADD_DRINK)
                            },
                            onComplete = { checked -> write(if (checked) "Dia marcado como completo." else "Dia desmarcado como completo.") {
                                diary.markDayComplete(date, checked)
                            } }
                        )
                        NutritionSection.PLAN -> PlannerWeek(
                            diary = diary,
                            start = LocalDate.parse(week),
                            onWeek = { week = it.toString() },
                            onOpenDay = { openDay(it) },
                            onShopping = { push(NutritionRoute.SHOPPING) },
                            onPreferences = { push(NutritionRoute.PREFERENCES) }
                        )
                        NutritionSection.HISTORY -> HistoryScreen(
                            diary, date, onDay = { openDay(it) }, onRecord = ::viewRecord, onFeedback = notify
                        )
                        NutritionSection.LIBRARY -> {
                            val all = nutritionQuery(diary, revision = revision) {
                                val custom = RecipeBook(db).all().groupBy { it.category }
                                val meals = categoryNames.keys.flatMap { id ->
                                    Catalog.options(id) + custom[id].orEmpty().flatMap { it.variants() }
                                }
                                MealCatalogData(meals, diary.preferences().recipes)
                            }
                            if (all == null) NutritionLoading() else NutritionLibraryScreen(
                                catalog = all,
                                onDetails = { meal ->
                                    category = meal.category
                                    selectedMealId = meal.id
                                    push(NutritionRoute.CATALOG_DETAILS)
                                },
                                onFoods = { push(NutritionRoute.FOODS) },
                                onRecipes = { push(NutritionRoute.RECIPES) },
                                onCompare = {
                                    compareInitial = emptyList()
                                    push(NutritionRoute.COMPARE)
                                },
                                onMeasures = { push(NutritionRoute.MEASURES) }
                            )
                        }
                    }
                }
            }
        }
        return
    }

    when (route) {
        NutritionRoute.SUMMARY -> if (day != null) NutritionSummaryScreen(day, ::back) else NutritionLoading()
        NutritionRoute.VIEW_RECORD -> when {
            day == null -> NutritionLoading()
            item?.consumed != null -> MealRecordScreen(
                date, item, ::back, { push(NutritionRoute.CORRECT_RECORD) }, { clearFor = category }
            )
            else -> PageHeader("Consumo indisponível", ::back)
        }
        NutritionRoute.PORTIONS, NutritionRoute.ADJUST_RECORD, NutritionRoute.CORRECT_RECORD -> {
            val recording = route != NutritionRoute.PORTIONS
            val original = if (route == NutritionRoute.CORRECT_RECORD) item?.consumed else item?.planned
            val options = nutritionQuery(diary, category, revision = revision) { diary.options(category) }
            when {
                day == null || foods == null || options == null -> NutritionLoading()
                original == null -> PageHeader("Refeição indisponível", ::back)
                !recording && item?.pinned == true -> PageHeader("Desafixe a refeição para editar", ::back)
                else -> MealEditor(
                    initial = original,
                    foods = foods,
                    isRecord = recording,
                    date = date,
                    onBack = ::back,
                    onSave = { saveMeal(it, recording) },
                    options = options,
                    personalMeasures = personalMeasures,
                    isCorrection = route == NutritionRoute.CORRECT_RECORD
                )
            }
        }
        NutritionRoute.CHANGE, NutritionRoute.ADD_DRINK -> {
            val options = nutritionQuery(diary, category, revision = revision) { diary.options(category) }
            if (options == null || favorites == null) NutritionLoading() else MealChoices(
                title = if (route == NutritionRoute.CHANGE) "Trocar refeição" else "Escolher bebida",
                category = category,
                options = options,
                favorites = favorites,
                onBack = ::back,
                onSelect = { meal ->
                    write("Planejamento atualizado.", after = ::back) { diary.choose(date, meal) }
                }
            )
        }
        NutritionRoute.PLAN_DETAILS, NutritionRoute.CATALOG_DETAILS -> {
            val catalog = route == NutritionRoute.CATALOG_DETAILS
            val choices = if (catalog) nutritionQuery(diary, category, revision = revision) { diary.options(category) } else null
            val meal = if (catalog) choices?.find { it.id == selectedMealId } else item?.planned
            when {
                catalog && choices == null || !catalog && day == null -> NutritionLoading()
                meal == null -> PageHeader("Ficha indisponível", ::back)
                else -> MealDetails(
                    meal = meal,
                    onBack = ::back,
                    choose = catalog,
                    canEdit = catalog || item?.pinned != true,
                    onCompare = {
                        compareInitial = meal.ingredients.map { it.food }.distinctBy { it.id }.take(3)
                        push(NutritionRoute.COMPARE)
                    }
                ) {
                    if (catalog) {
                        write("Refeição incluída no planejamento.", after = { openDay(date) }) { diary.choose(date, meal) }
                    } else push(NutritionRoute.PORTIONS)
                }
            }
        }
        NutritionRoute.SHOPPING -> ShoppingScreen(shop, LocalDate.parse(week), ::back)
        NutritionRoute.PREFERENCES -> if (foods == null) NutritionLoading() else PlannerPreferenceScreen(diary, foods, ::back)
        NutritionRoute.FOODS -> if (foods == null) NutritionLoading() else FoodLibrary(db, foods, ::back) { revision++ }
        NutritionRoute.RECIPES -> if (foods == null) NutritionLoading() else RecipeLibrary(db, foods, ::back, onUse = { meal ->
            write("Receita incluída no planejamento.", after = { openDay(date) }) { diary.choose(date, meal) }
        })
        NutritionRoute.COMPARE -> if (foods == null) NutritionLoading() else FoodComparisonScreen(foods, compareInitial, ::back)
        NutritionRoute.MEASURES -> if (foods == null) NutritionLoading()
            else PersonalMeasuresScreen(foods, personalMeasures, onChanged = { revision++ }, onBack = ::back)
    }
}

@Composable
private fun NutritionNavigation(selected: NutritionSection, onSelect: (NutritionSection) -> Unit) {
    val labelStyle = MaterialTheme.typography.labelMedium
    val shape = RoundedCornerShape(LingoTokens.radius.md)
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val spacing = 4.dp
    val horizontalTextPadding = 6.dp
    val sections = NutritionSection.entries
    val desiredWidths = sections.map { section ->
        val measured = measurer.measure(section.label, style = labelStyle, softWrap = false)
        with(density) { measured.size.width.toDp() + horizontalTextPadding * 2 }
            .coerceAtLeast(LingoTokens.minTouchTarget)
    }
    val rowWidth = desiredWidths.fold(0.dp) { total, width -> total + width } + spacing * (sections.size - 1)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 5.dp, bottom = 3.dp)
            .clip(shape)
            .background(colors.surfaceContainer)
            .selectableGroup()
            .padding(horizontal = 3.dp, vertical = 2.dp)
    ) {
        val scroll = rememberScrollState()
        val extra = (maxWidth - rowWidth).coerceAtLeast(0.dp) / sections.size
        val widths = desiredWidths.map { it + extra }
        val viewport = maxWidth
        LaunchedEffect(selected, viewport, widths) {
            val before = widths.take(selected.ordinal).fold(0.dp) { sum, width -> sum + width + spacing }
            val center = before + widths[selected.ordinal] / 2
            scroll.scrollTo(with(density) { (center - viewport / 2).roundToPx() }.coerceAtLeast(0))
        }
        Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(spacing)) {
            sections.forEach { section ->
                val active = section == selected
                Box(
                    Modifier.width(widths[section.ordinal])
                        .heightIn(min = LingoTokens.minTouchTarget)
                        .clip(shape)
                        .background(if (active) colors.secondaryContainer else colors.surfaceContainer)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(section) }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        section.label, style = labelStyle, maxLines = 1, softWrap = false,
                        textAlign = TextAlign.Center,
                        color = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun NutritionLoading() {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = LingoTokens.colors.success)
    }
}
