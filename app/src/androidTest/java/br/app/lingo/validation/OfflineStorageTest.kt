package br.app.lingo.validation

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.core.LingoDb
import br.app.lingo.domain.nutrition.Catalog
import br.app.lingo.domain.nutrition.Meal
import br.app.lingo.domain.nutrition.Nutrition
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.feature.nutrition.consumedTotals
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class OfflineStorageTest {
    private val name = "lingo-qa-" + UUID.randomUUID() + ".db"
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val beforeMidnight = Clock.fixed(Instant.parse("2025-06-02T02:59:00Z"), zone)
    private val firstDate = LocalDate.of(2025, 6, 1)
    private lateinit var helper: LingoDb

    @Before fun open() { helper = LingoDb(context, name) }

    @After fun cleanSyntheticDatabase() {
        helper.close()
        context.deleteDatabase(name)
    }

    private fun diary(clock: Clock = beforeMidnight, seed: Int = 7) =
        MealDiary(helper.writableDatabase, clock, Random(seed))

    @Test fun installedApplicationRunsWithoutInternetPermissionOrBackupFlag() {
        val packageInfo = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertFalse(packageInfo.requestedPermissions.orEmpty().contains("android.permission.INTERNET"))
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test fun firstLoadIsUniqueAndStableAfterReadsAndDatabaseReopen() {
        val first = diary().day(firstDate)
        assertEquals(setOf("breakfast","lunch","snack","dinner"), first.map { it.category }.toSet())
        assertEquals(4, first.size)
        assertTrue(first.all { it.consumed == null && !it.customized })
        assertTrue(first.all { row -> Catalog.options(row.category).any { it.id == row.planned.id } })
        assertEquals(first.associate { it.category to it.planned }, diary(seed = 22).day(firstDate)
            .associate { it.category to it.planned })
        helper.close()
        helper = LingoDb(context, name)
        assertEquals(first.associate { it.category to it.planned }, diary(seed = 99).day(firstDate)
            .associate { it.category to it.planned })
    }

    @Test fun simultaneousInitializationAndRepeatedConsumptionUseOneRowPerSlot() {
        val workers = Executors.newFixedThreadPool(4)
        try {
            val day = diary()
            val starts = List(8) { index -> Callable { diary(seed = index).day(firstDate).associate { it.category to it.planned.id } } }
            val results = workers.invokeAll(starts).map { it.get(10, TimeUnit.SECONDS) }
            assertEquals(1, results.distinct().size)
            val planned = day.day(firstDate).single { it.category == "dinner" }.planned
            workers.invokeAll(List(8) { Callable { diary().record(firstDate, planned) } })
                .forEach { it.get(10, TimeUnit.SECONDS) }
            val after = day.day(firstDate)
            assertEquals(4, after.size)
            assertEquals(1, after.count { it.consumed != null })
            assertEquals(planned, after.single { it.category == "dinner" }.consumed)
        } finally {
            workers.shutdownNow()
        }
    }

    @Test fun changingPlanAndShufflingPreserveConsumptionAndOtherCategories() {
        val store = diary()
        val initial = store.day(firstDate)
        val lunch = initial.single { it.category == "lunch" }.planned
        val different = Catalog.options("lunch").first { it.id != lunch.id }
        store.record(firstDate, different)
        val recorded = store.day(firstDate).single { it.category == "lunch" }
        assertEquals(different, recorded.consumed)
        assertEquals(lunch.id, recorded.planned.id)
        assertFalse(recorded.recordedAt.isNullOrBlank())
        store.choose(firstDate, lunch.copy(ingredients = lunch.ingredients.map { it.copy(grams = it.grams / 2.0) }))
        val afterEdit = store.day(firstDate).single { it.category == "lunch" }
        assertTrue(afterEdit.customized)
        assertEquals(different, afterEdit.consumed)
        assertEquals(recorded.recordedAt, afterEdit.recordedAt)
        store.shuffle(firstDate, "lunch")
        val shuffled = store.day(firstDate)
        assertNotEquals(lunch.id, shuffled.single { it.category == "lunch" }.planned.id)
        assertEquals(different, shuffled.single { it.category == "lunch" }.consumed)
        assertEquals(initial.filter { it.category != "lunch" }, shuffled.filter { it.category != "lunch" })
        assertEquals(shuffled, store.day(firstDate))
    }

    @Test fun previousDayCorrectionsUseSnapshotsAndCanBeUndone() {
        val store = diary()
        val breakfast = store.day(firstDate).single { it.category == "breakfast" }.planned
        val syntheticFood = Catalog.foods.single { it.id == "T3" }.copy(
            name = "Conferência sintética",
            source = "Rótulo sintético 1",
            values = listOf("133", "?", "30", "Tr", "NA")
        )
        val synthetic = breakfast.copy(ingredients = listOf(br.app.lingo.domain.nutrition.Ingredient(syntheticFood, 50.0)))
        store.record(firstDate, synthetic)
        store.choose(firstDate, breakfast)
        helper.close()
        helper = LingoDb(context, name)
        val restored = diary()
        val nextDay = firstDate.plusDays(1)
        assertTrue(restored.day(nextDay).all { it.consumed == null })
        val snapshot = requireNotNull(restored.day(firstDate).single { it.category == "breakfast" }.consumed)
        assertEquals(synthetic, snapshot)
        val original = Nutrition.totals(snapshot.ingredients)
        assertEquals(66.5, requireNotNull(original[0].known), 0.00001)
        assertTrue(original[1].partial)
        val corrected = snapshot.copy(ingredients = snapshot.ingredients.map { it.copy(grams = 25.0) })
        restored.record(firstDate, corrected)
        val correctedDay = restored.day(firstDate)
        val recordedLines = correctedDay.mapNotNull { it.consumed }.flatMap { it.ingredients }
        assertEquals(33.25, requireNotNull(Nutrition.totals(recordedLines)[0].known), 0.00001)
        assertEquals(33.25, requireNotNull(consumedTotals(correctedDay)[0].known), 0.00001)
        assertTrue(consumedTotals(correctedDay)[1].partial)
        assertEquals(breakfast, correctedDay.single { it.category == "breakfast" }.planned)
        restored.unmark(firstDate, "breakfast")
        restored.unmark(firstDate, "breakfast")
        assertTrue(restored.day(firstDate).all { it.consumed == null })
        assertEquals(0.0, requireNotNull(consumedTotals(restored.day(firstDate))[0].known), 0.00001)
        assertEquals(breakfast, restored.day(firstDate).single { it.category == "breakfast" }.planned)
    }

    @Test fun midnightAndZoneTransitionsFollowTheLocalCalendarAndPreserveHistory() {
        val before = diary()
        assertEquals(firstDate, before.today())
        val dinner = before.day(before.today()).single { it.category == "dinner" }.planned
        before.record(before.today(), dinner)
        val immediatelyAfter = Instant.parse("2025-06-02T03:01:00Z")
        val next = diary(Clock.fixed(immediatelyAfter, zone))
        assertEquals(firstDate.plusDays(1), next.today())
        assertTrue(next.day(next.today()).all { it.consumed == null })
        val west = diary(Clock.fixed(immediatelyAfter, ZoneId.of("America/Manaus")))
        assertEquals(firstDate, west.today())
        assertEquals(dinner, west.day(west.today()).single { it.category == "dinner" }.consumed)
    }

    @Test fun manyMistakesDoNotLimitPracticeAndCourseProgressIsIndependent() {
        val learning = LearningStore(helper.writableDatabase)
        repeat(40) { learning.recordAttempt("en-01-choice", false) }
        assertEquals(1, learning.reviewIds("en").count { it == "en-01-choice" })
        assertTrue(learning.reviewIds("es").isEmpty())
        learning.recordAttempt("en-01-choice", true)
        assertFalse(learning.reviewIds("en").contains("en-01-choice"))
        repeat(25) { learning.finishLesson("en-01") }
        assertEquals(25, learning.completionCount("en-01"))
        assertEquals(1, learning.stats("en").completedLessons)
        assertEquals(0, learning.stats("es").completedLessons)
        assertTrue(learning.stats("en").xp > 0)
        learning.recordAttempt("es-01-choice", false)
        learning.finishLesson("es-01")
        helper.close()
        helper = LingoDb(context, name)
        val reopened = LearningStore(helper.writableDatabase)
        assertEquals(25, reopened.completionCount("en-01"))
        assertEquals(1, reopened.completionCount("es-01"))
        assertTrue(reopened.reviewIds("es").contains("es-01-choice"))
        assertTrue(reopened.reviewIds("en").isEmpty())
        assertTrue(diary().day(firstDate).all { it.consumed == null })
    }

    @Test fun studySessionAcceptsAnEntireWrongLessonAndCanRepeatAndReviewIt() {
        val store = LearningStore(helper.writableDatabase)
        repeat(3) {
            store.start("en", "lesson", "en-01")
            val exerciseCount = requireNotNull(store.session("en")).ids.size
            repeat(exerciseCount) {
                val start = requireNotNull(store.session("en"))
                store.grade(start, false)
                store.grade(start, false)
                val graded = requireNotNull(store.session("en"))
                assertEquals(false, graded.feedback)
                store.advance(graded)
                store.advance(graded)
            }
            assertTrue(requireNotNull(store.session("en")).finished)
        }
        assertEquals(3, store.completionCount("en-01"))
        store.start("en", "review")
        val review = requireNotNull(store.session("en"))
        val pending = store.reviewIds("en").toSet()
        assertEquals(pending, review.ids.toSet())
        assertEquals(3 * pending.size, store.stats("en").attempts)
        store.grade(review, true)
        assertEquals(pending.size - 1, store.reviewIds("en").size)
        store.start("en", "practice")
        assertTrue(requireNotNull(store.session("en")).ids.isNotEmpty())
    }

    @Test fun optionalDrinkCannotDuplicateTheOneAlreadyIncludedInBreakfast() {
        val store = diary()
        val breakfast = Catalog.options("breakfast").single { it.id == "CF01-SU01" }
        val included = Catalog.options("drink").single { it.id == "SU01" }
        val other = Catalog.options("drink").single { it.id == "CH01" }
        store.choose(firstDate, breakfast)
        try {
            store.addDrink(firstDate, included)
            fail("Bebida já incluída no café deveria ser recusada")
        } catch (expected: IllegalArgumentException) { }
        assertEquals(4, store.day(firstDate).size)
        store.addDrink(firstDate, other)
        store.record(firstDate, breakfast)
        try {
            store.record(firstDate, included)
            fail("Bebida já consumida com o café deveria ser recusada")
        } catch (expected: IllegalArgumentException) { }
        store.record(firstDate, other)
        val energy = requireNotNull(Nutrition.totals(breakfast.ingredients + other.ingredients)[0].known)
        assertEquals(energy, requireNotNull(consumedTotals(store.day(firstDate))[0].known), 0.00001)
        store.unmark(firstDate, "drink")
        store.removeDrink(firstDate)
        assertEquals(4, store.day(firstDate).size)
        assertEquals(breakfast, store.day(firstDate).single { it.category == "breakfast" }.consumed)
    }
}
