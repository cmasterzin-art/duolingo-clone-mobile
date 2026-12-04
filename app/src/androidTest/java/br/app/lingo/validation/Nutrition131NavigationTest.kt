package br.app.lingo.validation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Nutrition131NavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun todayOffersQuickConfirmationAndSeparateNutritionDetails() {
        await("Meu dia")
        rule.onAllNodesWithText("Alimentação").onLast().performClick()
        await("Fiz esta refeição")
        rule.onAllNodesWithText("Fiz esta refeição").onFirst().assertIsDisplayed().performClick()
        await("Confirmar consumo")
        rule.onNodeWithText("Confirmar consumo").assertIsDisplayed().performClick()
        await("Consumo registrado.")
        await("Ver registro")
        rule.onAllNodesWithText("Ver registro").onFirst().assertIsDisplayed()
        rule.onNodeWithText("Ver resumo nutricional").assertIsDisplayed().performClick()
        await("Resumo nutricional")
        rule.onNodeWithText("Resumo nutricional").assertIsDisplayed()
    }

    private fun await(label: String) = rule.waitUntil(timeoutMillis = 15_000) {
        rule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
    }
}
