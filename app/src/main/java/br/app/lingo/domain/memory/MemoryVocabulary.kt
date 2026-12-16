package br.app.lingo.domain.memory

import br.app.lingo.domain.learning.Kind
import br.app.lingo.domain.learning.curriculumVocabulary
import br.app.lingo.domain.learning.dialogues
import br.app.lingo.domain.learning.exercisesById
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.lessonsById
import br.app.lingo.domain.learning.normalizedAnswer
import br.app.lingo.domain.learning.stories
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

data class VocabularyEntry(
    val id: String,
    val course: String,
    val term: String,
    val translation: String,
    val grammar: String = "",
    val example: String = "",
    val exampleTranslation: String = "",
    val lessonId: String? = null,
    val unit: String = "",
    val conceptId: String = ""
) {
    val isPersonal: Boolean get() = lessonId == null
}

private val combiningMarks = Regex("\\p{M}+")

fun memorySearchText(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(combiningMarks, "").lowercase(Locale.ROOT)

object MemoryVocabulary {
    private val hexChars = "0123456789abcdef".toCharArray()

    private fun expressionId(course: String, term: String, digest: MessageDigest): String {
        digest.reset()
        val bytes = digest.digest(normalizedAnswer(term).toByteArray(Charsets.UTF_8))
        val out = CharArray(course.length + 1 + 24)
        for (i in course.indices) out[i] = course[i]
        var pos = course.length
        out[pos++] = ':'
        for (i in 0 until 12) {
            val b = bytes[i].toInt() and 0xff
            out[pos++] = hexChars[b ushr 4]
            out[pos++] = hexChars[b and 0x0f]
        }
        return String(out)
    }

    private val vocabulary: List<VocabularyEntry> by lazy {
        val digest = MessageDigest.getInstance("SHA-256")
        val legacy = learningLessons.filter { lesson ->
            val ordinal = lesson.id.substringAfter('-').toIntOrNull()
            ordinal != null && ordinal in 1..(if (lesson.courseId == "en") 9 else 7)
        }.flatMap { lesson ->
            lesson.exercises.flatMap { it.phrases }.distinctBy { normalizedAnswer(it.target) }.map { phrase ->
                VocabularyEntry(
                    id = expressionId(lesson.courseId, phrase.target, digest),
                    course = lesson.courseId,
                    term = phrase.target,
                    translation = phrase.portuguese,
                    grammar = "Expressão",
                    example = phrase.target,
                    exampleTranslation = phrase.portuguese,
                    lessonId = lesson.id,
                    unit = lesson.unit,
                    conceptId = phrase.conceptId
                )
            }
        }
        val curated = curriculumVocabulary.map { seed ->
            val resolvedUnit = seed.unit.ifBlank { lessonsById[seed.lessonId]?.unit.orEmpty() }
            val resolvedConcept = seed.conceptId.ifBlank { seed.example.conceptId }
            VocabularyEntry(
                id = expressionId(seed.courseId, seed.term, digest),
                course = seed.courseId,
                term = seed.term,
                translation = seed.translation,
                grammar = seed.grammar,
                example = seed.example.target,
                exampleTranslation = seed.example.portuguese,
                lessonId = seed.lessonId,
                unit = resolvedUnit,
                conceptId = resolvedConcept
            )
        }
        val storyVocab = stories.flatMap { story ->
            story.vocabulary.map { phrase ->
                VocabularyEntry(
                    id = expressionId(story.courseId, phrase.target, digest),
                    course = story.courseId,
                    term = phrase.target,
                    translation = phrase.portuguese,
                    grammar = "Vocabulário de história",
                    example = phrase.target,
                    exampleTranslation = phrase.portuguese,
                    lessonId = story.id,
                    unit = "Histórias · ${story.title}",
                    conceptId = phrase.conceptId.ifBlank { story.id }
                )
            }
        }
        val ptOnlyMarkers = Regex("[ãõçêôà]")
        val dialogueVocab = dialogues.flatMap { dialogue ->
            dialogue.steps.mapNotNull { step ->
                val target = step.options.getOrNull(step.answerIndex) ?: return@mapNotNull null
                if (step.prompt.startsWith("Onde ") || ptOnlyMarkers.containsMatchIn(target.lowercase(Locale.ROOT))) {
                    return@mapNotNull null
                }
                VocabularyEntry(
                    id = expressionId(dialogue.courseId, target, digest),
                    course = dialogue.courseId,
                    term = target,
                    translation = step.prompt,
                    grammar = "Expressão de diálogo",
                    example = step.scene.ifBlank { target },
                    exampleTranslation = step.prompt,
                    lessonId = dialogue.id,
                    unit = "Diálogos · ${dialogue.title}",
                    conceptId = dialogue.id
                )
            }
        }
        legacy + curated + storyVocab + dialogueVocab
    }
    private val entriesByExample: Map<Pair<String, String>, VocabularyEntry> by lazy {
        buildMap {
            for (entry in vocabulary) {
                val key = entry.course to normalizedAnswer(entry.example)
                if (key !in this) put(key, entry)
            }
        }
    }

    val entries: List<VocabularyEntry> by lazy { vocabulary.distinctBy { it.id } }
    val byId: Map<String, VocabularyEntry> by lazy { entries.associateBy { it.id } }

    private val byCourseAndConcept: Map<Pair<String, String>, List<VocabularyEntry>> by lazy {
        entries.filter { it.conceptId.isNotBlank() }.groupBy { it.course to it.conceptId }
    }
    private val byCourseAndUnit: Map<Pair<String, String>, List<VocabularyEntry>> by lazy {
        entries.filter { it.unit.isNotBlank() }.groupBy { it.course to it.unit }
    }
    private val unitsByCourse: Map<String, List<String>> by lazy {
        entries.filter { it.unit.isNotBlank() }.groupBy { it.course }.mapValues { (_, list) -> list.map { it.unit }.distinct() }
    }
    private val conceptsByCourse: Map<String, List<String>> by lazy {
        entries.filter { it.conceptId.isNotBlank() }.groupBy { it.course }.mapValues { (_, list) -> list.map { it.conceptId }.distinct() }
    }

    fun byConcept(course: String, conceptId: String): List<VocabularyEntry> =
        if (conceptId.isBlank()) entries.filter { it.course == course && it.conceptId == conceptId }
        else byCourseAndConcept[course to conceptId].orEmpty()

    fun byUnit(course: String, unit: String): List<VocabularyEntry> =
        if (unit.isBlank()) entries.filter { it.course == course && it.unit == unit }
        else byCourseAndUnit[course to unit].orEmpty()

    fun units(course: String): List<String> = unitsByCourse[course].orEmpty()

    fun concepts(course: String): List<String> = conceptsByCourse[course].orEmpty()

    fun forExercise(exerciseId: String): VocabularyEntry? {
        val exercise = exercisesById[exerciseId] ?: return null
        if (exercise.kind == Kind.PAIR) return null
        return entriesByExample[exerciseId.substringBefore('-') to normalizedAnswer(exercise.phrase.target)]
    }

    // Completed steps survive a restart and are scoped to this session's sequence.
    internal fun firstInSession(exerciseId: String, completed: List<String>): VocabularyEntry? {
        val entry = forExercise(exerciseId) ?: return null
        return entry.takeUnless { completed.any { forExercise(it)?.id == entry.id } }
    }
}
