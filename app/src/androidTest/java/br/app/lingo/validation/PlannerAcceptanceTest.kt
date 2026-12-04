package br.app.lingo.validation

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.core.LingoDb
import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.feature.nutrition.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class PlannerAcceptanceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "lingo-planner-" + UUID.randomUUID() + ".db"
    private val monday = LocalDate.of(2026, 1, 5)
    private val clock = Clock.fixed(Instant.parse("2026-01-05T12:00:00Z"), ZoneOffset.UTC)
    private lateinit var helper: LingoDb
    private lateinit var diary: MealDiary

    @Before fun setup() {
        helper = LingoDb(context, name)
        diary = MealDiary(helper.writableDatabase, clock, Random(82))
    }

    @After fun cleanup() {
        helper.close()
        context.deleteDatabase(name)
    }

    @Test
    fun openingWeekDoesNotGeneratePlansAndExplicitGenerationPersists() {
        assertTrue(diary.history(monday, monday.plusDays(6)).all { it.meals.isEmpty() })
        assertEquals(28, diary.generateWeek(monday.plusDays(3)))
        val expected = diary.history(monday, monday.plusDays(6))
        assertEquals(7, expected.size)
        assertTrue(expected.all { it.meals.size == 4 && !it.recorded })
        assertEquals(0, diary.generateWeek(monday))
        helper.close()
        helper = LingoDb(context, name)
        diary = MealDiary(helper.writableDatabase, clock, Random(1))
        assertEquals(expected, diary.history(monday, monday.plusDays(6)))
    }

    @Test
    fun blockedFiltersLeaveSlotsOpenAndManualChoiceRemainsAvailable() {
        val dinner = Catalog.options("dinner")
        dinner.forEach { diary.setRecipePreference(it, RecipePreference.EXCLUDED) }
        assertEquals(21, diary.generateWeek(monday))
        assertTrue(diary.day(monday).none { it.category == "dinner" })
        assertThrows(IllegalArgumentException::class.java) { diary.shuffle(monday, "dinner") }
        diary.choose(monday, dinner.first())
        assertEquals(dinner.first(), diary.day(monday).single { it.category == "dinner" }.planned)
        val next = monday.plusDays(1)
        diary.setRecipePreference(dinner.first(), RecipePreference.FAVORITE)
        assertTrue(diary.day(next).none { it.category == "dinner" })
        diary.shuffle(next, "dinner")
        assertEquals(dinner.first(), diary.day(next).single { it.category == "dinner" }.planned)
    }

    @Test
    fun copyAndShuffleLeaveFixedPlanningAndRecordedConsumptionUntouched() {
        val mondayRows = diary.day(monday)
        val target = monday.plusDays(1)
        val planned = diary.day(target).single { it.category == "breakfast" }.planned
        val recorded = Catalog.options("breakfast").first { it.id != planned.id }
        diary.record(target, recorded)
        diary.setPinned(target, "breakfast", true)
        assertThrows(IllegalArgumentException::class.java) { diary.shuffle(target, "breakfast") }
        assertEquals(3, diary.copyPlan(monday, target))
        assertEquals(20, diary.generateWeek(monday))
        val week = diary.history(monday, monday.plusDays(6))
        val breakfast = week[1].meals.single { it.category == "breakfast" }
        assertTrue(breakfast.pinned)
        assertEquals(planned, breakfast.planned)
        assertEquals(recorded, breakfast.consumed)
        val sourceLunch = mondayRows.single { it.category == "lunch" }.planned
        val targetLunch = week[1].meals.single { it.category == "lunch" }.planned
        assertEquals(sourceLunch, targetLunch)
    }

    @Test
    fun historyDistinguishesPartialCompleteAndMissingDays() {
        val dinner = diary.day(monday).single { it.category == "dinner" }.planned
        diary.record(monday, dinner)
        diary.markDayComplete(monday, true)
        val complete = diary.history(monday, monday.plusDays(6))
        assertTrue(complete.first().complete)
        assertFalse(complete[1].recorded)
        val summary = historySummary(complete)
        assertEquals(1, summary.recordedDays)
        assertEquals(1, summary.confirmedDays)
        assertEquals(summary.consumed?.first()?.known, summary.averageRecorded?.first()?.known)
        diary.record(monday, dinner.copy(ingredients = dinner.ingredients.map { it.copy(grams = it.grams / 2) }))
        val corrected = diary.history(monday, monday).single()
        assertFalse(corrected.complete)
        assertTrue(corrected.recorded)
        diary.unmark(monday, "dinner")
        assertFalse(diary.history(monday, monday).single().recorded)
    }

    @Test
    fun shoppingPreservesEditsChecksAndManualItems() {
        diary.generateWeek(monday)
        val shop = PlannerShopping(helper.writableDatabase, diary)
        val line = shop.list(monday).first()
        shop.adjust(monday, line, 111.5)
        val adjusted = shop.list(monday.plusDays(2)).single { it.id == line.id }
        shop.toggle(monday, adjusted)
        shop.add(monday, "Produto de teste", "Outros", 2.0, "unidades")
        val saved = shop.list(monday)
        assertTrue(saved.single { it.id == line.id }.checked)
        assertEquals(111.5, saved.single { it.id == line.id }.amount, 1e-8)
        assertTrue(saved.single { it.label == "Produto de teste" }.manual)
        assertTrue(shop.list(monday.plusWeeks(1)).isEmpty())
        shop.reset(monday, saved.single { it.id == line.id })
        assertEquals(line.amount, shop.list(monday).single { it.id == line.id }.amount, 1e-8)
    }
}
