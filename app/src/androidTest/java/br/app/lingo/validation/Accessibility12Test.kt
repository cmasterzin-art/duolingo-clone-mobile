package br.app.lingo.validation

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Accessibility12Test {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun offlineNavigationAcrossPrimaryTabsImmersionSpeakingAndNutritionWorks() {
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("Meu dia").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Meu dia").assertIsDisplayed()
        assertTrue(rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).fetchSemanticsNodes().isNotEmpty())

        // Navigate to Idiomas tab and open Imersão & Prática oral
        rule.onAllNodesWithText("Idiomas").onLast().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("Imersão").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("Imersão").onFirst().assertIsDisplayed().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("Imersão e prática").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Imersão e prática").assertIsDisplayed()
        rule.onNodeWithText("Voltar à trilha").performClick()

        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("Prática oral").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("Prática oral").onFirst().assertIsDisplayed().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("Laboratório de Fala", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Laboratório de Fala", substring = true).assertIsDisplayed()

        // Navigate to Alimentação tab
        rule.onAllNodesWithText("Alimentação").onLast().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("Resumo do dia").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Resumo do dia").assertIsDisplayed()

        // Navigate to Perfil tab
        rule.onAllNodesWithText("Perfil").onLast().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("Meu perfil").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Meu perfil").assertIsDisplayed()
    }
}
