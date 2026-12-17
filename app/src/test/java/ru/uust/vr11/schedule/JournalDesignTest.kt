package ru.uust.vr11.schedule

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.ui.agenda.AgendaLessonStatus
import ru.uust.vr11.schedule.ui.agenda.agendaLessonStatus
import ru.uust.vr11.schedule.ui.theme.contrastRatio
import ru.uust.vr11.schedule.ui.theme.backdropColorsFor
import ru.uust.vr11.schedule.ui.theme.glassColorScheme
import ru.uust.vr11.schedule.ui.theme.journalColorScheme
import ru.uust.vr11.schedule.ui.theme.readableOn
import ru.uust.vr11.schedule.ui.agenda.delayToNextAgendaMinute
import java.time.LocalTime

class JournalDesignTest {
    @Test
    fun `light and dark journal keep labels readable on their surfaces`() {
        listOf(false, true).forEach { dark ->
            val colors = journalColorScheme(dark)
            assertAa(colors.onBackground, colors.background)
            assertAa(colors.onSurface, colors.surface)
            assertAa(colors.onSurfaceVariant, colors.surfaceVariant)
            assertAa(colors.onSurfaceVariant, colors.surfaceContainer)
            assertAa(colors.onPrimary, colors.primary)
            assertAa(colors.onPrimaryContainer, colors.primaryContainer)
        }
    }

    @Test
    fun `glass and fallback Material surfaces stay neutral in both schemes`() {
        listOf(false, true).forEach { dark ->
            val material = journalColorScheme(dark)
            val crystal = glassColorScheme(dark)
            val backdrop = backdropColorsFor(GlassPresets.Crystal, dark)
            val factory = listOf(
                material.primary, material.surface, material.background, material.primaryContainer,
                crystal.primary, crystal.surface, crystal.background, crystal.primaryContainer,
                backdrop.top, backdrop.bottom,
            ) + backdrop.accents.map { it.color }
            factory.forEach { color ->
                val chroma = maxOf(color.red, color.green, color.blue) - minOf(color.red, color.green, color.blue)
                assertTrue("$color is not close to neutral", chroma <= 0.025f)
            }
            assertAa(crystal.primary, crystal.surfaceContainerHighest)
            assertAa(crystal.onPrimary, crystal.primary)
            assertAa(crystal.onPrimaryContainer, crystal.primaryContainer)
        }
    }

    @Test
    fun `lesson badges distinguish next ongoing and finished classes`() {
        val lesson = Lesson(
            number = "2", type = "Лек", cabinet = "305-К2", time = "10:10–11:40",
            subject = "Линейная алгебра", teacher = "", start = LocalTime.of(10, 10), end = LocalTime.of(11, 40),
        )
        assertEquals(AgendaLessonStatus.NEXT, agendaLessonStatus(lesson, true, LocalTime.of(10, 0), true))
        assertEquals(AgendaLessonStatus.NOW, agendaLessonStatus(lesson, true, lesson.start, true))
        assertEquals(AgendaLessonStatus.PAST, agendaLessonStatus(lesson, true, LocalTime.of(11, 41), false))
        assertEquals(AgendaLessonStatus.STANDARD, agendaLessonStatus(lesson, false, lesson.start, true))
        assertEquals(AgendaLessonStatus.STANDARD, agendaLessonStatus(lesson, true, LocalTime.of(10, 0), false))
    }

    @Test
    fun `mid tone accents never lose their label`() {
        for (shade in 0..255) {
            val channel = shade / 255f
            val fill = Color(channel, channel, channel)
            assertAa(readableOn(fill), fill)
        }
    }

    @Test
    fun `clock ticks on the following wall time minute`() {
        assertEquals(60_000L, delayToNextAgendaMinute(0L))
        assertEquals(1L, delayToNextAgendaMinute(59_999L))
        assertEquals(48_000L, delayToNextAgendaMinute(72_000L))
    }

    private fun assertAa(foreground: Color, background: Color) {
        val ratio = contrastRatio(foreground, background)
        assertTrue("Expected at least 4.5:1, was $ratio", ratio >= 4.5f)
    }
}
