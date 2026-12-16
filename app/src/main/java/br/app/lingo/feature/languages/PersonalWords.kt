package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import br.app.lingo.core.*
import br.app.lingo.domain.learning.courseNames
import br.app.lingo.domain.lexical.Lexeme
import br.app.lingo.domain.lexical.Lexicon
import br.app.lingo.feature.memory.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun WordText(
    db: SQLiteDatabase, context: WordContext, text: String,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    revealExamples: Boolean = true,
    allowLookup: Boolean = true
) {
    val store = remember(db) { LexicalStore(db) }
    var words by remember(context, text) { mutableStateOf(emptyList<Lexeme>()) }
    var fresh by remember(context, text) { mutableStateOf(emptySet<String>()) }
    var selected by remember(context, text) { mutableStateOf<Lexeme?>(null) }
    LaunchedEffect(context, text) {
        val result = withContext(Dispatchers.IO) {
            val tokens = Lexicon.analyze(context.course, text)
            tokens to store.present(context, tokens)
        }
        words = result.first
        fresh = result.second
    }
    val highlight = MaterialTheme.colorScheme.primary
    val normal = LocalContentColor.current
    val annotated = remember(words, fresh, text, highlight, normal, allowLookup) {
        buildAnnotatedString {
            append(text)
            words.forEach { word ->
                val isNew = word.translation != null && word.id in fresh
                val linkStyle = SpanStyle(
                    color = if (isNew) highlight else normal,
                    fontWeight = if (isNew) FontWeight.ExtraBold else null,
                    textDecoration = if (isNew) TextDecoration.Underline else TextDecoration.None
                )
                if (!allowLookup) addStyle(linkStyle, word.start, word.end)
                else addLink(LinkAnnotation.Clickable(word.id, TextLinkStyles(style = linkStyle)) {
                    selected = word
                }, word.start, word.end)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(annotated, style = style, modifier = Modifier.semantics {
            if (allowLookup) customActions = words.distinctBy { it.id }.map { word ->
                val label = if (word.translation != null && word.id in fresh) "Palavra nova" else "Consultar"
                CustomAccessibilityAction("$label · ${word.form}") { selected = word; true }
            }
        })
        if (fresh.isNotEmpty()) {
            val count = if (fresh.size == 1) "1 nova" else "${fresh.size} novas"
            Text(if (allowLookup) "$count · toque para consultar" else "$count · consulte após revelar",
                style = MaterialTheme.typography.labelSmall, color = highlight)
        }
    }
    selected?.let { word ->
        WordDetails(db, context.course, word, text.takeUnless { "______" in it || " · " in it }, revealExamples) { selected = null }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WordDetails(db: SQLiteDatabase, course: String, word: Lexeme, phrase: String?,
                        examples: Boolean, close: () -> Unit) {
    val store = remember(db) { LexicalStore(db) }
    val scope = rememberCoroutineScope()
    var added by remember(word.id) { mutableStateOf(false) }
    var expanded by remember(word.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val sample = remember(word, phrase) {
        if (phrase != null && !EmbeddedSpeech.hasAsset(context, course, word.form) &&
            EmbeddedSpeech.hasAsset(context, course, phrase)) phrase else word.form
    }
    val player = rememberAudioPlayerController(course, sample)
    var unavailable by remember(sample) { mutableStateOf(false) }
    LaunchedEffect(course, word) {
        if (word.translation != null) withContext(Dispatchers.IO) { store.lookup(course, word.id) }
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(word.form, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                    Text(word.translation ?: "Tradução indisponível neste contexto", color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleLarge)
                }
                LingoPuppy(PuppyPose.STUDY, Modifier.size(66.dp))
            }
            if (word.grammar.isNotBlank()) Text(word.grammar, style = MaterialTheme.typography.labelLarge)
            if (word.translation != null) Text("Lingo · glossário do curso", style = MaterialTheme.typography.labelSmall)
            if (!word.lemma.equals(word.form, true)) Text("Forma de base · ${word.lemma}")
            if (examples && (word.example != null || word.alternative != null)) {
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Menos detalhes" else "Mais detalhes") }
                if (expanded) {
                    word.alternative?.let { Text(it) }
                    word.example?.let { Text(it, fontWeight = FontWeight.Bold) }
                    word.examplePt?.let { Text(it) }
                }
            }
            if (player.canPlay && !unavailable) {
                OutlinedButton(onClick = { player.play(1f) { unavailable = true } }) {
                    Text(if (sample == word.form) "Ouvir" else "Ouvir na frase")
                }
            }
            if (word.translation != null) LingoAction(
                text = if (added) "Salva no vocabulário" else "Adicionar ao vocabulário",
                enabled = !added, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { store.add(course, word) }
                        added = true
                    }
                }
            )
            TextButton(onClick = close, modifier = Modifier.fillMaxWidth()) { Text("Fechar") }
        }
    }
}

@Composable
internal fun PersonalWordsScreen(db: SQLiteDatabase, course: String, onBack: () -> Unit) {
    var language by rememberSaveable { mutableStateOf(course) }
    var unit by rememberSaveable(language) { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val store = remember(db) { LexicalStore(db) }
    var selected by remember { mutableStateOf<Lexeme?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var cards by remember { mutableStateOf(emptyList<WordReview>()) }
    var index by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var units by remember(language) { mutableStateOf(emptyList<String>()) }
    var words by remember(language, unit) { mutableStateOf(emptyList<FoundWord>()) }
    LaunchedEffect(language) {
        val current = language
        units = withContext(Dispatchers.IO) {
            db.rawQuery("""SELECT DISTINCT u.unit FROM lexical_unit u JOIN lexical_word w USING(course,id)
                WHERE u.course=? AND u.unit<>'' AND w.translation IS NOT NULL ORDER BY u.unit""",
                arrayOf(current)).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        }
    }
    LaunchedEffect(language, unit, revision) {
        val current = language
        val selectedUnit = unit
        words = withContext(Dispatchers.IO) { store.words(current, selectedUnit) }
    }
    val shown = remember(words, filter) {
        words.filter {
            when (filter) {
                1 -> it.reviews == 0
                2 -> ' ' in it.lexeme.lemma
                3 -> it.lapses >= 2
                else -> true
            }
        }
    }
    fun finish() {
        cards = emptyList()
        index = 0
        revision++
    }
    BackHandler { if (cards.isEmpty()) onBack() else finish() }
    val review = cards.getOrNull(index)
    if (review != null) {
        FlashcardView(db, review.card, index + 1, cards.size, ::finish,
            onRate = { grade, reviews -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { store.rate(review, grade, reviews) } },
            onNext = { if (index + 1 < cards.size) index++ else finish() })
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TextButton(onClick = onBack) { Text("Voltar à trilha") }
            Text("Palavras encontradas", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                courseNames.forEach { (id, title) -> FilterChip(language == id, { language = id; unit = null }, { Text(title) }) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Recentes", "Sem revisão", "Expressões", "Dificuldades").forEachIndexed { i, title ->
                    FilterChip(filter == i, { filter = i }, { Text(title) })
                }
            }
            if (units.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(unit == null, { unit = null }, { Text("Todas as unidades") })
                units.forEach { title -> FilterChip(unit == title, { unit = title }, { Text(title) }) }
            }
        }
        if (shown.isEmpty()) item { Text("Nenhuma palavra encontrada com estes filtros.") }
        val eligible = shown.filter { it.lexeme.translation != null }
        if (eligible.isNotEmpty()) item {
            LingoAction("Revisar palavras", modifier = Modifier.fillMaxWidth(), onClick = {
                val target = language
                scope.launch {
                    val queue = withContext(Dispatchers.IO) {
                        reviewQueue(eligible, System.currentTimeMillis()) { store.preview(target, it) }
                    }
                    if (target == language) cards = queue
                }
            })
        }
        items(shown, key = { it.lexeme.id }) { found ->
            Surface(onClick = { selected = found.lexeme }, shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(found.lexeme.form, style = MaterialTheme.typography.titleMedium)
                    Text(found.lexeme.translation ?: "Sem tradução revisada")
                    val contacts = if (found.exposures == 1) "1 exposição" else "${found.exposures} exposições"
                    val queries = if (found.lookups == 1) "1 consulta" else "${found.lookups} consultas"
                    Text("${found.status} · $contacts · $queries",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    selected?.let { WordDetails(db, language, it, null, true) { selected = null; revision++ } }
}
