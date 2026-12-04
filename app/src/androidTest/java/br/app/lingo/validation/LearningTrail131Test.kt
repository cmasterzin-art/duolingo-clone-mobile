package br.app.lingo.validation

import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.LingoTheme
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.feature.languages.LanguagesScreen
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.languages.createLearningSchema
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LearningTrail131Test {
    @get:Rule
    val ui = createComposeRule()

    private val database = SQLiteDatabase.create(null).also(::createLearningSchema)

    @After
    fun closeFixture() = database.close()

    @Test
    fun anchorsAtNextUnitRestoresEachCourseAndReopensFinishedLesson() {
        val english = learningLessons.filter { it.courseId == "en" }
        val first = english.first()
        val next = english.first { it.unit != first.unit }
        val store = LearningStore(database)
        english.takeWhile { it.unit == first.unit }.forEach { store.finishLesson(it.id) }

        ui.setContent { LingoTheme("light") { LanguagesScreen(database) } }
        waitForLabel(next.unit.substringAfter(" · "))
        ui.onNodeWithText(next.unit.substringAfter(" · ")).assertIsDisplayed()

        ui.onNodeWithContentDescription("Início da trilha").performClick()
        waitForLabel(first.unit.substringAfter(" · "))
        ui.onNodeWithText(first.unit.substringAfter(" · ")).assertIsDisplayed()

        ui.onNodeWithText("Espanhol").performClick()
        val spanishFirst = learningLessons.first { it.courseId == "es" }
        waitForLabel(spanishFirst.unit.substringAfter(" · "))
        ui.onNodeWithContentDescription("${spanishFirst.title}, Próxima lição").assertIsDisplayed()

        ui.onNodeWithText("Inglês").performClick()
        waitForLabel(first.unit.substringAfter(" · "))
        ui.onNodeWithContentDescription("${first.title}, Concluída").assertIsDisplayed().performClick()
        ui.onNodeWithText("Praticar novamente").assertIsDisplayed().performClick()
        ui.waitUntil(timeoutMillis = 10_000) { store.session("en")?.lessonId == first.id }
        waitForLabel(first.title)
        ui.onNodeWithText(first.title).assertIsDisplayed()
    }

    private fun waitForLabel(label: String) {
        ui.waitUntil(timeoutMillis = 10_000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
    }
}
