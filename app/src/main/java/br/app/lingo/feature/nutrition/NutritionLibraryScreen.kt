package br.app.lingo.feature.nutrition

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoEmptyState
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTone
import br.app.lingo.core.LingoTopBar
import br.app.lingo.domain.nutrition.Meal
import java.text.Normalizer

@Composable
internal fun NutritionSearchField(value: String, onChange: (String) -> Unit, label: String) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) {
                Icon(Icons.Default.Close, contentDescription = "Limpar busca")
            }
        }
    )
}

private val searchMarks = Regex("\\p{M}+")
private fun searchKey(value: String) = searchMarks.replace(Normalizer.normalize(value, Normalizer.Form.NFD), "").lowercase(pt)

internal data class MealCatalogData(val meals: List<Meal>, val favorites: Map<String, RecipePreference>)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NutritionLibraryScreen(
    catalog: MealCatalogData,
    onDetails: (Meal) -> Unit,
    onFoods: () -> Unit,
    onRecipes: () -> Unit,
    onCompare: () -> Unit,
    onMeasures: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var showTools by rememberSaveable { mutableStateOf(false) }
    val matches = remember(catalog, category, favoritesOnly, query) {
        val match = searchKey(query.trim())
        catalog.meals.filter {
            (category == null || it.category == category) &&
                (!favoritesOnly || catalog.favorites[it.id] == RecipePreference.FAVORITE) &&
                (match.isEmpty() || searchKey(it.name).contains(match) || it.ingredients.any { part -> searchKey(part.food.name).contains(match) })
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        item(key = "title") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Biblioteca alimentar",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() }
                )
                TextButton(onClick = { showTools = !showTools }) {
                    Text(if (showTools) "Ocultar ferramentas" else "Ferramentas")
                }
            }
            if (showTools) {
                LingoCard {
                    LingoSectionHeader(title = "Alimentos e receitas")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onFoods) { Text("Alimentos") }
                        OutlinedButton(onClick = onRecipes) { Text("Minhas receitas") }
                        TextButton(onClick = onCompare) { Text("Comparar alimentos") }
                        TextButton(onClick = onMeasures) { Text("Medidas caseiras e pessoais") }
                    }
                }
            }
        }
        item(key = "search") {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                NutritionSearchField(query, { query = it.take(120) }, "Buscar refeição ou ingrediente")
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = category == null, onClick = { category = null }, label = { Text("Todas") })
                    FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Favoritos") })
                    categoryNames.keys.forEach { id ->
                        FilterChip(
                            selected = category == id,
                            onClick = { category = id.takeUnless { category == id } },
                            label = { Text(libraryCategoryLabel(id)) }
                        )
                    }
                }
            }
        }
        if (matches.isEmpty()) item(key = "empty") {
            LingoEmptyState(
                title = "Nenhuma refeição encontrada.",
                message = "Experimente outra categoria ou termo de busca.",
                actionLabel = "Limpar filtros",
                onAction = {
                    query = ""
                    category = null
                    favoritesOnly = false
                }
            )
        }
        items(matches, key = { it.id }) { meal ->
            MealChoiceCard(meal, catalog.favorites[meal.id] == RecipePreference.FAVORITE) { onDetails(meal) }
        }
    }
}

private fun libraryCategoryLabel(category: String): String = when (category) {
    "drink" -> "Bebidas"
    "snack" -> "Lanches"
    else -> categoryNames.getValue(category)
}

@Composable
internal fun MealChoiceCard(meal: Meal, favorite: Boolean, onClick: () -> Unit) {
    LingoCard(onClick = onClick, containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            NutritionMark(mealSymbol(meal.category), size = 36.dp)
            Column(Modifier.weight(1f)) {
                Text(meal.name, style = MaterialTheme.typography.titleMedium)
                Text(categoryNames.getValue(meal.category), style = MaterialTheme.typography.bodySmall)
            }
            if (favorite) LingoBadge("Favorita", tone = LingoTone.Accent)
        }
    }
}

@Composable
internal fun MealChoices(
    title: String,
    category: String,
    options: List<Meal>,
    favorites: Map<String, RecipePreference>,
    onBack: () -> Unit,
    onSelect: (Meal) -> Unit
) {
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    val candidates = remember(options, favorites, favoritesOnly) {
        options.filter { !favoritesOnly || favorites[it.id] == RecipePreference.FAVORITE }
    }
    Column(Modifier.fillMaxSize()) {
        LingoTopBar(title, onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "title") {
                Text(categoryNames.getValue(category), style = MaterialTheme.typography.titleMedium)
                FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly }, label = { Text("Favoritos") })
            }
            if (candidates.isEmpty()) item(key = "empty") { LingoEmptyState("Nenhuma opção nesta lista.", "Confira os filtros e as receitas disponíveis.") }
            items(candidates, key = { it.id }) { meal ->
                MealChoiceCard(meal, favorites[meal.id] == RecipePreference.FAVORITE) { onSelect(meal) }
            }
        }
    }
}
