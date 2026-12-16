package br.app.lingo.validation

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.BuildConfig
import br.app.lingo.ProfileScreen
import br.app.lingo.core.LingoDb
import br.app.lingo.core.LingoTheme
import br.app.lingo.domain.learning.passages
import br.app.lingo.domain.learning.stories
import br.app.lingo.feature.languages.EmbeddedSpeech
import br.app.lingo.feature.languages.ImmersionDataStore
import br.app.lingo.feature.languages.ImmersionScreen
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.NutritionScreen
import br.app.lingo.feature.writing.WritingLabScreen
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class Lingo153UiTest {
    @get:Rule val rule = createComposeRule()
    private val files = SyntheticDatabase()
    private val helper = LingoDb(files.context, files.name())

    @After fun close() {
        helper.close()
        files.close()
    }

    private fun await(label: String) = rule.waitUntil(12_000L) {
        rule.onAllNodesWithText(label, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun press(label: String) {
        await(label)
        rule.onNodeWithText(label, ignoreCase = true).performScrollTo().performClick()
    }

    @Test fun readerScopesAudioTranslationAndBookmarkToOnePassage() {
        val db = helper.writableDatabase
        val store = ImmersionDataStore(db)
        val story = stories.first()
        val lines = story.passages()
        for (s in stories) {
            for (line in s.passages()) {
                EmbeddedSpeech.openAsset(files.context, s.courseId, line.target).use { assertTrue(it.length > 1000) }
            }
        }
        rule.setContent {
            LingoTheme("dark") {
                ImmersionScreen(db, onBack = {}, resumeItem = { _, _ -> error("Reading resumes in the hub") })
            }
        }
        press("Lingo Reader")
        press(story.title)
        press("Frase por frase")
        rule.onNodeWithContentDescription("Favoritar história").performClick()
        press("Ver tradução")
        rule.onNodeWithText(lines.first().translation).assertExists()
        press("Próxima")
        rule.onNodeWithText(lines.first().translation).assertDoesNotExist()
        press("Ver tradução")
        rule.onNodeWithText(lines[1].translation).assertExists()
        rule.onNodeWithText(story.translation).assertDoesNotExist()
        press("Ouvir frase")
        await("Parar")
        rule.waitUntil(8_000L) {
            store.readerProgress(story.id)?.let { it.favorite && it.positionIndex == 1 } == true
        }
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        press("Voltar")
        await("Todas as histórias")
        rule.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(0)
        press("Retomar · ${story.title}")
        await("Frase por frase")
        rule.onNodeWithText("Frase por frase").assertIsSelected()
        rule.onNodeWithText(lines[1].target).assertExists()
    }

    @Test fun switchLanguageInHubPassesTheSelectedCourseToEveryModule() {
        val db = helper.writableDatabase
        val visited = mutableListOf<Pair<String, String>>()
        rule.setContent {
            LingoTheme("light") {
                ImmersionScreen(db, onBack = {}, openModule = { name, language -> visited += name to language })
            }
        }
        press("Espanhol")
        rule.waitUntil(8_000L) { rule.onAllNodesWithText("Espanhol").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Espanhol").assertIsSelected()
        for (module in listOf("Lingo Radio", "Writing Lab", "Aventuras", "Fala e Shadowing", "Vocabulário")) {
            press(module)
        }
        assertEquals(listOf("radio", "writing", "adventures", "speaking", "memory").map { it to "es" }, visited)
    }

    @Test fun editorAutosavesAppliesCorrectionsRestoresAndFlushesOnExit() {
        val db = helper.writableDatabase
        val store = ImmersionDataStore(db)
        val shown = mutableStateOf(true)
        rule.setContent {
            LingoTheme("light") { if (shown.value) WritingLabScreen(db, initialActivityId = "en-late", onBack = {}) }
        }
        val before = "Hi! I will arrive late because my bus are delayed."
        val corrected = before.replace("bus are", "bus is")
        await("Seu texto")
        rule.onNode(hasSetTextAction()).performTextReplacement(before)
        await("Rascunho salvo neste dispositivo.")
        assertEquals(before, store.writingDraft("en-late")?.draftText)
        press("Analisar texto")
        press("Criar versão com as correções")
        press("Comparar versões (1)")
        assertEquals(corrected, store.writingDraft("en-late")?.draftText)
        press("Retomar esta versão")
        await("Comparar versões (2)")
        assertEquals(before, store.writingDraft("en-late")?.draftText)
        val atExit = "Hello. I will be there at nine."
        rule.onNode(hasSetTextAction()).performTextReplacement(atExit)
        rule.runOnIdle { shown.value = false }
        rule.waitUntil(8_000L) { store.writingDraft("en-late")?.draftText == atExit }
        assertEquals(listOf(corrected, before), store.revisions("en-late").map { it.text })
    }

    @Test fun profileShowsTheVersionFromTheInstalledBuild() {
        val db = helper.writableDatabase
        rule.setContent {
            LingoTheme("light") { ProfileScreen(db, LocalDate.of(2026, 6, 4), "light", setTheme = {}) }
        }
        press("Novidades da versão ${BuildConfig.VERSION_NAME}")
        await("Lingo Mobile ${BuildConfig.VERSION_NAME}")
        rule.onNodeWithText("Compilação ${BuildConfig.VERSION_CODE}", substring = true).assertExists()
        rule.onNodeWithText("Fechar").performClick()
        rule.onNodeWithText("Lingo Mobile ${BuildConfig.VERSION_NAME}").assertDoesNotExist()
    }

    @Test fun snackActionUndoesOnlyTheConfirmedConsumption() {
        val db = helper.writableDatabase
        val diary = MealDiary(db)
        val day = LocalDate.of(2026, 6, 4)
        val plan = diary.day(day)
        rule.setContent { LingoTheme("light") { NutritionScreen(db, day) } }
        await("Fiz esta refeição")
        rule.onAllNodesWithText("Fiz esta refeição").onFirst().performClick()
        await("Confirmar consumo")
        rule.onNodeWithText("Confirmar consumo").performClick()
        await("Desfazer")
        assertEquals(1, diary.day(day).count { it.consumed != null })
        rule.onNodeWithText("Desfazer").performClick()
        await("Alteração desfeita.")
        assertEquals(plan, diary.day(day))
    }
}
