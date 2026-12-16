package br.app.lingo.validation

import br.app.lingo.feature.engagement.nextTrigger
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class ReminderScheduleTest {
    private val target = LocalTime.of(19, 0)

    @Test
    fun proximoHorarioHoje() {
        assertEquals(LocalDateTime.of(2026, 12, 9, 19, 0), nextTrigger(LocalDateTime.of(2026, 12, 9, 10, 0), target))
    }

    @Test
    fun proximoHorarioAmanha() {
        assertEquals(LocalDateTime.of(2026, 12, 10, 19, 0), nextTrigger(LocalDateTime.of(2026, 12, 9, 20, 0), target))
    }

    @Test
    fun mesmoMinutoVaiParaAmanha() {
        assertEquals(LocalDateTime.of(2026, 12, 10, 19, 0), nextTrigger(LocalDateTime.of(2026, 12, 9, 19, 0), target))
    }
}
