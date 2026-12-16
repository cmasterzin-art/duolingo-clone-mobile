package br.app.lingo.feature.languages

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoTile
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.PuppyPose
import br.app.lingo.core.lipOf
import br.app.lingo.core.rememberReducedMotion
import br.app.lingo.domain.learning.Lesson

@Composable
internal fun unitColor(unitIndex: Int): Color = LingoTokens.colors.unitColors.let { it[unitIndex.mod(it.size)] }

/** Coloured unit banner that opens every stretch of the path. */
@Composable
internal fun TrailChapter(
    unit: String,
    number: Int,
    total: Int,
    done: Int,
    current: Boolean,
    review: () -> Unit
) {
    val color = unitColor(number - 1)
    val completed = total == done
    val level = unit.substringBefore(" · ").takeIf { it in setOf("Pré-A1", "A1", "A1+", "A2") } ?: "Pré-A1"
    val shape = RoundedCornerShape(LingoTokens.radius.lg)
    Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp)) {
        Box(Modifier.matchParentSize().padding(top = 5.dp).background(lipOf(color), shape))
        Column(
            Modifier.fillMaxWidth().padding(bottom = 5.dp).background(color, shape).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Unidade $number, nível $level",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                    Text(
                        unit.substringAfter(" · "),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                }
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = review)
                        .semantics { contentDescription = "Revisar unidade $number" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LingoProgress(
                    done.toFloat() / total,
                    Modifier.weight(1f),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.28f),
                    height = 10.dp
                )
                Text(
                    when {
                        completed -> "Concluída"
                        current -> "$done de $total, unidade atual"
                        else -> "$done de $total"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
        }
    }
}

/** Horizontal sway of the path, as a share of the room each side of the centre. */
private val zigzag = listOf(0f, -0.55f, -0.9f, -0.55f, 0f, 0.55f, 0.9f, 0.55f)
private val puppyPoses = listOf(PuppyPose.STUDY, PuppyPose.WAVE, PuppyPose.REVIEW, PuppyPose.ENCOURAGE, PuppyPose.SLEEP)

/**
 * One stop on the zig-zag path: a round 3D button. Tapping opens a card under it with the
 * lesson title, goal and the start button; the current stop floats a "start" bubble.
 */
@Composable
internal fun TrailLesson(
    lesson: Lesson,
    unitIndex: Int,
    routePosition: Int,
    chapterSize: Int,
    timesCompleted: Int,
    active: Boolean,
    recommended: Boolean,
    activeProgress: Float,
    expanded: Boolean,
    onToggle: () -> Unit,
    onStart: () -> Unit
) {
    val tokens = LingoTokens.colors
    val scheme = MaterialTheme.colorScheme
    val color = unitColor(unitIndex)
    val done = timesCompleted > 0
    val highlighted = active || recommended
    val status = when {
        active -> "Em andamento"
        recommended -> "Próxima lição"
        done -> if (timesCompleted == 1) "Concluída" else "Concluída $timesCompleted vezes"
        else -> "Lição disponível"
    }
    val showPuppy = chapterSize >= 3 && routePosition == 2 && !highlighted

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val room = ((maxWidth - 96.dp) / 2).coerceIn(0.dp, 84.dp)
        val shift = room * zigzag[routePosition % zigzag.size]
        Column(Modifier.fillMaxWidth().animateContentSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().padding(top = if (highlighted) 46.dp else 6.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                if (showPuppy) {
                    LingoPuppy(
                        pose = puppyPoses[unitIndex % puppyPoses.size],
                        modifier = Modifier
                            .align(if (shift <= 0.dp) Alignment.CenterEnd else Alignment.CenterStart)
                            .padding(horizontal = 6.dp)
                            .size(96.dp)
                    )
                }
                Box(Modifier.offset(x = shift), contentAlignment = Alignment.TopCenter) {
                    TrailNode(
                        color = color,
                        done = done,
                        highlighted = highlighted,
                        active = active,
                        progress = if (active) activeProgress else 0f,
                        description = "${lesson.title}. $status",
                        onClick = onToggle
                    )
                    if (highlighted && !expanded) {
                        StartBubble(if (active) "Continuar" else "Começar", color, Modifier.offset(y = (-44).dp))
                    }
                }
            }
            if (expanded) {
                LessonPopover(
                    lesson = lesson,
                    status = status,
                    color = if (done || highlighted) color else scheme.surfaceContainerHighest,
                    ink = if (done || highlighted) Color.White else scheme.onSurface,
                    tailShift = shift,
                    action = when {
                        active -> "Continuar"
                        done -> "Praticar de novo"
                        else -> "Começar, +10 XP"
                    },
                    actionColor = if (done || highlighted) color else tokens.action,
                    onStart = onStart
                )
            }
        }
    }
}

@Composable
private fun TrailNode(
    color: Color,
    done: Boolean,
    highlighted: Boolean,
    active: Boolean,
    progress: Float,
    description: String,
    onClick: () -> Unit
) {
    val tokens = LingoTokens.colors
    val scheme = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val travel by animateDpAsState(if (pressed) 6.dp else 0.dp, tween(60), label = "node travel")
    val colored = done || highlighted
    val face = if (colored) color else tokens.track
    val lip = if (colored) lipOf(color) else lipOf(tokens.track).copy(alpha = 0.55f)
    val ring = tokens.track
    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        if (highlighted) {
            Canvas(Modifier.size(96.dp)) {
                val w = 8.dp.toPx()
                val inset = w / 2
                val arcSize = Size(size.width - w, size.height - w)
                drawArc(ring, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
                if (progress > 0f) {
                    drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
                }
            }
        }
        Box(
            Modifier
                .size(width = 72.dp, height = 78.dp)
                .clip(RoundedCornerShape(50))
                .clickable(interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
        ) {
            Box(Modifier.align(Alignment.BottomCenter).size(72.dp).background(lip, CircleShape))
            Box(
                Modifier
                    .size(72.dp)
                    .offset { IntOffset(0, travel.roundToPx()) }
                    .background(face, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    when {
                        active -> Icons.Default.PlayArrow
                        done && !highlighted -> Icons.Default.Check
                        else -> Icons.Default.Star
                    },
                    contentDescription = null,
                    tint = if (colored) Color.White else scheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(34.dp)
                )
            }
        }
    }
}

@Composable
private fun StartBubble(text: String, color: Color, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val bob = if (reduced) null else {
        val transition = rememberInfiniteTransition(label = "bubble")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = -6f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "bubble bob"
        )
    }
    val tokens = LingoTokens.colors
    val surface = MaterialTheme.colorScheme.surface
    Column(
        modifier.graphicsLayer { translationY = (bob?.value ?: 0f).dp.toPx() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .background(surface, RoundedCornerShape(12.dp))
                .border(2.dp, tokens.tileBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text.uppercase(),
                color = color,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )
        }
        Canvas(Modifier.size(width = 16.dp, height = 9.dp).offset(y = (-2).dp)) {
            val tail = Path().apply {
                moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close()
            }
            drawPath(tail, surface)
            drawPath(tail, tokens.tileBorder, style = Stroke(2.dp.toPx()))
            drawLine(surface, Offset(2.dp.toPx(), 0f), Offset(size.width - 2.dp.toPx(), 0f), 3.dp.toPx())
        }
    }
}

@Composable
private fun LessonPopover(
    lesson: Lesson,
    status: String,
    color: Color,
    ink: Color,
    tailShift: androidx.compose.ui.unit.Dp,
    action: String,
    actionColor: Color,
    onStart: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.offset(x = tailShift).size(width = 22.dp, height = 11.dp)) {
            drawPath(Path().apply {
                moveTo(0f, size.height); lineTo(size.width / 2, 0f); lineTo(size.width, size.height); close()
            }, color)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(color, RoundedCornerShape(LingoTokens.radius.lg))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(status, style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.85f))
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall, color = ink)
            Text(lesson.goal, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.9f))
            LingoAction(
                text = action,
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                containerColor = if (ink == Color.White) Color.White else actionColor,
                contentColor = if (ink == Color.White) actionColor else LingoTokens.colors.onAction
            )
        }
    }
}

/** Shortcuts to the immersion sections, shown after the first unit. */
@Composable
internal fun TrailImmersionStations(
    openSection: (ImmersionSection) -> Unit
) {
    Column(Modifier.padding(top = 22.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LingoSectionHeader(title = "Outras paradas", subtitle = "Histórias, diálogos e escuta para variar o treino.")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(ImmersionSection.STORIES, ImmersionSection.DIALOGUES, ImmersionSection.LISTENING).forEachIndexed { i, section ->
                val tint = unitColor(i + 1)
                LingoTile(
                    onClick = { openSection(section) },
                    modifier = Modifier.weight(1f),
                    contentDescription = section.label
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            Modifier.size(40.dp).background(tint.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Icon(section.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp)) }
                        Text(
                            section.label,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
