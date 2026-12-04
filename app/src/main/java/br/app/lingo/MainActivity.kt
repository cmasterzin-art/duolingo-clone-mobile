package br.app.lingo

import android.os.Bundle
import android.database.sqlite.SQLiteDatabase
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import br.app.lingo.core.*
import br.app.lingo.feature.languages.LanguagesScreen
import br.app.lingo.feature.nutrition.NutritionScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val storage = (application as LingoApplication).storage
        setContent {
            val db by produceState<SQLiteDatabase?>(null) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { storage.writableDatabase }
            }
            db?.let { LingoApp(it, window) }
        }
    }
}

private data class Destination(val route: String, val label: String, val icon: ImageVector)
private val sections = listOf(
    Destination("home","Início",Icons.Default.Home),
    Destination("learning","Idiomas",Icons.Default.PlayArrow),
    Destination("meals","Alimentação",Icons.AutoMirrored.Filled.List),
    Destination("profile","Perfil",Icons.Default.Person)
)

@Composable
private fun LingoApp(db: SQLiteDatabase, window: android.view.Window) {
    val context = LocalContext.current
    val settings = remember(context) { context.getSharedPreferences("interface", 0) }
    var theme by remember { mutableStateOf(settings.getString("theme","system") ?: "system") }
    val today = localCalendarDay()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val selected = if (current == "resume") "learning" else current ?: "home"
    fun show(route: String) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = false }
            launchSingleTop = true
        }
    }
    LingoTheme(theme) {
        val lightBars = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
        Scaffold(
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    sections.forEach { item ->
                        NavigationBarItem(selected = selected == item.route,
                            onClick = { if (current != item.route) show(item.route) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label, maxLines=1) })
                    }
                }
            }
        ) { inner ->
            NavHost(navController=nav, startDestination="home",
                modifier=Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner)) {
                composable("home") { HomeScreen(db, today, { show("resume") }, { show("meals") }) }
                composable("learning") { LanguagesScreen(db) }
                composable("resume") { LanguagesScreen(db, true) }
                composable("meals") { NutritionScreen(db, today) }
                composable("profile") {
                    ProfileScreen(db, today, theme) { value ->
                        theme=value
                        settings.edit().putString("theme",value).apply()
                    }
                }
            }
        }
    }
}
