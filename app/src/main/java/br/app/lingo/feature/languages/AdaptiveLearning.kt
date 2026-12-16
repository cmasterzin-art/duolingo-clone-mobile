package br.app.lingo.feature.languages

import br.app.lingo.domain.learning.ErrorCategory
import br.app.lingo.domain.learning.Exercise
import br.app.lingo.domain.learning.Kind
import br.app.lingo.domain.learning.grammarNotes
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.memory.MemoryVocabulary

internal data class AttemptSummary(
    val attempts: Int,
    val hits: Int,
    val lastAttempt: Long,
    val recentMisses: Int,
    val lastMistake: Long?,
    val lastHit: Long? = null
) {
    // Input is chronological, with attempt ID breaking ties for the same millisecond.
    fun after(correct: Boolean, stamp: Long, since: Long) = AttemptSummary(
        attempts + 1, hits + if (correct) 1 else 0, stamp,
        if (correct) 0 else recentMisses + if (stamp >= since) 1 else 0,
        if (correct) null else stamp,
        if (correct) stamp else lastHit
    )
}

internal data class AdaptiveHistory(
    val attempts: Map<String, AttemptSummary> = emptyMap(),
    val outstanding: Set<String> = emptySet(),
    val dueCards: List<String> = emptyList(),
    val dueWordSources: Map<String, String> = emptyMap(),
    val newWords: List<String> = emptyList(),
    val finishedLessons: Set<String> = emptySet(),
    val categories: Map<ErrorCategory, Int> = emptyMap(),
    val errorConcepts: Map<String, String> = emptyMap()
)

private val listeningKinds = setOf(Kind.LISTEN, Kind.DICTATION, Kind.CONTEXT_DICTATION, Kind.MINIMAL_PAIR)

private data class Activity(
    val exercise: Exercise,
    val lesson: String,
    val topic: String,
    val card: String?
) {
    val id get() = exercise.id
    val kind get() = exercise.kind
}

// Built once from the immutable curriculum. A lesson is the fallback when the seed
// names no individual grammatical concept. No response is assigned a guessed error.
private val topicsByExercise by lazy {
    val labels = grammarNotes.associate { it.id to it.title }
    buildMap {
        learningLessons.forEach { lesson ->
            lesson.exercises.forEach { exercise ->
                put(exercise.id, labels[exercise.resolvedConceptId] ?: lesson.title)
            }
        }
    }
}

internal fun exerciseTopic(id: String) = topicsByExercise.getValue(id)

private val activitiesByCourse by lazy {
    learningLessons.groupBy { it.courseId }.mapValues { (_, lessons) ->
        lessons.flatMap { lesson ->
            lesson.exercises.map { exercise ->
                val title = exerciseTopic(exercise.id)
                Activity(exercise, lesson.id, title, MemoryVocabulary.forExercise(exercise.id)?.id)
            }
        }
    }
}

internal class AdaptivePlan(course: String, val history: AdaptiveHistory) {
    private val activities = activitiesByCourse.getValue(course)
    private val byId = activities.associateBy { it.id }
    private val attempts = history.attempts.filterKeys { it in byId }
    val answers = attempts.values.sumOf { it.attempts }
    val listeningMisses = attempts.entries.sumOf { (id, sample) ->
        if (byId.getValue(id).kind in listeningKinds) sample.recentMisses else 0
    }
    // Only outstanding errors and recent misses can drive a targeted session.
    private val difficult = activities.filter { activity ->
        val summary = attempts[activity.id]
        (activity.id in history.outstanding && (summary == null || summary.lastMistake != null)) ||
            (summary?.recentMisses ?: 0) > 0
    }.sortedWith(
        compareByDescending<Activity> { it.id in history.outstanding }
            .thenByDescending { attempts[it.id]?.recentMisses ?: 0 }
            .thenByDescending { attempts[it.id]?.lastMistake }
    )
    private val conceptTitles = grammarNotes.associate { it.id to it.title }
    val focusTopics = difficult.groupBy { activity ->
        history.errorConcepts[activity.id]?.let(conceptTitles::get) ?: activity.topic
    }.entries.sortedByDescending { (_, rows) ->
        rows.sumOf { attempts[it.id]?.recentMisses ?: 0 }
    }.map { it.key }

    val focusTerms = difficult.mapNotNull { it.card?.let(MemoryVocabulary.byId::get)?.term }
        .distinct().take(3)
    val hasDifficulties get() = difficult.isNotEmpty()

    private val dueExercises = activities.filter { it.card != null }.groupBy { it.card }.let { byCard ->
        history.dueCards.mapNotNull { card ->
            byCard[card]?.minByOrNull { attempts[it.id]?.attempts ?: 0 }
                ?: history.dueWordSources[card]?.let(byId::get)
        }.distinctBy { it.id }
    }
    val dueCount get() = dueExercises.size
    private val recentWords = history.newWords.mapNotNull(byId::get).distinctBy { it.id }
    val recentCount get() = recentWords.size

    fun session(minutes: Int?, focusOnly: Boolean = false): List<String> {
        require(minutes == null || minutes in setOf(5, 10, 15))
        val count = minutes?.times(2) ?: 12
        val weakTopics = difficult.mapTo(mutableSetOf()) { it.topic }
        val directIds = difficult.mapTo(mutableSetOf()) { it.id }
        val related = activities.filter { it.topic in weakTopics && it.id !in directIds }
            .sortedBy { attempts[it.id]?.attempts ?: 0 }
        if (focusOnly) return interleave(listOf(difficult, related), count)

        val upcoming = activities.filter { it.lesson !in history.finishedLessons }
        val next = upcoming.firstOrNull()?.lesson
        val practiceOrder = compareBy<Activity> { attempts[it.id]?.attempts ?: 0 }.thenBy { attempts[it.id]?.lastAttempt }
        val curricular = upcoming.filter { it.lesson == next }.sortedWith(practiceOrder)
        val practiced = activities.filter { it.lesson in history.finishedLessons || it.id in attempts }
            .sortedWith(practiceOrder)
        return interleave(
            listOf(difficult, dueExercises, recentWords, curricular, related, practiced, upcoming.sortedWith(practiceOrder)),
            count
        )
    }

    private fun interleave(sources: List<List<Activity>>, count: Int): List<String> {
        val buckets = sources.map { it.toMutableList() }
        val chosen = linkedSetOf<String>()
        var lastKind: Kind? = null
        while (chosen.size < count) {
            val before = chosen.size
            for (bucket in buckets) {
                val index = bucket.indexOfFirst { it.id !in chosen && it.kind != lastKind }
                val fallback = if (index == -1) bucket.indexOfFirst { it.id !in chosen } else index
                if (fallback < 0) continue
                val activity = bucket.removeAt(fallback)
                chosen.add(activity.id)
                lastKind = activity.kind
                if (chosen.size == count) break
            }
            if (before == chosen.size) break
        }
        return chosen.toList()
    }
}
