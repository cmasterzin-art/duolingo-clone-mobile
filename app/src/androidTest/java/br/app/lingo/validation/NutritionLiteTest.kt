package br.app.lingo.validation

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.LingoDb
import br.app.lingo.core.LingoTheme
import br.app.lingo.feature.engagement.weeklyEnergy
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.NutritionScreen
import br.app.lingo.feature.nutrition.TodayMetric
import br.app.lingo.feature.nutrition.readTodayMetrics
import br.app.lingo.feature.nutrition.saveTodayMetrics
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class NutritionLiteTest {
    @get:Rule val rule = createComposeRule()
    private val files = SyntheticDatabase()
    private val helper = LingoDb(files.context, files.name())
    private val day = LocalDate.of(2026, 4, 13)

    @After
    fun close() {
        helper.close()
        files.close()
    }

    @Test
    fun confirmationIsManualAndOnlySelectedNutrientsAppear() {
        val db = helper.writableDatabase
        val diary = MealDiary(db)
        val plan = diary.day(day)
        rule.setContent { LingoTheme("light") { NutritionScreen(db, day) } }
        await("Fiz esta refeição")
        rule.onAllNodesWithText("Fiz esta refeição").onFirst().performClick()
        await("Confirmar consumo")
        assertFalse(diary.day(day).any { it.consumed != null })
        rule.onNodeWithText("Confirmar consumo").performClick()
        await("1 de 4 refeições registradas")
        assertEquals(plan.map { it.planned }, diary.day(day).map { it.planned })
        assertEquals(1, diary.day(day).count { it.consumed != null })
        rule.onNodeWithText("kcal", substring = true).assertDoesNotExist()
        rule.onNodeWithContentDescription("Personalizar Hoje").performClick()
        rule.onNodeWithText("Proteínas").performClick()
        rule.onNodeWithText("Salvar").performClick()
        await("Consumido · Proteínas", substring = true)
        assertEquals(setOf(TodayMetric.PROTEIN), readTodayMetrics(db))
        rule.onNodeWithText("kcal", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Histórico").performClick()
        await("Energia da semana")
        rule.onNodeWithText("Energia da semana").assertExists()
    }

    @Test
    fun emptyDaysDoNotBecomeZeroAndPreferencesRoundTrip() {
        val db = helper.writableDatabase
        assertTrue(readTodayMetrics(db).isEmpty())
        saveTodayMetrics(db, setOf(TodayMetric.ENERGY, TodayMetric.FIBER))
        helper.close()
        val reopened = helper.writableDatabase
        assertEquals(setOf(TodayMetric.ENERGY, TodayMetric.FIBER), readTodayMetrics(reopened))
        saveTodayMetrics(reopened, emptySet())
        assertTrue(readTodayMetrics(reopened).isEmpty())
        val freshDiary = MealDiary(reopened)
        val plan = freshDiary.day(day)
        val energy = weeklyEnergy(freshDiary.history(day, day.plusDays(6)))
        assertNotNull(energy.first().planned?.known)
        assertTrue(energy.all { it.consumed == null })
        assertTrue(energy.drop(1).all { it.planned == null })
        freshDiary.record(day, plan.first().planned)
        val registered = weeklyEnergy(freshDiary.history(day, day)).single()
        assertEquals(freshDiary.day(day).single { it.consumed != null }.savedTotals?.first(), registered.consumed)
    }

    private fun await(label: String, substring: Boolean = false) = rule.waitUntil(timeoutMillis = 15_000) {
        rule.onAllNodesWithText(label, substring = substring).fetchSemanticsNodes().isNotEmpty()
    }
}
