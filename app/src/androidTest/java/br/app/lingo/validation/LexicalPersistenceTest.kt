package br.app.lingo.validation

import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.lingo.core.LingoDb
import br.app.lingo.core.LocalBackup
import br.app.lingo.domain.lexical.Lexicon
import br.app.lingo.domain.memory.ReviewGrade
import br.app.lingo.feature.languages.*
import br.app.lingo.feature.memory.MemoryStore
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class LexicalPersistenceTest {
    private val files = SyntheticDatabase()

    @After fun clean() = files.close()

    @Test fun firstContactSurvivesRepeatedRenderReopenAndRestoreWithoutRating() {
        val name = files.name()
        val first = WordContext("en", "study:synthetic:1", "Viagem")
        val words = Lexicon.analyze("en", "My suitcase is heavy.")
        val bag = words.single { it.lemma == "suitcase" }
        val bytes = ByteArrayOutputStream()
        LingoDb(files.context, name).use { helper ->
            val db = helper.writableDatabase
            val store = LexicalStore(db)
            val fresh = store.present(first, words, 1000)
            assertTrue(bag.id in fresh)
            repeat(4) { assertEquals(fresh, store.present(first, words, 2000)) }
            store.lookup("en", bag.id)
            val added = store.add("en", bag)
            assertEquals(added.id, store.add("en", bag).id)
            assertEquals(0, MemoryStore(db).card(added).state.reviews)
            assertEquals(1, store.words("en").single { it.lexeme.id == bag.id }.exposures)
            LocalBackup.export(db, bytes)
        }
        LingoDb(files.context, name).use { helper ->
            val db = helper.writableDatabase
            val store = LexicalStore(db)
            assertTrue(bag.id in store.present(first, words))
            val later = first.copy(activity = "study:synthetic:2", unit = "Passeio")
            assertTrue(store.present(later, words).isEmpty())
            assertEquals(2, store.words("en", "Passeio").first().exposures)
            assertTrue(store.words("es").isEmpty())
            LocalBackup.restore(db, LocalBackup.read(bytes.toByteArray().inputStream()))
            assertTrue(bag.id in store.present(first, words))
            val saved = store.words("en", "Viagem").single { it.lexeme.id == bag.id }
            assertEquals(1, saved.exposures)
            assertEquals(1, saved.lookups)
            assertTrue(store.words("en", "Passeio").isEmpty())
            val entry = store.add("en", bag)
            assertEquals(saved.cardId, entry.id)
            MemoryStore(db).rate(entry, ReviewGrade.GOOD, expectedReviews = 0)
            MemoryStore(db).rate(entry, ReviewGrade.GOOD, expectedReviews = 0)
            assertEquals(1, store.words("en").single { it.lexeme.id == bag.id }.reviews)
        }
    }

    @Test fun inflectionsReuseOneCardAndPracticeDoesNotFavoriteIt() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val store = LexicalStore(db)
            val forms = Lexicon.analyze("en", "walked, walk, walks")
            val entries = forms.mapIndexed { index, word ->
                store.present(WordContext("en", "test:$index", "Viagem"), listOf(word))
                store.add("en", word, favorite = false)
            }
            assertEquals(1, entries.distinctBy { it.id }.size)
            assertFalse(MemoryStore(db).card(entries.first()).favorite)
            assertEquals(3, store.words("en").single().exposures)
            assertTrue(runCatching { store.add("es", forms.first()) }.isFailure)
        }
    }

    @Test fun editedPersonalCardNoLongerPointsAtOldWord() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val memory = MemoryStore(db)
            val store = LexicalStore(db)
            val term = Lexicon.analyze("en", "suitcase").single()
            val personal = memory.newPersonal("en").copy(term = "suitcase", translation = term.translation!!)
            memory.savePersonal(personal)
            store.present(WordContext("en", "visit", "Viagem"), listOf(term))
            memory.savePersonal(personal.copy(term = "other"))
            assertNull(store.words("en").single().cardId)
            assertNotEquals(personal.id, store.add("en", term).id)
        }
    }

    @Test fun versionTwoBackupImportsOnlyProvenHistory() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val lessons = LearningStore(db)
            lessons.start("en", "lesson", "en-01")
            lessons.grade(requireNotNull(lessons.session("en")), true)
            val bytes = ByteArrayOutputStream()
            LocalBackup.export(db, bytes)
            val envelope = JSONObject(bytes.toString("UTF-8"))
            val data = JSONObject(envelope.getString("payload"))
            val tables = data.getJSONObject("tables")
            tables.remove("radio_timeline")
            tables.remove("writing_revision")
            listOf("lexical_word", "lexical_unit", "lexical_view", "study_time", "adventure_progress", "adventure_session",
                "radio_progress", "writing_draft", "reader_progress").forEach { tables.remove(it) }
            val payload = data.toString()
            val hash = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray())
                .joinToString("") { "%02x".format(it.toInt() and 255) }
            envelope.put("version", 2).put("schema", 3).put("payload", payload).put("sha256", hash)
            val doc = LocalBackup.read(envelope.toString().byteInputStream())
            LocalBackup.validate(doc)
            LocalBackup.restore(db, doc)
            val words = LexicalStore(db).words("en")
            assertTrue(words.any { it.lexeme.lemma == "good morning" })
            assertTrue(words.all { it.exposures == 1 })
            assertTrue(LexicalStore(db).words("es").isEmpty())
            assertEquals(1L, db.compileStatement("SELECT count(*) FROM learn_attempt").use { it.simpleQueryForLong() })
        }
    }

    @Test fun knownCourseEntryIsReusedAndGradingDoesNotDuplicateTime() {
        LingoDb(files.context, files.name()).use { helper ->
            val db = helper.writableDatabase
            val lessons = LearningStore(db)
            lessons.start("en", "lesson", "en-01")
            val step = requireNotNull(lessons.session("en"))
            val words = Lexicon.analyze("en", step.exercise!!.phrase.target)
            val store = LexicalStore(db)
            store.present(step.wordContext(), words)
            val greeting = words.single { it.lemma == "good morning" }
            val entry = store.add("en", greeting)
            assertFalse(entry.isPersonal)
            repeat(2) { lessons.grade(step, true, seconds = 14) }
            assertEquals(14L, db.compileStatement("SELECT sum(seconds) FROM study_time").use { it.simpleQueryForLong() })
            lessons.advance(requireNotNull(lessons.session("en")))
            assertTrue(store.present(requireNotNull(lessons.session("en")).wordContext(), words).isEmpty())
            assertTrue(store.present(WordContext("es", "story:test", "Familia"), Lexicon.analyze("es", "Hola")).isNotEmpty())
        }
    }
}
