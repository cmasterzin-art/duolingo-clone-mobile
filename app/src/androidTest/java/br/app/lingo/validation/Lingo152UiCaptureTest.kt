package br.app.lingo.validation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileInputStream

@RunWith(AndroidJUnit4::class)
class Lingo152UiCaptureTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun shell(cmd: String): String {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd)
        return pfd.use { FileInputStream(it.fileDescriptor).bufferedReader().use { r -> r.readText() } }
    }

    private fun saveScreenshot(name: String) {
        rule.waitForIdle()
        Thread.sleep(450)
        shell("mkdir -p /data/local/tmp/evidencias_152_after")
        shell("screencap -p /data/local/tmp/evidencias_152_after/$name")
    }

    private fun waitForText(text: String, substring: Boolean = true, timeoutMs: Long = 10_000L) {
        rule.waitUntil(timeoutMs) {
            rule.onAllNodesWithText(text, substring = substring, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun scrollUntilVisible(text: String, maxSwipes: Int = 6) {
        repeat(maxSwipes) {
            if (rule.onAllNodesWithText(text, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()) return
            rule.onRoot().performTouchInput { swipeUp() }
            rule.waitForIdle()
        }
    }

    private fun chooseTheme(name: String) {
        val label = "Tema $name"
        repeat(12) {
            if (rule.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()) {
                rule.onNodeWithContentDescription(label).performScrollTo().performClick()
                rule.waitForIdle()
                return
            }
            rule.onRoot().performTouchInput { swipeUp() }
            rule.waitForIdle()
        }
        error("Opção ausente: $label")
    }

    private fun openImmersionHubFromBottomNav() {
        waitForText("Idiomas", substring = false, timeoutMs = 15_000L)
        rule.onAllNodesWithText("Idiomas").onLast().performClick()
        waitForText("Imersão", substring = false)
        rule.onAllNodesWithText("Imersão").onFirst().performScrollTo().performClick()
        waitForText("Central de Imersão")
        rule.onNodeWithText("Central de Imersão").assertIsDisplayed()
    }

    @Test
    fun navigateAndCaptureImmersionHubRadioAndWritingLab() {
        // Open Immersion Hub.
        openImmersionHubFromBottomNav()
        saveScreenshot("immersion_hub_light_after.png")

        // Open Lingo Radio.
        rule.onNodeWithText("Lingo Radio").performClick()
        waitForText("A Calm Monday Morning")
        saveScreenshot("radio_list_light_after.png")

        rule.onNodeWithText("A Calm Monday Morning").performClick()
        waitForText("Todos os episódios")
        saveScreenshot("radio_player_light_after.png")

        // Back to Immersion Hub
        rule.onNodeWithText("Todos os episódios").performClick()
        waitForText("Lingo Radio")
        rule.onNodeWithText("Voltar").performClick()
        waitForText("Central de Imersão")

        // 3. Open Writing Lab (Light) + live WritingEngine feedback (keyboard auto-hides on Analyze!)
        rule.onNodeWithText("Writing Lab").performClick()
        waitForText("Meu primeiro dia")
        rule.onNodeWithText("A1", substring = false).performClick()
        waitForText("Vou me atrasar")
        rule.onNodeWithText("Vou me atrasar").performClick()
        waitForText("Todas as atividades")
        scrollUntilVisible("Texto em inglês")
        rule.onNodeWithText("Texto em inglês", substring = true).performTextReplacement("Hi! I will arrive late because my bus are delayed.")
        rule.onNodeWithText("Analisar texto", ignoreCase = true).performScrollTo().performClick()
        waitForText("Feedback verificável")
        rule.onNodeWithText("Feedback verificável").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Criar versão com as correções").performScrollTo().assertIsDisplayed()
        saveScreenshot("writing_feedback_light_after.png")

        // Go back to the hub first. The bottom tab restores its last destination.
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        rule.onNodeWithText("Todas as atividades").performClick()
        waitForText("Writing Lab")
        rule.onNodeWithText("Voltar").performScrollTo().performClick()
        waitForText("Central de Imersão")
        // Switch to dark mode via the in-app theme switcher.
        waitForText("Perfil", substring = false)
        rule.onAllNodesWithText("Perfil").onLast().performClick()
        chooseTheme("Escuro")
        rule.onAllNodesWithText("Idiomas").onLast().performClick()
        waitForText("Central de Imersão")
        rule.onNodeWithText("Central de Imersão").assertIsDisplayed()
        saveScreenshot("immersion_hub_dark_after.png")

        rule.onNodeWithText("Lingo Radio").performClick()
        waitForText("A Calm Monday Morning")
        rule.onNodeWithText("A Calm Monday Morning").performClick()
        waitForText("Todos os episódios")
        saveScreenshot("radio_player_dark_after.png")

        // Restore Light theme via Perfil tab
        rule.onAllNodesWithText("Perfil").onLast().performClick()
        chooseTheme("Claro")
    }
}
