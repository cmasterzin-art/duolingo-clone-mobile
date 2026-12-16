package br.app.lingo.feature.memory

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.app.lingo.domain.learning.normalizedAnswer
import br.app.lingo.domain.memory.VocabularyEntry

enum class ConcreteVisualConcept(val accessibilityHintPt: String, val bgColor: Color, val primary: Color, val secondary: Color) {
    COFFEE("Ilustração de uma xícara de café", Color(0xFFFFF3E0), Color(0xFF795548), Color(0xFFD7CCC8)),
    TEA("Ilustração de uma xícara de chá com folha", Color(0xFFE8F5E9), Color(0xFF2E7D32), Color(0xFFA5D6A7)),
    WATER("Ilustração de um copo de água", Color(0xFFE1F5FE), Color(0xFF0288D1), Color(0xFF81D4FA)),
    BREAD("Ilustração de um pão", Color(0xFFFFF8E1), Color(0xFFC68400), Color(0xFFFFE082)),
    APPLE("Ilustração de uma maçã", Color(0xFFFFEBEE), Color(0xFFD32F2F), Color(0xFF388E3C)),
    MILK("Ilustração de uma caixa de leite", Color(0xFFE3F2FD), Color(0xFF1976D2), Color(0xFFFFFFFF)),
    EGG("Ilustração de um ovo", Color(0xFFFFFDE7), Color(0xFFFFB300), Color(0xFFFFF8E1)),
    FISH("Ilustração de um peixe", Color(0xFFE0F7FA), Color(0xFF00838F), Color(0xFF80DEEA)),
    BANANA("Ilustração de uma banana", Color(0xFFFFFDE7), Color(0xFFFBC02D), Color(0xFF6D4C41)),
    CHEESE("Ilustração de uma fatia de queijo", Color(0xFFFFF8E1), Color(0xFFFFB300), Color(0xFFFFE082)),
    SOUP("Ilustração de uma tigela de sopa", Color(0xFFFBE9E7), Color(0xFFD84315), Color(0xFFFFCCBC)),
    BOOK("Ilustração de um livro aberto", Color(0xFFEDE7F6), Color(0xFF5E35B1), Color(0xFFB39DDB)),
    KEY("Ilustração de uma chave", Color(0xFFFFFDE7), Color(0xFFF9A825), Color(0xFFFFF59D)),
    HOUSE("Ilustração de uma casa", Color(0xFFFBE9E7), Color(0xFFD84315), Color(0xFFFFAB91)),
    DOOR("Ilustração de uma porta", Color(0xFFEFEBE9), Color(0xFF6D4C41), Color(0xFFFFCA28)),
    TABLE("Ilustração de uma mesa", Color(0xFFFFF3E0), Color(0xFF8D6E63), Color(0xFFBCAAA4)),
    CHAIR("Ilustração de uma cadeira", Color(0xFFEFEBE9), Color(0xFF5D4037), Color(0xFFBCAAA4)),
    WINDOW("Ilustração de uma janela", Color(0xFFE1F5FE), Color(0xFF0277BD), Color(0xFFB3E5FC)),
    BED("Ilustração de uma cama", Color(0xFFEDE7F6), Color(0xFF4527A0), Color(0xFFB39DDB)),
    PEN("Ilustração de uma caneta", Color(0xFFE8EAF6), Color(0xFF283593), Color(0xFF9FA8DA)),
    CAR("Ilustração de um carro", Color(0xFFE8EAF6), Color(0xFF3949AB), Color(0xFF9FA8DA)),
    BUS("Ilustração de um ônibus", Color(0xFFFFF8E1), Color(0xFFF57F17), Color(0xFFFFE082)),
    TRAIN("Ilustração de um trem", Color(0xFFE0F2F1), Color(0xFF00695C), Color(0xFF80CBC4)),
    PLANE("Ilustração de um avião", Color(0xFFE3F2FD), Color(0xFF1565C0), Color(0xFF90CAF9)),
    BICYCLE("Ilustração de uma bicicleta", Color(0xFFE8F5E9), Color(0xFF2E7D32), Color(0xFF455A64)),
    SUN("Ilustração do sol", Color(0xFFFFFDE7), Color(0xFFF9A825), Color(0xFFFFEE58)),
    MOON("Ilustração da lua crescente", Color(0xFFE8EAF6), Color(0xFF283593), Color(0xFFFFF59D)),
    CLOUD("Ilustração de uma nuvem", Color(0xFFE1F5FE), Color(0xFF607D8B), Color(0xFFFFFFFF)),
    RAIN("Ilustração de nuvem com chuva", Color(0xFFE1F5FE), Color(0xFF0277BD), Color(0xFF90A4AE)),
    CLOCK("Ilustração de um relógio", Color(0xFFECEFF1), Color(0xFF37474F), Color(0xFFEF5350)),
    PHONE("Ilustração de um telefone celular", Color(0xFFE0F7FA), Color(0xFF00838F), Color(0xFF80DEEA)),
    BAG("Ilustração de uma mala", Color(0xFFFCE4EC), Color(0xFFC2185B), Color(0xFFF48FB1)),
    SHIRT("Ilustração de uma camisa", Color(0xFFE8F5E9), Color(0xFF388E3C), Color(0xFFA5D6A7)),
    HAT("Ilustração de um chapéu", Color(0xFFFFF3E0), Color(0xFF6D4C41), Color(0xFFFFB74D)),
    SHOE("Ilustração de um sapato", Color(0xFFECEFF1), Color(0xFF37474F), Color(0xFFB0BEC5)),
    DOG("Ilustração de um cachorro", Color(0xFFFFF3E0), Color(0xFF8D5524), Color(0xFFFFCC80)),
    CAT("Ilustração de um gato", Color(0xFFF3E5F5), Color(0xFF7B1FA2), Color(0xFFCE93D8)),
    TREE("Ilustração de uma árvore", Color(0xFFE8F5E9), Color(0xFF2E7D32), Color(0xFF795548)),
    FLOWER("Ilustração de uma flor", Color(0xFFFCE4EC), Color(0xFFD81B60), Color(0xFFFFD54F)),
    TICKET("Ilustração de um bilhete", Color(0xFFFFF8E1), Color(0xFFEF6C00), Color(0xFFFFCC80)),
    MONEY("Ilustração de dinheiro ou cartão", Color(0xFFE8F5E9), Color(0xFF1B5E20), Color(0xFF81C784)),
    HOSPITAL("Ilustração de clínica ou farmácia", Color(0xFFE0F2F1), Color(0xFF00796B), Color(0xFFEF5350))
}

/**
 * Maps 42 unambiguous concrete vocabulary concepts (EN and ES) to distinct original vector illustrations.
 * Never returns artificial imagery for abstract terms, verbs, or ambiguous phrases.
 */
object VocabularyIllustrationCatalog {
    private val exactConceptMap: Map<String, ConcreteVisualConcept> = mapOf(
        "coffee" to ConcreteVisualConcept.COFFEE, "a coffee" to ConcreteVisualConcept.COFFEE,
        "café" to ConcreteVisualConcept.COFFEE, "el café" to ConcreteVisualConcept.COFFEE, "un café" to ConcreteVisualConcept.COFFEE,
        "tea" to ConcreteVisualConcept.TEA, "té" to ConcreteVisualConcept.TEA, "el té" to ConcreteVisualConcept.TEA,
        "water" to ConcreteVisualConcept.WATER, "agua" to ConcreteVisualConcept.WATER, "el agua" to ConcreteVisualConcept.WATER,
        "bread" to ConcreteVisualConcept.BREAD, "pan" to ConcreteVisualConcept.BREAD, "el pan" to ConcreteVisualConcept.BREAD,
        "apple" to ConcreteVisualConcept.APPLE, "an apple" to ConcreteVisualConcept.APPLE, "manzana" to ConcreteVisualConcept.APPLE, "la manzana" to ConcreteVisualConcept.APPLE,
        "milk" to ConcreteVisualConcept.MILK, "leche" to ConcreteVisualConcept.MILK, "la leche" to ConcreteVisualConcept.MILK,
        "egg" to ConcreteVisualConcept.EGG, "eggs" to ConcreteVisualConcept.EGG, "huevo" to ConcreteVisualConcept.EGG, "huevos" to ConcreteVisualConcept.EGG,
        "fish" to ConcreteVisualConcept.FISH, "pescado" to ConcreteVisualConcept.FISH, "pez" to ConcreteVisualConcept.FISH,
        "banana" to ConcreteVisualConcept.BANANA, "plátano" to ConcreteVisualConcept.BANANA,
        "cheese" to ConcreteVisualConcept.CHEESE, "queso" to ConcreteVisualConcept.CHEESE,
        "soup" to ConcreteVisualConcept.SOUP, "sopa" to ConcreteVisualConcept.SOUP,
        "book" to ConcreteVisualConcept.BOOK, "a book" to ConcreteVisualConcept.BOOK, "libro" to ConcreteVisualConcept.BOOK, "el libro" to ConcreteVisualConcept.BOOK,
        "key" to ConcreteVisualConcept.KEY, "the key" to ConcreteVisualConcept.KEY, "llave" to ConcreteVisualConcept.KEY, "la llave" to ConcreteVisualConcept.KEY,
        "house" to ConcreteVisualConcept.HOUSE, "home" to ConcreteVisualConcept.HOUSE, "casa" to ConcreteVisualConcept.HOUSE, "la casa" to ConcreteVisualConcept.HOUSE,
        "door" to ConcreteVisualConcept.DOOR, "the door" to ConcreteVisualConcept.DOOR, "puerta" to ConcreteVisualConcept.DOOR, "la puerta" to ConcreteVisualConcept.DOOR,
        "table" to ConcreteVisualConcept.TABLE, "the table" to ConcreteVisualConcept.TABLE, "mesa" to ConcreteVisualConcept.TABLE, "la mesa" to ConcreteVisualConcept.TABLE,
        "chair" to ConcreteVisualConcept.CHAIR, "silla" to ConcreteVisualConcept.CHAIR, "la silla" to ConcreteVisualConcept.CHAIR,
        "window" to ConcreteVisualConcept.WINDOW, "ventana" to ConcreteVisualConcept.WINDOW, "la ventana" to ConcreteVisualConcept.WINDOW,
        "bed" to ConcreteVisualConcept.BED, "cama" to ConcreteVisualConcept.BED, "la cama" to ConcreteVisualConcept.BED,
        "pen" to ConcreteVisualConcept.PEN, "bolígrafo" to ConcreteVisualConcept.PEN, "pluma" to ConcreteVisualConcept.PEN,
        "clock" to ConcreteVisualConcept.CLOCK, "watch" to ConcreteVisualConcept.CLOCK, "reloj" to ConcreteVisualConcept.CLOCK,
        "phone" to ConcreteVisualConcept.PHONE, "teléfono" to ConcreteVisualConcept.PHONE, "el teléfono" to ConcreteVisualConcept.PHONE,
        "bag" to ConcreteVisualConcept.BAG, "suitcase" to ConcreteVisualConcept.BAG, "maleta" to ConcreteVisualConcept.BAG, "bolsa" to ConcreteVisualConcept.BAG,
        "shirt" to ConcreteVisualConcept.SHIRT, "camisa" to ConcreteVisualConcept.SHIRT, "la camisa" to ConcreteVisualConcept.SHIRT,
        "hat" to ConcreteVisualConcept.HAT, "sombrero" to ConcreteVisualConcept.HAT,
        "shoe" to ConcreteVisualConcept.SHOE, "shoes" to ConcreteVisualConcept.SHOE, "zapato" to ConcreteVisualConcept.SHOE, "zapatos" to ConcreteVisualConcept.SHOE,
        "car" to ConcreteVisualConcept.CAR, "coche" to ConcreteVisualConcept.CAR, "carro" to ConcreteVisualConcept.CAR,
        "bus" to ConcreteVisualConcept.BUS, "autobús" to ConcreteVisualConcept.BUS,
        "train" to ConcreteVisualConcept.TRAIN, "tren" to ConcreteVisualConcept.TRAIN, "el tren" to ConcreteVisualConcept.TRAIN,
        "plane" to ConcreteVisualConcept.PLANE, "airplane" to ConcreteVisualConcept.PLANE, "avión" to ConcreteVisualConcept.PLANE, "el avión" to ConcreteVisualConcept.PLANE,
        "bicycle" to ConcreteVisualConcept.BICYCLE, "bike" to ConcreteVisualConcept.BICYCLE, "bicicleta" to ConcreteVisualConcept.BICYCLE,
        "ticket" to ConcreteVisualConcept.TICKET, "boleto" to ConcreteVisualConcept.TICKET, "billete" to ConcreteVisualConcept.TICKET,
        "money" to ConcreteVisualConcept.MONEY, "card" to ConcreteVisualConcept.MONEY, "dinero" to ConcreteVisualConcept.MONEY, "tarjeta" to ConcreteVisualConcept.MONEY,
        "sun" to ConcreteVisualConcept.SUN, "sol" to ConcreteVisualConcept.SUN, "el sol" to ConcreteVisualConcept.SUN,
        "moon" to ConcreteVisualConcept.MOON, "luna" to ConcreteVisualConcept.MOON, "la luna" to ConcreteVisualConcept.MOON,
        "cloud" to ConcreteVisualConcept.CLOUD, "nube" to ConcreteVisualConcept.CLOUD,
        "rain" to ConcreteVisualConcept.RAIN, "lluvia" to ConcreteVisualConcept.RAIN, "la lluvia" to ConcreteVisualConcept.RAIN,
        "tree" to ConcreteVisualConcept.TREE, "árbol" to ConcreteVisualConcept.TREE, "park" to ConcreteVisualConcept.TREE, "parque" to ConcreteVisualConcept.TREE,
        "flower" to ConcreteVisualConcept.FLOWER, "flor" to ConcreteVisualConcept.FLOWER,
        "dog" to ConcreteVisualConcept.DOG, "perro" to ConcreteVisualConcept.DOG, "el perro" to ConcreteVisualConcept.DOG,
        "cat" to ConcreteVisualConcept.CAT, "gato" to ConcreteVisualConcept.CAT, "el gato" to ConcreteVisualConcept.CAT,
        "hospital" to ConcreteVisualConcept.HOSPITAL, "pharmacy" to ConcreteVisualConcept.HOSPITAL, "farmacia" to ConcreteVisualConcept.HOSPITAL
    )

    fun conceptFor(entry: VocabularyEntry): ConcreteVisualConcept? {
        val norm = normalizedAnswer(entry.term)
        exactConceptMap[norm]?.let { return it }
        val tokens = norm.split(' ').filter { it.isNotBlank() }
        if (tokens.size in 2..3) {
            val determiners = setOf("a", "an", "the", "my", "el", "la", "un", "una", "mi")
            if (tokens.first() in determiners) {
                exactConceptMap[tokens.drop(1).joinToString(" ")]?.let { return it }
            }
        }
        return null
    }
}

@Composable
fun ConcreteConceptIllustration(
    concept: ConcreteVisualConcept,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(124.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(concept.bgColor)
            .semantics { contentDescription = concept.accessibilityHintPt },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val p = concept.primary
            val s = concept.secondary
            when (concept) {
                ConcreteVisualConcept.COFFEE, ConcreteVisualConcept.TEA -> {
                    drawRoundRect(p, Offset(cx - 28f, cy - 10f), Size(56f, 44f), CornerRadius(14f, 14f))
                    drawCircle(p, 12f, Offset(cx + 30f, cy + 12f), style = Stroke(6f))
                    drawLine(p.copy(alpha = 0.6f), Offset(cx - 10f, cy - 20f), Offset(cx - 6f, cy - 34f), 4f, StrokeCap.Round)
                    drawLine(p.copy(alpha = 0.6f), Offset(cx + 8f, cy - 20f), Offset(cx + 12f, cy - 34f), 4f, StrokeCap.Round)
                    if (concept == ConcreteVisualConcept.TEA) drawOval(s, Offset(cx - 12f, cy + 4f), Size(24f, 14f))
                }
                ConcreteVisualConcept.WATER -> {
                    val glass = Path().apply { moveTo(cx - 24f, cy - 30f); lineTo(cx + 24f, cy - 30f); lineTo(cx + 18f, cy + 32f); lineTo(cx - 18f, cy + 32f); close() }
                    drawPath(glass, s)
                    val water = Path().apply { moveTo(cx - 21f, cy - 6f); lineTo(cx + 21f, cy - 6f); lineTo(cx + 18f, cy + 32f); lineTo(cx - 18f, cy + 32f); close() }
                    drawPath(water, p)
                }
                ConcreteVisualConcept.MILK -> {
                    drawRoundRect(s, Offset(cx - 22f, cy - 16f), Size(44f, 52f), CornerRadius(6f, 6f))
                    drawRoundRect(p, Offset(cx - 22f, cy - 16f), Size(44f, 52f), CornerRadius(6f, 6f), style = Stroke(4f))
                    val top = Path().apply { moveTo(cx - 22f, cy - 16f); lineTo(cx, cy - 34f); lineTo(cx + 22f, cy - 16f); close() }
                    drawPath(top, p)
                    drawRect(p.copy(alpha = 0.35f), Offset(cx - 16f, cy + 2f), Size(32f, 16f))
                }
                ConcreteVisualConcept.APPLE -> {
                    drawCircle(p, 28f, Offset(cx, cy + 6f))
                    drawLine(Color(0xFF5D4037), Offset(cx, cy - 22f), Offset(cx + 4f, cy - 36f), 5f, StrokeCap.Round)
                    drawOval(s, Offset(cx + 4f, cy - 34f), Size(20f, 11f))
                }
                ConcreteVisualConcept.BREAD -> {
                    drawRoundRect(p, Offset(cx - 34f, cy - 12f), Size(68f, 36f), CornerRadius(18f, 18f))
                    drawLine(s, Offset(cx - 16f, cy - 8f), Offset(cx - 8f, cy + 6f), 4f, StrokeCap.Round)
                    drawLine(s, Offset(cx + 2f, cy - 8f), Offset(cx + 10f, cy + 6f), 4f, StrokeCap.Round)
                }
                ConcreteVisualConcept.EGG -> {
                    drawOval(Color.White, Offset(cx - 22f, cy - 30f), Size(44f, 60f))
                    drawOval(p, Offset(cx - 22f, cy - 30f), Size(44f, 60f), style = Stroke(4f))
                    drawCircle(p, 11f, Offset(cx, cy + 4f))
                }
                ConcreteVisualConcept.FISH -> {
                    drawOval(p, Offset(cx - 30f, cy - 16f), Size(48f, 32f))
                    val tail = Path().apply { moveTo(cx + 16f, cy); lineTo(cx + 34f, cy - 16f); lineTo(cx + 34f, cy + 16f); close() }
                    drawPath(tail, p)
                    drawCircle(Color.White, 4f, Offset(cx - 16f, cy - 4f))
                }
                ConcreteVisualConcept.BANANA -> {
                    drawArc(p, 20f, 150f, false, Offset(cx - 32f, cy - 26f), Size(64f, 52f), style = Stroke(14f, cap = StrokeCap.Round))
                    drawCircle(s, 4f, Offset(cx + 28f, cy + 4f))
                }
                ConcreteVisualConcept.CHEESE -> {
                    val wedge = Path().apply { moveTo(cx - 32f, cy + 20f); lineTo(cx + 32f, cy + 20f); lineTo(cx + 24f, cy - 22f); close() }
                    drawPath(wedge, p)
                    drawCircle(s, 6f, Offset(cx + 2f, cy + 6f))
                    drawCircle(s, 4f, Offset(cx + 16f, cy - 4f))
                }
                ConcreteVisualConcept.SOUP -> {
                    drawArc(p, 0f, 180f, true, Offset(cx - 34f, cy - 12f), Size(68f, 52f))
                    drawLine(s, Offset(cx - 10f, cy - 18f), Offset(cx - 6f, cy - 30f), 4f, StrokeCap.Round)
                    drawLine(s, Offset(cx + 8f, cy - 18f), Offset(cx + 12f, cy - 30f), 4f, StrokeCap.Round)
                }
                ConcreteVisualConcept.BOOK -> {
                    drawRoundRect(p, Offset(cx - 34f, cy - 24f), Size(32f, 48f), CornerRadius(6f, 6f))
                    drawRoundRect(p.copy(alpha = 0.85f), Offset(cx + 2f, cy - 24f), Size(32f, 48f), CornerRadius(6f, 6f))
                    drawLine(s, Offset(cx - 26f, cy - 10f), Offset(cx - 10f, cy - 10f), 3f)
                    drawLine(s, Offset(cx + 10f, cy - 10f), Offset(cx + 26f, cy - 10f), 3f)
                }
                ConcreteVisualConcept.KEY -> {
                    drawCircle(p, 16f, Offset(cx - 18f, cy), style = Stroke(7f))
                    drawLine(p, Offset(cx - 2f, cy), Offset(cx + 34f, cy), 7f, StrokeCap.Round)
                    drawLine(p, Offset(cx + 20f, cy), Offset(cx + 20f, cy + 12f), 6f, StrokeCap.Round)
                    drawLine(p, Offset(cx + 30f, cy), Offset(cx + 30f, cy + 10f), 6f, StrokeCap.Round)
                }
                ConcreteVisualConcept.HOUSE -> {
                    val roof = Path().apply { moveTo(cx, cy - 36f); lineTo(cx + 36f, cy - 4f); lineTo(cx - 36f, cy - 4f); close() }
                    drawPath(roof, p)
                    drawRoundRect(s, Offset(cx - 26f, cy - 4f), Size(52f, 38f), CornerRadius(4f, 4f))
                    drawRect(p, Offset(cx - 8f, cy + 12f), Size(16f, 22f))
                }
                ConcreteVisualConcept.DOOR -> {
                    drawRoundRect(p, Offset(cx - 22f, cy - 34f), Size(44f, 68f), CornerRadius(6f, 6f))
                    drawCircle(s, 5f, Offset(cx + 12f, cy + 2f))
                }
                ConcreteVisualConcept.TABLE -> {
                    drawRoundRect(p, Offset(cx - 36f, cy - 16f), Size(72f, 12f), CornerRadius(4f, 4f))
                    drawRect(s, Offset(cx - 28f, cy - 4f), Size(8f, 32f))
                    drawRect(s, Offset(cx + 20f, cy - 4f), Size(8f, 32f))
                }
                ConcreteVisualConcept.CHAIR -> {
                    drawRect(p, Offset(cx - 18f, cy - 32f), Size(8f, 34f))
                    drawRect(p, Offset(cx - 18f, cy - 2f), Size(36f, 8f))
                    drawRect(s, Offset(cx - 18f, cy + 6f), Size(7f, 26f))
                    drawRect(s, Offset(cx + 11f, cy + 6f), Size(7f, 26f))
                }
                ConcreteVisualConcept.WINDOW -> {
                    drawRoundRect(s, Offset(cx - 28f, cy - 28f), Size(56f, 56f), CornerRadius(6f, 6f))
                    drawRoundRect(p, Offset(cx - 28f, cy - 28f), Size(56f, 56f), CornerRadius(6f, 6f), style = Stroke(5f))
                    drawLine(p, Offset(cx, cy - 28f), Offset(cx, cy + 28f), 4f)
                    drawLine(p, Offset(cx - 28f, cy), Offset(cx + 28f, cy), 4f)
                }
                ConcreteVisualConcept.BED -> {
                    drawRoundRect(p, Offset(cx - 34f, cy - 4f), Size(68f, 22f), CornerRadius(6f, 6f))
                    drawRoundRect(s, Offset(cx - 28f, cy - 16f), Size(20f, 12f), CornerRadius(5f, 5f))
                    drawRect(p, Offset(cx - 34f, cy - 24f), Size(7f, 48f))
                    drawRect(p, Offset(cx + 27f, cy + 12f), Size(7f, 12f))
                }
                ConcreteVisualConcept.PEN -> {
                    drawLine(p, Offset(cx - 26f, cy + 26f), Offset(cx + 26f, cy - 26f), 10f, StrokeCap.Round)
                    drawLine(s, Offset(cx + 14f, cy - 14f), Offset(cx + 26f, cy - 26f), 10f, StrokeCap.Round)
                }
                ConcreteVisualConcept.SUN -> {
                    drawCircle(p, 20f, Offset(cx, cy))
                    for (deg in 0 until 360 step 45) {
                        val rad = Math.toRadians(deg.toDouble())
                        drawLine(
                            p,
                            Offset(cx + (26f * kotlin.math.cos(rad)).toFloat(), cy + (26f * kotlin.math.sin(rad)).toFloat()),
                            Offset(cx + (36f * kotlin.math.cos(rad)).toFloat(), cy + (36f * kotlin.math.sin(rad)).toFloat()),
                            4f,
                            StrokeCap.Round
                        )
                    }
                }
                ConcreteVisualConcept.MOON -> {
                    drawCircle(p, 26f, Offset(cx - 4f, cy))
                    drawCircle(concept.bgColor, 22f, Offset(cx + 10f, cy - 6f))
                }
                ConcreteVisualConcept.CLOUD, ConcreteVisualConcept.RAIN -> {
                    drawCircle(s, 18f, Offset(cx - 14f, cy - 6f))
                    drawCircle(s, 22f, Offset(cx + 6f, cy - 10f))
                    drawRoundRect(s, Offset(cx - 30f, cy - 6f), Size(60f, 20f), CornerRadius(10f, 10f))
                    if (concept == ConcreteVisualConcept.RAIN) {
                        drawLine(p, Offset(cx - 14f, cy + 18f), Offset(cx - 18f, cy + 30f), 4f, StrokeCap.Round)
                        drawLine(p, Offset(cx, cy + 18f), Offset(cx - 4f, cy + 30f), 4f, StrokeCap.Round)
                        drawLine(p, Offset(cx + 14f, cy + 18f), Offset(cx + 10f, cy + 30f), 4f, StrokeCap.Round)
                    }
                }
                ConcreteVisualConcept.CLOCK -> {
                    drawCircle(Color.White, 30f, Offset(cx, cy))
                    drawCircle(p, 30f, Offset(cx, cy), style = Stroke(5f))
                    drawLine(p, Offset(cx, cy), Offset(cx, cy - 16f), 4f, StrokeCap.Round)
                    drawLine(s, Offset(cx, cy), Offset(cx + 14f, cy + 4f), 3.5f, StrokeCap.Round)
                }
                ConcreteVisualConcept.PHONE -> {
                    drawRoundRect(p, Offset(cx - 18f, cy - 32f), Size(36f, 64f), CornerRadius(8f, 8f))
                    drawRoundRect(s, Offset(cx - 13f, cy - 22f), Size(26f, 42f), CornerRadius(3f, 3f))
                    drawCircle(Color.White, 3f, Offset(cx, cy + 26f))
                }
                ConcreteVisualConcept.BAG -> {
                    drawRoundRect(p, Offset(cx - 28f, cy - 14f), Size(56f, 44f), CornerRadius(10f, 10f))
                    drawArc(p, 180f, 180f, false, Offset(cx - 14f, cy - 28f), Size(28f, 26f), style = Stroke(5f))
                    drawRect(s, Offset(cx - 28f, cy + 2f), Size(56f, 8f))
                }
                ConcreteVisualConcept.SHIRT -> {
                    val shirt = Path().apply {
                        moveTo(cx - 14f, cy - 28f); lineTo(cx + 14f, cy - 28f)
                        lineTo(cx + 34f, cy - 12f); lineTo(cx + 24f, cy + 2f); lineTo(cx + 18f, cy - 4f)
                        lineTo(cx + 18f, cy + 30f); lineTo(cx - 18f, cy + 30f)
                        lineTo(cx - 18f, cy - 4f); lineTo(cx - 24f, cy + 2f); lineTo(cx - 34f, cy - 12f); close()
                    }
                    drawPath(shirt, p)
                    drawCircle(concept.bgColor, 8f, Offset(cx, cy - 28f))
                }
                ConcreteVisualConcept.HAT -> {
                    drawOval(p, Offset(cx - 36f, cy + 4f), Size(72f, 18f))
                    drawArc(p, 180f, 180f, true, Offset(cx - 22f, cy - 22f), Size(44f, 48f))
                    drawRect(s, Offset(cx - 22f, cy), Size(44f, 7f))
                }
                ConcreteVisualConcept.SHOE -> {
                    val shoe = Path().apply {
                        moveTo(cx - 30f, cy + 16f); lineTo(cx + 32f, cy + 16f)
                        lineTo(cx + 30f, cy + 4f); lineTo(cx + 6f, cy - 2f)
                        lineTo(cx - 4f, cy - 20f); lineTo(cx - 28f, cy - 16f); close()
                    }
                    drawPath(shoe, p)
                    drawRect(s, Offset(cx - 30f, cy + 14f), Size(62f, 6f))
                }
                ConcreteVisualConcept.DOG -> {
                    drawCircle(p, 22f, Offset(cx, cy + 2f))
                    drawOval(s, Offset(cx - 32f, cy - 12f), Size(14f, 28f))
                    drawOval(s, Offset(cx + 18f, cy - 12f), Size(14f, 28f))
                    drawCircle(Color.White, 4f, Offset(cx - 8f, cy - 2f))
                    drawCircle(Color.White, 4f, Offset(cx + 8f, cy - 2f))
                    drawCircle(Color(0xFF212121), 5f, Offset(cx, cy + 8f))
                }
                ConcreteVisualConcept.CAT -> {
                    val earL = Path().apply { moveTo(cx - 20f, cy - 6f); lineTo(cx - 24f, cy - 30f); lineTo(cx - 4f, cy - 16f); close() }
                    val earR = Path().apply { moveTo(cx + 20f, cy - 6f); lineTo(cx + 24f, cy - 30f); lineTo(cx + 4f, cy - 16f); close() }
                    drawPath(earL, p); drawPath(earR, p)
                    drawCircle(p, 22f, Offset(cx, cy + 4f))
                    drawCircle(s, 4f, Offset(cx - 8f, cy))
                    drawCircle(s, 4f, Offset(cx + 8f, cy))
                    drawCircle(Color.White, 3.5f, Offset(cx, cy + 9f))
                }
                ConcreteVisualConcept.PLANE -> {
                    val pl = Path().apply { moveTo(cx - 34f, cy + 10f); lineTo(cx + 34f, cy - 18f); lineTo(cx + 6f, cy + 26f); close() }
                    drawPath(pl, p)
                }
                ConcreteVisualConcept.BICYCLE -> {
                    drawCircle(s, 14f, Offset(cx - 20f, cy + 12f), style = Stroke(4f))
                    drawCircle(s, 14f, Offset(cx + 20f, cy + 12f), style = Stroke(4f))
                    drawLine(p, Offset(cx - 20f, cy + 12f), Offset(cx, cy - 8f), 4f)
                    drawLine(p, Offset(cx, cy - 8f), Offset(cx + 20f, cy + 12f), 4f)
                    drawLine(p, Offset(cx - 20f, cy + 12f), Offset(cx + 2f, cy + 12f), 4f)
                }
                ConcreteVisualConcept.CAR, ConcreteVisualConcept.BUS, ConcreteVisualConcept.TRAIN -> {
                    drawRoundRect(p, Offset(cx - 34f, cy - 14f), Size(68f, 30f), CornerRadius(10f, 10f))
                    drawRect(s, Offset(cx - 24f, cy - 8f), Size(20f, 12f))
                    drawRect(s, Offset(cx + 4f, cy - 8f), Size(20f, 12f))
                    drawCircle(Color(0xFF263238), 9f, Offset(cx - 18f, cy + 20f))
                    drawCircle(Color(0xFF263238), 9f, Offset(cx + 18f, cy + 20f))
                }
                ConcreteVisualConcept.HOSPITAL -> {
                    drawCircle(Color.White, 30f, Offset(cx, cy))
                    drawRoundRect(s, Offset(cx - 7f, cy - 20f), Size(14f, 40f), CornerRadius(4f, 4f))
                    drawRoundRect(s, Offset(cx - 20f, cy - 7f), Size(40f, 14f), CornerRadius(4f, 4f))
                }
                ConcreteVisualConcept.TREE -> {
                    drawRect(s, Offset(cx - 7f, cy + 6f), Size(14f, 28f))
                    drawCircle(p, 24f, Offset(cx, cy - 10f))
                }
                ConcreteVisualConcept.FLOWER -> {
                    for (deg in 0 until 360 step 60) {
                        val rad = Math.toRadians(deg.toDouble())
                        drawCircle(p, 11f, Offset(cx + (16f * kotlin.math.cos(rad)).toFloat(), cy + (16f * kotlin.math.sin(rad)).toFloat()))
                    }
                    drawCircle(s, 11f, Offset(cx, cy))
                }
                ConcreteVisualConcept.TICKET -> {
                    drawRoundRect(p, Offset(cx - 34f, cy - 18f), Size(68f, 36f), CornerRadius(8f, 8f))
                    drawCircle(concept.bgColor, 8f, Offset(cx - 34f, cy))
                    drawCircle(concept.bgColor, 8f, Offset(cx + 34f, cy))
                    drawLine(s, Offset(cx + 8f, cy - 14f), Offset(cx + 8f, cy + 14f), 3f)
                }
                ConcreteVisualConcept.MONEY -> {
                    drawRoundRect(p, Offset(cx - 34f, cy - 20f), Size(68f, 40f), CornerRadius(8f, 8f))
                    drawCircle(s, 11f, Offset(cx, cy))
                    drawRect(s, Offset(cx - 26f, cy - 12f), Size(10f, 6f))
                }
            }
        }
    }
}
