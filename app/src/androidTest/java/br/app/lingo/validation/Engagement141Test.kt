package br.app.lingo.validation

import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.LingoDb
import br.app.lingo.core.LocalBackup
import br.app.lingo.core.PuppyAccessory
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.listeningSessions
import br.app.lingo.domain.learning.stories
import br.app.lingo.domain.memory.MemoryVocabulary
import br.app.lingo.domain.memory.ReviewGrade
import br.app.lingo.feature.engagement.CHEST_BONUS_XP
import br.app.lingo.feature.engagement.EngagementStore
import br.app.lingo.feature.engagement.equipStyle
import br.app.lingo.feature.engagement.equippedStyle
import br.app.lingo.feature.languages.LearningStore
import br.app.lingo.feature.memory.MemoryStore
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class Engagement141Test {
    private val files = SyntheticDatabase()
    private val day = LocalDate.of(2026, 10, 15)

    @After
    fun close() = files.close()

    @Test
    fun educationalChestAndStyleSurviveBackupAndCanOnlyBeClaimedOnce() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val store = EngagementStore(db)
            val learning = LearningStore(db)
            val instant = day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant()
            val stamp = instant.toEpochMilli()
            assertFalse(store.openChest(day))
            assertFalse(equipStyle(db, PuppyAccessory.CAP))
            val lesson = learningLessons.first()
            repeat(10) { i -> learning.recordAttempt(lesson.exercises.first().id, i != 4, stamp + i) }
            assertEquals(5, store.activity(day).bestRun)
            repeat(2) { learning.finishLesson(lesson.id, stamp + 20L + it) }
            stories.first().let { learning.recordImmersion(it.id, it.courseId, "story", 1, stamp) }
            listeningSessions.first().let { learning.recordImmersion(it.id, it.courseId, "listening", 1, stamp) }
            val memory = MemoryStore(db)
            MemoryVocabulary.entries.take(5).forEach { memory.rate(it, ReviewGrade.GOOD, at = instant.plusSeconds(60)) }
            assertEquals(3, store.missionsDone(day))
            assertTrue(store.openChest(day))
            assertFalse(store.openChest(day))
            assertTrue(equipStyle(db, PuppyAccessory.CAP))
            val bytes = ByteArrayOutputStream().also { LocalBackup.export(db, it) }.toByteArray()
            assertTrue(equipStyle(db, PuppyAccessory.ORIGINAL))
            LocalBackup.restore(db, LocalBackup.read(bytes.inputStream()))
            assertEquals(PuppyAccessory.CAP, equippedStyle(db))
            assertFalse(store.openChest(day))
            assertEquals(CHEST_BONUS_XP, store.totalBonusXp())
            assertEquals(1, store.freezes())
            assertEquals(0, store.missionsDone(day.plusDays(1)))
        }
    }

    @Test
    fun immersionDayUsesTheLocalMidnightInTheSelectedZone() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val store = EngagementStore(db)
            val utc = ZoneId.of("UTC")
            val brazil = ZoneId.of("America/Sao_Paulo")
            val stamp = day.atStartOfDay(utc).toInstant().toEpochMilli()
            val story = stories.first()
            LearningStore(db).recordImmersion(story.id, story.courseId, "story", 1, stamp)
            assertEquals(1, store.activity(day, utc).stories)
            assertEquals(0, store.activity(day, brazil).stories)
            assertEquals(1, store.activity(day.minusDays(1), brazil).stories)
        }
    }

    @Test
    fun legacyRewardAndFreezeSurviveDateReversal() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val store = EngagementStore(db)
            db.execSQL("INSERT INTO learn_pref(name,value) VALUES (?, 'opened')", arrayOf("chest:$day"))
            db.execSQL("INSERT INTO learn_pref(name,value) VALUES ('freezes','2')")
            assertEquals(3, store.missionsDone(day))
            assertFalse(store.openChest(day))
            val studied = setOf(day, day.plusDays(2))
            store.settleStreak(day, studied)
            val later = day.plusDays(2)
            val settled = store.settleStreak(later, studied)
            assertEquals(3, settled.streak)
            assertEquals(1, settled.freezesLeft)
            store.settleStreak(day, studied)
            assertEquals(day.plusDays(1), store.judgedThrough())
            assertTrue(store.settleStreak(later, studied).newlyFrozen.isEmpty())
            assertEquals(1, store.freezes())
            assertEquals(setOf(day.plusDays(1)), store.frozenDays())
        }
    }
}
