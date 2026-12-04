package br.app.lingo

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private enum class Section(val route: String, val label: String) {
    HOME("home", "Início"),
    LEARNING("learning", "Idiomas"),
    MEALS("meals", "Alimentação"),
    PROFILE("profile", "Perfil")
}

@Composable
internal fun LingoNavigation(selected: String, navigate: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    Surface(color = colors.surfaceContainerLowest) {
        Column {
            HorizontalDivider(color = colors.outlineVariant)
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                Section.entries.forEach { section ->
                    val active = selected == section.route
                    val fill by animateColorAsState(
                        if (active) colors.primaryContainer else Color.Transparent,
                        label = "tab selection"
                    )
                    val iconInk = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
                    Column(
                        modifier = Modifier
                            .weight(if (section == Section.MEALS && fontScale >= 1.3f) 1.5f else 1f)
                            .heightIn(min = 61.dp)
                            .selectable(active, role = Role.Tab, onClick = { navigate(section.route) })
                            .padding(horizontal = 2.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            Modifier.size(48.dp, 29.dp).background(fill, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) { SectionIcon(section, iconInk) }
                        Text(
                            section.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) colors.onSurface else colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionIcon(section: Section, ink: Color) {
    Canvas(Modifier.size(22.dp)) {
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            val line = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (section) {
                Section.HOME -> drawPath(Path().apply {
                    moveTo(3f, 11f); lineTo(12f, 3.5f); lineTo(21f, 11f)
                    lineTo(19f, 11f); lineTo(19f, 20.5f); lineTo(14.6f, 20.5f)
                    lineTo(14.6f, 15f); lineTo(9.4f, 15f); lineTo(9.4f, 20.5f)
                    lineTo(5f, 20.5f); lineTo(5f, 11f); close()
                }, ink, style = line)
                Section.LEARNING -> {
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
                    drawCircle(ink, 8.7f, Offset(12f, 12f), style = line)
                    drawCircle(ink, 4.9f, Offset(12f, 12f), style = line)
                }
                Section.PROFILE -> {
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
