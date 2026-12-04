package br.app.lingo

import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.lingo.feature.languages.learningSummary
import br.app.lingo.feature.nutrition.nutritionSummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val brazil = Locale.forLanguageTag("pt-BR")

@Composable
fun HomeScreen(db: SQLiteDatabase, date: LocalDate, study: () -> Unit, meals: () -> Unit) {
    val learning = remember(db, date) { learningSummary(db) }
    val nutrition = remember(db, date) { nutritionSummary(db,date) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=22.dp, vertical=20.dp),
        verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Lingo Mobile", style=MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Text("Meu caderno", color=MaterialTheme.colorScheme.onSurfaceVariant,
                style=MaterialTheme.typography.labelMedium)
        }
        HorizontalDivider()
        Column {
            Text(date.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM",brazil)).replaceFirstChar { it.titlecase(brazil) },
                style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
            Text("Meu dia", Modifier.semantics { heading() }, style=MaterialTheme.typography.headlineLarge)
        }
        Surface(color=Color(0xff164f49), contentColor=Color.White, shape=RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("IDIOMAS", style=MaterialTheme.typography.labelMedium, color=Color(0xffbbdfcd))
                        Text("Minha trilha", style=MaterialTheme.typography.headlineMedium)
                    }
                    BookMark()
                }
                Text(learning, style=MaterialTheme.typography.bodyLarge)
                Button(onClick=study, colors=ButtonDefaults.buttonColors(containerColor=Color(0xffdbefbd),contentColor=Color(0xff183c30))) {
                    Text("Continuar estudando")
                }
            }
        }
        Text("Alimentação", Modifier.semantics { heading() }, style=MaterialTheme.typography.headlineMedium)
        Text(nutrition, style=MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick=meals) { Text("Abrir cardápio do dia") }
    }
}

@Composable
private fun BookMark() {
    Canvas(Modifier.size(68.dp,54.dp)) {
        val w=size.width; val h=size.height
        fun leaf(x1:Float,y1:Float,x2:Float,y2:Float,ink:Color) {
            val path=Path().apply {
                moveTo(x1*w,y1*h)
                quadraticTo((x1+x2)*w/2,(y1-0.09f)*h,x2*w,y2*h)
                lineTo(x2*w,(y2+0.64f)*h)
                quadraticTo((x1+x2)*w/2,(y1+0.56f)*h,x1*w,(y1+0.64f)*h)
                close()
            }
            drawPath(path, ink)
        }
        leaf(.07f,.16f,.47f,.31f,Color(0xfff2d89c))
        leaf(.95f,.16f,.51f,.31f,Color(0xffa8d8bb))
        for (i in 0..2) {
            val y=(.34f+i*.13f)*h
            drawLine(Color(0xff5a886d),Offset(.64f*w,y+.05f*h),Offset(.84f*w,y),1.6.dp.toPx())
        }
    }
}
