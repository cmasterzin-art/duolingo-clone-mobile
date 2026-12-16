package br.app.lingo.feature.nutrition

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.app.lingo.core.LingoAction
import br.app.lingo.core.LingoTokens

internal enum class NutritionSymbol {
    PLATE, MUG, LUNCH, SNACK, DINNER, GLASS, CALENDAR, HISTORY, BASKET
}

internal fun mealSymbol(category: String): NutritionSymbol = when (category) {
    "breakfast" -> NutritionSymbol.MUG
    "lunch" -> NutritionSymbol.LUNCH
    "snack" -> NutritionSymbol.SNACK
    "dinner" -> NutritionSymbol.DINNER
    "drink" -> NutritionSymbol.GLASS
    else -> NutritionSymbol.PLATE
}

@Composable
internal fun NutritionMark(symbol: NutritionSymbol, size: Dp = 42.dp) {
    val colors = LingoTokens.colors
    val ink = colors.onSuccessContainer
    val accent = colors.success
    Surface(
        modifier = Modifier.size(size),
        shape = RoundedCornerShape(LingoTokens.radius.sm),
        color = colors.successContainer
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(size * 0.55f)) {
                scale(this.size.width / 24f, this.size.height / 24f, pivot = Offset.Zero) {
                    val stroke = Stroke(1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)

                    fun outline(path: Path.() -> Unit) = drawPath(Path().apply(path), ink, style = stroke)
                    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
                        drawLine(ink, Offset(x1, y1), Offset(x2, y2), stroke.width, StrokeCap.Round)

                    when (symbol) {
                        NutritionSymbol.PLATE -> {
                            drawCircle(ink, 9.5f, Offset(12f, 12f), style = stroke)
                            drawCircle(accent, 5.4f, Offset(12f, 12f), style = stroke)
                            drawCircle(accent, 1.15f, Offset(12f, 12f))
                        }
                        NutritionSymbol.MUG -> {
                            outline {
                                moveTo(3.5f, 8f)
                                lineTo(16f, 8f)
                                lineTo(16f, 15f)
                                quadraticTo(16f, 19f, 12f, 19f)
                                lineTo(7.5f, 19f)
                                quadraticTo(3.5f, 19f, 3.5f, 15f)
                                close()
                                moveTo(16f, 9f)
                                lineTo(18.5f, 9f)
                                cubicTo(22f, 9f, 22f, 15f, 16f, 15f)
                            }
                            line(8.5f, 3f, 8.5f, 5f)
                            line(12f, 2f, 12f, 5f)
                        }
                        NutritionSymbol.LUNCH -> {
                            outline {
                                moveTo(4f, 3f)
                                lineTo(4f, 8f)
                                quadraticTo(4f, 11f, 7.5f, 11f)
                                quadraticTo(11f, 11f, 11f, 8f)
                                lineTo(11f, 3f)
                                moveTo(19f, 21f)
                                lineTo(19f, 3f)
                                quadraticTo(14f, 6f, 14f, 11.5f)
                                lineTo(19f, 11.5f)
                            }
                            line(7.5f, 3f, 7.5f, 21f)
                        }
                        NutritionSymbol.SNACK -> {
                            outline {
                                moveTo(12f, 8f)
                                cubicTo(8f, 4f, 3f, 7f, 3f, 12f)
                                cubicTo(3f, 17f, 6f, 21f, 9f, 21f)
                                quadraticTo(12f, 19f, 15f, 21f)
                                cubicTo(18f, 21f, 21f, 17f, 21f, 12f)
                                cubicTo(21f, 7f, 16f, 4f, 12f, 8f)
                                quadraticTo(12f, 3f, 16f, 2.5f)
                            }
                        }
                        NutritionSymbol.DINNER -> {
                            outline {
                                moveTo(2.5f, 12f)
                                lineTo(21.5f, 12f)
                                quadraticTo(20f, 20f, 12f, 20f)
                                quadraticTo(4f, 20f, 2.5f, 12f)
                                close()
                            }
                            line(8f, 9f, 10f, 5f)
                            line(13f, 9f, 16f, 3.5f)
                        }
                        NutritionSymbol.GLASS -> {
                            outline {
                                moveTo(5f, 4f)
                                lineTo(19f, 4f)
                                lineTo(17f, 21f)
                                lineTo(7f, 21f)
                                close()
                            }
                            line(6f, 9.5f, 18f, 9.5f)
                        }
                        NutritionSymbol.CALENDAR -> {
                            drawRoundRect(ink, Offset(3f, 5f), Size(18f, 16f), CornerRadius(2.5f), style = stroke)
                            line(3f, 10f, 21f, 10f)
                            line(8f, 3f, 8f, 7f)
                            line(16f, 3f, 16f, 7f)
                            drawCircle(accent, 1.5f, Offset(12f, 15.5f))
                        }
                        NutritionSymbol.HISTORY -> {
                            drawCircle(ink, 9f, Offset(12f, 12f), style = stroke)
                            line(12f, 7f, 12f, 12f)
                            line(12f, 12f, 16f, 14.5f)
                        }
                        NutritionSymbol.BASKET -> {
                            outline {
                                moveTo(3.5f, 9f)
                                lineTo(20.5f, 9f)
                                lineTo(18.5f, 20f)
                                lineTo(5.5f, 20f)
                                close()
                                moveTo(8f, 9f)
                                quadraticTo(8f, 3.5f, 12f, 3.5f)
                                quadraticTo(16f, 3.5f, 16f, 9f)
                            }
                            line(9.5f, 13f, 10f, 16.5f)
                            line(14.5f, 13f, 14f, 16.5f)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NutritionAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) = LingoAction(
    text = label,
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    uppercase = false,
    containerColor = LingoTokens.colors.success,
    contentColor = LingoTokens.colors.onSuccess
)

@Composable
internal fun NutritionChecklist(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    supporting: String? = null
) {
    val colors = LingoTokens.colors
    Surface(
        shape = RoundedCornerShape(LingoTokens.radius.sm),
        color = if (checked) colors.successContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = if (checked) colors.onSuccessContainer else MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LingoTokens.minTouchTarget)
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = colors.success,
                    checkmarkColor = colors.onSuccess
                )
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                if (!supporting.isNullOrBlank()) {
                    Text(supporting, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
