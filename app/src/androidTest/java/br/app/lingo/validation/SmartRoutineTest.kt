package br.app.lingo.validation

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.lingo.core.LingoDb
import br.app.lingo.feature.engagement.EngagementStore
import br.app.lingo.feature.engagement.ReminderKind
import br.app.lingo.feature.engagement.reminderNeeded
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.nutrition.MealDiary
import br.app.lingo.widget.loadWidgetData
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SmartRoutineTest {
    @Test fun widgetsAreReadOnlyForConsumptionAndRemindersSkipCompletedTasks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "routine-${UUID.randomUUID()}.db"
        try {
            LingoDb(context, name).use { helper ->
                val db = helper.writableDatabase
                val store = EngagementStore(db)
                val now = ZonedDateTime.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                val day = now.toLocalDate()
                assertFalse(store.showMealsOnWidget())
                assertEquals("Detalhes ocultos", loadWidgetData(db, "meals", day).detail)
                assertTrue(reminderNeeded(db, ReminderKind.MEAL, now))
                store.setShowMealsOnWidget(true)
                val diary = MealDiary(db)
                val first = diary.day(day).first().planned
                assertEquals(first.name, loadWidgetData(db, "meals", day).detail)
                assertTrue(diary.day(day).none { it.consumed != null })
                diary.record(day, first)
                assertFalse(reminderNeeded(db, ReminderKind.MEAL, now))
                assertTrue(loadWidgetData(db, "meals", day).footer.contains("✓ Café"))
                assertTrue(reminderNeeded(db, ReminderKind.PLAN, now))
                diary.generateWeek(day.plusDays(1))
                assertFalse(reminderNeeded(db, ReminderKind.PLAN, now))
                assertTrue(reminderNeeded(db, ReminderKind.STUDY, now))
                assertFalse(reminderNeeded(db, ReminderKind.REVIEW, now))
                LearningStore(db).recordAttempt("en-01-choice", false, now.toInstant().toEpochMilli())
                assertFalse(reminderNeeded(db, ReminderKind.STUDY, now))
                assertTrue(reminderNeeded(db, ReminderKind.REVIEW, now.plusHours(1)))
                assertTrue(loadWidgetData(db, "learning", day).title.contains("Inglês"))
                assertNotNull(loadWidgetData(db, "resume", day).puppy)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
