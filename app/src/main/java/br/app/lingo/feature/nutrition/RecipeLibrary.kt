package br.app.lingo.feature.nutrition

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoTone
import br.app.lingo.domain.nutrition.*
import java.math.BigDecimal
import java.util.UUID

private data class RecipeLine(
    val id: String,
    val food: Food,
    val mass: String,
    val group: String = "",
    val optional: Boolean = false,
    val enabled: Boolean = true
)

private data class EditRecipe(val recipe: CustomRecipe? = null, val template: Meal? = null)
private fun rowKey() = UUID.randomUUID().toString().replace("-", "").take(12)

internal fun CustomRecipe.automaticYield(): Double =
    defaultMeal().ingredients.sumOf { BigDecimal.valueOf(it.grams) }.toDouble()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeLibrary(db: SQLiteDatabase, foods: List<Food>, onBack: () -> Unit, onUse: ((Meal) -> Unit)? = null) {
    val book = remember(db) { RecipeBook(db) }
    val planner = remember(db) { PlannerState(db) }
    val measureStore = remember(db) { PersonalMeasureStore(db) }
    var revision by remember { mutableIntStateOf(0) }
    val library = nutritionQuery(book, planner, revision = revision) { book.all() to planner.preferences().recipes }
    if (library == null) {
        NutritionLoading()
        return
    }
    val (recipes, recipePrefs) = library
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var edit by remember { mutableStateOf<EditRecipe?>(null) }
    var details by remember { mutableStateOf<CustomRecipe?>(null) }
    var templates by rememberSaveable { mutableStateOf(false) }
    var templateType by rememberSaveable { mutableStateOf("breakfast") }
    var use by remember { mutableStateOf<List<Meal>?>(null) }
    BackHandler(enabled = edit != null || details != null || templates) {
        when {
            edit != null -> edit = null
            details != null -> details = null
            else -> templates = false
        }
    }
    details?.let { recipe ->
        MealDetails(recipe.defaultMeal(), onBack = { details = null }, actionLabel = "Editar receita") {
            details = null
            edit = EditRecipe(recipe = recipe)
        }
        return
    }
    val selection = edit
    if (selection != null) {
        CustomRecipeEditor(selection, foods, measureStore, { edit = null }) {
            book.save(it, editing = selection.recipe != null)
            edit = null
            templates = false
            revision++
        }
        return
    }
    use?.let { variants ->
        AlertDialog(onDismissRequest = { use = null }, title = { Text("Escolha a preparação") }, text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(variants, key = { it.id }) { meal ->
                    TextButton(onClick = { use = null; onUse?.invoke(meal) }) { Text(meal.name) }
                }
            }
        }, confirmButton = { TextButton(onClick = { use = null }) { Text("Voltar") } })
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (templates) {
            item {
                PageHeader("Duplicar modelo", { templates = false })
                CategoryPicker(templateType, { templateType = it })
            }
            items(Catalog.options(templateType), key = { it.id }) { meal ->
                TextButton(onClick = { edit = EditRecipe(template = meal) }) { Text(meal.name) }
            }
        } else {
            item {
                PageHeader("Minhas receitas", onBack)
                LocalFoodField(query, { query = it }, "Buscar receita")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NutritionAction("Nova receita", onClick = { edit = EditRecipe() })
                    OutlinedButton(onClick = { templates = true }) { Text("Duplicar modelo") }
                    FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Favoritas") })
                }
            }
            val filtered = recipes.filter {
                it.name.contains(query.trim(), true) &&
                    (!favoritesOnly || recipePrefs[it.id] == RecipePreference.FAVORITE)
            }
            items(filtered, key = { it.id }) { recipe ->
                val isFavorite = recipePrefs[recipe.id] == RecipePreference.FAVORITE
                LingoCard(onClick = { details = recipe }, containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        NutritionMark(mealSymbol(recipe.category), size = 36.dp)
                        Column(Modifier.weight(1f)) {
                            Text(recipe.name, style = MaterialTheme.typography.titleMedium)
                            Text(categoryNames.getValue(recipe.category), style = MaterialTheme.typography.bodySmall)
                        }
                        if (isFavorite) LingoBadge("Favorita", tone = LingoTone.Accent)
                        Box {
                            var showActions by remember { mutableStateOf(false) }
                            IconButton(onClick = { showActions = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Opções de ${recipe.name}")
                            }
                            DropdownMenu(expanded = showActions, onDismissRequest = { showActions = false }) {
                                DropdownMenuItem(text = { Text("Editar receita") }, onClick = {
                                    showActions = false
                                    edit = EditRecipe(recipe = recipe)
                                })
                                DropdownMenuItem(
                                    text = { Text(if (isFavorite) "Remover dos favoritos" else "Favoritar") },
                                    onClick = {
                                        showActions = false
                                        planner.saveRecipe(recipe.defaultMeal(), if (isFavorite) null else RecipePreference.FAVORITE)
                                        revision++
                                    }
                                )
                                if (onUse != null) DropdownMenuItem(text = { Text("Planejar") }, onClick = {
                                    showActions = false
                                    use = recipe.variants()
                                })
                            }
                        }
                    }
                }
            }
            if (filtered.isEmpty()) item { Text(if (query.isBlank() && !favoritesOnly) "Suas receitas salvas aparecem aqui." else "Nenhuma receita encontrada.") }
        }
    }
}

@Composable
private fun CategoryPicker(value: String, onChange: (String) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { menu = true }) { Text(categoryNames.getValue(value)) }
        DropdownMenu(menu, { menu = false }) {
            categoryNames.forEach { (category, title) ->
                DropdownMenuItem(text = { Text(title) }, onClick = { onChange(category); menu = false })
            }
        }
    }
}

@Composable
private fun CustomRecipeEditor(
    edit: EditRecipe,
    foods: List<Food>,
    measureStore: PersonalMeasureStore,
    onBack: () -> Unit,
    onSave: (CustomRecipe) -> Unit
) {
    val source = edit.recipe
    val template = edit.template
    val id = rememberSaveable { source?.id ?: "recipe-" + UUID.randomUUID().toString() }
    var name by rememberSaveable { mutableStateOf(source?.name ?: template?.name.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(source?.category ?: template?.category ?: "dinner") }
    var preparation by rememberSaveable { mutableStateOf(source?.preparation ?: template?.preparation.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(source?.note ?: template?.note.orEmpty()) }
    var yieldText by rememberSaveable { mutableStateOf((source?.yieldGrams ?: template?.yieldGrams)?.let(::exactDecimal).orEmpty()) }
    var servingsText by rememberSaveable { mutableStateOf(source?.servings?.toString().orEmpty()) }
    var previewText by rememberSaveable { mutableStateOf("") }
    var picker by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<Food?>(null) }
    var measureRow by remember { mutableStateOf<RecipeLine?>(null) }
    var showAllExtended by remember { mutableStateOf(false) }
    var formMessage by remember { mutableStateOf<String?>(null) }
    var components by remember {
        mutableStateOf(source?.components?.map {
            RecipeLine(it.id, it.ingredient.food, exactDecimal(it.ingredient.grams), it.alternativeGroup,
                it.optional, it.includedByDefault)
        } ?: template?.ingredients?.map { RecipeLine(rowKey(), it.food, exactDecimal(it.grams)) }.orEmpty())
    }
    fun update(line: RecipeLine) { components = components.map { if (it.id == line.id) line else it } }
    picker?.let { row ->
        RecipeFoodPicker(foods, { picker = null }) { food ->
            if (row == "new") components += RecipeLine(rowKey(), food, "")
            else components.find { it.id == row }?.let { update(it.copy(food = food)) }
            picker = null
        }
    }
    detail?.let { FoodInfoDialog(it, { detail = null }) }
    measureRow?.let { target ->
        MeasureDialog(
            food = target.food,
            personalMeasures = measureStore.forFood(target.food.id),
            onBack = { measureRow = null }
        ) { grams ->
            update(target.copy(mass = exactDecimal(grams)))
            measureRow = null
        }
    }

    // Default ingredient selection is independent of the final measured yield.
    val composition = runCatching {
        require(components.isNotEmpty()) { "Adicione os ingredientes." }
        val rows = components.map { line ->
            val mass = validMass(line.mass) ?: error("Confira a massa de ${line.food.name}.")
            RecipeComponent(line.id, Ingredient(line.food, mass), line.optional, line.enabled, line.group.trim())
        }
        val groups = rows.filter { it.alternativeGroup.isNotBlank() }.groupBy { it.alternativeGroup.lowercase() }
        require(groups.values.all { it.size >= 2 }) { "Cada grupo precisa de duas ou mais alternativas." }
        require(rows.any { !it.optional }) { "Inclua um ingrediente fixo ou grupo de alternativas." }
        CustomRecipe(id, name.trim().ifBlank { "Receita" }, category, preparation.trim().ifBlank { "Preparo" },
            1.0, null, rows, note.trim(),
            source?.drinkId ?: template?.drinkId)
    }
    val draft = runCatching {
        val measuredYield = validMass(yieldText) ?: error("Informe o rendimento final em gramas.")
        val servings = if (servingsText.isBlank()) null else servingsText.toIntOrNull()
            ?: error("Informe um número inteiro positivo de porções.")
        require(servings == null || servings > 0) { "Informe um número inteiro positivo de porções." }
        require(name.isNotBlank() && preparation.isNotBlank()) { "Informe nome e preparo." }
        composition.getOrThrow().copy(yieldGrams = measuredYield, servings = servings)
    }
    val previewRecipe = draft.getOrNull()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PageHeader(if (source != null) "Editar receita" else "Criar receita", onBack)
            LocalFoodField(name, { name = it }, "Nome da receita")
            if (source == null) CategoryPicker(category, { category = it })
            else Text(categoryNames.getValue(category))
            LocalFoodField(preparation, { preparation = it }, "Preparo")
            LocalFoodField(note, { note = it }, "Observações e limitações")
        }
        item {
            Text("Ingredientes", style = MaterialTheme.typography.titleMedium)
            Text("Para escolher somente um item entre alternativas, dê o mesmo nome de grupo a duas ou mais linhas.",
                style = MaterialTheme.typography.bodySmall)
        }
        items(components, key = { it.id }) { line ->
            Column {
                Text(line.food.name, style = MaterialTheme.typography.titleMedium)
                WeightInput(line.mass, { update(line.copy(mass = it)) }, "Massa adicionada (g)")
                LocalFoodField(line.group, { update(line.copy(group = it, optional = if (it.isBlank()) line.optional else false)) },
                    "Grupo de alternativas (opcional)")
                if (line.group.isBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(line.optional, { update(line.copy(optional = it)) })
                    Text("Ingrediente opcional")
                }
                if (line.optional) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(line.enabled, { update(line.copy(enabled = it)) })
                    Text("Incluir na preparação padrão")
                }
                Row {
                    TextButton(onClick = { picker = line.id }) { Text("Substituir") }
                    TextButton(onClick = { measureRow = line }) { Text("Medida") }
                    TextButton(onClick = { detail = line.food }) { Text("Fonte") }
                    TextButton(onClick = { components = components.filter { it.id != line.id } }) { Text("Remover") }
                }
                HorizontalDivider()
            }
        }
        item {
            OutlinedButton(onClick = { picker = "new" }) { Text("Adicionar alimento") }
            val ingredientSum = composition.getOrNull()?.automaticYield()
            if (ingredientSum != null && ingredientSum.isFinite() && ingredientSum > 0.0) {
                TextButton(onClick = { yieldText = exactDecimal(ingredientSum) }) {
                    Text("Usar soma dos ingredientes (${grams(ingredientSum)} g) como rendimento")
                }
            }
            WeightInput(yieldText, { yieldText = it }, "Rendimento final pesado (g)")
            WeightInput(servingsText, { servingsText = it }, "Número de porções (opcional)")
        }
        item {
            Text("Composição da opção padrão", style = MaterialTheme.typography.titleMedium)
            WeightInput(previewText, { previewText = it }, "Calcular porção personalizada (g)")
            if (previewRecipe != null) {
                val meal = previewRecipe.defaultMeal()
                Text("Receita inteira • " + summaryLine(Nutrition.totals(meal.ingredients)))
                AvailableCarbs(meal.ingredients)
                val portion = validMass(previewText) ?: previewRecipe.servingMass()?.takeIf { previewText.isBlank() }
                if (portion != null) {
                    val ingredients = runCatching { Nutrition.serving(meal, portion) }.getOrNull()
                    if (ingredients != null) {
                        Text("Porção de ${grams(portion)} g • " + summaryLine(Nutrition.totals(ingredients)))
                        AvailableCarbs(ingredients)
                        ExtendedNutrientsPreview(ingredients, showAllExtended) { showAllExtended = !showAllExtended }
                    }
                } else {
                    ExtendedNutrientsPreview(meal.ingredients, showAllExtended) { showAllExtended = !showAllExtended }
                }
            }
            formMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = {
                draft.fold(onSuccess = onSave, onFailure = { formMessage = it.message ?: "Confira os dados da receita." })
            }) { Text("Salvar receita") }
        }
    }
}

@Composable
private fun RecipeFoodPicker(foods: List<Food>, onBack: () -> Unit, onPick: (Food) -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(foods, query) { QuickPortionStore.searchFoods(foods, query) }
    AlertDialog(onDismissRequest = onBack, title = { Text("Adicionar alimento") }, text = {
        Column {
            LocalFoodField(query, { query = it }, "Buscar alimento")
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(results, key = { it.id }) { food ->
                    TextButton(onClick = { onPick(food) }) { Text(food.name + " • " + food.preparation) }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onBack) { Text("Voltar") } })
}
