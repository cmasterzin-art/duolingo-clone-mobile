package br.app.lingo.feature.memory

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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.PuppyPose
import br.app.lingo.domain.memory.MemoryState
import br.app.lingo.domain.memory.ReviewGrade
import br.app.lingo.domain.memory.VocabularyEntry
import br.app.lingo.feature.languages.SpeechControls
import java.time.Instant

private enum class PromptMode(val label: String) {
    DIRECT("Tradução"), REVERSE("Inversa"), CONTEXT("Contexto"), AUDIO("Escuta")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChipRows(values: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        for (value in values) {
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label(value)) })
        }
    }
}

@Composable
internal fun FlashcardView(
    card: CardMemory,
    position: Int,
    size: Int,
    onBack: () -> Unit,
    onRate: (ReviewGrade, Int) -> MemoryState,
    onNext: () -> Unit
) {
    val entry = card.entry
    var mode by rememberSaveable(entry.id, position) { mutableStateOf(PromptMode.DIRECT) }
    var answerVisible by rememberSaveable(entry.id, position) { mutableStateOf(false) }
    var gradedDue by rememberSaveable(entry.id, position) { mutableStateOf<Long?>(null) }
    val offeredModes = if (entry.example.isBlank()) PromptMode.entries - PromptMode.CONTEXT else PromptMode.entries
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            MemoryHeader("Revisão por cartões", onBack)
            Text("Cartão $position de $size", style = MaterialTheme.typography.labelLarge)
            LingoProgress((position - if (gradedDue != null) 0 else 1).toFloat() / size, Modifier.padding(vertical = 6.dp))
            ChipRows(offeredModes, mode, { it.label }) {
                if (gradedDue == null) {
                    mode = it
                    answerVisible = false
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LingoPuppy(pose = PuppyPose.REVIEW, modifier = Modifier.size(62.dp))
                    when (mode) {
                        PromptMode.DIRECT -> {
                            Text("Qual é a tradução?", style = MaterialTheme.typography.labelLarge)
                            Text(entry.term, style = MaterialTheme.typography.headlineSmall)
                        }
                        PromptMode.REVERSE -> {
                            Text("Como você diria isto no idioma estudado?", style = MaterialTheme.typography.labelLarge)
                            Text(entry.translation, style = MaterialTheme.typography.headlineSmall)
                        }
                        PromptMode.CONTEXT -> ContextPrompt(entry)
                        PromptMode.AUDIO -> {
                            Text("Ouça e tente reconhecer a expressão.", style = MaterialTheme.typography.labelLarge)
                            SpeechControls(entry.course, entry.term)
                        }
                    }
                }
            }
        }
        if (answerVisible) item {
            Text("Resposta", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            val answer = if (mode == PromptMode.DIRECT || mode == PromptMode.AUDIO) entry.translation else entry.term
            Text(answer, style = MaterialTheme.typography.headlineSmall)
            if (mode == PromptMode.AUDIO) Text(entry.term)
            if (entry.grammar.isNotBlank()) Text(entry.grammar, style = MaterialTheme.typography.labelLarge)
            if (entry.example.isNotBlank()) Text(entry.example)
            if (entry.exampleTranslation.isNotBlank()) Text(entry.exampleTranslation)
            if (mode != PromptMode.AUDIO) SpeechControls(entry.course, entry.term)
        } else item {
            LingoAction("Mostrar resposta", onClick = { answerVisible = true })
        }
        val due = gradedDue
        if (answerVisible && due == null) item {
            Text("Como foi lembrar?", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            for (pair in ReviewGrade.entries.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (grade in pair) {
                        OutlinedButton(onClick = {
                            if (gradedDue == null) {
                                gradedDue = onRate(grade, card.state.reviews).due?.toEpochMilli()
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
        Text(phrase.replaceRange(offset, offset + entry.term.length, "_____"),
            style = MaterialTheme.typography.headlineSmall)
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
                    onSave(initial.copy(term = term.trim(), translation = translation.trim(), grammar = grammar.trim(),
                        example = example.trim(), exampleTranslation = exampleTranslation.trim()))
                } catch (invalid: IllegalArgumentException) {
                    error = invalid.message ?: "Confira os dados da expressão."
                }
            }, enabled = valid) { Text("Salvar expressão") }
        }
    }
}

@Composable
private fun VocabularyField(label: String, value: String, max: Int, onChange: (String) -> Unit) {
    OutlinedTextField(value, { if (it.length <= max) onChange(it) }, Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true)
}
