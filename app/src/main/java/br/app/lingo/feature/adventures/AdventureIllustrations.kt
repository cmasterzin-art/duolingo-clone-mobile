package br.app.lingo.feature.adventures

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.adventures.AdventureSceneType
import br.app.lingo.domain.adventures.CharacterRole

private data class ScenePalette(val top: Color, val bottom: Color, val accent: Color, val prop: Color)

private fun paletteFor(scene: AdventureSceneType): ScenePalette = when (scene) {
    AdventureSceneType.CAFE -> ScenePalette(Color(0xFFFFF3E0), Color(0xFFFFE0B2), Color(0xFF8D5524), Color(0xFFD87A34))
    AdventureSceneType.AIRPORT -> ScenePalette(Color(0xFFE3F2FD), Color(0xFFBBDEFB), Color(0xFF1565C0), Color(0xFF42A5F5))
    AdventureSceneType.HOTEL -> ScenePalette(Color(0xFFEDE7F6), Color(0xFFD1C4E9), Color(0xFF5E35B1), Color(0xFF9575CD))
    AdventureSceneType.RESTAURANT -> ScenePalette(Color(0xFFFCE4EC), Color(0xFFF8BBD0), Color(0xFFC2185B), Color(0xFFEC407A))
    AdventureSceneType.MARKET -> ScenePalette(Color(0xFFE8F5E9), Color(0xFFC8E6C9), Color(0xFF2E7D32), Color(0xFF66BB6A))
    AdventureSceneType.CAMPUS -> ScenePalette(Color(0xFFE0F7FA), Color(0xFFB2EBF2), Color(0xFF00838F), Color(0xFF26C6DA))
    AdventureSceneType.OFFICE -> ScenePalette(Color(0xFFECEFF1), Color(0xFFCFD8DC), Color(0xFF37474F), Color(0xFF78909C))
    AdventureSceneType.STREET -> ScenePalette(Color(0xFFF1F8E9), Color(0xFFDCEDC8), Color(0xFF558B2F), Color(0xFF9CCC65))
    AdventureSceneType.HEALTH -> ScenePalette(Color(0xFFE0F2F1), Color(0xFFB2DFDB), Color(0xFF00695C), Color(0xFF26A69A))
    AdventureSceneType.SHOP -> ScenePalette(Color(0xFFFFF8E1), Color(0xFFFFECB3), Color(0xFFEF6C00), Color(0xFFFFB74D))
}

/**
 * Original lightweight vector scene banner + expressive character avatar for Lingo Adventures.
 */
@Composable
fun AdventureSceneBanner(
    scene: AdventureSceneType,
    speakerName: String,
    role: CharacterRole,
    level: String,
    modifier: Modifier = Modifier
) {
    val palette = paletteFor(scene)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(palette.top, palette.bottom)))
    ) {
        // Scene vector backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Soft hills / floor band
            drawRoundRect(
                color = palette.prop.copy(alpha = 0.22f),
                topLeft = Offset(0f, h * 0.68f),
                size = Size(w, h * 0.36f),
                cornerRadius = CornerRadius(24f, 24f)
            )
            // Scene-specific iconic prop on the right side
            val cx = w * 0.84f
            val cy = h * 0.50f
            when (scene) {
                AdventureSceneType.CAFE -> {
                    // Coffee cup + steam
                    drawRoundRect(palette.accent, Offset(cx - 26f, cy - 10f), Size(52f, 44f), CornerRadius(12f, 12f))
                    drawCircle(palette.accent, 12f, Offset(cx + 28f, cy + 12f), style = Stroke(6f))
                    drawLine(palette.accent.copy(alpha = 0.6f), Offset(cx - 8f, cy - 22f), Offset(cx - 4f, cy - 36f), 4f, StrokeCap.Round)
                    drawLine(palette.accent.copy(alpha = 0.6f), Offset(cx + 8f, cy - 22f), Offset(cx + 12f, cy - 36f), 4f, StrokeCap.Round)
                }
                AdventureSceneType.AIRPORT -> {
                    // Stylized paper airplane
                    val plane = Path().apply {
                        moveTo(cx - 34f, cy + 8f)
                        lineTo(cx + 34f, cy - 20f)
                        lineTo(cx + 6f, cy + 24f)
                        close()
                    }
                    drawPath(plane, palette.accent)
                }
                AdventureSceneType.HOTEL, AdventureSceneType.OFFICE, AdventureSceneType.CAMPUS -> {
                    // Stylized building with windows
                    drawRoundRect(palette.accent, Offset(cx - 26f, cy - 34f), Size(52f, 68f), CornerRadius(8f, 8f))
                    for (r in 0..2) {
                        for (c in 0..1) {
                            drawRect(
                                Color.White.copy(alpha = 0.85f),
                                Offset(cx - 16f + c * 20f, cy - 24f + r * 18f),
                                Size(12f, 10f)
                            )
                        }
                    }
                }
                AdventureSceneType.RESTAURANT -> {
                    // Plate & cloche
                    drawArc(palette.accent, 180f, 180f, true, Offset(cx - 30f, cy - 14f), Size(60f, 54f))
                    drawCircle(palette.accent, 6f, Offset(cx, cy - 16f))
                    drawLine(palette.accent, Offset(cx - 36f, cy + 16f), Offset(cx + 36f, cy + 16f), 6f, StrokeCap.Round)
                }
                AdventureSceneType.HEALTH -> {
                    // Medical cross badge
                    drawCircle(Color.White.copy(alpha = 0.85f), 28f, Offset(cx, cy))
                    drawRoundRect(palette.accent, Offset(cx - 6f, cy - 18f), Size(12f, 36f), CornerRadius(4f, 4f))
                    drawRoundRect(palette.accent, Offset(cx - 18f, cy - 6f), Size(36f, 12f), CornerRadius(4f, 4f))
                }
                else -> {
                    // Friendly location pin / storefront awning
                    drawCircle(palette.accent, 22f, Offset(cx, cy - 4f))
                    drawCircle(Color.White.copy(alpha = 0.9f), 9f, Offset(cx, cy - 4f))
                }
            }
        }

        // Character avatar + name + badges
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CharacterAvatar(role = role, accent = palette.accent)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(8.dp), color = palette.accent) {
                        Text(
                            level,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.88f)) {
                        Text(
                            scene.labelPt,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF1F2937),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    speakerName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF1A242B)
                )
                Text(
                    role.displayNamePt,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF3A4A54)
                )
            }
        }
    }
}

@Composable
fun CharacterAvatar(role: CharacterRole, accent: Color, modifier: Modifier = Modifier) {
    val skin = when (role.ordinal % 3) {
        0 -> Color(0xFFF3C6A5)
        1 -> Color(0xFFD69E74)
        else -> Color(0xFF9E6B4B)
    }
    Box(
        modifier = modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Shoulders / uniform
            drawArc(
                color = accent,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(w * 0.12f, h * 0.62f),
                size = Size(w * 0.76f, h * 0.56f)
            )
            // Head
            drawCircle(skin, radius = w * 0.24f, center = Offset(w * 0.5f, h * 0.42f))
            // Hair cap
            drawArc(
                color = Color(0xFF2D2A32),
                startAngle = 185f,
                sweepAngle = 170f,
                useCenter = true,
                topLeft = Offset(w * 0.25f, h * 0.16f),
                size = Size(w * 0.50f, h * 0.34f)
            )
            // Friendly eyes
            drawCircle(Color(0xFF1E242B), radius = 2.6f, center = Offset(w * 0.42f, h * 0.43f))
            drawCircle(Color(0xFF1E242B), radius = 2.6f, center = Offset(w * 0.58f, h * 0.43f))
            // Smile
            drawArc(
                color = Color(0xFF5D2E1E),
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.41f, h * 0.45f),
                size = Size(w * 0.18f, h * 0.12f),
                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
            )
        }
    }
}
