package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.widget.WidgetUiState
import ru.uust.vr11.schedule.widget.buildWidgetState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Построение состояния виджета — та же функция кормит и рабочий стол, и живое
 * превью в приложении, поэтому проверяем и данные, и выбранный день.
 */
class WidgetStateBuilderTest {

    private fun lesson(number: String, subject: String, start: Int, end: Int, cabinet: String) =
        Lesson(
            number = number,
            type = "Пр",
            cabinet = cabinet,
            time = "",
            subject = subject,
            teacher = "Иванов И. И.",
            start = LocalTime.of(start, 0),
            end = LocalTime.of(end, 30),
        )

    private val monday = LocalDate.of(2026, 11, 30)

    private val mondayLessons = listOf(
        lesson("1", "Математика", 10, 11, "305-ФМИТ"),
        lesson("2", "Физика", 12, 13, "412-ФМИТ"),
        lesson("3", "Алгоритмы", 14, 15, "201-ФМИТ"),
    )

    private fun data(lessons: List<Lesson> = mondayLessons) = ScheduleData(
        updatedAt = 0L,
        days = listOf(
            DaySchedule(date = monday, weekdayTitle = "Понедельник", lessons = lessons),
        ),
        groupId = 77,
        groupName = "VR11",
    )

    @Test
    fun `state carries real lessons from the schedule`() {
        val state = buildWidgetState(
            groupName = "VR11",
            data = data(),
            settings = WidgetSettings(),
            now = LocalDateTime.of(2026, 11, 30, 9, 0),
        )

        assertEquals("VR11", state.groupName)
        assertEquals(3, state.lessons.size)
        assertEquals("Математика", state.focusLesson?.subject)
        // «Дальше» — строго пары после главной, главная не дублируется.
        assertEquals(
            listOf("Физика", "Алгоритмы"),
            state.nextLessons.map { it.subject },
        )
    }

    @Test
    fun `focus follows the ongoing lesson and next list starts after it`() {
        val state = buildWidgetState(
            groupName = "VR11",
            data = data(),
            settings = WidgetSettings(),
            // Идёт вторая пара: 12:00–13:30.
            now = LocalDateTime.of(2026, 11, 30, 12, 40),
        )

        assertEquals(1, state.focusIndex)
        assertEquals("Физика", state.focusLesson?.subject)
        assertTrue(state.ongoing)
        assertEquals(WidgetUiState.HEADER_NOW, state.capsHeader)
        assertEquals(listOf("Алгоритмы"), state.nextLessons.map { it.subject })
    }

    @Test
    fun `missing schedule falls back to the empty state`() {
        val state = buildWidgetState(
            groupName = "VR11",
            data = null,
            settings = WidgetSettings(),
            now = LocalDateTime.of(2026, 11, 30, 9, 0),
        )

        assertTrue(!state.hasData)
        assertTrue(state.lessons.isEmpty())
        assertNull(state.focusLesson)
        assertTrue(state.nextLessons.isEmpty())
    }

    @Test
    fun `empty day produces no focus lesson`() {
        val state = buildWidgetState(
            groupName = "VR11",
            data = data(lessons = emptyList()),
            settings = WidgetSettings(),
            now = LocalDateTime.of(2026, 11, 30, 9, 0),
        )

        assertTrue(state.hasData)
        assertNull(state.focusLesson)
        assertEquals(WidgetUiState.HEADER_DONE, state.capsHeader)
    }

    @Test
    fun `future day focuses the first lesson and keeps all others in next`() {
        val state = buildWidgetState(
            groupName = "VR11",
            data = data(),
            settings = WidgetSettings(),
            // Воскресенье: виджет переключается на понедельник.
            now = LocalDateTime.of(2026, 11, 29, 18, 0),
        )

        assertTrue(!state.isToday)
        assertEquals(0, state.focusIndex)
        assertEquals("Математика", state.focusLesson?.subject)
        assertEquals(
            listOf("Физика", "Алгоритмы"),
            state.nextLessons.map { it.subject },
        )
        assertEquals("Завтра", state.relativeDayLabel)
    }
}
