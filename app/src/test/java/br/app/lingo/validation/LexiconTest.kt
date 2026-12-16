package br.app.lingo.validation

import br.app.lingo.domain.learning.Kind
import br.app.lingo.domain.learning.dialogues
import br.app.lingo.domain.learning.learningLessons
import br.app.lingo.domain.learning.stories
import br.app.lingo.domain.lexical.Lexicon
import org.junit.Assert.*
import org.junit.Test

class LexiconTest {
    private fun token(sentence: String, form: String, language: String = "en") =
        Lexicon.analyze(language, sentence).single { it.form == form }

    @Test fun differentSensesHaveIndependentIdentities() {
        for ((word, financial, other) in listOf(
            Triple("bank", "I went to the bank.", "The river bank."),
            Triple("light", "Turn on the light.", "This bag is light."),
            Triple("book", "I read a book.", "I want to book a room.")
        )) {
            val main = token(financial, word)
            val alternative = token(other, word)
            assertNotEquals(main.id, alternative.id)
            assertEquals(main.lemma, alternative.lemma)
            assertNotNull(alternative.examplePt)
        }
        assertEquals("margem", token("The river bank.", "bank").translation)
        assertEquals("leve", token("This bag is light.", "light").translation)
        assertEquals("reservar", token("I want to book a room.", "book").translation)
    }

    @Test fun curriculumDisambiguation() {
        assertEquals("deixar", token("He left his umbrella in the taxi.", "left").translation)
        assertEquals("sair", token("The train has just left the platform.", "left").translation)
        assertEquals("restante", token("There isn't much milk left in the carton.", "left").translation)
        assertEquals("à esquerda", token("Turn left at the next traffic light.", "left").translation)
        assertEquals("mudança", token("He didn't tell me about the change.", "change").translation)
        assertEquals("troco", token("Here is your change.", "change").translation)
        assertEquals("esperto", token("Clara es muy lista y aprende rápido.", "lista", "es").translation)
        assertEquals("pronto", token("Ya estoy listo para salir.", "listo", "es").translation)
        assertEquals("sob", token("Las encontré bajo el sofá.", "bajo", "es").translation)
        assertEquals("desço", token("Bajo en la próxima parada.", "Bajo", "es").translation)
    }

    @Test fun offsetsAndCompoundsRespectPunctuationAndBlanks() {
        val text = "🐾 I’ll look  after her, look ______ after. Look, after."
        val words = Lexicon.analyze("en", text)
        assertTrue(words.all { text.substring(it.start, it.end) == it.form })
        assertEquals(1, words.count { it.lemma == "look after" })
        assertEquals("cuidar de", words.single { it.lemma == "look after" }.translation)
        assertEquals("eu vou", words.single { it.form == "I’ll" }.translation)
        assertEquals("bom dia", Lexicon.analyze("en", "Good morning!").single().translation)
        assertEquals("bom dia", Lexicon.analyze("es", "¡Buenos días!").single().translation)
        assertEquals("muito obrigado, muito obrigada", Lexicon.analyze("en", "Thank you very much.").single().translation)
    }

    @Test fun aliasesAndUnknowns() {
        val walks = Lexicon.analyze("en", "walk, walks, walked")
        assertEquals(3, walks.size)
        assertEquals(1, walks.distinctBy { it.id }.size)
        assertEquals(1, Lexicon.analyze("es", "niño, niños").distinctBy { it.id }.size)
        assertEquals(2, Lexicon.analyze("es", "esta, está").distinctBy { it.id }.size)
        assertEquals(1, Lexicon.analyze("es", "está, esta\u0301").distinctBy { it.id }.size)
        assertNotEquals(Lexicon.analyze("en", "hotel").single().id, Lexicon.analyze("es", "hotel").single().id)
        assertNull(Lexicon.analyze("en", "Qqqna").single().translation)
        assertTrue(Lexicon.analyze("es", "______ ! ¿? 123").isEmpty())
    }

    @Test fun courseCoverage() {
        for (course in listOf("en", "es")) {
            val targets = learningLessons.filter { it.courseId == course }.flatMap { lesson ->
                lesson.exercises.flatMap { exercise ->
                    if (exercise.kind == Kind.PAIR) exercise.phrases.map { it.target }
                    else listOf(exercise.phrase.target)
                }
            }
            val groups = mapOf(
                "exercícios" to targets,
                "histórias" to stories.filter { it.courseId == course }.map { it.target },
                "diálogos" to dialogues.filter { it.courseId == course }.flatMap { it.steps.map { step -> step.scene } }
            )
            println("$course · " + Lexicon.entryCount(course) + " lemas, " + Lexicon.expressionCount(course) + " expressões")
            for ((group, sentences) in groups) {
                val tokens = sentences.flatMap { Lexicon.analyze(course, it) }
                val unknown = tokens.filter { it.translation.isNullOrBlank() || it.grammar.isBlank() }
                val expressions = tokens.count { ' ' in it.form }
                val senses = tokens.count { '#' in it.id }
                println("$course · $group · " + tokens.size + " unidades, $expressions expressões, $senses sentidos secundários")
                assertTrue("$course · $group · " + unknown.map { it.form }.distinct(), unknown.isEmpty())
            }
        }
    }
}
