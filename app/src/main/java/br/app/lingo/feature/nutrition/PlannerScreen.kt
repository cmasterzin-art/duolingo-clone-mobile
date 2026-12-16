package br.app.lingo.feature.nutrition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoEmptyState
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.LingoTopBar
import br.app.lingo.domain.nutrition.Food
import br.app.lingo.domain.nutrition.Nutrition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val shortDate = DateTimeFormatter.ofPattern("dd/MM", pt)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NutritionDatePicker(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    // Material represents calendar days at midnight UTC, independent of the device time zone.
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = state.selectedDateMillis != null, onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            }) { Text("Confirmar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    ) { DatePicker(state) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlannerWeek(diary: MealDiary, start: LocalDate, onWeek: (LocalDate) -> Unit,
    onOpenDay: (LocalDate) -> Unit, onShopping: () -> Unit, onPreferences: () -> Unit) {
    var revision by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var generating by remember { mutableStateOf(false) }
    var result by remember(start) { mutableStateOf<String?>(null) }
    val loaded = nutritionQuery(diary, start, revision = revision) {
        diary.history(start, start.plusDays(6)) to diary.weekTemplates()
    }
    if (loaded == null) {
        NutritionLoading()
        return
    }
    val (days, templates) = loaded
    var copyFrom by rememberSaveable { mutableStateOf<String?>(null) }
    var copy by remember { mutableStateOf<Pair<LocalDate, LocalDate>?>(null) }
    var saveTemplateDialog by remember { mutableStateOf(false) }
    var applyTemplateDialog by remember { mutableStateOf(false) }
    copyFrom?.let { source ->
        val from = LocalDate.parse(source)
        NutritionDatePicker(from.plusDays(1), onDismiss = { copyFrom = null }) { target ->
            copyFrom = null
            copy = from to target
        }
    }
    if (saveTemplateDialog) {
        var templateName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { saveTemplateDialog = false },
            title = { Text("Salvar semana como modelo") },
            text = {
                OutlinedTextField(
                    value = templateName,
                    onValueChange = { templateName = it.take(80) },
                    label = { Text("Nome do modelo semanal") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )
            },
            confirmButton = {
                TextButton(
                    enabled = templateName.isNotBlank(),
                    onClick = {
                        result = try {
                            val saved = diary.saveWeekAsTemplate(start, templateName)
                            revision++
                            "Modelo \"${saved.name}\" salvo."
                        } catch (e: IllegalArgumentException) { e.message }
                        saveTemplateDialog = false
                    }
                ) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { saveTemplateDialog = false }) { Text("Cancelar") } }
        )
    }
    if (applyTemplateDialog) {
        AlertDialog(
            onDismissRequest = { applyTemplateDialog = false },
            title = { Text("Modelos semanais salvos") },
            text = {
                LazyColumn(Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (templates.isEmpty()) {
                        item { LingoEmptyState("Nenhum modelo salvo ainda.", "Salve uma semana para reutilizar as refeições.") }
                    }
                    items(templates, key = { it.id }) { template ->
                        Column {
                            Text(template.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Refeições fixadas e consumos já registrados serão preservados.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    result = try {
                                        val count = diary.applyWeekTemplate(template.id, start)
                                        revision++
                                        "Modelo \"${template.name}\" aplicado ($count refeições atualizadas)."
                                    } catch (e: IllegalArgumentException) { e.message }
                                    applyTemplateDialog = false
                                }) { Text("Aplicar nesta semana") }
                                TextButton(onClick = {
                                    diary.deleteWeekTemplate(template.id)
                                    revision++
                                }) { Text("Excluir modelo", color = MaterialTheme.colorScheme.error) }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { applyTemplateDialog = false }) { Text("Fechar") } }
        )
    }
    copy?.let { (source, target) ->
        AlertDialog(onDismissRequest = { copy = null }, title = { Text("Copiar cardápio?") },
            text = { Text("De ${source.format(shortDate)} para ${target.format(shortDate)}. Refeições fixadas e registros de consumo são preservados.") },
            confirmButton = {
                TextButton(onClick = {
                    result = try {
                        val copied = diary.copyPlan(source, target)
                        revision++
                        "$copied refeições copiadas para ${target.format(shortDate)}."
                    } catch (e: IllegalArgumentException) { e.message }
                    copy = null
                }) { Text("Copiar") }
            },
            dismissButton = { TextButton(onClick = { copy = null }) { Text("Cancelar") } })
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "header") {
            LingoSectionHeader(title = "Planejamento semanal")
            PeriodStepper(start, start.plusDays(6), { onWeek(start.minusWeeks(1)) }, { onWeek(start.plusWeeks(1)) })
        }
        item(key = "week-actions") {
            LingoCard(containerColor = LingoTokens.colors.successContainer, contentColor = LingoTokens.colors.onSuccessContainer) {
                val planned = days.sumOf { day -> day.meals.count { it.category in mainCategories } }
                LingoSectionHeader(
                    title = "Organizar a semana",
                    subtitle = "$planned de ${days.size * mainCategories.size} refeições planejadas",
                    trailing = { NutritionMark(NutritionSymbol.CALENDAR) }
                )
                NutritionAction(
                    label = if (generating) "Gerando sugestões…" else "Gerar sugestões nas vagas",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !generating,
                    onClick = {
                        generating = true
                        result = null
                        scope.launch {
                            try {
                                result = withContext(Dispatchers.IO) {
                                    val added = diary.generateWeek(start)
                                    val blank = diary.history(start, start.plusDays(6)).sumOf { day ->
                                        mainCategories.count { category -> day.meals.none { it.category == category } }
                                    }
                                    if (blank > 0) "$added refeições adicionadas. $blank vagas continuam sem opções com os filtros atuais."
                                    else "$added refeições adicionadas. As escolhas existentes foram mantidas."
                                }
                                revision++
                            } catch (_: android.database.sqlite.SQLiteException) {
                                result = "Não foi possível gerar a semana. Tente novamente."
                            } catch (e: IllegalArgumentException) {
                                result = e.message ?: "Confira as preferências da semana."
                            } finally {
                                generating = false
                            }
                        }
                    }
                )
                OutlinedButton(onClick = onShopping, modifier = Modifier.fillMaxWidth()) {
                    Text("Lista de compras da semana")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { saveTemplateDialog = true },
                        enabled = days.any { it.meals.isNotEmpty() }
                    ) { Text("Salvar modelo") }
                    TextButton(onClick = { applyTemplateDialog = true }) {
                        Text("Modelos (${templates.size})")
                    }
                }
                TextButton(onClick = onPreferences) { Text("Despensa e preferências") }
                result?.let { LingoFeedbackBanner(message = it) }
            }
        }
        items(days, key = { it.date.toString() }) { day ->
            val mealsByCategory = remember(day.meals) { day.meals.associateBy { it.category } }
            LingoCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                LingoSectionHeader(title = day.date.format(dateFormat).replaceFirstChar { it.uppercase(pt) })
                categoryNames.forEach { (category, name) ->
                    val row = mealsByCategory[category]
                    if (row != null || category != "drink") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NutritionMark(mealSymbol(category), size = 30.dp)
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.labelMedium)
                                Text(row?.planned?.name ?: "Em aberto", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (row?.pinned == true) LingoBadge("Fixada", tone = LingoTone.Info)
                        }
                    }
                }
                if (day.meals.isNotEmpty()) {
                    Text(summaryLine(Nutrition.totals(day.meals.flatMap { it.planned.ingredients })),
                        style = MaterialTheme.typography.bodySmall)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onOpenDay(day.date) }) { Text("Abrir este dia") }
                    if (day.meals.isNotEmpty()) TextButton(onClick = {
                        copyFrom = day.date.toString()
                    }) { Text("Copiar para outra data") }
                }
            }
        }
    }
}

@Composable
internal fun PeriodStepper(start: LocalDate, end: LocalDate, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Período anterior")
        }
        Text(
            text = if (start == end) "${start.format(shortDate)}/${start.year}" else
                "${start.format(shortDate)}–${end.format(shortDate)}/${end.year}",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center
        )
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Próximo período")
        }
    }
}

@Composable
internal fun PlannerPreferenceScreen(diary: MealDiary, foods: List<Food>, onBack: () -> Unit) {
    var revision by remember { mutableIntStateOf(0) }
    val preferences = nutritionQuery(diary, revision = revision) { diary.preferences() }
    var group by rememberSaveable { mutableStateOf("foods") }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("breakfast") }
    var chooseCategory by remember { mutableStateOf(false) }
    val meals = if (group == "recipes") nutritionQuery(diary, category, revision = revision) { diary.options(category) }.orEmpty() else emptyList()
    if (preferences == null) {
        NutritionLoading()
        return
    }
    val filter = query.trim()
    Column(Modifier.fillMaxSize()) {
        LingoTopBar("Despensa e preferências", onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("Ingredientes indisponíveis e receitas excluídas ficam fora do sorteio. Favoritos e ingredientes disponíveis ganham prioridade.",
                    style = MaterialTheme.typography.bodySmall)
                SettingSwitch("Preferir maior variedade", preferences.settings.preferVariety) {
                    diary.savePlannerSettings(preferences.settings.copy(preferVariety = it))
                    revision++
                }
                SettingSwitch("Evitar as mesmas opções nos últimos sete dias", preferences.settings.avoidRecent) {
                    diary.savePlannerSettings(preferences.settings.copy(avoidRecent = it))
                    revision++
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(group == "foods", { group = "foods"; query = "" }, { Text("Despensa") })
                    FilterChip(group == "recipes", { group = "recipes"; query = "" }, { Text("Receitas") })
                }
                if (group == "recipes") Box {
                    OutlinedButton(onClick = { chooseCategory = true }) { Text(categoryNames.getValue(category)) }
                    DropdownMenu(chooseCategory, { chooseCategory = false }) {
                        categoryNames.forEach { (id, name) ->
                            DropdownMenuItem(text = { Text(name) }, onClick = { category = id; chooseCategory = false })
                        }
                    }
                }
                NutritionSearchField(query, { query = it }, if (group == "foods") "Buscar ingrediente" else "Buscar receita")
            }
            if (group == "foods") {
                val filtered = foods.filter { it.name.contains(filter, true) || it.synonyms.any { alias -> alias.contains(filter, true) } }
                if (filtered.isEmpty()) item { LingoEmptyState("Nenhum ingrediente encontrado.", "Tente outro termo ou limpe a busca.") }
                items(filtered, key = { it.id }) { food ->
                    PreferenceRow(food.name, availabilityName(preferences.ingredients[food.id]),
                        listOf(null, Availability.AVAILABLE, Availability.UNAVAILABLE).map { availabilityName(it) to it }) {
                        diary.setAvailability(food, it)
                        revision++
                    }
                }
            } else {
                val filtered = meals.filter { it.name.contains(filter, true) }
                if (filtered.isEmpty()) item { LingoEmptyState("Nenhuma receita encontrada.", "Tente outro termo ou limpe a busca.") }
                items(filtered, key = { it.id }) { meal ->
                    PreferenceRow(meal.name, recipePreferenceName(preferences.recipes[meal.id]),
                        listOf(null, RecipePreference.FAVORITE, RecipePreference.EXCLUDED).map { recipePreferenceName(it) to it }) {
                        diary.setRecipePreference(meal, it)
                        revision++
                    }
                }
            }
        }
    }
}

private fun availabilityName(value: Availability?) = when (value) {
    Availability.AVAILABLE -> "Disponível"
    Availability.UNAVAILABLE -> "Indisponível"
    null -> "Sem preferência"
}

private fun recipePreferenceName(value: RecipePreference?) = when (value) {
    RecipePreference.FAVORITE -> "Favorita"
    RecipePreference.EXCLUDED -> "Excluída do sorteio"
    null -> "Sem preferência"
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun <T> PreferenceRow(label: String, selection: String, choices: List<Pair<String, T>>, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Box {
            TextButton(onClick = { open = true }) { Text(selection) }
            DropdownMenu(open, { open = false }) {
                choices.forEach { (name, value) -> DropdownMenuItem(text = { Text(name) }, onClick = {
                    open = false
                    onSelect(value)
                }) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShoppingScreen(shop: PlannerShopping, start: LocalDate, onBack: () -> Unit) {
    var revision by remember { mutableIntStateOf(0) }
    val lines = nutritionQuery(shop, start, revision = revision) { shop.list(start) }
    if (lines == null) {
        NutritionLoading()
        return
    }
    var editing by remember { mutableStateOf<ShoppingLine?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var delete by remember { mutableStateOf<ShoppingLine?>(null) }
    delete?.let { line ->
        AlertDialog(onDismissRequest = { delete = null }, title = { Text("Remover item manual?") },
            text = { Text(line.label) }, confirmButton = {
                TextButton(onClick = { shop.remove(start, line); delete = null; revision++ }) { Text("Remover") }
            }, dismissButton = { TextButton(onClick = { delete = null }) { Text("Cancelar") } })
    }
    if (editing != null || adding) ShoppingEditor(editing, { editing = null; adding = false }) { name, category, mass, unit ->
        val line = editing
        if (line == null) shop.add(start, name, category, mass, unit)
        else shop.adjust(start, line, mass)
        editing = null
        adding = false
        revision++
    }
    Column(Modifier.fillMaxSize()) {
        LingoTopBar("Lista de compras", onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "header") {
                LingoCard(containerColor = LingoTokens.colors.surfaceCard) {
                    LingoSectionHeader(
                        title = "${start.format(shortDate)} a ${start.plusDays(6).format(shortDate)}",
                        subtitle = "${lines.count { it.checked }} de ${lines.size} itens marcados",
                        trailing = { NutritionMark(NutritionSymbol.BASKET) }
                    )
                    Text(
                        "Os itens calculados conservam o peso e o preparo da receita. Pesos de alimentos prontos não são convertidos para ingredientes crus.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    NutritionAction("Adicionar item", onClick = { adding = true })
                }
            }
            if (lines.isEmpty()) item(key = "empty") {
                LingoEmptyState(
                    title = "Lista sem itens",
                    message = "Planeje refeições na semana ou adicione itens manualmente."
                )
            }
            lines.groupBy { it.category }.forEach { (category, group) ->
                item { LingoSectionHeader(title = category) }
                items(group, key = { it.id }) { line ->
                    LingoCard(contentPadding = PaddingValues(6.dp)) {
                        NutritionChecklist(
                            label = "${line.label} · ${grams(line.amount)} ${line.unit}",
                            checked = line.checked,
                            onCheckedChange = { shop.toggle(start, line); revision++ },
                            supporting = line.preparation
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 8.dp)) {
                            TextButton(onClick = { editing = line }) { Text("Editar quantidade") }
                            if (line.manual) TextButton(onClick = { delete = line }) { Text("Retirar") }
                            if (line.adjusted) TextButton(onClick = { shop.reset(start, line); revision++ }) { Text("Recalcular") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoppingEditor(line: ShoppingLine?, onClose: () -> Unit, onSave: (String, String, Double, String) -> Unit) {
    var label by remember { mutableStateOf(line?.label.orEmpty()) }
    var category by remember { mutableStateOf(line?.category ?: "Outros") }
    var quantity by remember { mutableStateOf(line?.amount?.let(::grams).orEmpty()) }
    var unit by remember { mutableStateOf(line?.unit ?: "g") }
    val value = validMass(quantity)
    AlertDialog(onDismissRequest = onClose, title = { Text(if (line == null) "Novo item" else line.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (line == null) {
                    OutlinedTextField(label, { label = it.take(120) }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), label = { Text("Produto") })
                    OutlinedTextField(category, { category = it.take(60) }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), label = { Text("Categoria") })
                    OutlinedTextField(unit, { unit = it.take(24) }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), label = { Text("Unidade") })
                } else Text(line.unit)
                OutlinedTextField(quantity, { quantity = it.take(24) }, singleLine = true, label = { Text("Quantidade") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done))
            }
        }, confirmButton = {
            TextButton(enabled = label.isNotBlank() && category.isNotBlank() && unit.isNotBlank() && value != null,
                onClick = { value?.let { onSave(label, category, it, unit) } }) { Text("Salvar") }
        }, dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } })
}
