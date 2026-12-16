package br.app.lingo.feature.languages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.app.lingo.core.FlameIcon
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoSecondaryAction
import br.app.lingo.core.LingoSounds
import br.app.lingo.core.LingoTile
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.TileState
import br.app.lingo.core.answerHaptic
import br.app.lingo.core.rememberReducedMotion
import br.app.lingo.domain.learning.*
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val textKinds = setOf(
    Kind.TYPE, Kind.GAP, Kind.DIALOGUE_GAP, Kind.DICTATION, Kind.CONTEXT_DICTATION,
    Kind.ERROR_FIX, Kind.TRANSFORM, Kind.GUIDED_WRITING, Kind.SIMULATION
)
private val choiceKinds = setOf(Kind.CHOICE, Kind.LISTEN, Kind.READING)

@Composable
internal fun StudyScreen(
    db: android.database.sqlite.SQLiteDatabase,
    session: StudySession,
    courseXp: Int,
    daily: DailySnapshot,
    soundsOn: Boolean,
    unitProgress: Pair<Int, Int>?,
    nextTitle: String?,
    onNext: () -> Unit,
    grade: (Boolean, Int) -> Unit,
    advance: () -> Unit,
    back: () -> Unit,
    onGradeResult: ((GradeResult) -> Unit)? = null
) {
    val exercise = session.exercise
    val title = session.lessonId?.let(lessonsById::get)?.title ?: when (session.mode) {
        "adaptive" -> "Estudo personalizado"
        "difficulties" -> "Minhas dificuldades"
        "review" -> "Revisão de erros"
        "mixed", "unit" -> "Revisão cumulativa"
        "concept" -> "Revisão por conceito"
        else -> "Prática livre"
    }
    if (session.finished || exercise == null) {
        LessonRecap(session, title, courseXp, daily, soundsOn, unitProgress, nextTitle, onNext, back)
        return
    }
    val wordsContext = remember(session.token, session.position) { session.wordContext() }
    val timer = rememberStudyTimer(session.token, session.position, session.feedback == null)
    val phrase = exercise.phrase
    val feedback = session.feedback
    val language = courseNames.getValue(session.course)
    val hint = exercise.resolvedPromptHint
    val tokens = LingoTokens.colors
    val view = LocalView.current
    var lastResult by remember(session.token, session.position) { mutableStateOf<GradeResult?>(null) }
    var justAnswered by remember(session.token, session.position) { mutableStateOf(false) }
    var combo by rememberSaveable(session.token) { mutableIntStateOf(0) }
    var answer by rememberSaveable(session.token, session.position) { mutableStateOf("") }
    var chosen by rememberSaveable(session.token, session.position) { mutableStateOf(intArrayOf()) }

    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    LaunchedEffect(session.position) { scroll.scrollTo(0) }

    fun beginSubmission(): Boolean {
        if (justAnswered || feedback != null) return false
        justAnswered = true
        return true
    }

    fun react(correct: Boolean) {
        combo = if (correct) combo + 1 else 0
        view.answerHaptic(correct)
        if (soundsOn) LingoSounds.play(if (correct) LingoSounds.Cue.Correct else LingoSounds.Cue.Wrong)
    }

    fun submitAnswer(value: String) {
        if (!beginSubmission()) return
        focus.clearFocus()
        val result = PedagogicalGrader.grade(exercise, value)
        lastResult = result
        onGradeResult?.invoke(result)
        react(result.accepted)
        grade(result.accepted, timer.seconds())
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

    val minimalOptions = remember(session.token, exercise.id) {
        exercise.phrases.map { it.target }.distinct().shuffled(Random((session.token + exercise.id).hashCode()))
    }
    val usesText = exercise.kind in textKinds || (exercise.kind == Kind.MINIMAL_PAIR && minimalOptions.size < 2)
    val words = remember(exercise.id) { if (exercise.kind == Kind.ORDER) exercise.words() else emptyList() }
    val canCheck = when {
        exercise.kind == Kind.ORDER -> chosen.size == words.size
        usesText -> answer.isNotBlank()
        else -> answer.isNotEmpty()
    }
    val locked = feedback != null || justAnswered

    Column(Modifier.fillMaxSize().imePadding()) {
        // Header: leave button, chunky progress bar and the combo counter.
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 18.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = back) {
                Icon(Icons.Default.Close, contentDescription = "Sair da atividade", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
            }
            val answered = session.position + if (feedback == null) 0 else 1
            LingoProgress(
                answered.toFloat() / session.ids.size,
                Modifier.weight(1f).semantics { contentDescription = "Exercício ${session.position + 1} de ${session.ids.size}" },
                height = 16.dp
            )
            if (combo >= 2) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$combo acertos seguidos" }) {
                    FlameIcon(Modifier.size(20.dp))
                    Text("$combo", color = tokens.flame, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                }
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = tokens.unitColors[1])
            Text(
                instruction,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium
            )

            key(session.position) {
                when (exercise.kind) {
                    Kind.TYPE, Kind.ORDER -> LessonPrompt(phrase.portuguese)
                    Kind.CHOICE -> LessonPrompt(phrase.target) { WordText(db, wordsContext, phrase.target, MaterialTheme.typography.titleLarge, locked) }
                    Kind.READING -> {
                        if (hint.isNotBlank()) HintCard(hint)
                        LessonPrompt(phrase.target) { WordText(db, wordsContext, phrase.target, MaterialTheme.typography.titleLarge, locked) }
                    }
                    Kind.GAP -> {
                        LessonPrompt(exercise.cloze()) { WordText(db, wordsContext, exercise.cloze(), MaterialTheme.typography.titleLarge, locked) }
                        Text(phrase.portuguese, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Kind.DIALOGUE_GAP -> {
                        if (hint.isNotBlank()) HintCard(hint)
                        LessonPrompt(exercise.cloze()) { WordText(db, wordsContext, exercise.cloze(), MaterialTheme.typography.titleLarge, locked) }
                        Text(phrase.portuguese, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Kind.LISTEN, Kind.DICTATION -> SpeechControls(session.course, phrase.target) {
                        WordText(db, wordsContext, phrase.target, MaterialTheme.typography.titleLarge, locked)
                    }
                    Kind.CONTEXT_DICTATION -> {
                        if (hint.isNotBlank()) HintCard(hint)
                        SpeechControls(session.course, phrase.target) {
                            WordText(db, wordsContext, phrase.target, MaterialTheme.typography.titleLarge, locked)
                        }
                    }
                    Kind.ERROR_FIX -> {
                        Text(phrase.portuguese, style = MaterialTheme.typography.bodyLarge)
                        Surface(
                            color = tokens.wrongSheet,
                            contentColor = tokens.wrongInk,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(2.dp, tokens.coral.copy(alpha = 0.45f))
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Frase com erro", style = MaterialTheme.typography.labelMedium)
                                WordText(db, wordsContext, hint.ifBlank { phrase.target }, MaterialTheme.typography.titleLarge, locked)
                            }
                        }
                    }
                    Kind.TRANSFORM -> {
                        if (hint.isNotBlank()) Text(hint, style = MaterialTheme.typography.titleMedium)
                        LessonPrompt(phrase.portuguese, PuppyPose.ENCOURAGE)
                    }
                    Kind.GUIDED_WRITING -> {
                        LessonPrompt(phrase.portuguese, PuppyPose.ENCOURAGE)
                        if (hint.isNotBlank()) Text("Orientação: $hint", style = MaterialTheme.typography.bodyMedium)
                    }
                    Kind.MINIMAL_PAIR -> {
                        SpeechControls(session.course, phrase.target) {
                            WordText(db, wordsContext, phrase.target, MaterialTheme.typography.titleLarge, locked)
                        }
                        if (hint.isNotBlank()) Text(hint, style = MaterialTheme.typography.bodySmall)
                    }
                    Kind.SIMULATION -> {
                        if (hint.isNotBlank()) HintCard(hint)
                        LessonPrompt(phrase.portuguese, PuppyPose.WAVE)
                    }
                    Kind.PAIR -> LessonPrompt("Toque em uma frase e depois na tradução dela.", PuppyPose.POINT)
                }

                // Keep the selection gesture on answer tiles. The dictionary presents only
                // the same visible tiles in the same shuffled order, never the solution.
                if (!locked && exercise.kind in setOf(Kind.ORDER, Kind.PAIR, Kind.MINIMAL_PAIR) && !usesText) {
                    val visible = remember(exercise.id, session.token) {
                        when (exercise.kind) {
                            Kind.ORDER -> tileOrder(words, exercise.id, session.token).map(words::get)
                            Kind.PAIR -> exercise.phrases.map { it.target }
                            else -> minimalOptions
                        }
                    }
                    var consult by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(wordsContext) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            val tokens = visible.flatMap { br.app.lingo.domain.lexical.Lexicon.analyze(session.course, it) }
                            LexicalStore(db).present(wordsContext, tokens)
                        }
                    }
                    TextButton(onClick = { consult = !consult }) {
                        Text(if (consult) "Ocultar palavras" else "Consultar palavras")
                    }
                    if (consult) WordText(db, wordsContext, visible.joinToString(" · "), revealExamples = false)
                }
                when {
                    exercise.kind == Kind.ORDER -> WordOrder(words, exercise.id, session.token, chosen, locked, feedback) { chosen = it }
                    exercise.kind == Kind.PAIR -> MatchPairs(exercise, session.token, locked) { correct ->
                        if (!beginSubmission()) return@MatchPairs
                        react(correct)
                        grade(correct, timer.seconds())
                    }
                    usesText -> {
                        var useVoice by rememberSaveable(session.token, session.position) { mutableStateOf(false) }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (useVoice && !locked) {
                                br.app.lingo.feature.speaking.SpeakingAnswerPanel(
                                    courseId = session.course,
                                    activityKey = "${session.token}_${exercise.id}",
                                    referenceHint = exercise.solution(),
                                    onTranscriptReady = { answer = it },
                                    onSwitchToText = { useVoice = false }
                                )
                            }
                            AnswerField(
                                value = answer,
                                onValueChange = { answer = it },
                                locked = locked,
                                single = exercise.kind in setOf(Kind.GAP, Kind.DIALOGUE_GAP, Kind.MINIMAL_PAIR),
                                label = when (exercise.kind) {
                                    Kind.GAP, Kind.DIALOGUE_GAP -> "Palavra que falta"
                                    Kind.DICTATION, Kind.CONTEXT_DICTATION -> "Frase ouvida"
                                    Kind.ERROR_FIX -> "Frase corrigida"
                                    Kind.TRANSFORM -> "Frase transformada"
                                    Kind.GUIDED_WRITING -> "Sua produção em ${language.lowercase()}"
                                    Kind.SIMULATION -> "Sua resposta"
                                    Kind.MINIMAL_PAIR -> "Palavra ouvida"
                                    else -> "Sua tradução"
                                }
                            )
                            if (!locked && !useVoice) {
                                TextButton(onClick = { useVoice = true }) {
                                    Text("Responder falando (offline)")
                                }
                            }
                        }
                    }
                    exercise.kind in choiceKinds -> {
                        val choices = remember(session.token, exercise.id) {
                            exercise.phrases.map { it.portuguese }.distinct()
                                .shuffled(Random((session.token + exercise.id).hashCode()))
                        }
                        LessonOptions(choices, answer, locked, feedback) { answer = it }
                    }
                    else -> LessonOptions(minimalOptions, answer, locked, feedback) { answer = it }
                }
            }
        }

        // Bottom: check button, then the answer sheet once graded.
        if (feedback == null) {
            if (exercise.kind != Kind.PAIR) {
                Column {
                    HorizontalDivider(color = tokens.tileBorder, thickness = 2.dp)
                    LingoAction(
                        "Conferir",
                        onClick = {
                            if (exercise.kind == Kind.ORDER) submitAnswer(chosen.joinToString(" ") { words[it] })
                            else submitAnswer(answer)
                        },
                        enabled = canCheck && !locked,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
            }
        } else {
            AnswerSheet(
                db = db,
                session = session,
                exercise = exercise,
                feedback = feedback,
                result = lastResult,
                animate = justAnswered,
                advance = advance
            )
        }
    }
}

@Composable
private fun HintCard(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(2.dp, LingoTokens.colors.tileBorder)
    ) {
        Text(text, Modifier.fillMaxWidth().padding(14.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun AnswerField(value: String, onValueChange: (String) -> Unit, locked: Boolean, single: Boolean, label: String) {
    val tokens = LingoTokens.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        readOnly = locked,
        label = { Text(label) },
        singleLine = single,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        minLines = if (single) 1 else 3,
        shape = RoundedCornerShape(LingoTokens.radius.md),
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = tokens.sky,
            unfocusedBorderColor = tokens.tileBorder,
            focusedLabelColor = tokens.onSkyContainer,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            cursorColor = tokens.sky
        )
    )
}

@Composable
private fun AnswerSheet(
    db: android.database.sqlite.SQLiteDatabase,
    session: StudySession,
    exercise: Exercise,
    feedback: Boolean,
    result: GradeResult?,
    animate: Boolean,
    advance: () -> Unit
) {
    val tokens = LingoTokens.colors
    val typo = result?.verdict == GradeVerdict.MINOR_TYPO
    val (sheet, ink, button, onButton) = when {
        typo -> listOf(tokens.warningContainer, tokens.onWarningContainer, tokens.warning, tokens.onWarning)
        feedback -> listOf(tokens.correctSheet, tokens.correctInk, tokens.action, tokens.onAction)
        else -> listOf(tokens.wrongSheet, tokens.wrongInk, tokens.coral, tokens.onCoral)
    }
    val title = when (result?.verdict) {
        GradeVerdict.CORRECT -> listOf("Excelente!", "Muito bem!", "Isso aí!", "Mandou bem!")[session.position % 4]
        GradeVerdict.VALID_VARIANT -> "Variante aceita"
        GradeVerdict.MINOR_TYPO -> "Quase! Atenção à grafia"
        GradeVerdict.GRAMMAR_ERROR, GradeVerdict.SEMANTIC_ERROR, GradeVerdict.UNDETERMINED ->
            result.errorCategory?.let { "Vamos revisar: ${it.labelPt.lowercase()}" } ?: "Vamos revisar"
        null -> if (feedback) "Excelente!" else "Vamos revisar"
    }
    val linkedGrammar = remember(result, exercise.id) {
        val cid = result?.conceptId ?: exercise.resolvedConceptId
        grammarNotes.firstOrNull { it.id == cid }
    }
    var showGrammarNote by remember(session.token, session.position) { mutableStateOf(false) }
    val visible = remember { MutableTransitionStateCompat(!animate) }
    LaunchedEffect(Unit) { visible.targetState = true }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.62f).dp

    AnimatedVisibility(
        visibleState = visible.state,
        enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(160))
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(sheet)
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(40.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (feedback) Icons.Default.Check else Icons.Default.Close, contentDescription = null, tint = ink, modifier = Modifier.size(26.dp))
                }
                Text(
                    title,
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    color = ink
                )
                LingoPuppy(
                    pose = when {
                        typo -> PuppyPose.REVIEW
                        feedback -> PuppyPose.CELEBRATE
                        else -> PuppyPose.OOPS
                    },
                    modifier = Modifier.size(56.dp)
                )
            }
            val bodyStyle = MaterialTheme.typography.bodyLarge
            if (exercise.kind == Kind.PAIR) {
                exercise.phrases.forEach {
                    WordText(db, session.wordContext(), it.target, bodyStyle)
                    Text(it.portuguese, color = ink, style = bodyStyle)
                }
            } else if (result != null) {
                if (exercise.kind !in choiceKinds) {
                    WordText(db, session.wordContext(), exercise.phrase.target, MaterialTheme.typography.titleMedium)
                } else if (result.verdict == GradeVerdict.VALID_VARIANT || result.verdict == GradeVerdict.MINOR_TYPO) {
                    LabeledAnswer("Forma principal", exercise.solution(), ink)
                } else if (!feedback) {
                    LabeledAnswer("Resposta correta", result.expectedAnswers.firstOrNull() ?: exercise.solution(), ink)
                }
                if (exercise.kind == Kind.LISTEN) {
                    WordText(db, session.wordContext(), exercise.phrase.target, bodyStyle)
                }
                if (result.explanation.isNotBlank()) Text(result.explanation, color = ink, style = MaterialTheme.typography.bodyMedium)
                val rich = result.richExplanation
                if (!feedback && rich != null) {
                    var showDeepDive by remember(session.token, session.position) { mutableStateOf(false) }
                    var reinforcementInput by rememberSaveable(session.token, session.position) { mutableStateOf("") }
                    var reinforcementChecked by remember(session.token, session.position) { mutableStateOf<Boolean?>(null) }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Nível 1: Essencial
                            Text(rich.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(rich.essentialReason, style = MaterialTheme.typography.bodySmall)
                            // Nível 2: Comparativo
                            if (rich.userAttempt.isNotBlank()) {
                                Text("Sua resposta: “${rich.userAttempt}”", style = MaterialTheme.typography.bodySmall, color = tokens.coral)
                            }
                            Text("Construção correta: “${rich.correctConstruction}”", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = tokens.action)
                            // Nível 3: Aprofundamento sob demanda
                            TextButton(
                                onClick = { showDeepDive = !showDeepDive },
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (showDeepDive) "Ocultar aprofundamento" else "Aprofundar e praticar reforço",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (showDeepDive) {
                                Text("Exemplo comparativo: ${rich.comparativeExample}", style = MaterialTheme.typography.bodySmall)
                                rich.brazilianTip?.let { tip ->
                                    Text("Para brasileiros: $tip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                rich.reinforcement?.let { reinf ->
                                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                    Text(reinf.promptPt, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    OutlinedTextField(
                                        value = reinforcementInput,
                                        onValueChange = { reinforcementInput = it; reinforcementChecked = null },
                                        placeholder = { Text(reinf.hint.ifBlank { "Digite sua resposta" }) },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            enabled = reinforcementInput.isNotBlank(),
                                            onClick = {
                                                val check = PedagogicalGrader.gradeText(
                                                    courseId = session.course,
                                                    expectedPrimary = reinf.expectedTarget,
                                                    alternatives = reinf.acceptedVariants,
                                                    userInput = reinforcementInput
                                                )
                                                reinforcementChecked = check.accepted
                                            }
                                        ) { Text("Testar reforço") }
                                        reinforcementChecked?.let { ok ->
                                            Text(
                                                if (ok) "Correto! (${reinf.expectedTarget})" else "Esperado: ${reinf.expectedTarget}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (ok) tokens.action else tokens.coral
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (linkedGrammar != null) {
                    TextButton(
                        onClick = { showGrammarNote = !showGrammarNote },
                        colors = ButtonDefaults.textButtonColors(contentColor = ink),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (showGrammarNote) "Ocultar nota gramatical" else "Nota gramatical: ${linkedGrammar.title}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (showGrammarNote) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(linkedGrammar.title, style = MaterialTheme.typography.titleSmall)
                                Text(linkedGrammar.body, style = MaterialTheme.typography.bodySmall)
                                Text("Erro frequente: ${linkedGrammar.typicalError}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            } else {
                if (exercise.kind in choiceKinds) LabeledAnswer("Resposta", exercise.solution(), ink)
                else WordText(db, session.wordContext(), exercise.phrase.target, MaterialTheme.typography.titleMedium)
                if (exercise.phrase.note.isNotBlank()) Text(exercise.phrase.note, color = ink, style = MaterialTheme.typography.bodyMedium)
            }
            LingoAction(
                text = if (session.position + 1 == session.ids.size) "Concluir" else "Continuar",
                onClick = advance,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                containerColor = button,
                contentColor = onButton
            )
        }
    }
}

/** Visibility state that can start already shown, so a resumed answer does not slide in again. */
private class MutableTransitionStateCompat(initial: Boolean) {
    val state = androidx.compose.animation.core.MutableTransitionState(initial)
    var targetState: Boolean
        get() = state.targetState
        set(value) { state.targetState = value }
}

@Composable
private fun LabeledAnswer(label: String, value: String, ink: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Text(value, color = ink, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun tileOrder(words: List<String>, exerciseId: String, token: String): List<Int> {
    val indices = words.indices.toList()
    val shuffle = indices.shuffled(Random((token + exerciseId).hashCode()))
    return if (shuffle == indices && indices.size > 1) indices.drop(1) + indices.first() else shuffle
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordOrder(
    words: List<String>,
    exerciseId: String,
    token: String,
    chosen: IntArray,
    locked: Boolean,
    feedback: Boolean?,
    onChange: (IntArray) -> Unit
) {
    val order = remember(exerciseId, token) { tileOrder(words, exerciseId, token) }
    val lineColor = LingoTokens.colors.tileBorder
    val rowPitch = 58.dp
    // Answer lines: chosen words sit on ruled lines, as on a worksheet.
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = rowPitch * 2)
            .drawBehind {
                val pitch = rowPitch.toPx()
                var y = pitch
                while (y <= size.height + 1f) {
                    drawLine(lineColor, Offset(0f, y - 1.dp.toPx()), Offset(size.width, y - 1.dp.toPx()), 2.dp.toPx())
                    y += pitch
                }
            }
            .semantics { contentDescription = if (chosen.isEmpty()) "Sua frase, vazia" else "Sua frase" }
    ) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val state = when (feedback) {
                true -> TileState.Correct
                false -> TileState.Wrong
                null -> TileState.Idle
            }
            chosen.forEach { i ->
                WordChip(words[i], state = state, enabled = !locked) { onChange(chosen.filter { it != i }.toIntArray()) }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        order.forEach { i ->
            if (i in chosen) WordSlot(words[i])
            else WordChip(words[i], enabled = !locked) { onChange(chosen + i) }
        }
    }
}

@Composable
private fun WordChip(word: String, state: TileState = TileState.Idle, enabled: Boolean, onClick: () -> Unit) {
    LingoTile(onClick = onClick, enabled = enabled, state = state, shape = RoundedCornerShape(12.dp)) {
        Text(
            word,
            Modifier.align(Alignment.Center).padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** Grey placeholder left in the bank while its word is in the answer. */
@Composable
private fun WordSlot(word: String) {
    Box(
        Modifier
            .padding(bottom = 4.dp)
            .background(LingoTokens.colors.track, RoundedCornerShape(12.dp))
            .heightIn(min = 44.dp)
            .semantics { contentDescription = "$word, já usada" }
    ) {
        Text(
            word,
            Modifier.align(Alignment.Center).padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.Transparent
        )
    }
}

@Composable
private fun MatchPairs(exercise: Exercise, token: String, locked: Boolean, grade: (Boolean) -> Unit) {
    val phrases = exercise.phrases
    val order = remember(exercise.id, token) { phrases.indices.shuffled(Random((token + exercise.id).hashCode())) }
    var matched by rememberSaveable { mutableStateOf(intArrayOf()) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    var wrongTarget by remember { mutableIntStateOf(-1) }
    Text(
        "Pares encontrados: ${matched.size} de ${phrases.size}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val sources: @Composable () -> Unit = {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            phrases.forEachIndexed { i, phrase ->
                val done = i in matched
                PairTile(
                    text = phrase.target,
                    state = when {
                        done -> TileState.Disabled
                        selected == i -> TileState.Selected
                        else -> TileState.Idle
                    },
                    enabled = !done && !locked,
                    selected = selected == i,
                    faded = done
                ) { selected = i }
            }
        }
    }
    val translations: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            order.forEach { i ->
                val done = i in matched
                PairTile(
                    text = phrases[i].portuguese,
                    state = when {
                        done -> TileState.Disabled
                        wrongTarget == i -> TileState.Wrong
                        else -> TileState.Idle
                    },
                    enabled = !done && !locked && selected >= 0,
                    faded = done
                ) {
                    if (selected < 0 || i in matched) return@PairTile
                    if (selected != i) {
                        wrongTarget = i
                        grade(false)
                    } else {
                        matched += i
                        selected = -1
                        if (matched.size == phrases.size) grade(true)
                    }
                }
            }
        }
    }
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 320.dp && fontScale <= 1.3f) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) { sources() }
                Box(Modifier.weight(1f)) { translations() }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                sources()
                translations()
            }
        }
    }
}

@Composable
private fun PairTile(
    text: String,
    state: TileState,
    enabled: Boolean,
    selected: Boolean = false,
    faded: Boolean = false,
    onClick: () -> Unit
) {
    LingoTile(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics { this.selected = selected },
        enabled = enabled,
        state = state
    ) {
        Text(
            text,
            Modifier.align(Alignment.Center).padding(horizontal = 10.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = when (state) {
                TileState.Selected -> LingoTokens.colors.onSkyContainer
                TileState.Wrong -> LingoTokens.colors.wrongInk
                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = if (faded) 0.35f else 1f)
            }
        )
    }
}

/** The puppy "says" the prompt from a speech bubble with a rim, like the rest of the tiles. */
@Composable
private fun LessonPrompt(text: String, pose: PuppyPose = PuppyPose.STUDY, content: (@Composable () -> Unit)? = null) {
    val tokens = LingoTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LingoPuppy(pose = pose, modifier = Modifier.size(92.dp))
        Box(Modifier.weight(1f).padding(bottom = 18.dp)) {
            Canvas(Modifier.align(Alignment.BottomStart).offset(x = (-9).dp, y = (-14).dp).size(12.dp, 16.dp)) {
                val tail = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width + 2f, 0f); lineTo(0f, size.height / 2); lineTo(size.width + 2f, size.height); close()
                }
                drawPath(tail, tokens.surfaceCard)
                drawPath(tail, tokens.tileBorder, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            }
            Box(Modifier.fillMaxWidth()
                .background(tokens.surfaceCard, RoundedCornerShape(18.dp))
                .border(2.dp, tokens.tileBorder, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (content != null) content()
                else Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun LessonOption(
    choice: String,
    selected: Boolean,
    state: TileState = if (selected) TileState.Selected else TileState.Idle,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val tokens = LingoTokens.colors
    LingoTile(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics { this.selected = selected },
        state = state,
        enabled = enabled,
        role = Role.RadioButton
    ) {
        Text(
            choice,
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = when (state) {
                TileState.Selected -> tokens.onSkyContainer
                TileState.Correct -> tokens.correctInk
                TileState.Wrong -> tokens.wrongInk
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun LessonOptions(options: List<String>, selected: String, locked: Boolean, feedback: Boolean?, onSelected: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        options.forEach { choice ->
            val isSelected = selected == choice
            val state = when {
                isSelected && feedback == true -> TileState.Correct
                isSelected && feedback == false -> TileState.Wrong
                isSelected -> TileState.Selected
                else -> TileState.Idle
            }
            LessonOption(choice, isSelected, state, enabled = !locked) { onSelected(choice) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Lesson complete

private data class Piece(val x: Float, val vx: Float, val vy: Float, val spin: Float, val size: Float, val color: Color, val wide: Boolean)

/** One-shot confetti burst from the top of the screen. Skipped when animations are off. */
@Composable
internal fun Confetti(modifier: Modifier = Modifier) {
    val tokens = LingoTokens.colors
    val palette = listOf(tokens.grass, tokens.sky, tokens.gold, tokens.flame, tokens.coral) + tokens.unitColors.take(2)
    val pieces = remember {
        val random = Random(7)
        List(70) {
            val angle = Math.toRadians(random.nextDouble(-160.0, -20.0))
            val speed = random.nextDouble(0.45, 1.05).toFloat()
            Piece(
                x = random.nextFloat() * 0.6f + 0.2f,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat() * 1.25f,
                spin = random.nextFloat() * 720f - 360f,
                size = random.nextFloat() * 6f + 6f,
                color = palette[random.nextInt(palette.size)],
                wide = random.nextBoolean()
            )
        }
    }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(2600, easing = LinearEasing)) }
    Canvas(modifier) {
        val t = time.value
        if (t >= 1f) return@Canvas
        val fade = if (t > 0.75f) (1f - t) / 0.25f else 1f
        pieces.forEach { p ->
            val seconds = t * 2.6f
            val x = p.x * size.width + p.vx * size.width * 0.5f * seconds
            val y = size.height * 0.28f + p.vy * size.height * 0.45f * seconds + 0.5f * size.height * 0.55f * seconds * seconds
            val w = p.size.dp.toPx() * if (p.wide) 1.6f else 0.8f
            val h = p.size.dp.toPx() * if (p.wide) 0.7f else 1.2f
            rotate(p.spin * seconds, Offset(x, y)) {
                drawRect(p.color.copy(alpha = fade), topLeft = Offset(x - w / 2, y - h / 2), size = Size(w, h))
            }
        }
    }
}

@Composable
private fun LessonRecap(
    session: StudySession,
    title: String,
    courseXp: Int,
    daily: DailySnapshot,
    soundsOn: Boolean,
    unitProgress: Pair<Int, Int>?,
    nextTitle: String?,
    onNext: () -> Unit,
    back: () -> Unit
) {
    val tokens = LingoTokens.colors
    val reduced = rememberReducedMotion()
    val view = LocalView.current
    var celebrated by rememberSaveable(session.token) { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        started = true
        if (!celebrated) {
            celebrated = true
            view.answerHaptic(true)
            if (soundsOn) LingoSounds.play(LingoSounds.Cue.Complete)
        }
    }
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.6f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "celebração"
    )
    val earned = 5 * session.hits + if (session.mode == "lesson") 10 else 0
    val accuracy = if (session.ids.isEmpty()) 0 else session.hits * 100 / session.ids.size
    val unitDone = unitProgress?.let { it.first == it.second } == true

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LingoPuppy(
                    pose = if (unitDone) PuppyPose.PROUD else PuppyPose.CELEBRATE,
                    modifier = Modifier.padding(top = 12.dp).size(170.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                )
                Text(
                    when {
                        unitDone -> "Unidade concluída!"
                        accuracy == 100 -> "Lição perfeita!"
                        session.mode == "lesson" -> "Lição concluída!"
                        else -> "Treino concluído!"
                    },
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                    color = tokens.goldInk,
                    textAlign = TextAlign.Center
                )
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecapStat("XP ganho", earned, "", tokens.gold, started, Modifier.weight(1f)) { BoltIcon24() }
                    RecapStat("Precisão", accuracy, "%", tokens.grass, started, Modifier.weight(1f)) {
                        Icon(Icons.Default.Check, null, tint = tokens.grass, modifier = Modifier.size(22.dp))
                    }
                    RecapStat("Meta do dia", daily.xpToday, "/${daily.goal}", tokens.sky, started, Modifier.weight(1f)) {
                        br.app.lingo.core.LingoGoalRing(daily.goalProgress, Modifier.size(22.dp), color = tokens.sky, stroke = 4.dp)
                    }
                }

                StreakCard(daily)

                unitProgress?.let { (done, total) ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (done == total) "Unidade completa: $done de $total lições" else "Progresso da unidade: $done de $total lições",
                            style = MaterialTheme.typography.labelLarge
                        )
                        LingoProgress(done.toFloat() / total, Modifier.fillMaxWidth())
                    }
                }
                Text("$courseXp XP no curso", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (nextTitle != null) {
                    Text("A seguir: $nextTitle", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            }
            HorizontalDivider(color = tokens.tileBorder, thickness = 2.dp)
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (nextTitle != null) {
                    LingoAction("Próxima lição", onClick = onNext, modifier = Modifier.fillMaxWidth(), icon = Icons.Default.PlayArrow)
                    LingoSecondaryAction("Voltar à trilha", onClick = back, modifier = Modifier.fillMaxWidth())
                } else {
                    LingoAction("Voltar à trilha", onClick = back, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        if (!reduced) Confetti(Modifier.matchParentSize())
    }
}

@Composable
private fun BoltIcon24() = br.app.lingo.core.BoltIcon(Modifier.size(22.dp))

/** Duolingo-style stat card: coloured frame and header, white body with a counting number. */
@Composable
private fun RecapStat(
    label: String,
    value: Int,
    suffix: String,
    color: Color,
    started: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    val shown by animateIntAsState(if (started) value else 0, tween(900, delayMillis = 250), label = label)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .background(color, shape)
            .padding(2.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label: $value$suffix" }
    ) {
        Text(
            label,
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (color == LingoTokens.colors.gold) Color(0xFF4A3300) else Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(Modifier.width(4.dp))
            Text("$shown$suffix", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Streak with the last seven days as dots: filled when there was study that day. */
@Composable
internal fun StreakCard(daily: DailySnapshot, modifier: Modifier = Modifier) {
    val tokens = LingoTokens.colors
    val brazil = Locale.forLanguageTag("pt-BR")
    br.app.lingo.core.LingoCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FlameIcon(Modifier.size(40.dp), active = daily.studiedToday)
            Column(Modifier.weight(1f)) {
                Text(
                    when (daily.streak) {
                        0 -> "Comece uma sequência hoje"
                        1 -> "1 dia de sequência"
                        else -> "${daily.streak} dias de sequência"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = if (daily.studiedToday) tokens.flame else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    if (daily.studiedToday) "Estudo de hoje feito. Volte amanhã para continuar."
                    else "Faça uma lição hoje para manter a chama acesa." +
                        if (daily.freezes > 0) " Você tem ${daily.freezes} protetor${if (daily.freezes > 1) "es" else ""} de sequência." else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            daily.week.forEachIndexed { index, (day, studied) ->
                val isToday = index == daily.week.lastIndex
                val frozen = !studied && day in daily.frozen
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = day.dayOfWeek.getDisplayName(TextStyle.FULL, brazil) + when {
                            studied -> ", estudou"
                            frozen -> ", sequência protegida"
                            else -> ", sem estudo"
                        }
                    }
                ) {
                    Text(
                        day.dayOfWeek.getDisplayName(TextStyle.NARROW, brazil).uppercase(brazil),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isToday) tokens.flame else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        Modifier
                            .size(30.dp)
                            .background(
                                when {
                                    studied -> tokens.flame
                                    frozen -> tokens.skyContainer
                                    else -> tokens.track
                                },
                                CircleShape
                            )
                            .then(if (isToday) Modifier.border(2.dp, tokens.flame, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (studied) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        if (frozen) br.app.lingo.feature.engagement.FreezeIcon(Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
