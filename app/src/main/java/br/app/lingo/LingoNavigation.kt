package br.app.lingo

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoTokens
import br.app.lingo.core.rememberReducedMotion

private enum class Section(val route: String, val label: String) {
    HOME("home", "Início"),
    LEARNING("learning", "Idiomas"),
    MEALS("meals", "Alimentação"),
    PROFILE("profile", "Perfil")
}

@Composable
internal fun LingoNavigation(
    selected: String,
    returnToTrail: Boolean = false,
    navigate: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LingoTokens.colors
    val reduced = rememberReducedMotion()
    val fontScale = LocalDensity.current.fontScale
    Surface(color = colors.surface) {
        Column {
            HorizontalDivider(color = tokens.tileBorder, thickness = 2.dp)
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                Section.entries.forEach { section ->
                    val active = selected == section.route
                    val accent = when (section) {
                        Section.HOME -> tokens.flame
                        Section.LEARNING -> tokens.grass
                        Section.MEALS -> tokens.coral
                        Section.PROFILE -> tokens.unitColors[1]
                    }
                    val fillTarget = if (active) tokens.skyContainer else Color.Transparent
                    val rimTarget = if (active) tokens.sky else Color.Transparent
                    val fill = if (reduced) fillTarget else animateColorAsState(fillTarget, label = "tab selection").value
                    val rim = if (reduced) rimTarget else animateColorAsState(rimTarget, label = "tab rim").value
                    val iconInk = if (active) accent else colors.onSurfaceVariant
                    Column(
                        modifier = Modifier
                            .weight(if (section == Section.MEALS) (1.25f * fontScale).coerceIn(1.25f, 1.6f) else 1f)
                            .heightIn(min = 61.dp)
                            .semantics {
                                if (returnToTrail && section == Section.LEARNING) {
                                    text = AnnotatedString("Voltar à trilha")
                                }
                            }
                            .selectable(active, role = Role.Tab, onClick = { navigate(section.route) })
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            Modifier.size(56.dp, 34.dp)
                                .background(fill, RoundedCornerShape(12.dp))
                                .border(2.dp, rim, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) { SectionIcon(section, iconInk, active) }
                        Text(
                            section.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (active) tokens.onSkyContainer else colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionIcon(section: Section, ink: Color, filled: Boolean) {
    Canvas(Modifier.size(24.dp)) {
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            val line = Stroke(width = if (filled) 2.2f else 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val soft = ink.copy(alpha = if (filled) 0.28f else 0f)
            when (section) {
                Section.HOME -> {
                    val house = Path().apply {
                        moveTo(3f, 11f); lineTo(12f, 3.5f); lineTo(21f, 11f)
                        lineTo(19f, 11f); lineTo(19f, 20.5f); lineTo(14.6f, 20.5f)
                        lineTo(14.6f, 15f); lineTo(9.4f, 15f); lineTo(9.4f, 20.5f)
                        lineTo(5f, 20.5f); lineTo(5f, 11f); close()
                    }
                    drawPath(house, soft)
                    drawPath(house, ink, style = line)
                }
                Section.LEARNING -> {
                    drawCircle(soft, 2.4f, Offset(5f, 19f))
                    drawPath(Path().apply {
                        moveTo(5f, 18f)
                        cubicTo(5f, 13f, 18f, 16f, 18f, 9f)
                    }, ink, style = line)
                    drawCircle(ink, 2.4f, Offset(5f, 19f), style = line)
                    drawPath(Path().apply {
                        moveTo(18f, 2f); lineTo(19.4f, 5f); lineTo(22f, 6.5f)
                        lineTo(19.4f, 8f); lineTo(18f, 11f); lineTo(16.6f, 8f)
                        lineTo(14f, 6.5f); lineTo(16.6f, 5f); close()
                    }, ink, style = line)
                }
                Section.MEALS -> {
                    drawCircle(soft, 8.7f, Offset(12f, 12f))
                    drawCircle(ink, 8.7f, Offset(12f, 12f), style = line)
                    drawCircle(ink, 4.9f, Offset(12f, 12f), style = line)
                }
                Section.PROFILE -> {
                    drawCircle(soft, 3.4f, Offset(12f, 7f))
                    drawCircle(ink, 3.4f, Offset(12f, 7f), style = line)
                    drawPath(Path().apply {
                        moveTo(4.5f, 20f)
                        cubicTo(4.5f, 12f, 19.5f, 12f, 19.5f, 20f)
                        close()
                    }, ink, style = line)
                }
            }
        }
    }
}
