package br.app.lingo.feature.languages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoSectionHeader
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.PuppyPose
import br.app.lingo.domain.learning.Lesson

@Composable
internal fun TrailChapter(
    unit: String,
    number: Int,
    total: Int,
    done: Int,
    current: Boolean,
    review: () -> Unit
) {
    val colors = LingoTokens.colors
    val completed = total == done
    val (color, ink) = when {
        completed -> colors.successContainer to colors.onSuccessContainer
        current -> colors.heroBg to colors.heroOnBg
        else -> colors.infoContainer to colors.onInfoContainer
    }
    val level = unit.substringBefore(" · ").takeIf { it in setOf("Pré-A1", "A1", "A1+", "A2") } ?: "Pré-A1"
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp),
        color = color,
        contentColor = ink,
        shape = MaterialTheme.shapes.large
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("UNIDADE $number   /   CEFR $level", style = MaterialTheme.typography.labelMedium)
                    Text(
                        unit.substringAfter(" · "),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                if (completed || current) {
                    LingoPuppy(
                        pose = if (completed) PuppyPose.PROUD else PuppyPose.POINT,
                        modifier = Modifier.size(66.dp)
                    )
                }
            }
            LingoProgress(
                done.toFloat() / total,
                Modifier.fillMaxWidth(),
                color = if (current && !completed) colors.heroAccent else ink,
                trackColor = ink.copy(alpha = 0.18f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val progressLabel = if (completed) "Unidade concluída" else "$done/$total lições"
                Column(Modifier.weight(1f)) {
                    Text(progressLabel, style = MaterialTheme.typography.labelMedium)
                    if (current && !completed) Text("Unidade atual", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = review, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
                    Text("Revisar unidade", color = ink, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
    }
}

private val trailOffsets = listOf(0.dp, 12.dp, 22.dp, 12.dp)
private val nodeSize = 47.dp

@Composable
internal fun TrailLesson(
    lesson: Lesson,
    routePosition: Int,
    lastInChapter: Boolean,
    timesCompleted: Int,
    active: Boolean,
    recommended: Boolean,
    onClick: () -> Unit
) {
    val colors = LingoTokens.colors
    val scheme = MaterialTheme.colorScheme
    val done = timesCompleted > 0
    val highlighted = active || recommended
    val offset = trailOffsets[routePosition % trailOffsets.size]
    val previous = trailOffsets[(routePosition + trailOffsets.size - 1) % trailOffsets.size]
    val following = trailOffsets[(routePosition + 1) % trailOffsets.size]
    val line = colors.notebookBorder
    val (face, ink) = when {
        highlighted -> scheme.primary to scheme.onPrimary
        done -> colors.successContainer to colors.onSuccessContainer
        else -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
    }
    val shape = MaterialTheme.shapes.medium
    Row(
        modifier = Modifier.fillMaxWidth().drawBehind {
            // Every lazy row draws its own segment and shares endpoint coordinates with its neighbors.
            val inset = 8.dp.toPx() + nodeSize.toPx() / 2
            val x = inset + offset.toPx()
            val y = size.height / 2
            val start = inset + (previous.toPx() + offset.toPx()) / 2
            val end = inset + (offset.toPx() + following.toPx()) / 2
            val path = Path()
            if (routePosition > 0) {
                path.moveTo(start, 0f)
                path.quadraticTo(x, y / 2, x, y)
            } else path.moveTo(x, y)
            if (!lastInChapter) path.quadraticTo(x, y + y / 2, end, size.height)
            drawPath(path, line, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
        }.clickable(role = Role.Button, onClick = onClick).padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.padding(start = 8.dp, end = 10.dp).size(69.dp, 53.dp)
        ) {
            Box(
                Modifier.padding(start = offset).size(nodeSize, 53.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    Modifier.align(Alignment.BottomCenter).size(nodeSize)
                        .background(if (highlighted) colors.heroBg else line, CircleShape)
                )
                Box(
                    Modifier.size(nodeSize).background(face, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        when {
                            active -> Icons.Default.PlayArrow
                            done -> Icons.Default.Check
                            recommended -> Icons.Default.PlayArrow
                            else -> Icons.Default.Star
                        },
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        val cardColor = if (highlighted) scheme.primaryContainer else scheme.surface
        Surface(
            modifier = Modifier.weight(1f),
            color = cardColor,
            contentColor = if (highlighted) scheme.onPrimaryContainer else scheme.onSurface,
            shape = shape,
            border = BorderStroke(if (highlighted) 2.dp else 1.dp, if (highlighted) scheme.primary else line)
        ) {
            Row(
                modifier = Modifier.defaultMinSize(minHeight = 65.dp).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val status = when {
                        active -> "Em andamento"
                        done -> "Concluída $timesCompleted ×"
                        recommended -> "Próxima lição"
                        else -> "Lição disponível"
                    }
                    Text(status, style = MaterialTheme.typography.labelMedium)
                    Text(lesson.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(lesson.goal, style = MaterialTheme.typography.bodySmall)
                }
                if (highlighted) Icon(
                    Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrailImmersionStations(
    openSection: (ImmersionSection) -> Unit
) {
    Column(Modifier.padding(top = 18.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LingoSectionHeader(title = "Outras paradas")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(ImmersionSection.STORIES, ImmersionSection.DIALOGUES, ImmersionSection.LISTENING).forEach { section ->
                OutlinedButton(
                    onClick = { openSection(section) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(section.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(section.label, modifier = Modifier.padding(start = 5.dp))
                }
            }
        }
    }
}

