package br.app.lingo.validation

import br.app.lingo.feature.engagement.DayActivity
import br.app.lingo.feature.engagement.Mission
import br.app.lingo.feature.engagement.MissionKind
import br.app.lingo.feature.engagement.computeStreak
import br.app.lingo.feature.engagement.done
import br.app.lingo.feature.engagement.missionsFor
import br.app.lingo.feature.engagement.parseFreezes
import br.app.lingo.feature.engagement.parseTime
import java.time.LocalTime
import br.app.lingo.feature.engagement.progressOf
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class EngagementRulesTest {
    private val d = LocalDate.of(2026, 12, 9)
    private val since = LocalDate.of(2026, 1, 1)
    private fun days(vararg back: Long) = back.map { d.minusDays(it) }.toSet()

    @Test
    fun semLacuna() {
        val r = computeStreak(d, days(2, 1, 0), emptySet(), 0, since)
        assertEquals(3, r.streak)
        assertEquals(emptyList<LocalDate>(), r.newlyFrozen)
    }

    @Test
    fun lacunaCoberta() {
        val r = computeStreak(d, days(3, 2, 0), emptySet(), 1, since)
        assertEquals(4, r.streak)
        assertEquals(listOf(d.minusDays(1)), r.newlyFrozen)
        assertEquals(0, r.freezesLeft)
    }

    @Test
    fun lacunaSemProtetor() {
        assertEquals(1, computeStreak(d, days(3, 2, 0), emptySet(), 0, since).streak)
    }

    @Test
    fun duasLacunasUmProtetor() {
        val r = computeStreak(d, days(4, 2, 0), emptySet(), 1, since)
        assertEquals(3, r.streak)
        assertEquals(listOf(d.minusDays(1)), r.newlyFrozen)
    }

    @Test
    fun hojeSemEstudo() {
        val r = computeStreak(d, days(1), emptySet(), 2, since)
        assertEquals(1, r.streak)
        assertEquals(emptyList<LocalDate>(), r.newlyFrozen)
        assertEquals(2, r.freezesLeft)
    }

    @Test
    fun jaCongeladoNaoGastaDeNovo() {
        val r = computeStreak(d, days(2, 0), setOf(d.minusDays(1)), 0, since)
        assertEquals(3, r.streak)
        assertEquals(emptyList<LocalDate>(), r.newlyFrozen)
    }

    @Test
    fun antesDaInstalacao() {
        // D-2 is before installation, so the gap can't be bridged: nothing is spent.
        val r = computeStreak(d, days(3, 0), emptySet(), 2, d.minusDays(1))
        assertEquals(1, r.streak)
        assertEquals(emptyList<LocalDate>(), r.newlyFrozen)
        assertEquals(2, r.freezesLeft)
    }

    @Test
    fun naoCongelaAntesDaPrimeiraAtividade() {
        val r = computeStreak(d, days(0), emptySet(), 2, since)
        assertEquals(1, r.streak)
        assertEquals(emptyList<LocalDate>(), r.newlyFrozen)
    }

    @Test
    fun lacunaMaiorQueProtetoresNaoGasta() {
        val r = computeStreak(d, days(4, 0), emptySet(), 2, since)
        assertEquals(1, r.streak)
        assertEquals(emptyList<LocalDate>(), r.newlyFrozen)
        assertEquals(2, r.freezesLeft)
    }

    @Test
    fun diaJaJulgadoNaoECongeladoDepois() {
        val r = computeStreak(d, days(2, 0), emptySet(), 1, since, judgedThrough = d.minusDays(1))
        assertEquals(1, r.streak)
        assertEquals(emptyList<LocalDate>(), r.newlyFrozen)
        assertEquals(1, r.freezesLeft)
    }

    @Test
    fun missoesDeterministicas() {
        assertEquals(missionsFor(d), missionsFor(LocalDate.of(2026, 12, 9)))
    }

    @Test
    fun missoesEducacionaisVariamSemDependerDoDiario() {
        repeat(400) { i ->
            val list = missionsFor(d.plusDays(i.toLong()))
            assertEquals(3, list.size)
            assertTrue(list.any { it.kind in setOf(MissionKind.STORY, MissionKind.LISTENING, MissionKind.CARDS) })
            assertTrue(list.none { it.done(DayActivity()) })
            assertTrue(list.all { it.done(DayActivity(2, 30, 8, 5, bestRun = 3, stories = 1, listening = 1)) })
            assertEquals(3, list.map { it.kind }.toSet().size)
        }
    }

    @Test
    fun progressoLimitado() {
        val a = DayActivity(lessons = 5)
        val m = Mission(MissionKind.LESSONS, 2)
        assertEquals(2, progressOf(m, a))
        assertTrue(m.done(a))
    }

    @Test
    fun historiaConcluidaSemRegistroAlimentar() {
        val a = DayActivity(stories = 1)
        val m = Mission(MissionKind.STORY, 1)
        assertEquals(1, progressOf(m, a))
        assertTrue(m.done(a))
    }

    @Test
    fun parseFreezesSeguro() {
        assertEquals(0, parseFreezes(null))
        assertEquals(2, parseFreezes("9"))
        assertEquals(0, parseFreezes("-1"))
        assertEquals(0, parseFreezes("abc"))
        assertEquals(1, parseFreezes("1"))
    }

    @Test
    fun parseTimeSeguro() {
        val default = LocalTime.of(19, 0)
        assertEquals(default, parseTime("abc", default))
        assertEquals(default, parseTime(null, default))
        assertEquals(LocalTime.of(7, 30), parseTime("07:30", default))
    }
}
