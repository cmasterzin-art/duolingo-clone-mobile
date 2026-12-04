package br.app.lingo.feature.languages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoProgress
import br.app.lingo.core.LingoPuppy
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.PuppyPose
import java.util.Locale
import kotlin.math.roundToInt

internal enum class TrailKind(val label: String) {
    LESSON("Lição"),
    REVIEW("Revisar unidade"),
    STORY("Histórias"),
    DIALOGUE("Diálogos"),
    LISTENING("Escuta"),
    SPEAKING("Prática oral")
}

internal enum class TrailState(val label: String) {
    AVAILABLE("Disponível"),
    COMPLETE("Concluída"),
    NEXT("Próxima lição"),
    ACTIVE("Em andamento")
}

private enum class TrailScene { WELCOME, FAMILY, HOME, FOOD, MARKET, TRAVEL, WORK, SPEECH }

private fun trailScene(unit: String): TrailScene {
    val title = unit.lowercase(Locale.ROOT)
    return when {
        listOf("família", "pessoas").any(title::contains) -> TrailScene.FAMILY
        listOf("casa", "rotina").any(title::contains) -> TrailScene.HOME
        listOf("pedidos", "refei", "aliment", "comida", "restaurante", "café").any(title::contains) -> TrailScene.FOOD
        listOf("compras", "preço", "roupa", "loja").any(title::contains) -> TrailScene.MARKET
        listOf("viag", "transporte", "cidade", "trajeto", "deslocamento").any(title::contains) -> TrailScene.TRAVEL
        listOf("trabalho", "profiss", "estudo", "compromisso").any(title::contains) -> TrailScene.WORK
        listOf("encontro", "saudaç", "apresenta").any(title::contains) -> TrailScene.WELCOME
        else -> TrailScene.SPEECH
    }
}

@Composable
internal fun TrailChapter(
    unit: String,
    number: Int,
    total: Int,
    done: Int,
    current: Boolean
) {
    val scene = trailScene(unit)
    val colors = LingoTokens.colors
    val scheme = MaterialTheme.colorScheme
    val (background, ink) = when (scene) {
        TrailScene.WELCOME -> colors.heroBg to colors.heroOnBg
        TrailScene.HOME, TrailScene.TRAVEL -> colors.infoContainer to colors.onInfoContainer
        TrailScene.FOOD, TrailScene.FAMILY -> colors.successContainer to colors.onSuccessContainer
        TrailScene.MARKET, TrailScene.WORK -> colors.warningContainer to colors.onWarningContainer
        TrailScene.SPEECH -> scheme.primaryContainer to scheme.onPrimaryContainer
    }
    val level = unit.substringBefore(" · ").takeIf { it in setOf("Pré-A1", "A1", "A1+", "A2") } ?: "Pré-A1"
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 4.dp),
        color = background,
        contentColor = ink,
        shape = RoundedCornerShape(23.dp)
    ) {
        Column(Modifier.padding(horizontal = 17.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("UNIDADE $number  ·  $level", style = MaterialTheme.typography.labelSmall)
                    Text(
                        unit.substringAfter(" · "),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                if (LocalDensity.current.fontScale < 1.6f) {
                    SceneTile(scene, ink, Modifier.size(54.dp))
                }
            }
            Text(
                when {
                    total == done -> "Unidade concluída · $done/$total lições"
                    current -> "Unidade atual · $done/$total lições"
                    else -> "$done/$total lições"
                },
                style = MaterialTheme.typography.labelMedium
            )
            LingoProgress(
                done.toFloat() / total,
                Modifier.fillMaxWidth().height(6.dp),
                color = if (scene == TrailScene.WELCOME) colors.heroAccent else ink,
                trackColor = ink.copy(alpha = 0.21f)
            )
        }
    }
}

// The same midpoint is computed by two adjacent lazy items. Connectors stay continuous
// with different row heights and without a Canvas or coordinates spanning the whole list.
private val wave = floatArrayOf(0.50f, 0.28f, 0.36f, 0.61f, 0.73f, 0.60f, 0.43f, 0.27f, 0.39f, 0.56f)
internal fun trailPosition(step: Int): Float = wave[Math.floorMod(step, wave.size)]

@Composable
internal fun TrailTrackNode(
    trackWidth: Dp,
    position: Int,
    last: Boolean,
    title: String,
    kind: TrailKind,
    state: TrailState,
    progress: Float?,
    decorate: Boolean,
    unit: String,
    onOpen: () -> Unit,
    onContinue: () -> Unit
) {
    val colors = LingoTokens.colors
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val nodeSize = (trackWidth * 0.22f).coerceIn(62.dp, 76.dp)
    val ringSpace = 7.dp
    val depth = 7.dp
    val markerHeight = nodeSize + depth + ringSpace * 2
    val decorated = decorate && trackWidth >= 250.dp && density.fontScale < 1.45f
    val el = trailPosition(position)
    val captionAlignment = remember(el) {
        Alignment { child, track, _ ->
            val left = (track.width * el - child.width / 2f).roundToInt()
            IntOffset(left.coerceIn(0, (track.width - child.width).coerceAtLeast(0)), 0)
        }
    }
    val highlighted = state == TrailState.ACTIVE || state == TrailState.NEXT
    val amber = colors.heroAccent
    val face: Color
    val ink: Color
    val base: Color
    when {
        state == TrailState.ACTIVE -> {
            face = amber; ink = colors.heroOnAccent; base = colors.warning
        }
        state == TrailState.NEXT -> {
            face = scheme.primary; ink = scheme.onPrimary; base = lerp(scheme.primary, colors.heroBg, 0.55f)
        }
        state == TrailState.COMPLETE -> {
            face = colors.success; ink = colors.onSuccess; base = lerp(colors.success, Color.Black, 0.23f)
        }
        kind == TrailKind.REVIEW -> {
            face = colors.warningContainer; ink = colors.onWarningContainer
            base = lerp(face, ink, 0.28f)
        }
        kind != TrailKind.LESSON -> {
            face = colors.infoContainer; ink = colors.onInfoContainer
            base = lerp(face, ink, 0.28f)
        }
        else -> {
            face = scheme.primaryContainer; ink = scheme.onPrimaryContainer; base = lerp(face, ink, 0.28f)
        }
    }
    Column(
        Modifier.fillMaxWidth().drawWithCache {
            fun nodeX(fraction: Float) = size.width * fraction
            val inc = trailPosition(position - 1)
            val out = trailPosition(position + 1)
            val x = nodeX(el)
            val y = (ringSpace + nodeSize / 2).toPx()
            val start = nodeX((inc + el) / 2f)
            val end = nodeX((out + el) / 2f)
            val path = Path()
            if (position > 0) {
                path.moveTo(start, 0f)
                path.cubicTo(start, y * 0.4f, x, y * 0.63f, x, y)
            } else path.moveTo(x, y)
            if (!last) {
                val rise = size.height - y
                path.cubicTo(x, y + rise * 0.37f, end, size.height - rise * 0.4f, end, size.height)
            }
            onDrawBehind {
                drawPath(path, colors.notebookBorder, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    ) {
        Box(
            Modifier.fillMaxWidth().height(markerHeight).drawWithCache {
                val radius = nodeSize.toPx() / 2f
                val ringRadius = radius + 3.75.dp.toPx()
                val center = Offset(size.width * el, ringSpace.toPx() + radius)
                val baseCenter = center + Offset(0f, depth.toPx())
                val ringInk = if (state == TrailState.ACTIVE) colors.warning else scheme.primary
                val ringStroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                onDrawBehind {
                    if (highlighted) {
                        drawCircle(
                            ringInk.copy(alpha = if (progress == null) 0.42f else 0.25f),
                            radius = ringRadius,
                            center = center,
                            style = ringStroke
                        )
                        if (progress != null && progress > 0f) {
                            drawArc(
                                ringInk, startAngle = -90f, sweepAngle = progress.coerceIn(0f, 1f) * 360f,
                                useCenter = false, topLeft = center - Offset(ringRadius, ringRadius),
                                size = Size(ringRadius * 2f, ringRadius * 2f), style = ringStroke
                            )
                        }
                    }
                    drawCircle(base, radius, baseCenter)
                    drawCircle(face, radius, center)
                }
            }
        ) {
            if (decorated) {
                val opposite = if (el < 0.50f) 0.75f else 0.23f
                val decorationSize = 80.dp
                val at = (trackWidth * opposite - decorationSize / 2).coerceAtLeast(0.dp)
                if (position == 1 && kind == TrailKind.LESSON) {
                    LingoPuppy(
                        pose = if (state == TrailState.COMPLETE) PuppyPose.PROUD else PuppyPose.POINT,
                        modifier = Modifier.absoluteOffset(x = at, y = 4.dp).size(decorationSize),
                        animate = false
                    )
                } else {
                    SceneTile(
                        trailScene(unit),
                        colors.info,
                        Modifier.absoluteOffset(x = at + 9.dp, y = 17.dp).size(61.dp)
                    )
                }
            }
            Box(
                Modifier.absoluteOffset(x = trackWidth * el - nodeSize / 2, y = ringSpace)
                    .size(nodeSize, nodeSize + depth)
                    .clip(RoundedCornerShape(nodeSize / 2))
                    .semantics {
                        contentDescription = buildString {
                            append(title)
                            if (kind == TrailKind.LESSON) append(", ").append(state.label)
                            if (progress != null) append(", ").append((progress * 100).roundToInt()).append(" por cento")
                        }
                    }
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (kind == TrailKind.LESSON) "Ver lição" else "Abrir $title",
                        onClick = onOpen
                    )
            ) {
                Box(
                    Modifier.size(nodeSize),
                    contentAlignment = Alignment.Center
                ) {
                    val glyph = when (state) {
                        TrailState.COMPLETE -> Icons.Default.Check
                        TrailState.NEXT, TrailState.ACTIVE -> Icons.Default.PlayArrow
                        else -> if (kind == TrailKind.REVIEW) Icons.Default.Refresh else Icons.Default.Star
                    }
                    if (kind == TrailKind.LESSON || kind == TrailKind.REVIEW) {
                        Icon(glyph, null, Modifier.size(31.dp), tint = ink)
                    } else {
                        ActivityGlyph(kind, ink, Modifier.size(31.dp))
                    }
                }
            }
        }
        if (highlighted) {
            val calloutColor = if (state == TrailState.ACTIVE) colors.warningContainer else scheme.primaryContainer
            Box(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Canvas(Modifier.absoluteOffset(x = trackWidth * el - 7.dp).size(14.dp, 8.dp)) {
                    drawPath(Path().apply {
                        moveTo(center.x, 0f)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    }, calloutColor)
                }
                Surface(
                    modifier = Modifier.align(captionAlignment)
                        .widthIn(max = 260.dp)
                        .padding(horizontal = 8.dp)
                        .padding(top = 7.dp),
                    onClick = onContinue,
                    shape = RoundedCornerShape(15.dp),
                    color = calloutColor,
                    contentColor = if (state == TrailState.ACTIVE) colors.onWarningContainer else scheme.onPrimaryContainer
                ) {
                    Column(
                        Modifier.defaultMinSize(minHeight = 48.dp).padding(horizontal = 13.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            if (state == TrailState.ACTIVE) "Retomar · em andamento" else "Começar lição",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
        } else if (kind != TrailKind.LESSON) {
            Box(Modifier.fillMaxWidth()) {
                Surface(
                    modifier = Modifier.align(captionAlignment).padding(bottom = 4.dp),
                    color = scheme.surface,
                    shape = CircleShape
                ) {
                    Text(title, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ActivityGlyph(kind: TrailKind, ink: Color, modifier: Modifier) {
    Canvas(modifier) {
        scale(size.width / 32f, size.height / 32f, pivot = Offset.Zero) {
            when (kind) {
                TrailKind.STORY -> {
                    glyphPath(ink) {
                        moveTo(16f, 8f); cubicTo(12f, 5f, 7f, 5f, 3f, 7f); lineTo(3f, 24f)
                        cubicTo(8f, 22f, 12f, 23f, 16f, 26f)
                        cubicTo(20f, 23f, 24f, 22f, 29f, 24f); lineTo(29f, 7f)
                        cubicTo(25f, 5f, 20f, 5f, 16f, 8f); lineTo(16f, 25f)
                    }
                }
                TrailKind.DIALOGUE -> speech(ink)
                TrailKind.LISTENING -> {
                    glyphPath(ink) { moveTo(5f, 18f); lineTo(5f, 15f); cubicTo(5f, 2f, 27f, 2f, 27f, 15f); lineTo(27f, 18f) }
                    drawRoundRect(ink, Offset(3f, 15f), Size(7f, 11f), CornerRadius(2f))
                    drawRoundRect(ink, Offset(22f, 15f), Size(7f, 11f), CornerRadius(2f))
                }
                TrailKind.SPEAKING -> {
                    drawRoundRect(ink, Offset(12f, 3f), Size(8f, 16f), CornerRadius(4f))
                    glyphPath(ink) {
                        moveTo(7f, 15f); cubicTo(7f, 27f, 25f, 27f, 25f, 15f)
                        moveTo(16f, 24f); lineTo(16f, 29f); moveTo(11f, 29f); lineTo(21f, 29f)
                    }
                }
                TrailKind.LESSON, TrailKind.REVIEW -> Unit
            }
        }
    }
}

@Composable
private fun SceneTile(scene: TrailScene, ink: Color, modifier: Modifier) {
    Canvas(modifier) {
        scale(size.width / 32f, size.height / 32f, pivot = Offset.Zero) {
            drawCircle(ink.copy(alpha = 0.10f), 14f, Offset(16f, 16f))
            val strokeInk = ink.copy(alpha = 0.87f)
            when (scene) {
                TrailScene.WELCOME, TrailScene.SPEECH -> speech(strokeInk)
                TrailScene.FAMILY -> {
                    drawCircle(strokeInk, 3f, Offset(12f, 11f), style = Stroke(1.8f))
                    drawCircle(strokeInk, 2.5f, Offset(21f, 13f), style = Stroke(1.8f))
                    glyphPath(strokeInk) {
                        moveTo(5f, 24f); cubicTo(5f, 16f, 19f, 16f, 19f, 24f)
                        moveTo(20f, 18f); quadraticTo(27f, 18f, 27f, 24f)
                    }
                }
                TrailScene.HOME -> glyphPath(strokeInk) {
                    moveTo(5f, 16f); lineTo(16f, 6f); lineTo(27f, 16f)
                    moveTo(8f, 14f); lineTo(8f, 25f); lineTo(24f, 25f); lineTo(24f, 14f)
                    moveTo(13f, 25f); lineTo(13f, 19f); lineTo(19f, 19f); lineTo(19f, 25f)
                }
                TrailScene.FOOD -> {
                    drawCircle(strokeInk, 8f, Offset(16f, 16f), style = Stroke(2f))
                    drawCircle(strokeInk, 5f, Offset(16f, 16f), style = Stroke(1.4f))
                    drawLine(strokeInk, Offset(5f, 10f), Offset(5f, 23f), 1.6f, StrokeCap.Round)
                    drawLine(strokeInk, Offset(27f, 10f), Offset(27f, 23f), 1.6f, StrokeCap.Round)
                }
                TrailScene.MARKET, TrailScene.WORK -> glyphPath(strokeInk) {
                    moveTo(7f, 13f); lineTo(25f, 13f); lineTo(24f, 25f); lineTo(8f, 25f); close()
                    moveTo(12f, 13f); lineTo(12f, 10f); quadraticTo(16f, 4f, 20f, 10f); lineTo(20f, 13f)
                    moveTo(12f, 19f); lineTo(20f, 19f)
                }
                TrailScene.TRAVEL -> glyphPath(strokeInk) {
                    moveTo(5f, 17f); lineTo(13f, 16f); lineTo(18f, 7f); lineTo(22f, 7f); lineTo(20f, 15f)
                    lineTo(27f, 14f); quadraticTo(29f, 17f, 26f, 18f); lineTo(19f, 20f)
                    lineTo(21f, 25f); lineTo(17f, 25f); lineTo(14f, 21f); lineTo(8f, 22f); close()
                }
            }
        }
    }
}

private fun DrawScope.speech(ink: Color) {
    glyphPath(ink) {
        moveTo(10f, 7f); lineTo(22f, 7f); quadraticTo(27f, 7f, 27f, 12f); lineTo(27f, 18f)
        quadraticTo(27f, 23f, 22f, 23f); lineTo(13f, 23f); lineTo(7f, 27f); lineTo(8f, 22f)
        quadraticTo(5f, 21f, 5f, 18f); lineTo(5f, 12f); quadraticTo(5f, 7f, 10f, 7f); close()
    }
    listOf(11f, 16f, 21f).forEach { drawCircle(ink, 1f, Offset(it, 15f)) }
}

private fun DrawScope.glyphPath(ink: Color, points: Path.() -> Unit) {
    drawPath(Path().apply(points), ink, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
