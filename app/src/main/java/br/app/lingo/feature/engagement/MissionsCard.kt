package br.app.lingo.feature.engagement

import android.database.sqlite.SQLiteDatabase
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoCard
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoSounds
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.answerHaptic
import br.app.lingo.core.rememberReducedMotion
import br.app.lingo.feature.languages.Confetti
import br.app.lingo.widget.LingoWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin

private data class MissionState(val missions: List<Pair<Mission, Int>>, val opened: Boolean) {
    val done get() = if (opened) 3 else missions.count { (m, p) -> p >= m.target }
}

/** Number of finished missions for [day], for compact shortcuts. */
fun missionsDoneCount(db: SQLiteDatabase, day: LocalDate): Int = EngagementStore(db).missionsDone(day)

/** Today's three missions and, once all are done, the chest. */
@Composable
fun MissionsCard(
    db: SQLiteDatabase,
    day: LocalDate,
    soundsOn: Boolean,
    onChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LingoTokens.colors
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val context = view.context
    var revision by remember { mutableIntStateOf(0) }
    var state by remember(db, day) { mutableStateOf<MissionState?>(null) }
    var reward by remember(day) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(db, day, revision) {
        state = withContext(Dispatchers.IO) {
            val store = EngagementStore(db)
            if (store.chestOpened(day)) MissionState(emptyList(), opened = true)
            else {
                val activity = store.activity(day)
                MissionState(missionsFor(day).map { it to progressOf(it, activity) }, opened = false)
            }
        }
    }
    val current = state ?: return
    LingoCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Missões do dia", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text(
                "${current.done}/3",
                style = MaterialTheme.typography.titleMedium,
                color = if (current.done == 3) tokens.grass else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        current.missions.forEach { (mission, progress) -> MissionRow(mission, progress) }
        when {
            current.opened -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChestArt(Modifier.size(48.dp), open = true, animate = false)
                Text(
                    if (reward == true) "Baú aberto: +$CHEST_BONUS_XP XP e um protetor de sequência!"
                    else "Baú de hoje aberto: +$CHEST_BONUS_XP XP. Volte amanhã para novas missões.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.goldInk,
                    fontWeight = FontWeight.Bold
                )
            }
            current.done == 3 -> ChestReady(soundsOn) {
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        val store = EngagementStore(db)
                        val before = store.freezes()
                        if (store.openChest(day)) store.freezes() > before else null
                    }
                    if (result != null) {
                        if (soundsOn) LingoSounds.play(LingoSounds.Cue.Complete)
                        view.answerHaptic(true)
                        reward = result
                        LingoWidgetUpdater.refresh(context)
                    }
                    revision++
                    onChanged()
                }
            }
            else -> Text(
                "Complete as três para ganhar $CHEST_BONUS_XP XP e guardar até $MAX_FREEZES protetores de sequência.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MissionRow(mission: Mission, progress: Int) {
    val tokens = LingoTokens.colors
    val done = progress >= mission.target
    val accent = tokens.sky
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "${mission.title}: $progress de ${mission.target}" + if (done) ", concluída" else ""
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(40.dp).background(if (done) tokens.grass else accent.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (done) Icons.Default.Check else Icons.Default.Star,
                null,
                tint = if (done) Color.White else accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(mission.title, style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LingoProgress(
                    progress / mission.target.toFloat(),
                    Modifier.weight(1f),
                    color = if (done) tokens.grass else tokens.gold,
                    height = 10.dp
                )
                Text(
                    "$progress/${mission.target}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ChestReady(soundsOn: Boolean, onOpen: () -> Unit) {
    val reduced = rememberReducedMotion()
    var opening by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
        ChestArt(Modifier.size(96.dp).padding(bottom = 40.dp), open = opening, animate = !reduced && !opening)
        if (opening && !reduced) Confetti(Modifier.fillMaxSize())
        LingoAction(
            text = "Abrir baú",
            onClick = {
                if (!opening) {
                    opening = true
                    onOpen()
                }
            },
            enabled = !opening,
            containerColor = LingoTokens.colors.gold,
            contentColor = Color(0xFF4A3200),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        )
    }
}

/** Golden chest drawn in Canvas. Sways while closed; the lid flips open. */
@Composable
fun ChestArt(modifier: Modifier = Modifier, open: Boolean, animate: Boolean) {
    val tokens = LingoTokens.colors
    val sway = if (animate) {
        rememberInfiniteTransition(label = "chest").animateFloat(
            -5f, 5f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "sway"
        ).value
    } else 0f
    val lid = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open) { lid.animateTo(if (open) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 300f)) }
    val wood = Color(0xFFB0662B)
    val woodDark = Color(0xFF7A4219)
    Canvas(modifier.graphicsLayer { rotationZ = sway }) {
        val w = size.width
        val h = size.height
        val bodyTop = h * 0.45f
        val r = CornerRadius(w * 0.08f)
        if (lid.value > 0.3f) {
            // Glow from inside the open chest.
            drawCircle(tokens.gold.copy(alpha = 0.35f * lid.value), radius = w * 0.5f, center = Offset(w / 2, bodyTop))
            for (i in 0 until 8) {
                val a = Math.toRadians(-90.0 + (i - 3.5) * 18.0)
                drawLine(
                    tokens.gold.copy(alpha = 0.6f * lid.value),
                    Offset(w / 2, bodyTop),
                    Offset(w / 2 + cos(a).toFloat() * w * 0.55f, bodyTop + sin(a).toFloat() * w * 0.55f),
                    strokeWidth = w * 0.025f,
                    cap = StrokeCap.Round
                )
            }
        }
        drawRoundRect(woodDark, Offset(0f, bodyTop + h * 0.05f), Size(w, h - bodyTop - h * 0.05f), r)
        drawRoundRect(wood, Offset(0f, bodyTop), Size(w, h - bodyTop - h * 0.08f), r)
        drawRect(tokens.gold, Offset(w * 0.12f, bodyTop), Size(w * 0.1f, h - bodyTop - h * 0.08f))
        drawRect(tokens.gold, Offset(w * 0.78f, bodyTop), Size(w * 0.1f, h - bodyTop - h * 0.08f))
        rotate(-110f * lid.value, Offset(w * 0.04f, bodyTop)) {
            drawRoundRect(woodDark, Offset(0f, h * 0.14f), Size(w, bodyTop - h * 0.12f), CornerRadius(w * 0.2f, w * 0.2f))
            drawRoundRect(wood, Offset(0f, h * 0.12f), Size(w, bodyTop - h * 0.14f), CornerRadius(w * 0.2f, w * 0.2f))
            drawRect(tokens.gold, Offset(w * 0.12f, h * 0.12f), Size(w * 0.1f, bodyTop - h * 0.14f))
            drawRect(tokens.gold, Offset(w * 0.78f, h * 0.12f), Size(w * 0.1f, bodyTop - h * 0.14f))
            drawRoundRect(tokens.goldInk, Offset(w * 0.42f, bodyTop - h * 0.1f), Size(w * 0.16f, h * 0.16f), CornerRadius(w * 0.03f))
        }
    }
}

/** Six-armed snowflake used for streak freezes. */
@Composable
fun FreezeIcon(modifier: Modifier = Modifier, color: Color = LingoTokens.colors.sky) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val len = size.minDimension * 0.46f
        val stroke = Stroke(size.minDimension * 0.1f, cap = StrokeCap.Round)
        for (i in 0 until 6) {
            val a = Math.toRadians(i * 60.0 - 90)
            val end = Offset(c.x + cos(a).toFloat() * len, c.y + sin(a).toFloat() * len)
            drawLine(color, c, end, stroke.width, StrokeCap.Round)
            val mid = Offset(c.x + cos(a).toFloat() * len * 0.6f, c.y + sin(a).toFloat() * len * 0.6f)
            for (side in listOf(-1, 1)) {
                val b = a + side * Math.toRadians(40.0)
                drawLine(
                    color, mid,
                    Offset(mid.x + cos(b).toFloat() * len * 0.32f, mid.y + sin(b).toFloat() * len * 0.32f),
                    stroke.width * 0.8f, StrokeCap.Round
                )
            }
        }
    }
}
