package br.app.lingo.feature.memory

import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.PuppyPose
import br.app.lingo.domain.learning.GradeResult
import br.app.lingo.domain.learning.PedagogicalGrader
import br.app.lingo.domain.memory.MemoryState
import br.app.lingo.domain.memory.ReviewGrade
import br.app.lingo.domain.memory.VocabularyEntry
import br.app.lingo.feature.languages.SpeechControls
import br.app.lingo.feature.languages.WordContext
import br.app.lingo.feature.languages.WordText
import br.app.lingo.feature.speaking.SpeakingAnswerPanel
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

private enum class PromptMode(val label: String) {
    IMAGE("Imagem"),
    REVERSE("PT → Idioma"),
    AUDIO("Áudio → Palavra"),
    CONTEXT("Contexto"),
    DIRECT("Reconhecimento")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChipRows(values: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        for (value in values) key(value) {
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label(value)) })
        }
    }
}

@Composable
internal fun FlashcardView(
    db: SQLiteDatabase,
    card: CardMemory,
    position: Int,
    size: Int,
    onBack: () -> Unit,
    onRate: suspend (ReviewGrade, Int) -> MemoryState,
    onNext: () -> Unit
) {
    val entry = card.entry
    val visit = rememberSaveable(entry.id, position) { "card:" + UUID.randomUUID() }
    val context = WordContext(entry.course, visit, entry.unit.ifBlank { "Vocabulário" })
    val visualConcept = remember(entry.id, entry.term) { VocabularyIllustrationCatalog.conceptFor(entry) }
    val offeredModes = remember(entry.id, visualConcept, entry.example) {
        buildList {
            if (visualConcept != null) add(PromptMode.IMAGE)
            add(PromptMode.REVERSE)
            add(PromptMode.AUDIO)
            if (entry.example.isNotBlank()) add(PromptMode.CONTEXT)
            add(PromptMode.DIRECT)
        }
    }
    var mode by rememberSaveable(entry.id, position) {
        mutableStateOf(if (visualConcept != null) PromptMode.IMAGE else PromptMode.REVERSE)
    }
    if (mode !in offeredModes) mode = offeredModes.first()

    var answerVisible by rememberSaveable(entry.id, position) { mutableStateOf(false) }
    var typedRecall by rememberSaveable(entry.id, position, mode) { mutableStateOf("") }
    var useVoiceRecall by rememberSaveable(entry.id, position) { mutableStateOf(false) }
    var recallCheck by remember(entry.id, position, mode) { mutableStateOf<GradeResult?>(null) }

    val observed = rememberSaveable(entry.id, position) { card.state.reviews }
    var gradedDue by rememberSaveable(entry.id, position) {
        mutableStateOf(card.state.due?.takeIf { card.state.reviews > observed }?.toEpochMilli())
    }
    val scope = rememberCoroutineScope()
    var saving by remember(entry.id, position) { mutableStateOf(false) }
    var saveFailed by remember(entry.id, position) { mutableStateOf(false) }
    val colors = LingoTokens.colors
    val activeProductionMode = mode != PromptMode.DIRECT

    fun checkActiveRecall() {
        if (typedRecall.isBlank()) {
            answerVisible = true
            return
        }
        recallCheck = PedagogicalGrader.gradeText(
            courseId = entry.course,
            expectedPrimary = entry.term,
            alternatives = emptyList(),
            userInput = typedRecall,
            isDictation = (mode == PromptMode.AUDIO)
        )
        answerVisible = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            MemoryHeader("Cartões de recuperação ativa", onBack)
            Text("Cartão $position de $size", style = MaterialTheme.typography.labelLarge)
            LingoProgress((position - if (gradedDue != null) 0 else 1).toFloat() / size, Modifier.padding(vertical = 6.dp))
            ChipRows(offeredModes, mode, { it.label }) {
                if (!saving && gradedDue == null) {
                    mode = it
                    answerVisible = false
                    recallCheck = null
                    typedRecall = ""
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = if (mode == PromptMode.IMAGE) Alignment.CenterHorizontally else Alignment.Start
                ) {
                    when (mode) {
                        PromptMode.IMAGE -> {
                            visualConcept?.let { ConcreteConceptIllustration(it) }
                            Text(
                                "Como se diz isto em ${if (entry.course == "en") "inglês" else "espanhol"}?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        PromptMode.REVERSE -> {
                            LingoPuppy(pose = PuppyPose.REVIEW, modifier = Modifier.size(56.dp))
                            Text("Produza no idioma estudado:", style = MaterialTheme.typography.labelLarge)
                            Text(entry.translation, style = MaterialTheme.typography.headlineSmall)
                        }
                        PromptMode.AUDIO -> {
                            LingoPuppy(pose = PuppyPose.REVIEW, modifier = Modifier.size(56.dp))
                            Text("Ouça e escreva ou fale a palavra:", style = MaterialTheme.typography.labelLarge)
                            SpeechControls(entry.course, entry.term)
                        }
                        PromptMode.CONTEXT -> {
                            LingoPuppy(pose = PuppyPose.REVIEW, modifier = Modifier.size(56.dp))
                            ContextPrompt(entry)
                        }
                        PromptMode.DIRECT -> {
                            LingoPuppy(pose = PuppyPose.REVIEW, modifier = Modifier.size(56.dp))
                            Text("Qual é a tradução?", style = MaterialTheme.typography.labelLarge)
                            WordText(db, context, entry.term, MaterialTheme.typography.headlineSmall, allowLookup = answerVisible)
                        }
                    }
                }
            }
        }

        // Active production box (written or oral) without pre-baked multiple choice alternatives
        if (!answerVisible && activeProductionMode) {
            item {
                if (useVoiceRecall) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeakingAnswerPanel(
                            courseId = entry.course,
                            activityKey = "flash_${entry.id}_$position",
                            referenceHint = entry.term,
                            onTranscriptReady = { typedRecall = it },
                            onSwitchToText = { useVoiceRecall = false }
                        )
                        if (typedRecall.isNotBlank()) {
                            OutlinedTextField(
                                value = typedRecall,
                                onValueChange = { typedRecall = it },
                                label = { Text("Texto captado") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LingoAction(
                                text = if (typedRecall.isBlank()) "Mostrar resposta" else "Conferir",
                                onClick = ::checkActiveRecall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = typedRecall,
                            onValueChange = { typedRecall = it },
                            label = { Text("Digite a palavra ou expressão (produção livre)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { checkActiveRecall() })
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LingoAction(
                                text = if (typedRecall.isBlank()) "Mostrar resposta" else "Conferir",
                                onClick = ::checkActiveRecall,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = { useVoiceRecall = true }) {
                                Text("Falar")
                            }
                        }
                    }
                }
            }
        } else if (!answerVisible) {
            item {
                LingoAction("Mostrar resposta", onClick = { answerVisible = true })
            }
        }

        if (answerVisible) item {
            recallCheck?.let { check ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (check.accepted) colors.grass.copy(alpha = 0.14f) else colors.warning.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (check.accepted) "Lembrança confirmada!" else "Compare sua tentativa com a resposta",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(check.explanation, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Text("Resposta", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            val answer = if (mode == PromptMode.DIRECT) entry.translation else entry.term
            if (mode == PromptMode.DIRECT) {
                Text(answer, style = MaterialTheme.typography.headlineSmall)
            } else {
                WordText(db, context, answer, MaterialTheme.typography.headlineSmall)
                Text(entry.translation, style = MaterialTheme.typography.bodyLarge)
            }
            if (entry.grammar.isNotBlank()) Text(entry.grammar, style = MaterialTheme.typography.labelLarge)
            if (entry.example.isNotBlank()) WordText(db, context, entry.example)
            if (entry.exampleTranslation.isNotBlank()) Text(entry.exampleTranslation)
            if (mode != PromptMode.AUDIO) SpeechControls(entry.course, entry.term)
        }

        val due = gradedDue
        if (answerVisible && due == null) item {
            Text("Como foi lembrar? (FSRS-6)", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            if (saveFailed) Text("Não foi possível salvar a avaliação. Tente novamente.", color = MaterialTheme.colorScheme.error)
            for (pair in ReviewGrade.entries.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (grade in pair) {
                        OutlinedButton(enabled = !saving, onClick = {
                            if (saving || gradedDue != null) return@OutlinedButton
                            saving = true
                            saveFailed = false
                            scope.launch {
                                try {
                                    gradedDue = onRate(grade, observed).due?.toEpochMilli()
                                } catch (_: android.database.sqlite.SQLiteException) {
                                    saveFailed = true
                                } finally {
                                    saving = false
                                }
                            }
                        }, modifier = Modifier.weight(1f)) { Text(grade.label) }
                    }
                }
            }
        } else if (due != null) item {
            Text("Próxima sugestão · ${memoryTime(Instant.ofEpochMilli(due))}")
            LingoAction(if (position == size) "Concluir revisão" else "Próximo cartão", onClick = onNext)
        }
    }
}

@Composable
private fun ContextPrompt(entry: VocabularyEntry) {
    val phrase = entry.example
    val offset = phrase.indexOf(entry.term, ignoreCase = true)
    if (offset >= 0 && phrase.length - entry.term.length > 4) {
        Text("Que expressão completa a frase?", style = MaterialTheme.typography.labelLarge)
        Text(
            phrase.replaceRange(offset, offset + entry.term.length, "_____"),
            style = MaterialTheme.typography.headlineSmall
        )
        if (entry.exampleTranslation.isNotBlank()) Text(entry.exampleTranslation)
    } else {
        Text("Reconheça a expressão na situação apresentada.", style = MaterialTheme.typography.labelLarge)
        Text(entry.exampleTranslation.ifBlank { entry.translation }, style = MaterialTheme.typography.headlineSmall)
        if (entry.grammar.isNotBlank()) Text(entry.grammar)
    }
}

@Composable
internal fun VocabularyEditor(initial: VocabularyEntry, onBack: () -> Unit, onSave: (VocabularyEntry) -> Unit) {
    var term by rememberSaveable(initial.id) { mutableStateOf(initial.term) }
    var translation by rememberSaveable(initial.id) { mutableStateOf(initial.translation) }
    var grammar by rememberSaveable(initial.id) { mutableStateOf(initial.grammar) }
    var example by rememberSaveable(initial.id) { mutableStateOf(initial.example) }
    var exampleTranslation by rememberSaveable(initial.id) { mutableStateOf(initial.exampleTranslation) }
    var error by rememberSaveable(initial.id) { mutableStateOf<String?>(null) }
    val valid = term.isNotBlank() && translation.isNotBlank()
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { MemoryHeader("Expressão pessoal", onBack) }
        item { VocabularyField("Expressão", term, 160) { term = it; error = null } }
        item { VocabularyField("Tradução", translation, 160) { translation = it; error = null } }
        item { VocabularyField("Classe gramatical ou observação", grammar, 100) { grammar = it } }
        item { VocabularyField("Exemplo no idioma estudado", example, 280) { example = it } }
        item { VocabularyField("Tradução do exemplo", exampleTranslation, 280) { exampleTranslation = it } }
        item {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = {
                try {
                    onSave(
                        initial.copy(
                            term = term.trim(),
                            translation = translation.trim(),
                            grammar = grammar.trim(),
                            example = example.trim(),
                            exampleTranslation = exampleTranslation.trim()
                        )
                    )
                } catch (invalid: IllegalArgumentException) {
                    error = invalid.message ?: "Confira os dados da expressão."
                }
            }, enabled = valid) { Text("Salvar expressão") }
        }
    }
}

@Composable
private fun VocabularyField(label: String, value: String, max: Int, onChange: (String) -> Unit) {
    OutlinedTextField(
        value,
        { if (it.length <= max) onChange(it) },
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true
    )
}
