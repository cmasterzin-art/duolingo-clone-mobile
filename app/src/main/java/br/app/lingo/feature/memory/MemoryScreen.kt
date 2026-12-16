package br.app.lingo.feature.memory

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import br.app.lingo.core.dbQuery
import br.app.lingo.domain.learning.courseNames
import br.app.lingo.domain.learning.grammarNotes
import br.app.lingo.domain.learning.lessonsById
import br.app.lingo.domain.memory.MemoryStage
import br.app.lingo.domain.memory.MemoryState
import br.app.lingo.domain.memory.VocabularyEntry
import br.app.lingo.domain.memory.memorySearchText
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoCard
import br.app.lingo.core.PuppyPose
import br.app.lingo.feature.languages.LearningIntro
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.SpeechControls
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class VocabularyFilter(val label: String) {
    ALL("Tudo"), DUE("Pendentes"), WEAK("Com erros"), FAVORITES("Favoritos"), PERSONAL("Pessoal")
}

private fun conceptLabel(conceptId: String): String =
    grammarNotes.firstOrNull { it.id == conceptId }?.title ?: conceptId

@Composable
fun MemoryScreen(db: SQLiteDatabase, courseId: String? = null, onBack: () -> Unit) {
    val store = remember(db) { MemoryStore(db) }
    val initialCourse = dbQuery(store, courseId) { courseId ?: LearningStore(db).selectedCourse() } ?: return
    var course by rememberSaveable { mutableStateOf(initialCourse) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(VocabularyFilter.ALL) }
    var selectedUnit by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedConcept by rememberSaveable { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    val language = course
    val data = dbQuery(store, language, revision = revision) {
        store.cards(language) to store.weakConceptIds(language)
    } ?: return
    var cards by remember(data) { mutableStateOf(data.first) }
    val weakConcepts = data.second
    val units = remember(cards) { store.availableUnits(cards) }
    val concepts = remember(cards, selectedUnit, weakConcepts) {
        val scoped = if (selectedUnit == null) cards else cards.filter { it.entry.unit == selectedUnit }
        val allConcepts = store.availableConcepts(scoped)
        val weakFirst = allConcepts.filter { it in weakConcepts }
        val others = allConcepts.filter { it !in weakConcepts }
        (weakFirst + others).take(16)
    }
    var editor by remember { mutableStateOf<VocabularyEntry?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var queue by rememberSaveable { mutableStateOf<List<String>>(arrayListOf()) }
    var position by rememberSaveable { mutableIntStateOf(0) }

    var rating by remember { mutableStateOf(false) }
    val current = cards.find { it.entry.id == selected }
    val inReview = queue.isNotEmpty()
    fun close() {
        if (rating) return
        when {
            editor != null -> editor = null
            inReview -> { queue = arrayListOf(); position = 0 }
            selected != null -> selected = null
            else -> onBack()
        }
    }
    fun start(reviewCards: List<CardMemory>) {
        queue = ArrayList(reviewCards.map { it.entry.id })
        position = 0
    }
    BackHandler(onBack = ::close)

    when {
        editor != null -> {
            VocabularyEditor(requireNotNull(editor), onBack = ::close) { entry ->
                store.savePersonal(entry)
                editor = null
                selected = entry.id
                revision++
            }
        }
        inReview -> {
            val cardPosition = position
            val active = cards.find { it.entry.id == queue.getOrNull(cardPosition) }
            if (active == null) {
                LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val countLabel = if (position == 1) "cartão" else "cartões"
                    item { LearningIntro("Revisão concluída", "Você revisou $position $countLabel.", PuppyPose.CELEBRATE) }
                    item { LingoAction("Voltar ao vocabulário", onClick = ::close) }
                }
            } else {
                FlashcardView(
                    db = db,
                    card = active,
                    position = cardPosition + 1,
                    size = queue.size,
                    onBack = ::close,
                    onRate = { grade, observed ->
                        rating = true
                        try {
                            val updated = withContext(Dispatchers.IO) {
                                store.rate(active.entry, grade, expectedReviews = observed)
                            }
                            cards = cards.map { if (it.entry.id == active.entry.id) it.copy(state = updated) else it }
                            updated
                        } finally {
                            rating = false
                        }
                    },
                    onNext = {
                        if (position == cardPosition) {
                            position = cardPosition + 1
                        }
                    }
                )
            }
        }
        current != null -> VocabularyDetail(
            card = current,
            history = dbQuery(store, current.entry.id, current.state.reviews) { store.history(current.entry) }.orEmpty(),
            onBack = ::close,
            onReview = { start(listOf(current)) },
            onFavorite = { store.setFavorite(current.entry, !current.favorite); revision++ },
            onEdit = { editor = current.entry },
            onDuplicate = { editor = current.entry.copy(id = store.newPersonal(course).id, lessonId = null) }
        )
        else -> {
            var clockTick by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(30_000L)
                    clockTick++
                }
            }
            // Filtering the complete queue preserves the store's priority and tie-breaks.
            val snapshot = cards
            val queueKey = remember(snapshot) { Any() }
            val ordered = dbQuery(store, language, queueKey, revision = clockTick) {
                store.queue(snapshot, includeUpcoming = true)
            }.orEmpty()
            val scheduled = remember(ordered, clockTick) {
                val now = Instant.now()
                ordered.filter { card -> card.state.due?.let { it <= now } != false }
            }
            val scheduledIds = remember(scheduled) { scheduled.mapTo(HashSet()) { it.entry.id } }
            val upcoming = remember(ordered, scheduledIds) {
                ordered.filter { it.state.due != null && it.entry.id !in scheduledIds }.take(12)
            }
            val pending = remember(scheduled) { scheduled.count { it.state.due != null } }
            val searchable = remember(cards, scheduledIds, query, filter, selectedUnit, selectedConcept, weakConcepts) {
                val text = memorySearchText(query.trim())
                cards.filter { card ->
                    val entry = card.entry
                    val matchesText = text.isEmpty() || listOf(entry.term, entry.translation, entry.example, entry.grammar, entry.unit, entry.conceptId)
                        .any { text in memorySearchText(it) }
                    val matchesUnit = selectedUnit == null || entry.unit == selectedUnit
                    val matchesConcept = selectedConcept == null || entry.conceptId == selectedConcept
                    matchesText && matchesUnit && matchesConcept && when (filter) {
                        VocabularyFilter.ALL -> true
                        VocabularyFilter.DUE -> card.state.due != null && entry.id in scheduledIds
                        VocabularyFilter.WEAK -> entry.conceptId.isNotBlank() && entry.conceptId in weakConcepts
                        VocabularyFilter.FAVORITES -> card.favorite
                        VocabularyFilter.PERSONAL -> entry.isPersonal
                    }
                }
            }
            val weakCards = remember(ordered, weakConcepts) {
                ordered.filter { it.entry.conceptId.isNotBlank() && it.entry.conceptId in weakConcepts }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                item {
                    MemoryHeader("Vocabulário e revisão", onBack)
                    ChipRows(courseNames.keys.toList(), course, { courseNames.getValue(it) }) {
                        course = it
                        selectedUnit = null
                        selectedConcept = null
                    }
                    val newCards = remember(cards) { cards.count { it.state.stage == MemoryStage.NEW } }
                    val learning = remember(cards) {
                        cards.count { it.state.stage == MemoryStage.LEARNING || it.state.stage == MemoryStage.RELEARNING }
                    }
                    LearningIntro(
                        "Revisão adaptativa",
                        "$pending pendentes · $newCards novas · $learning em aprendizado",
                        PuppyPose.REVIEW
                    )
                    LingoAction(
                        "Revisar pendentes e novas",
                        onClick = { start(scheduled.take(12)) },
                        enabled = scheduled.isNotEmpty(),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    if (weakCards.isNotEmpty()) {
                        OutlinedButton(onClick = { start(weakCards.take(12)) }) {
                            Text("Revisar conceitos com erros (${weakCards.size})")
                        }
                    }
                    if (selectedUnit != null || selectedConcept != null) {
                        OutlinedButton(
                            onClick = {
                                val ids = searchable.mapTo(HashSet()) { it.entry.id }
                                start(ordered.filter { it.entry.id in ids }.take(12))
                            },
                            enabled = ordered.isNotEmpty() && searchable.isNotEmpty()
                        ) {
                            Text("Revisar filtro atual (${searchable.size.coerceAtMost(12)})")
                        }
                    }
                    OutlinedButton(
                        onClick = { start(upcoming) },
                        enabled = upcoming.isNotEmpty()
                    ) {
                        Text("Antecipar revisão")
                    }
                    Text("Uma data sugerida ajuda a organizar o estudo. Você pode abrir qualquer cartão a qualquer momento.",
                        style = MaterialTheme.typography.bodySmall)
                }
                item {
                    HorizontalDivider()
                    Text("Dicionário", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        query, { query = it }, Modifier.fillMaxWidth(),
                        label = { Text("Buscar expressão") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        trailingIcon = {
                            if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Limpar busca")
                            }
                        }
                    )
                    ChipRows(VocabularyFilter.entries, filter, { it.label }) { filter = it }
                    if (units.isNotEmpty()) {
                        Text("Unidade", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedUnit == null,
                                    onClick = { selectedUnit = null },
                                    label = { Text("Todas") }
                                )
                            }
                            items(units, key = { it }) { unit ->
                                FilterChip(
                                    selected = selectedUnit == unit,
                                    onClick = { selectedUnit = if (selectedUnit == unit) null else unit },
                                    label = { Text(unit) }
                                )
                            }
                        }
                    }
                    if (concepts.isNotEmpty()) {
                        Text("Conceito", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedConcept == null,
                                    onClick = { selectedConcept = null },
                                    label = { Text("Todos") }
                                )
                            }
                            items(concepts, key = { it }) { concept ->
                                val tag = if (concept in weakConcepts) " · erro" else ""
                                FilterChip(
                                    selected = selectedConcept == concept,
                                    onClick = { selectedConcept = if (selectedConcept == concept) null else concept },
                                    label = { Text(conceptLabel(concept) + tag) }
                                )
                            }
                        }
                    }
                    TextButton(onClick = { editor = store.newPersonal(course) }) { Text("Adicionar expressão") }
                    if (searchable.isEmpty()) {
                        LingoCard { Text("Nenhuma expressão corresponde ao filtro.") }
                    }
                }
                items(searchable, key = { it.entry.id }) { card ->
                    Surface(
                        onClick = { selected = card.entry.id },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(card.entry.term, style = MaterialTheme.typography.titleMedium)
                            Text(card.entry.translation, style = MaterialTheme.typography.bodyMedium)
                            val meta = buildList {
                                add(card.state.stage.label)
                                if (card.entry.unit.isNotBlank()) add(card.entry.unit)
                                if (card.entry.conceptId in weakConcepts) add("Reforço")
                                if (card.favorite) add("Favorito")
                            }.joinToString(" · ")
                            Text(meta, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VocabularyDetail(
    card: CardMemory,
    history: List<ReviewHistory>,
    onBack: () -> Unit,
    onReview: () -> Unit,
    onFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit
) {
    val entry = card.entry
    val evaluations = remember(history) {
        val duplicates = mutableMapOf<ReviewHistory, Int>()
        history.map { row ->
            val occurrence = duplicates.getOrDefault(row, 0)
            duplicates[row] = occurrence + 1
            "${row.at}-${row.source}-${row.grade}-$occurrence" to row
        }
    }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { MemoryHeader("Ficha de vocabulário", onBack) }
        item {
            Text(entry.term, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Text(entry.translation, style = MaterialTheme.typography.bodyLarge)
            if (entry.grammar.isNotBlank()) Text(entry.grammar, style = MaterialTheme.typography.labelLarge)
            val lesson = entry.lessonId?.let(lessonsById::get)
            val origin = lesson?.let { "${it.unit} · ${it.title}" }
                ?: entry.unit.ifBlank { if (entry.isPersonal) "Expressão pessoal" else "Vocabulário do curso" }
            Text(origin)
            if (entry.conceptId.isNotBlank()) {
                Text("Conceito: ${conceptLabel(entry.conceptId)}", style = MaterialTheme.typography.labelMedium)
            }
            SpeechControls(entry.course, entry.term)
        }
        if (entry.example.isNotBlank()) item {
            Text("Exemplo", style = MaterialTheme.typography.titleMedium)
            Text(entry.example)
            if (entry.exampleTranslation.isNotBlank()) Text(entry.exampleTranslation)
        }
        item {
            Text(memoryStatus(card.state), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onReview) { Text("Revisar este cartão") }
            OutlinedButton(onClick = onFavorite) {
                Text(if (card.favorite) "Retirar dos favoritos" else "Favoritar")
            }
            if (entry.isPersonal) TextButton(onClick = onEdit) { Text("Editar observações e exemplo") }
            TextButton(onClick = onDuplicate) { Text("Duplicar no meu dicionário") }
            Text("Últimas avaliações", style = MaterialTheme.typography.titleMedium)
            if (!entry.isPersonal) Text("Nos exercícios vinculados, acertos registram “Bom” e erros registram “Errei”.",
                style = MaterialTheme.typography.bodySmall)
            if (history.isEmpty()) Text("Este cartão ainda não recebeu avaliações.")
        }
        items(evaluations, key = { it.first }) { (_, evaluation) ->
            Text("${evaluation.grade.label} · ${memoryTime(evaluation.at)} · " +
                if (evaluation.source == ReviewSource.EXERCISE) "Exercício" else "Flashcard")
        }
    }
}

internal fun memoryStatus(state: MemoryState): String {
    val reviews = "${state.reviews} avaliações · ${state.lapses} esquecimentos"
    return state.due?.let { "${state.stage.label} · $reviews\nPróxima sugestão · ${memoryTime(it)}" }
        ?: "${state.stage.label} · sem data sugerida"
}

internal fun memoryTime(value: java.time.Instant): String =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"))
        .withZone(ZoneId.systemDefault()).format(value)

@Composable
internal fun MemoryHeader(title: String, onBack: () -> Unit) {
    TextButton(onClick = onBack) { Text("‹ Voltar") }
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
}
