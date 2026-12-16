package br.app.lingo.feature.engagement

import br.app.lingo.domain.learning.listeningSessions
import br.app.lingo.domain.learning.stories
import br.app.lingo.domain.memory.MemoryVocabulary
import java.time.LocalDate
import kotlin.random.Random

enum class MissionKind { LESSONS, XP, CORRECT, RUN, CARDS, STORY, LISTENING }

data class Mission(val kind: MissionKind, val target: Int) {
    val title: String
        get() = when (kind) {
            MissionKind.LESSONS -> if (target == 1) "Conclua 1 lição" else "Conclua $target lições"
            MissionKind.XP -> "Ganhe $target XP em atividades"
            MissionKind.CORRECT -> "Acerte $target exercícios"
            MissionKind.RUN -> "Acerte $target exercícios seguidos"
            MissionKind.CARDS -> "Pratique $target cartões diferentes"
            MissionKind.STORY -> "Conclua uma história"
            MissionKind.LISTENING -> "Conclua uma sessão de escuta"
        }
}

data class DayActivity(
    val lessons: Int = 0,
    val xp: Int = 0,
    val correct: Int = 0,
    val cards: Int = 0,
    val bestRun: Int = 0,
    val stories: Int = 0,
    val listening: Int = 0
)

// The daily pool depends only on bundled activities available to both courses.
// Switching courses, changing preferences and completing actions cannot reroll it.
private val practiceMissions by lazy {
    val courses = listOf("en", "es")
    val cardCount = courses.minOf { id -> MemoryVocabulary.entries.count { it.course == id } }
    buildList {
        if (cardCount >= 2) add(Mission(MissionKind.CARDS, minOf(cardCount, 5)))
        if (courses.all { id -> stories.any { it.courseId == id } }) add(Mission(MissionKind.STORY, 1))
        if (courses.all { id -> listeningSessions.any { it.courseId == id } }) add(Mission(MissionKind.LISTENING, 1))
    }
}

fun missionsFor(day: LocalDate): List<Mission> {
    val random = Random(day.toEpochDay())
    val core = listOf(
        Mission(MissionKind.LESSONS, random.nextInt(1, 3)),
        Mission(MissionKind.XP, if (random.nextBoolean()) 20 else 30),
        Mission(MissionKind.CORRECT, random.nextInt(5, 9)),
        Mission(MissionKind.RUN, 3)
    ).shuffled(random)
    return core.take(2) + (practiceMissions.randomOrNull(random) ?: core[2])
}

fun progressOf(mission: Mission, activity: DayActivity): Int {
    val value = when (mission.kind) {
        MissionKind.LESSONS -> activity.lessons
        MissionKind.XP -> activity.xp
        MissionKind.CORRECT -> activity.correct
        MissionKind.RUN -> activity.bestRun
        MissionKind.CARDS -> activity.cards
        MissionKind.STORY -> activity.stories
        MissionKind.LISTENING -> activity.listening
    }
    return value.coerceIn(0, mission.target)
}

fun Mission.done(activity: DayActivity): Boolean = progressOf(this, activity) >= target
