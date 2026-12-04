package br.app.lingo.feature.languages

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.PuppyPose
import br.app.lingo.domain.learning.*
import kotlin.random.Random

@Composable
internal fun StudyScreen(
    session: StudySession,
    courseXp: Int,
    unitProgress: Pair<Int, Int>?,
    nextTitle: String?,
    onNext: () -> Unit,
    grade: (Boolean) -> Unit,
    gradeResult: (GradeResult) -> Unit,
    advance: () -> Unit,
    back: () -> Unit
) {
    val exercise = session.exercise
    val title = session.lessonId?.let(lessonsById::get)?.title ?: when (session.mode) {
        "review" -> "Revisão de erros"
        "mixed", "unit" -> "Revisão cumulativa"
        "concept" -> "Revisão por conceito"
        else -> "Prática livre"
    }
    if (session.finished || exercise == null) {
        LessonRecap(session, title, courseXp, unitProgress, nextTitle, onNext, back)
        return
    }
    val phrase = exercise.phrase
    val feedback = session.feedback
    val language = courseNames.getValue(session.course)
    val hint = exercise.resolvedPromptHint
    var lastResult by remember(session.token, session.position) { mutableStateOf<GradeResult?>(null) }

    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    LaunchedEffect(session.position) { scroll.scrollTo(0) }

    fun submitAnswer(answer: String) {
        focus.clearFocus()
        val result = PedagogicalGrader.grade(exercise, answer)
        lastResult = result
        gradeResult(result)
    }

    val instruction = when (exercise.kind) {
        Kind.TYPE -> "Traduza para ${language.lowercase()}"
        Kind.CHOICE -> "Escolha a tradução"
        Kind.LISTEN -> "Identifique o significado"
        Kind.DICTATION -> "Escreva a frase que ouvir"
        Kind.ORDER -> "Organize as palavras"
        Kind.GAP -> "Complete a lacuna"
        Kind.PAIR -> "Associe as frases"
        Kind.READING -> "Leia e escolha o sentido"
        Kind.DIALOGUE_GAP -> "Complete o diálogo"
        Kind.ERROR_FIX -> "Corrija a frase"
        Kind.TRANSFORM -> "Transforme a frase"
        Kind.CONTEXT_DICTATION -> "Ditado em contexto"
        Kind.GUIDED_WRITING -> "Escrita guiada"
        Kind.MINIMAL_PAIR -> "Qual expressão você ouviu?"
        Kind.SIMULATION -> "Responda à situação"
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = back) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar à trilha")
            }
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(
                "${session.position + 1} de ${session.ids.size}",
                modifier = Modifier.semantics { contentDescription = "Exercício ${session.position + 1} de ${session.ids.size}" },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val answered = session.position + if (feedback == null) 0 else 1
        LingoProgress(answered.toFloat() / session.ids.size, Modifier.fillMaxWidth())
        Text(
            instruction,
            modifier = Modifier.semantics { heading() }.padding(top = 6.dp),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold
        )

        key(session.position) {
            when (exercise.kind) {
                Kind.TYPE, Kind.ORDER -> LessonPrompt(phrase.portuguese)
                Kind.CHOICE -> LessonPrompt(phrase.target)
                Kind.READING -> {
                    if (hint.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                            Text(hint, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    LessonPrompt(phrase.target)
                }
                Kind.GAP -> {
                    LessonPrompt(exercise.cloze())
                    Text(phrase.portuguese)
                }
                Kind.DIALOGUE_GAP -> {
                    if (hint.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                            Text(hint, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    LessonPrompt(exercise.cloze())
                    Text(phrase.portuguese)
                }
                Kind.LISTEN, Kind.DICTATION -> SpeechControls(session.course, phrase.target)
                Kind.CONTEXT_DICTATION -> {
                    if (hint.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                            Text(hint, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    SpeechControls(session.course, phrase.target)
                }
                Kind.ERROR_FIX -> {
                    Text(phrase.portuguese, style = MaterialTheme.typography.bodyLarge)
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Frase com erro", style = MaterialTheme.typography.labelMedium)
                            Text(hint.ifBlank { phrase.target }, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
                Kind.TRANSFORM -> {
                    if (hint.isNotBlank()) Text(hint, style = MaterialTheme.typography.titleMedium)
                    Text(phrase.portuguese, style = MaterialTheme.typography.bodyLarge)
                }
                Kind.GUIDED_WRITING -> {
                    Text(phrase.portuguese, style = MaterialTheme.typography.titleLarge)
                    if (hint.isNotBlank()) Text("Orientação: $hint", style = MaterialTheme.typography.bodyMedium)
                }
                Kind.MINIMAL_PAIR -> {
                    SpeechControls(session.course, phrase.target)
                    if (hint.isNotBlank()) Text(hint, style = MaterialTheme.typography.bodySmall)
                }
                Kind.SIMULATION -> {
                    if (hint.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                            Text(hint, Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Text(phrase.portuguese, style = MaterialTheme.typography.titleLarge)
                }
                Kind.PAIR -> LessonPrompt("Selecione uma frase e toque na tradução correspondente.", PuppyPose.POINT)
            }

            if (feedback == null) {
                when (exercise.kind) {
                    Kind.TYPE, Kind.GAP, Kind.DIALOGUE_GAP, Kind.DICTATION, Kind.CONTEXT_DICTATION,
                    Kind.ERROR_FIX, Kind.TRANSFORM, Kind.GUIDED_WRITING, Kind.SIMULATION -> {
                        var answer by rememberSaveable { mutableStateOf("") }
                        OutlinedTextField(
                            value = answer,
                            onValueChange = { answer = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = {
                                Text(
                                    when (exercise.kind) {
                                        Kind.GAP, Kind.DIALOGUE_GAP -> "Palavra que falta"
                                        Kind.DICTATION, Kind.CONTEXT_DICTATION -> "Frase ouvida"
                                        Kind.ERROR_FIX -> "Frase corrigida"
                                        Kind.TRANSFORM -> "Frase transformada"
                                        Kind.GUIDED_WRITING -> "Sua produção em ${language.lowercase()}"
                                        Kind.SIMULATION -> "Sua resposta"
                                        else -> "Sua tradução"
                                    }
                                )
                            },
                            singleLine = false
                        )
                        LingoAction("Conferir", onClick = { submitAnswer(answer) }, enabled = answer.isNotBlank(), modifier = Modifier.fillMaxWidth())
                    }
                    Kind.CHOICE, Kind.LISTEN, Kind.READING -> {
                        val choices = remember(session.token, exercise.id) {
                            val options = exercise.phrases.map { it.portuguese }.distinct()
                            options.shuffled(Random((session.token + exercise.id).hashCode()))
                        }
                        var selected by rememberSaveable { mutableStateOf("") }
                        LessonOptions(choices, selected) { selected = it }
                        LingoAction("Conferir", onClick = { submitAnswer(selected) }, enabled = selected.isNotEmpty(), modifier = Modifier.fillMaxWidth())
                    }
                    Kind.MINIMAL_PAIR -> {
                        val options = remember(session.token, exercise.id) {
                            exercise.phrases.map { it.target }.distinct()
                                .shuffled(Random((session.token + exercise.id).hashCode()))
                        }
                        if (options.size >= 2) {
                            var selected by rememberSaveable { mutableStateOf("") }
                            LessonOptions(options, selected) { selected = it }
                            LingoAction("Conferir", onClick = { submitAnswer(selected) }, enabled = selected.isNotEmpty(), modifier = Modifier.fillMaxWidth())
                        } else {
                            var answer by rememberSaveable { mutableStateOf("") }
                            OutlinedTextField(
                                value = answer,
                                onValueChange = { answer = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Palavra ouvida") },
                                singleLine = true
                            )
                            LingoAction("Conferir", onClick = { submitAnswer(answer) }, enabled = answer.isNotBlank(), modifier = Modifier.fillMaxWidth())
                        }
                    }
                    Kind.ORDER -> WordOrder(exercise, session.token, ::submitAnswer)
                    Kind.PAIR -> MatchPairs(exercise, session.token, grade)
                }
            } else {
                val result = lastResult
                var showGrammarNote by remember(session.token, session.position) { mutableStateOf(false) }
                val linkedGrammar = remember(result, exercise.id) {
                    val cid = result?.conceptId ?: exercise.resolvedConceptId
                    grammarNotes.firstOrNull { it.id == cid }
                }
                val feedbackTitle = when (result?.verdict) {
                    GradeVerdict.CORRECT -> "Correto!"
                    GradeVerdict.VALID_VARIANT -> "Variante aceita"
                    GradeVerdict.MINOR_TYPO -> "Pequeno erro de digitação"
                    GradeVerdict.GRAMMAR_ERROR, GradeVerdict.SEMANTIC_ERROR, GradeVerdict.UNDETERMINED ->
                        result.errorCategory?.let { "Vamos revisar · ${it.labelPt}" } ?: "Vamos revisar"
                    null -> if (feedback) "Correto!" else "Vamos revisar"
                }
                val colors = LingoTokens.colors
                val (container, ink) = when {
                    result?.verdict == GradeVerdict.MINOR_TYPO -> colors.warningContainer to colors.onWarningContainer
                    feedback -> colors.successContainer to colors.onSuccessContainer
                    else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                }
                val pose = when {
                    result?.verdict == GradeVerdict.MINOR_TYPO -> PuppyPose.REVIEW
                    feedback -> PuppyPose.CELEBRATE
                    else -> PuppyPose.OOPS
                }
                var revealed by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { revealed = true }
                val alpha by animateFloatAsState(if (revealed) 1f else 0f, label = "feedback")
                LessonFeedbackPanel(
                    title = feedbackTitle,
                    pose = pose,
                    container = container,
                    ink = ink,
                    modifier = Modifier.graphicsLayer { this.alpha = alpha }
                ) {
                    if (exercise.kind == Kind.PAIR) {
                        exercise.phrases.forEach { Text("${it.target} · ${it.portuguese}") }
                    } else if (result != null) {
                        if (result.verdict == GradeVerdict.VALID_VARIANT || result.verdict == GradeVerdict.MINOR_TYPO) {
                            Text("Forma principal: ${exercise.solution()}")
                        } else if (!feedback) {
                            Text("Resposta esperada: ${result.expectedAnswers.firstOrNull() ?: exercise.solution()}")
                        } else {
                            Text("Resposta: ${exercise.solution()}")
                        }
                        if (result.explanation.isNotBlank()) Text(result.explanation)
                        if (linkedGrammar != null) {
                            TextButton(onClick = { showGrammarNote = !showGrammarNote }) {
                                Text(if (showGrammarNote) "Ocultar nota gramatical" else "Nota gramatical: ${linkedGrammar.title}")
                            }
                            if (showGrammarNote) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(linkedGrammar.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(linkedGrammar.body, style = MaterialTheme.typography.bodySmall)
                                        Text("Erro frequente: ${linkedGrammar.typicalError}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    } else {
                        Text("Resposta: ${exercise.solution()}")
                        if (phrase.note.isNotBlank()) Text(phrase.note)
                    }
                }
                LingoAction(
                    text = if (session.position + 1 == session.ids.size) "Concluir atividade" else "Continuar",
                    onClick = advance,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordOrder(exercise: Exercise, token: String, submit: (String) -> Unit) {
    val words = exercise.words()
    val order = remember(exercise.id, token) {
        val indices = words.indices.toList()
        val shuffle = indices.shuffled(Random((token + exercise.id).hashCode()))
        if (shuffle == indices && indices.size > 1) indices.drop(1) + indices.first() else shuffle
    }
    var chosen by rememberSaveable { mutableStateOf(intArrayOf()) }
    Text("Sua frase", style = MaterialTheme.typography.labelLarge)
    if (chosen.isEmpty()) Text("Toque nas palavras abaixo.")
    else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        chosen.forEach { i ->
            InputChip(
                selected = true,
                onClick = { chosen = chosen.filter { it != i }.toIntArray() },
                label = { Text(words[i]) }
            )
        }
    }
    HorizontalDivider()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        order.forEach { i ->
            AssistChip(onClick = { chosen += i }, enabled = i !in chosen, label = { Text(words[i]) })
        }
    }
    LingoAction(
        text = "Conferir",
        onClick = { submit(chosen.joinToString(" ") { words[it] }) },
        enabled = chosen.size == words.size,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun MatchPairs(exercise: Exercise, token: String, grade: (Boolean) -> Unit) {
    val phrases = exercise.phrases
    val order = remember(exercise.id, token) { phrases.indices.shuffled(Random((token + exercise.id).hashCode())) }
    var matched by rememberSaveable { mutableStateOf(intArrayOf()) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    LingoBadge("Pares encontrados: ${matched.size}/${phrases.size}", tone = LingoTone.Info)
    val sources: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Frases", style = MaterialTheme.typography.titleMedium)
            phrases.forEachIndexed { i, phrase ->
                if (i !in matched) {
                    FilterChip(
                        selected = selected == i,
                        onClick = { selected = i },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        label = { Text(phrase.target, modifier = Modifier.padding(vertical = 8.dp)) }
                    )
                }
            }
        }
    }
    val translations: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Traduções", style = MaterialTheme.typography.titleMedium)
            order.filter { it !in matched }.forEach { i ->
                OutlinedButton(
                    enabled = selected >= 0,
                    onClick = {
                        if (selected != i) grade(false)
                        else {
                            matched += i
                            selected = -1
                            if (matched.size == phrases.size) grade(true)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) { Text(phrases[i].portuguese) }
            }
        }
    }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 320.dp && fontScale <= 1.3f) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { sources() }
                Box(Modifier.weight(1f)) { translations() }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                sources()
                translations()
            }
        }
    }
}


@Composable
private fun LessonPrompt(text: String, pose: PuppyPose = PuppyPose.STUDY) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (LocalDensity.current.fontScale < 1.5f) {
            LingoPuppy(pose = pose, modifier = Modifier.size(58.dp))
        }
        Surface(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 5.dp, bottomEnd = 22.dp)
        ) {
            Text(
                text,
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun LessonOption(choice: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) colors.primaryContainer else colors.surface, label = "alternativa")
    val shape = MaterialTheme.shapes.medium
    Box(
        Modifier.fillMaxWidth().selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onClick
        )
    ) {
        Surface(
            modifier = Modifier.matchParentSize().padding(top = 4.dp),
            color = if (selected) colors.primary else colors.outlineVariant,
            shape = shape,
            content = {}
        )
        Surface(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            color = bg,
            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
            shape = shape,
            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant)
        ) {
            Row(
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RadioButton(selected = selected, onClick = null, modifier = Modifier.size(22.dp))
                Text(choice, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun LessonFeedbackPanel(
    title: String,
    pose: PuppyPose,
    container: Color,
    ink: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        color = container,
        contentColor = ink,
        shape = MaterialTheme.shapes.large
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LingoPuppy(pose = pose, modifier = Modifier.size(58.dp))
                Text(
                    title,
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            content()
        }
    }
}

@Composable
private fun LessonRecap(
    session: StudySession,
    title: String,
    courseXp: Int,
    unitProgress: Pair<Int, Int>?,
    nextTitle: String?,
    onNext: () -> Unit,
    back: () -> Unit
) {
    val colors = LingoTokens.colors
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.86f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "celebração"
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.heroBg,
            contentColor = colors.heroOnBg,
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LingoPuppy(
                    pose = if (unitProgress?.let { it.first == it.second } == true) PuppyPose.PROUD else PuppyPose.CELEBRATE,
                    modifier = Modifier.size(148.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                )
                Text(
                    "Atividade concluída",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.heroMuted, textAlign = TextAlign.Center)
            }
        }
        LingoCard {
            Text(
                "${session.hits} de ${session.ids.size} respostas certas",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            LingoBadge(text = "$courseXp XP no curso", tone = LingoTone.Accent, icon = Icons.Default.Star)
            unitProgress?.let { (done, total) ->
                val unitLabel = if (done == total) "Unidade concluída" else "Progresso da unidade"
                Text("$unitLabel · $done/$total lições", style = MaterialTheme.typography.labelLarge)
                LingoProgress(done.toFloat() / total, Modifier.fillMaxWidth())
            }
        }
        if (nextTitle != null) {
            Text("A seguir · $nextTitle", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            LingoAction("Próxima lição", onClick = onNext, modifier = Modifier.fillMaxWidth(), icon = Icons.Default.PlayArrow)
            OutlinedButton(onClick = back, modifier = Modifier.fillMaxWidth()) { Text("Voltar à trilha") }
        } else {
            LingoAction("Voltar à trilha", onClick = back, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun LessonOptions(options: List<String>, selected: String, onSelected: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { choice ->
            LessonOption(choice, selected == choice) { onSelected(choice) }
        }
    }
}
