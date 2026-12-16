package br.app.lingo

import android.database.sqlite.SQLiteDatabase
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.platform.LocalDensity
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
import br.app.lingo.feature.engagement.EXTRA_TAB
import br.app.lingo.feature.engagement.EngagementStore
import br.app.lingo.feature.engagement.Reminders
import br.app.lingo.feature.languages.ImmersionScreen
import br.app.lingo.feature.languages.ImmersionSection
import br.app.lingo.feature.languages.LanguagesScreen
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.memory.MemoryScreen
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.NutritionScreen
import br.app.lingo.feature.speaking.SpeakingLabScreen
import br.app.lingo.feature.speaking.SpeakingRecordingStorage
import br.app.lingo.widget.LingoWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** Tab requested by a notification or the widget ("learning" or "meals"). */
    private var requestedTab by mutableStateOf<String?>(null)

    override fun onStop() {
        super.onStop()
        // Lessons, meals and chests all change what the widget shows; refresh it when leaving the app.
        val context = applicationContext
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch { LingoWidgetUpdater.refresh(context) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        requestedTab = intent.getStringExtra(EXTRA_TAB)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) requestedTab = intent.getStringExtra(EXTRA_TAB)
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
                    Reminders.apply(appContext, EngagementStore(opened))
                    opened
                }
                runOnUiThread { db = database }
            }
            db?.let { LingoApp(it, window, requestedTab) { requestedTab = null } }
        }
    }
}

@Composable
private fun LingoApp(db: SQLiteDatabase, window: android.view.Window, requestedTab: String?, onTabHandled: () -> Unit) {
    var theme by remember(db) { mutableStateOf(appTheme(db)) }
    val today = localCalendarDay()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val learningRoutes = setOf(
        "learning", "resume", "memory", "study-library", "immersion", "immersion/{section}",
        "speaking", "speaking/{activityId}", "adventures",
        "radio", "radio/{episodeId}", "writing", "writing/{activityId}",
        "hub/{module}/{language}", "adventure/{scenarioId}"
    )
    val selected = if (current in learningRoutes) "learning" else current ?: "home"
    // Lessons run full screen: the tab bar steps aside while a session is open.
    var immersive by remember { mutableStateOf(false) }

    fun show(route: String, restoreTab: Boolean = false) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            if (restoreTab) restoreState = true
        }
    }

    LaunchedEffect(requestedTab) {
        val tab = requestedTab ?: return@LaunchedEffect
        if (tab in setOf("learning", "meals", "resume", "memory")) show(tab)
        onTabHandled()
    }

    var restoreRevision by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LingoTheme(theme) {
        br.app.lingo.feature.engagement.PuppyStyleProvider(db, restoreRevision) {
            LingoScaffold(db, window, today, nav, selected, immersive, { immersive = it },
                show = { show(it, restoreTab = true) }, theme = theme,
                onRestore = {
                    // Cached destinations may contain text and navigation state from before the restore.
                    for (route in listOf("learning", "resume", "meals", "memory")) {
                        nav.clearBackStack(route)
                    }
                    restoreRevision++
                }, setTheme = {
                    theme = it
                    saveAppTheme(db, it)
                })
        }
    }
}

@Composable
private fun LingoScaffold(
    db: SQLiteDatabase, window: android.view.Window, today: java.time.LocalDate,
    nav: androidx.navigation.NavHostController, selected: String, immersive: Boolean,
    onImmersiveChange: (Boolean) -> Unit, show: (String) -> Unit, theme: String,
    onRestore: () -> Unit, setTheme: (String) -> Unit
) {
    val current = nav.currentBackStackEntryAsState().value?.destination?.route
    val lightBars = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = lightBars
            isAppearanceLightNavigationBars = lightBars
        }
    }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Scaffold(
        bottomBar = {
            if (!immersive && !imeVisible) {
                val returnToTrail = selected == "learning" &&
                    nav.previousBackStackEntry?.destination?.route in setOf("learning", "resume")
                LingoNavigation(selected, returnToTrail) { route ->
                    when {
                        returnToTrail && route == "learning" -> nav.popBackStack()
                        current != route -> show(route)
                    }
                }
            }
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
                .imePadding()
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
                    day = today,
                    openMemory = { nav.navigate("memory") },
                    openLibrary = { nav.navigate("immersion") },
                    openSpeaking = { nav.navigate("speaking") },
                    openAdventures = { nav.navigate("adventures") },
                    openImmersionSection = { section -> nav.navigate("immersion/${section.name}") },
                    onImmersiveChange = onImmersiveChange
                )
            }
            composable("resume") {
                LanguagesScreen(
                    db = db,
                    day = today,
                    resume = true,
                    openMemory = { nav.navigate("memory") },
                    openLibrary = { nav.navigate("immersion") },
                    openSpeaking = { nav.navigate("speaking") },
                    openAdventures = { nav.navigate("adventures") },
                    openImmersionSection = { section -> nav.navigate("immersion/${section.name}") },
                    onImmersiveChange = onImmersiveChange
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
                        openSpeakingLab = { activityId ->
                            if (activityId.isBlank()) nav.navigate("speaking") else nav.navigate("speaking/$activityId")
                        },
                        openModule = { module, course -> nav.navigate("hub/$module/$course") },
                        resumeItem = { module, id -> nav.navigate("$module/$id") },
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
            composable("adventures") {
                val course = br.app.lingo.core.dbQuery(db) { LearningStore(db).selectedCourse() }
                if (course != null) br.app.lingo.feature.adventures.AdventuresHubScreen(
                    db = db, courseId = course, onBack = { nav.popBackStack() }
                )
            }
            composable("adventure/{scenarioId}") { entry ->
                val id = entry.arguments?.getString("scenarioId")
                val adventure = id?.let { br.app.lingo.domain.adventures.AdventureCatalog.byId(it) }
                if (adventure != null) br.app.lingo.feature.adventures.AdventuresHubScreen(
                    db = db, courseId = adventure.courseId, initialScenarioId = adventure.id,
                    onBack = { nav.popBackStack() }
                )
            }
            listOf("hub/{module}/{language}", "radio", "radio/{episodeId}", "writing", "writing/{activityId}").forEach { route ->
                composable(route) { entry ->
                    val args = entry.arguments
                    val course = args?.getString("language")
                    val back: () -> Unit = { nav.popBackStack() }
                    val adventure: (String) -> Unit = { id -> nav.navigate("adventure/$id") }
                    when (args?.getString("module") ?: route.substringBefore('/')) {
                        "memory" -> MemoryScreen(db, course, back)
                        "speaking" -> SpeakingLabScreen(db, courseId = course, onBack = back)
                        "adventures" -> br.app.lingo.feature.adventures.AdventuresHubScreen(
                            db, requireNotNull(course), onBack = back
                        )
                        "radio" -> br.app.lingo.feature.radio.RadioScreen(
                            db = db, courseId = course, initialEpisodeId = args?.getString("episodeId"),
                            onBack = back, openAdventures = adventure,
                            openWritingActivity = { id -> nav.navigate("writing/$id") }
                        )
                        "writing" -> br.app.lingo.feature.writing.WritingLabScreen(
                            db = db, courseId = course, initialActivityId = args?.getString("activityId"),
                            onBack = back, openAdventures = adventure,
                            openRadioEpisode = { id -> nav.navigate("radio/$id") }
                        )
                    }
                }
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
                ProfileScreen(db, today, theme, onRestore, setTheme)
            }
        }
    }
}
