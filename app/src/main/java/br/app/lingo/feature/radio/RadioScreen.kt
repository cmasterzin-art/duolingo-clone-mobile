package br.app.lingo.feature.radio

import android.database.sqlite.SQLiteDatabase
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import br.app.lingo.feature.languages.saveImmersion
import br.app.lingo.domain.radio.track
import br.app.lingo.domain.radio.radioTime
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoFeedbackBanner
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.dbQuery
import br.app.lingo.domain.learning.ConnectionTargetKind
import br.app.lingo.domain.learning.LearningConnections
import br.app.lingo.domain.radio.RadioCatalog
import br.app.lingo.domain.radio.RadioEpisode
import br.app.lingo.domain.radio.RadioShow
import br.app.lingo.feature.languages.ImmersionDataStore
import br.app.lingo.feature.languages.immersionIo
import br.app.lingo.feature.languages.LearningIntro
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.RadioProgress
import br.app.lingo.feature.languages.WordContext
import br.app.lingo.feature.languages.WordText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadioScreen(
    db: SQLiteDatabase,
    initialEpisodeId: String? = null,
    courseId: String? = null,
    onBack: () -> Unit,
    openAdventures: (String) -> Unit = {},
    openWritingActivity: (String) -> Unit = {}
) {
    val context = LocalContext.current.applicationContext
    val learningStore = remember(db) { LearningStore(db) }
    val immersionStore = remember(db) { ImmersionDataStore(db) }
    val scope = rememberCoroutineScope()

    val initialCourse = dbQuery(learningStore, initialEpisodeId, courseId) {
        initialEpisodeId?.let { RadioCatalog.byId(it)?.courseId } ?: courseId ?: learningStore.selectedCourse()
    } ?: return

    var course by rememberSaveable { mutableStateOf(initialCourse) }
    var selectedEpisodeId by rememberSaveable { mutableStateOf(initialEpisodeId) }
    var selectedShowFilter by rememberSaveable { mutableStateOf("ALL") }
    var revision by remember { mutableIntStateOf(0) }

    val progressList = dbQuery(immersionStore, course, revision = revision, dispatcher = immersionIo) {
        immersionStore.radioProgressByCourse(course)
    } ?: return
    val progressById = remember(progressList) { progressList.associateBy { it.episodeId } }

    var saveFailed by remember { mutableStateOf(false) }
    fun persist(
        episode: RadioEpisode, position: Int? = null, heard: String? = null,
        favorite: Boolean = false, quiz: Boolean = false
    ) {
        scope.saveImmersion(
            write = { immersionStore.updateRadio(episode, position, heard, favorite, quiz) },
            onFailure = { saveFailed = true },
            onSaved = { saveFailed = false; revision++ }
        )
    }

    var playNext by remember { mutableStateOf(false) }
    fun next(episode: RadioEpisode): RadioEpisode? {
        val list = RadioCatalog.forCourse(episode.courseId)
        return list.getOrNull(list.indexOfFirst { it.id == episode.id } + 1)
    }
    val player = remember(context, db) {
        RadioPlayer(
            context = context,
            onSave = { ep, position, heard -> persist(ep, position, heard) },
            onNext = { completed ->
                next(completed)?.let {
                    playNext = true
                    selectedEpisodeId = it.id
                }
            }
        )
    }
    val playbackState by player.state.collectAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                playNext = false
                player.pause()
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player.release()
        }
    }

    val selectedEpisode = remember(selectedEpisodeId) { selectedEpisodeId?.let { RadioCatalog.byId(it) } }

    val listState = rememberLazyListState()
    val episodeState = rememberLazyListState()
    LaunchedEffect(selectedEpisode?.id) {
        val ep = selectedEpisode ?: return@LaunchedEffect
        val startNow = playNext && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        playNext = false
        player.load(ep, progressById[ep.id], startNow)
        episodeState.scrollToItem(0)
    }

    fun handleBack() {
        if (selectedEpisode != null) {
            player.pause()
            player.release()
            selectedEpisodeId = null
        } else {
            player.pause()
            onBack()
        }
    }
    BackHandler(onBack = ::handleBack)

    LazyColumn(
        state = if (selectedEpisode == null) listState else episodeState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = ::handleBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (selectedEpisode != null) "Todos os episódios" else "Voltar")
            }
        }

        if (saveFailed) item { LingoFeedbackBanner("Não foi possível salvar o progresso.", tone = LingoTone.Warning) }
        if (selectedEpisode == null) {
            item {
                LearningIntro(
                    title = "Lingo Radio",
                    subtitle = "Ouça offline, repita uma fala e confira o que entendeu.",
                    pose = PuppyPose.STUDY
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = course == "en",
                        onClick = { course = "en"; selectedShowFilter = "ALL" },
                        label = { Text("Inglês (16)") }
                    )
                    FilterChip(
                        selected = course == "es",
                        onClick = { course = "es"; selectedShowFilter = "ALL" },
                        label = { Text("Espanhol (8)") }
                    )
                }
            }

            val courseEpisodes = RadioCatalog.forCourse(course)
            val showsInCourse = courseEpisodes.map { it.show }.distinct()
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedShowFilter == "ALL",
                            onClick = { selectedShowFilter = "ALL" },
                            label = { Text("Todos") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedShowFilter == "FAV",
                            onClick = { selectedShowFilter = "FAV" },
                            label = { Text("Favoritos") }
                        )
                    }
                    item {
                        FilterChip(selectedShowFilter == "STARTED", { selectedShowFilter = "STARTED" },
                            label = { Text("Em andamento") })
                    }
                    item {
                        FilterChip(selectedShowFilter == "DONE", { selectedShowFilter = "DONE" },
                            label = { Text("Concluídos") })
                    }
                    items(showsInCourse, key = { it.name }) { show ->
                        FilterChip(
                            selected = selectedShowFilter == show.name,
                            onClick = { selectedShowFilter = show.name },
                            label = { Text(show.title) }
                        )
                    }
                }
            }

            val filtered = courseEpisodes.filter { ep ->
                when (selectedShowFilter) {
                    "FAV" -> progressById[ep.id]?.favorite == true
                    "STARTED" -> progressById[ep.id]?.inProgress == true
                    "DONE" -> progressById[ep.id]?.completed == true
                    "ALL" -> true
                    else -> ep.show.name == selectedShowFilter
                }
            }

            if (filtered.isEmpty()) {
                item {
                    LingoFeedbackBanner(when (selectedShowFilter) {
                        "FAV" -> "Use o coração para guardar seus episódios preferidos aqui."
                        "STARTED" -> "Você ainda não tem episódios em andamento."
                        else -> "Nenhum episódio concluído neste idioma."
                    })
                }
            }

            val resume = progressList.firstOrNull { it.inProgress }
            val ordered = if (selectedShowFilter == "ALL" && resume != null)
                filtered.sortedByDescending { it.id == resume.episodeId } else filtered
            items(ordered, key = { it.id }) { episode ->
                val prog = progressById[episode.id]
                EpisodeListCard(
                    episode = episode,
                    progress = prog,
                    onOpen = { selectedEpisodeId = episode.id },
                    onToggleFavorite = {
                        persist(episode, favorite = true)
                    }
                )
            }
        } else {
            val prog = progressById[selectedEpisode.id]
            val visit = "radio:${selectedEpisode.id}"
            val connections = LearningConnections.forRadioEpisode(selectedEpisode)

            item(key = "ep-header-${selectedEpisode.id}") {
                RadioEpisodeHeader(
                    episode = selectedEpisode,
                    isFavorite = prog?.favorite == true,
                    onToggleFavorite = {
                        persist(selectedEpisode, favorite = true)
                    }
                )
            }

            if (selectedEpisode.isFictionalNews) {
                item {
                    LingoFeedbackBanner(
                        message = "Boletim fictício educativo: os fatos deste episódio foram criados exclusivamente para prática de compreensão auditiva.",
                        tone = LingoTone.Info
                    )
                }
            }

            item(key = "ep-player-${selectedEpisode.id}") {
                RadioPlayerCard(
                    episode = selectedEpisode,
                    state = playbackState,
                    player = player,
                    hasNext = next(selectedEpisode) != null,
                    onNextEpisode = {
                        next(selectedEpisode)?.let {
                            player.pause()
                            selectedEpisodeId = it.id
                        }
                    }
                )
            }

            item(key = "ep-transcript-${selectedEpisode.id}") {
                var showTranscript by rememberSaveable(selectedEpisode.id) { mutableStateOf(false) }
                var showTranslation by rememberSaveable(selectedEpisode.id) { mutableStateOf(false) }

                LingoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "1. Escuta e transcrição opcional",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            "Tente ouvir primeiro sem o texto. Quando quiser, abra a transcrição sincronizada e toque em qualquer palavra para ver a tradução ou salvar no vocabulário.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showTranscript = !showTranscript }) {
                                Text(if (showTranscript) "Ocultar transcrição" else "Mostrar transcrição")
                            }
                            if (showTranscript) {
                                TextButton(onClick = { showTranslation = !showTranslation }) {
                                    Text(if (showTranslation) "Ocultar tradução" else "Ver tradução em PT")
                                }
                            }
                        }

                        if (showTranscript) {
                            selectedEpisode.segments.forEachIndexed { idx, segment ->
                                val isCurrent = playbackState.episodeId == selectedEpisode.id &&
                                    playbackState.currentSegmentIndex == idx
                                Surface(
                                    color = if (isCurrent) LingoTokens.colors.skyContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    border = if (isCurrent) BorderStroke(1.5.dp, LingoTokens.colors.sky) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { player.seekToSegment(idx) }
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                segment.speaker,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isCurrent) LingoTokens.colors.onSkyContainer else MaterialTheme.colorScheme.primary
                                            )
                                            if (isCurrent) {
                                                LingoBadge(
                                                    if (playbackState.isPlaying) "Reproduzindo" else "Selecionado",
                                                    tone = LingoTone.Info
                                                )
                                            }
                                        }
                                        WordText(
                                            db = db,
                                            context = WordContext(selectedEpisode.courseId, visit, selectedEpisode.title),
                                            text = segment.text
                                        )
                                        if (showTranslation) {
                                            Text(
                                                segment.translationPt,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "ep-quiz-${selectedEpisode.id}") {
                val current = playbackState.takeIf { it.episodeId == selectedEpisode.id }
                val hasListened = prog?.completed == true ||
                    current?.let { selectedEpisode.track.heardSegment(it.heard) } == true
                RadioComprehensionSection(
                    episode = selectedEpisode,
                    hasListened = hasListened,
                    alreadyCompleted = prog?.completed == true,
                    onAllAnsweredCorrectly = {
                        if (current != null && hasListened && prog?.completed != true) {
                            persist(selectedEpisode, current.positionMs, current.heard, quiz = true)
                        }
                    }
                )
            }

            item(key = "ep-vocab-${selectedEpisode.id}") {
                LingoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "3. Expressões-chave do episódio",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() }
                        )
                        selectedEpisode.vocabulary.forEach { vocab ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    WordText(
                                        db = db,
                                        context = WordContext(selectedEpisode.courseId, visit, selectedEpisode.title),
                                        text = vocab.term,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(vocab.translationPt, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        vocab.contextExample,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (connections.isNotEmpty()) {
                item(key = "ep-connections-${selectedEpisode.id}") {
                    LingoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Continue no mesmo tema (opcional)",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.semantics { heading() }
                            )
                            connections.forEach { conn ->
                                OutlinedButton(
                                    onClick = {
                                        player.pause()
                                        when (conn.kind) {
                                            ConnectionTargetKind.ADVENTURE -> openAdventures(conn.targetId)
                                            ConnectionTargetKind.WRITING -> openWritingActivity(conn.targetId)
                                            else -> Unit
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${conn.kind.labelPt}: ${conn.titlePt}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EpisodeListCard(
    episode: RadioEpisode,
    progress: RadioProgress?,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    LingoCard(modifier = Modifier.clickable(onClick = onOpen)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RadioShowCover(show = episode.show, size = 64.dp)
                Text(radioTime(episode.track.durationMs), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LingoBadge(episode.level, tone = LingoTone.Info)
                    Text(
                        episode.show.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Text(episode.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(episode.titlePt, style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (episode.isFictionalNews) {
                        LingoBadge("Fictício", tone = LingoTone.Warning)
                    }
                    if (progress?.completed == true) {
                        LingoBadge("Concluído", tone = LingoTone.Success)
                    } else if (progress?.inProgress == true) {
                        val resumeAt = progress.resumeAt(episode)
                        LingoBadge(if (resumeAt > 0) "Retomar · ${radioTime(resumeAt)}" else "Reouvir", tone = LingoTone.Info)
                    }
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (progress?.favorite == true) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (progress?.favorite == true) "Remover dos favoritos" else "Favoritar episódio",
                    tint = if (progress?.favorite == true) LingoTokens.colors.coral else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadioEpisodeHeader(
    episode: RadioEpisode,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        RadioShowCover(show = episode.show, size = 84.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LingoBadge(episode.level, tone = LingoTone.Info)
                LingoBadge(episode.show.title, tone = LingoTone.Success)
            }
            Text(
                episode.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Text(episode.summaryPt, style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (isFavorite) "Remover favorito" else "Favoritar",
                tint = if (isFavorite) LingoTokens.colors.coral else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadioPlayerCard(
    episode: RadioEpisode,
    state: RadioPlaybackState,
    player: RadioPlayer,
    hasNext: Boolean,
    onNextEpisode: () -> Unit
) {
    var drag by remember(episode.id) { mutableStateOf<Float?>(null) }
    val position = drag?.toInt() ?: state.positionMs
    val duration = episode.track.durationMs
    val index = episode.track.segmentAt(position)
    val ready = state.ready && state.episodeId == episode.id
    LingoCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${episode.segments[index].speaker} · ${index + 1}/${episode.segments.size}",
                    style = MaterialTheme.typography.titleMedium)
                Text("${radioTime(position)} / ${radioTime(duration)}", style = MaterialTheme.typography.labelLarge)
            }
            Slider(
                value = position.toFloat().coerceIn(0f, duration.toFloat()),
                valueRange = 0f..duration.toFloat(),
                enabled = ready,
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    drag?.let { player.seek(it.toInt()) }
                    drag = null
                },
                modifier = Modifier.fillMaxWidth().semantics {
                    contentDescription = "Posição no episódio"
                    stateDescription = "${radioTime(position)} de ${radioTime(duration)}"
                }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { player.seekBySeconds(-10) }, enabled = ready,
                    modifier = Modifier.semantics { contentDescription = "Voltar 10 segundos" }) { Text("−10 s") }
                LingoAction(
                    text = when {
                        state.isPlaying -> "Pausar"
                        position >= duration -> "Reouvir"
                        position > 0 -> "Retomar"
                        else -> "Ouvir"
                    },
                    enabled = ready, onClick = player::togglePlayPause, modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { player.seekBySeconds(10) }, enabled = ready,
                    modifier = Modifier.semantics { contentDescription = "Avançar 10 segundos" }) { Text("+10 s") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(.75f to "0,75×", 1f to "1×", 1.25f to "1,25×").forEach { (rate, label) ->
                    FilterChip(state.speed == rate, { player.setSpeed(rate) }, label = { Text(label) })
                }
                FilterChip(state.repeatSegment, { player.setRepeatSegment(!state.repeatSegment) },
                    enabled = ready, label = { Text("Repetir fala") })
            }
            if (hasNext) FlowRow(
                modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(checked = state.continuousPlay, onCheckedChange = player::setContinuousPlay,
                        modifier = Modifier.semantics { contentDescription = "Reprodução contínua" })
                    Text("Tocar em sequência", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onNextEpisode) { Text("Próximo") }
            }
            if (ready && state.heard.contains('1')) {
                val percent = episode.track.percentHeard(state.heard)
                Text("$percent% do episódio ouvido", style = MaterialTheme.typography.labelMedium)
            }
            state.statusNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun RadioComprehensionSection(
    episode: RadioEpisode,
    hasListened: Boolean,
    alreadyCompleted: Boolean,
    onAllAnsweredCorrectly: () -> Unit
) {
    // Persist answers across rotation/process death alongside checked state (P1-1 fix)
    var serializedAnswers by rememberSaveable(episode.id) { mutableStateOf("") }
    val selectedAnswers = remember(serializedAnswers) {
        if (serializedAnswers.isBlank()) emptyMap()
        else serializedAnswers.split(";").mapNotNull { entry ->
            val parts = entry.split("=")
            if (parts.size == 2) parts[0] to (parts[1].toIntOrNull() ?: return@mapNotNull null) else null
        }.toMap()
    }
    fun selectAnswer(qId: String, optIdx: Int) {
        val next = selectedAnswers.toMutableMap().apply { put(qId, optIdx) }
        serializedAnswers = next.entries.joinToString(";") { "${it.key}=${it.value}" }
    }

    var shuffleSeed by rememberSaveable(episode.id) { mutableIntStateOf(kotlin.random.Random.nextInt()) }
    var checked by rememberSaveable(episode.id) { mutableStateOf(false) }
    var isReviewAttempt by rememberSaveable(episode.id) { mutableStateOf(alreadyCompleted) }

    LingoCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "2. Perguntas de compreensão",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                if (!hasListened) "Ouça pelo menos um trecho acima para habilitar a verificação das respostas."
                else "Responda sem pressa. As explicações só aparecem após você verificar suas respostas.",
                style = MaterialTheme.typography.bodySmall
            )

            episode.questions.forEachIndexed { qIdx, question ->
                val chosen = selectedAnswers[question.id]
                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LingoBadge("${qIdx + 1}. ${question.type.labelPt}", tone = LingoTone.Info)
                    Text(question.promptPt, style = MaterialTheme.typography.titleSmall)
                    val order = remember(shuffleSeed, question) {
                        question.options.indices.shuffled(kotlin.random.Random(shuffleSeed xor question.id.hashCode()))
                    }
                    order.forEach { optIdx ->
                        val optionText = question.options[optIdx]
                        val isSelected = chosen == optIdx
                        val isCorrectOption = checked && optIdx == question.correctIndex
                        val isWrongSelection = checked && isSelected && optIdx != question.correctIndex
                        val bg = when {
                            isCorrectOption -> LingoTokens.colors.successContainer
                            isWrongSelection -> MaterialTheme.colorScheme.errorContainer
                            isSelected -> LingoTokens.colors.skyContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(10.dp),
                            border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .selectable(
                                    selected = isSelected,
                                    enabled = !checked,
                                    role = Role.RadioButton,
                                    onClick = { selectAnswer(question.id, optIdx) }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(optionText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                if (isCorrectOption) {
                                    Icon(Icons.Filled.Check, contentDescription = "Resposta correta", tint = LingoTokens.colors.grass)
                                } else if (isWrongSelection) {
                                    Icon(Icons.Filled.Close, contentDescription = "Sua resposta, incorreta", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    if (checked) {
                        Text(
                            question.explanationPt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (qIdx < episode.questions.lastIndex) HorizontalDivider()
            }

            val allAnswered = episode.questions.all { selectedAnswers.containsKey(it.id) }
            if (!checked) {
                LingoAction(
                    text = if (hasListened) "Verificar respostas" else "Ouça o episódio para verificar",
                    enabled = allAnswered && hasListened,
                    onClick = {
                        checked = true
                        val allCorrect = episode.questions.all { selectedAnswers[it.id] == it.correctIndex }
                        if (allCorrect && !alreadyCompleted) onAllAnsweredCorrectly()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                val correctCount = episode.questions.count { selectedAnswers[it.id] == it.correctIndex }
                LingoFeedbackBanner(
                    message = if (isReviewAttempt)
                        "Revisão concluída: você acertou $correctCount de ${episode.questions.size} perguntas."
                    else
                        "Você acertou $correctCount de ${episode.questions.size} perguntas.",
                    tone = if (correctCount == episode.questions.size) LingoTone.Success else LingoTone.Info
                )
                OutlinedButton(
                    onClick = {
                        serializedAnswers = ""
                        shuffleSeed++
                        checked = false
                        isReviewAttempt = alreadyCompleted
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Revisar novamente")
                }
            }
        }
    }
}
