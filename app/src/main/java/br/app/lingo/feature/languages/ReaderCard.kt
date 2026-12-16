package br.app.lingo.feature.languages

import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.app.lingo.core.LingoBadge
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.LingoTone
import br.app.lingo.domain.learning.Story
import br.app.lingo.domain.learning.passages

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReaderCard(
    db: SQLiteDatabase,
    story: Story,
    visit: String,
    saved: ReaderProgress?,
    onBookmark: (Int) -> Unit,
    onFavorite: () -> Unit
) {
    val lines = remember(story.id) { story.passages() }
    var active by rememberSaveable(story.id) {
        mutableIntStateOf((saved?.positionIndex ?: 0).coerceIn(lines.indices))
    }
    var large by rememberSaveable(story.id) { mutableStateOf(false) }
    var translated by rememberSaveable(story.id) { mutableStateOf(false) }
    var focused by rememberSaveable(story.id) { mutableStateOf(active > 0) }
    val text = if (focused) lines[active].target else story.target
    val translation = if (focused) lines[active].translation else story.translation
    val player = rememberAudioPlayerController(story.courseId, text)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.stop()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    fun mark(index: Int) {
        active = index
        translated = false
        onBookmark(index)
    }
    val style = MaterialTheme.typography.bodyLarge.let {
        if (large) it.copy(fontSize = it.fontSize * 1.3f, lineHeight = it.lineHeight * 1.3f) else it
    }
    val favorite = saved?.favorite == true
    LingoCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Lingo Reader", style = MaterialTheme.typography.titleMedium)
                    if (saved?.completed == true) LingoBadge("Concluída", tone = LingoTone.Success)
                }
                TextButton(
                    onClick = { large = !large },
                    modifier = Modifier.semantics {
                        contentDescription = if (large) "Usar tamanho original" else "Aumentar letra"
                    }
                ) { Text(if (large) "A−" else "A+") }
                IconButton(onClick = onFavorite) {
                    Icon(
                        imageVector = if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (favorite) "Remover história dos favoritos" else "Favoritar história",
                        tint = if (favorite) LingoTokens.colors.coral else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FilterChip(
                    selected = focused,
                    onClick = { focused = !focused; translated = false },
                    label = { Text("Frase por frase") }
                )
                Text("${active + 1} de ${lines.size}", style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(vertical = 14.dp))
            }
            if (player.canPlay) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { if (player.isPlaying) player.stop() else player.play(1f) }) {
                        Icon(if (player.isPlaying) Icons.Filled.Close else Icons.Filled.PlayArrow, null,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (player.isPlaying) "Parar" else if (focused) "Ouvir frase" else "Ouvir história")
                    }
                    OutlinedButton(onClick = { player.play(.75f) }) { Text("Devagar") }
                }
            } else {
                Text("Áudio indisponível. Você pode continuar a leitura.", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                if (focused) "Toque numa palavra para consultar o significado."
                else "Toque no número da frase para marcar onde parou. Toque numa palavra para consultar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            lines.forEachIndexed { index, line ->
                if (focused && index != active) return@forEachIndexed
                val marked = index == active
                Surface(
                    color = if (marked) LingoTokens.colors.skyContainer.copy(alpha = .55f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = if (marked) BorderStroke(1.dp, LingoTokens.colors.sky) else null,
                    modifier = Modifier.fillMaxWidth().then(
                        if (focused) Modifier else Modifier.clickable(onClickLabel = "Marcar frase ${index + 1}") { mark(index) }
                    )
                ) {
                    Row(Modifier.padding(vertical = 12.dp).padding(end = 10.dp)) {
                        if (!focused) {
                            Text("${index + 1}", modifier = Modifier.widthIn(min = 40.dp).padding(start = 12.dp),
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        } else Spacer(Modifier.width(12.dp))
                        WordText(db, WordContext(story.courseId, visit, story.title), line.target, style)
                    }
                }
            }
            if (focused) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(enabled = active > 0, onClick = { mark(active - 1) }) { Text("Anterior") }
                    TextButton(enabled = active < lines.lastIndex, onClick = { mark(active + 1) }) { Text("Próxima") }
                }
            }
            TextButton(onClick = { translated = !translated }) {
                Text(if (translated) "Ocultar tradução" else "Ver tradução")
            }
            if (translated) Text(translation, style = style)
        }
    }
}
