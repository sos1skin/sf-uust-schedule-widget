package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.domain.ScheduleLogic
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ScheduleLogicTest {

    private fun lesson(startHour: Int, endHour: Int, minute: Int = 0) = Lesson(
        number = "1",
        type = "Пр",
        cabinet = "305",
        time = "%02d:%02d - %02d:%02d".format(startHour, minute, endHour, minute),
        subject = "Предмет",
        teacher = "Преподаватель",
        start = LocalTime.of(startHour, minute),
        end = LocalTime.of(endHour, minute),
    )

    private fun day(date: LocalDate, lessons: List<Lesson>) =
        DaySchedule(date = date, weekdayTitle = "", lessons = lessons)

    private val monday = LocalDate.of(2026, 11, 30) // понедельник
    private val tuesday = monday.plusDays(1)
    private val saturday = monday.plusDays(5)
    private val sunday = monday.plusDays(6)
    private val nextMonday = monday.plusDays(7)

    private val data = ScheduleData(
        updatedAt = 0L,
        days = listOf(
            day(monday, listOf(lesson(10, 11, 40), lesson(12, 13, 20))),
            day(tuesday, listOf(lesson(10, 11, 40))),
            day(saturday, emptyList()),
            day(nextMonday, listOf(lesson(10, 11, 40))),
        ),
    )

    @Test
    fun `shows today while lessons are not over`() {
        val selected = ScheduleLogic.selectDay(data, LocalDateTime.of(monday, LocalTime.of(9, 0)))

        assertTrue(selected!!.isToday)
        assertEquals(monday, selected.day.date)
    }

    @Test
    fun `shows next day when all lessons are over`() {
        val selected = ScheduleLogic.selectDay(data, LocalDateTime.of(monday, LocalTime.of(14, 0)))

        assertFalse(selected!!.isToday)
        assertEquals(tuesday, selected.day.date)
    }

    @Test
    fun `skips sunday to next study day`() {
        val selected = ScheduleLogic.selectDay(data, LocalDateTime.of(sunday, LocalTime.of(12, 0)))

        assertFalse(selected!!.isToday)
        assertEquals(nextMonday, selected.day.date)
    }

    @Test
    fun `saturday without lessons points to next week`() {
        val now = LocalDateTime.of(saturday, LocalTime.of(12, 0))
        val currentWeekOnly = ScheduleData(
            updatedAt = 0L,
            days = data.days.filter { it.date <= saturday },
        )

        assertFalse(ScheduleLogic.isTodayUsable(currentWeekOnly, now))
        // в текущей неделе учебных дней больше нет — значит, нужен запрос week=1
        assertNull(ScheduleLogic.nextStudyDay(currentWeekOnly, now))
        assertEquals(nextMonday, ScheduleLogic.selectDay(data, now)!!.day.date)
    }

    @Test
    fun `highlights current lesson`() {
        val lessons = listOf(lesson(10, 11, 40), lesson(12, 13, 20))
        val now = LocalDateTime.of(monday, LocalTime.of(10, 30))

        assertEquals(0, ScheduleLogic.highlightIndex(lessons, now, isToday = true))
    }

    @Test
    fun `highlights next upcoming lesson`() {
        val lessons = listOf(lesson(10, 11, 40), lesson(12, 13, 20))
        val now = LocalDateTime.of(monday, LocalTime.of(11, 50))

        assertEquals(1, ScheduleLogic.highlightIndex(lessons, now, isToday = true))
        assertNull(ScheduleLogic.highlightIndex(lessons, now, isToday = false))
    }

    @Test
    fun `no highlight when all lessons are over`() {
        val lessons = listOf(lesson(10, 11, 40))
        val now = LocalDateTime.of(monday, LocalTime.of(15, 0))

        assertNull(ScheduleLogic.highlightIndex(lessons, now, isToday = true))
        assertTrue(ScheduleLogic.isPast(lessons[0], now, isToday = true))
        assertFalse(ScheduleLogic.isPast(lessons[0], now, isToday = false))
    }

    @Test
    fun `formats day label in russian`() {
        assertEquals("Пн, 30 ноя", ScheduleLogic.formatDayLabel(monday))
        assertEquals("Сб, 5 дек", ScheduleLogic.formatDayLabel(LocalDate.of(2026, 12, 5)))
    }

    @Test
    fun `formats relative day for widget footer`() {
        assertEquals("Сегодня", ScheduleLogic.formatRelativeDay(monday, monday))
        assertEquals("Завтра", ScheduleLogic.formatRelativeDay(tuesday, monday))
        assertEquals("Вчера", ScheduleLogic.formatRelativeDay(monday.minusDays(1), monday))
        // В понедельник следующей недели — полная подпись с предлогом.
        assertEquals("В понедельник", ScheduleLogic.formatRelativeDay(nextMonday, monday))
        assertEquals("В среду", ScheduleLogic.formatRelativeDay(monday.plusDays(2), monday))
    }

    @Test
    fun `detects ongoing lesson for header`() {
        // lesson(10, 11, 40) — это пара 10:40–11:40, lesson(12, 13, 20) — 12:20–13:20.
        val lessons = listOf(lesson(10, 11, 40), lesson(12, 13, 20))

        assertTrue(
            ScheduleLogic.isOngoing(lessons, LocalDateTime.of(monday, LocalTime.of(11, 0)), true),
        )
        // Между парами идёт перемена — идущей пары нет.
        assertFalse(
            ScheduleLogic.isOngoing(lessons, LocalDateTime.of(monday, LocalTime.of(11, 50)), true),
        )
        // Для будущего дня заголовок «СЕЙЧАС ИДЁТ» не показывается.
        assertFalse(
            ScheduleLogic.isOngoing(lessons, LocalDateTime.of(monday, LocalTime.of(11, 0)), false),
        )
    }
}
