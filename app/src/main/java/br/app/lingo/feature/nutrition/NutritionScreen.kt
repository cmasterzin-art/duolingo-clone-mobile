package br.app.lingo.feature.nutrition

import android.app.DatePickerDialog
import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.nutrition.*
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val pt = Locale.forLanguageTag("pt-BR")
internal val dateFormat = DateTimeFormatter.ofPattern("EEE, d 'de' MMMM", pt)
internal val nutrientNames = listOf("Energia", "Proteína", "Carboidratos totais", "Gorduras", "Fibras")
internal fun grams(n: Double): String =
    java.text.DecimalFormat("0.###", java.text.DecimalFormatSymbols(pt)).format(n)
private val decimalMass = Regex("(?:[0-9]+(?:[.][0-9]*)?|[.][0-9]+)")
internal fun number(s: String): Double? = s.trim().replace(',', '.')
    .takeIf(decimalMass::matches)
    ?.toDoubleOrNull()
    ?.takeIf { it.isFinite() && it >= 0 }
internal fun validMass(s: String): Double? = number(s)?.takeIf { it > 0 }
internal fun summaryLine(amounts: List<Amount>) = amounts.mapIndexed { index, a ->
    val names = listOf("kcal", "g prot.", "g carb.", "g gord.", "g fibra")
    "${Nutrition.format(a,index)} ${names[index]}"
}.joinToString("  ·  ")

private enum class Action { DETAILS, EDIT, RECORD, CHANGE, ADD_DRINK, CATALOG, FOODS, LABEL }

@Composable
fun NutritionScreen(db: SQLiteDatabase, today: LocalDate) {
    val diary = remember(db) { MealDiary(db) }
    var savedDate by rememberSaveable { mutableStateOf<String?>(null) }
    val date = savedDate?.let(LocalDate::parse) ?: today
    var revision by remember { mutableIntStateOf(0) }
    val rows = remember(diary, date, revision) { diary.day(date) }
    val foods = remember(diary, revision) { diary.foods() }
    var mode by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var category by rememberSaveable(date) { mutableStateOf("breakfast") }
    var selected by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var fromCatalog by rememberSaveable(date) { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var clear by remember { mutableStateOf<String?>(null) }
    val item = rows.firstOrNull { it.category == category }
    val action = mode?.let(Action::valueOf)
    fun open(a: Action, c: String = category, id: String? = null, catalog: Boolean = false) {
        category = c; selected = id; fromCatalog = catalog; mode = a.name; error = null
    }
    fun close() {
        mode = when {
            action == Action.LABEL -> Action.FOODS.name
            action == Action.DETAILS && fromCatalog -> Action.CATALOG.name
            else -> null
        }
    }
    fun write(operation: () -> Unit): Boolean {
        return try {
            operation(); revision++; error = null; true
        } catch (e: IllegalArgumentException) { error = e.message; false }
    }
    BackHandler(enabled = action != null) { close() }

    if (error != null) AlertDialog(onDismissRequest = { error = null },
        title = { Text("Confira a refeição") }, text = { Text(error.orEmpty()) },
        confirmButton = { TextButton(onClick = { error = null }) { Text("Entendi") } })
    clear?.let { c ->
        AlertDialog(onDismissRequest = { clear = null }, title = { Text("Desmarcar consumo?") },
            text = { Text("${categoryNames[c]} deixará de contar no consumo de ${date.format(dateFormat)}.") },
            confirmButton = { TextButton(onClick = { write { diary.unmark(date, c) }; clear = null }) { Text("Desmarcar") } },
            dismissButton = { TextButton(onClick = { clear = null }) { Text("Voltar") } })
    }

    val context = LocalContext.current
    fun calendar() {
        DatePickerDialog(context, { _, y, m, d ->
            val picked = LocalDate.of(y, m + 1, d)
            savedDate = if (picked == today) null else picked.toString()
        }, date.year, date.monthValue - 1, date.dayOfMonth).show()
    }
    when (action) {
        Action.FOODS -> FoodLibrary(foods, onBack = ::close, onNew = { open(Action.LABEL) })
        Action.LABEL -> LabelForm(onBack = ::close, onSave = { f ->
            if (write { diary.saveLabel(f) }) open(Action.FOODS)
        })
        Action.CATALOG, Action.CHANGE, Action.ADD_DRINK -> VariantList(
            initialCategory = if (action == Action.ADD_DRINK) "drink" else category,
            allCategories = action == Action.CATALOG,
            title = when (action) { Action.CATALOG -> "Catálogo de refeições"; Action.ADD_DRINK -> "Escolher bebida"; else -> "Trocar refeição" },
            onBack = ::close, onSelect = { m ->
                if (action == Action.CATALOG) open(Action.DETAILS, m.category, m.id, true)
                else if (write { diary.choose(date, m) }) mode = null
            })
        Action.DETAILS -> {
            val meal = selected?.let { id -> Catalog.meals.find { it.id == id } } ?: item?.planned
            if (meal != null) MealDetails(meal, ::close, choose = fromCatalog) {
                if (fromCatalog) {
                    if (write { diary.choose(date, meal) }) mode = null
                } else open(Action.EDIT, meal.category)
            }
        }
        Action.EDIT, Action.RECORD -> {
            val meal = selected?.let { id -> Catalog.meals.find { it.id == id } }
                ?: (if (action == Action.RECORD) item?.consumed else null) ?: item?.planned
            if (meal != null) MealEditor(meal, foods, action == Action.RECORD, date, ::close, { m ->
                if (write { if (action == Action.RECORD) diary.record(date, m) else diary.choose(date, m) }) mode = null
            })
        }
        null -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text("Cardápio", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = ::calendar) { Text(date.format(dateFormat).replaceFirstChar { it.uppercase(pt) }) }
                    if (savedDate != null) TextButton(onClick = { savedDate = null }) { Text("Hoje") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { open(Action.CATALOG) }) { Text("Catálogo") }
                    OutlinedButton(onClick = { open(Action.FOODS) }) { Text("Biblioteca") }
                }
            }
            item { DailyTotals(rows) }
            items(rows, key = { it.category }) { r ->
                DayEntry(r, onDetails = { open(Action.DETAILS, r.category) },
                    onEdit = { open(Action.EDIT, r.category) }, onChoose = { open(Action.CHANGE, r.category) },
                    onShuffle = { write { diary.shuffle(date, r.category) } },
                    onRecord = { open(Action.RECORD, r.category) }, onClear = { clear = r.category },
                    onRemoveDrink = { write { diary.removeDrink(date) } })
            }
            if (rows.none { it.category == "drink" }) item {
                OutlinedButton(onClick = { open(Action.ADD_DRINK, "drink") }) { Text("Adicionar bebida avulsa") }
            }
        }
    }
}

@Composable
private fun DailyTotals(rows: List<DayMeal>) {
    val planned = Nutrition.totals(rows.flatMap { it.planned.ingredients })
    val consumed = consumedTotals(rows)
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Resumo do dia", style = MaterialTheme.typography.titleMedium)
            Row {
                Text("Nutriente", Modifier.weight(1.2f))
                Text("Planejado", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text("Consumido", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            }
            nutrientNames.forEachIndexed { index, name ->
                Row {
                    Text("$name (${if (index == 0) "kcal" else "g"})", Modifier.weight(1.2f), style = MaterialTheme.typography.bodySmall)
                    Text(Nutrition.format(planned[index], index), Modifier.weight(1f))
                    Text(Nutrition.format(consumed[index], index), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DayEntry(row: DayMeal, onDetails: () -> Unit, onEdit: () -> Unit, onChoose: () -> Unit,
    onShuffle: () -> Unit, onRecord: () -> Unit, onClear: () -> Unit, onRemoveDrink: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(categoryNames.getValue(row.category), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(if (row.customized) "Planejada" else "Sugerida", color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.labelMedium)
        }
        Text(row.planned.name, style = MaterialTheme.typography.titleLarge)
        Text(row.planned.ingredients.filter { it.grams > 0 }.joinToString(" · ") { "${it.food.name} ${grams(it.grams)} g" },
            style = MaterialTheme.typography.bodySmall)
        Text(summaryLine(Nutrition.totals(row.planned.ingredients)), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = onDetails) { Text("Ficha") }
            Box {
                TextButton(onClick = { menu = true }) { Text("Opções ▾") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    fun done(fn: () -> Unit) { menu = false; fn() }
                    DropdownMenuItem(text = { Text("Editar porções e ingredientes") }, onClick = { done(onEdit) })
                    DropdownMenuItem(text = { Text("Trocar refeição") }, onClick = { done(onChoose) })
                    DropdownMenuItem(text = { Text("Sortear outra") }, onClick = { done(onShuffle) })
                    if (row.category == "drink") DropdownMenuItem(text = { Text("Retirar bebida") }, onClick = { done(onRemoveDrink) })
                }
            }
        }
        if (row.consumed == null) {
            Button(onClick = onRecord) { Text("Fiz esta refeição") }
        } else {
            val time = row.recordedAt?.let { ZonedDateTime.parse(it).format(DateTimeFormatter.ofPattern("HH:mm")) }
            Text("Consumido às $time · ${row.consumed.name}", color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge)
            Text(summaryLine(row.savedTotals.orEmpty()), style = MaterialTheme.typography.bodySmall)
            Row {
                OutlinedButton(onClick = onRecord) { Text("Ver ou corrigir") }
                TextButton(onClick = onClear) { Text("Desmarcar") }
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}

@Composable
internal fun PageHeader(title: String, onBack: () -> Unit) {
    Column {
        TextButton(onClick = onBack) { Text("‹ Voltar") }
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun VariantList(initialCategory: String, allCategories: Boolean, title: String, onBack: () -> Unit,
    onSelect: (Meal) -> Unit) {
    var category by rememberSaveable { mutableStateOf(initialCategory) }
    var categories by remember { mutableStateOf(false) }
    val options = Catalog.options(category)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            PageHeader(title, onBack)
            if (allCategories) Box {
                OutlinedButton(onClick = { categories = true }) { Text(categoryNames.getValue(category) + " ▾") }
                DropdownMenu(categories, { categories = false }) {
                    categoryNames.forEach { (id, name) -> DropdownMenuItem(text = { Text(name) }, onClick = {
                        category = id; categories = false
                    }) }
                }
            } else Text(categoryNames.getValue(category))
        }
        items(options, key = { it.id }) { meal ->
            Surface(onClick = { onSelect(meal) }, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(meal.name, style = MaterialTheme.typography.titleMedium)
                    Text(meal.ingredients.filter { it.grams > 0 }.joinToString(", ") { it.food.name }, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
