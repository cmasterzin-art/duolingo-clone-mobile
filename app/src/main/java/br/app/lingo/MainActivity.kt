package br.app.lingo

import android.database.sqlite.SQLiteDatabase
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.app.lingo.core.LingoTheme
import br.app.lingo.core.appTheme
import br.app.lingo.core.localCalendarDay
import br.app.lingo.core.saveAppTheme
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.feature.languages.ImmersionScreen
import br.app.lingo.feature.languages.ImmersionSection
import br.app.lingo.feature.languages.LanguagesScreen
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.memory.MemoryScreen
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.NutritionScreen
import br.app.lingo.feature.speaking.SpeakingLabScreen
import br.app.lingo.feature.speaking.SpeakingRecordingStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val storage = (application as LingoApplication).storage
        val appContext = applicationContext
        setContent {
            var db by remember { mutableStateOf<SQLiteDatabase?>(null) }
            LaunchedEffect(Unit) {
                val database = withContext(Dispatchers.IO) {
                    learningLessons.size
                    Catalog.meals.size
                    val opened = storage.writableDatabase
                    SpeakingRecordingStorage.cleanupTempRecordings(appContext, opened)
                    MealDiary(opened).day(java.time.LocalDate.now())
                    opened
                }
                runOnUiThread { db = database }
            }
            db?.let { LingoApp(it, window) }
        }
    }
}

@Composable
private fun LingoApp(db: SQLiteDatabase, window: android.view.Window) {
    var theme by remember(db) { mutableStateOf(appTheme(db)) }
    val today = localCalendarDay()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val learningRoutes = setOf(
        "learning", "resume", "memory", "study-library", "immersion", "immersion/{section}", "speaking", "speaking/{activityId}"
    )
    val selected = if (current in learningRoutes) "learning" else current ?: "home"

    fun show(route: String) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = current in learningRoutes }
            launchSingleTop = true
            restoreState = route == "learning"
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
                LingoNavigation(selected) { route -> if (current != route) show(route) }
            }
        ) { inner ->
            NavHost(
                navController = nav,
                startDestination = "home",
                enterTransition = { fadeIn(tween(145)) },
                exitTransition = { fadeOut(tween(100)) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .consumeWindowInsets(inner)
            ) {
                composable("home") {
                    HomeScreen(
                        db = db,
                        date = today,
                        study = { show("resume") },
                        meals = { show("meals") },
                        openTrail = { show("learning") },
                        openMemory = { nav.navigate("memory") },
                        openImmersion = { nav.navigate("immersion") },
                        openSpeaking = { nav.navigate("speaking") }
                    )
                }
                composable("learning") {
                    LanguagesScreen(
                        db = db,
                        openMemory = { nav.navigate("memory") },
                        openLibrary = { nav.navigate("immersion") },
                        openSpeaking = { nav.navigate("speaking") },
                        openImmersionSection = { section -> nav.navigate("immersion/${section.name}") }
                    )
                }
                composable("resume") {
                    LanguagesScreen(
                        db = db,
                        resume = true,
                        openMemory = { nav.navigate("memory") },
                        openLibrary = { nav.navigate("immersion") },
                        openSpeaking = { nav.navigate("speaking") },
                        openImmersionSection = { section -> nav.navigate("immersion/${section.name}") }
                    )
                }
                composable("memory") {
                    MemoryScreen(db) { nav.popBackStack() }
                }
                listOf("immersion", "immersion/{section}", "study-library").forEach { route ->
                    composable(route) { entry ->
                        val section = ImmersionSection.entries.firstOrNull {
                            it.name == entry.arguments?.getString("section")
                        } ?: ImmersionSection.STORIES
                        ImmersionScreen(
                            db = db,
                            initialSection = section,
                            onBack = { nav.popBackStack() },
                            openSpeakingLab = { activityId -> nav.navigate("speaking/$activityId") },
                            onStartConceptReview = { course, concept ->
                                LearningStore(db).apply {
                                    selectCourse(course)
                                    startConceptReview(course, concept)
                                }
                                show("resume")
                            }
                        )
                    }
                }
                composable("speaking") {
                    SpeakingLabScreen(
                        db = db,
                        onBack = { nav.popBackStack() }
                    )
                }
                composable(
                    route = "speaking/{activityId}",
                    arguments = listOf(navArgument("activityId") { type = NavType.StringType })
                ) { entry ->
                    val activityId = entry.arguments?.getString("activityId")
                    SpeakingLabScreen(
                        db = db,
                        initialActivityId = activityId,
                        onBack = { nav.popBackStack() }
                    )
                }
                composable("meals") {
                    NutritionScreen(db, today)
                }
                composable("profile") {
                    ProfileScreen(db, today, theme) { value ->
                        theme = value
                        saveAppTheme(db, value)
                    }
                }
            }
        }
    }
}
