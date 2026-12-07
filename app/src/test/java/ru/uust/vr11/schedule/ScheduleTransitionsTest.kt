package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.uust.vr11.schedule.domain.ScheduleTransitions
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Расчёт момента, на который ставится локальный будильник.
 *
 * Ошибка здесь стоит дорого: слишком поздний будильник — виджет полчаса
 * показывает закончившуюся пару, слишком ранний — будильник срабатывает
 * впустую и переставляется на тот же момент (бесконечный цикл).
 */
class ScheduleTransitionsTest {

    private fun lesson(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) = Lesson(
        number = "1",
        type = "Пр",
        cabinet = "305-ФМИТ",
        time = "",
        subject = "Предмет",
        teacher = "Преподаватель",
        start = LocalTime.of(startHour, startMinute),
        end = LocalTime.of(endHour, endMinute),
    )

    private val monday = LocalDate.of(2026, 11, 30)
    private val tuesday = monday.plusDays(1)

    private val data = ScheduleData(
        updatedAt = 0L,
        days = listOf(
            DaySchedule(
                date = monday,
                weekdayTitle = "Понедельник",
                lessons = listOf(
                    lesson(10, 10, 11, 40),
                    lesson(12, 0, 13, 30),
                ),
            ),
            DaySchedule(
                date = tuesday,
                weekdayTitle = "Вторник",
                lessons = listOf(lesson(10, 10, 11, 40)),
            ),
        ),
    )

    @Test
    fun `next moment is the end of the ongoing lesson`() {
        // Пара 10:10–11:40 идёт — переключение нужно ровно в 11:40.
        val next = ScheduleTransitions.nextMoment(data, LocalDateTime.of(monday, LocalTime.of(10, 30)))

        assertEquals(LocalDateTime.of(monday, LocalTime.of(11, 40)), next)
    }

    @Test
    fun `between lessons the next moment is the start of the upcoming one`() {
        // 11:40–12:00 перемена: виджет сменит заголовок на «СЕЙЧАС ИДЁТ» в 12:00.
        val next = ScheduleTransitions.nextMoment(data, LocalDateTime.of(monday, LocalTime.of(11, 50)))

        assertEquals(LocalDateTime.of(monday, LocalTime.of(12, 0)), next)
    }

    @Test
    fun `after the last lesson of the day midnight takes over`() {
        // Обе пары позади: следующий смысловой момент — полночь, когда
        // selectDay переключится на вторник.
        val next = ScheduleTransitions.nextMoment(data, LocalDateTime.of(monday, LocalTime.of(15, 0)))

        assertEquals(LocalDateTime.of(tuesday, LocalTime.of(0, 0)), next)
    }

    @Test
    fun `moment exactly equal to now is skipped`() {
        // Будильник не должен срабатывать на тот же момент: иначе он
        // переставится на самого себя и зациклится.
        val next = ScheduleTransitions.nextMoment(data, LocalDateTime.of(monday, LocalTime.of(11, 40)))

        assertEquals(LocalDateTime.of(monday, LocalTime.of(12, 0)), next)
    }

    @Test
    fun `no moment after the loaded data returns null`() {
        // Данные кончились: последняя полночь в наборе — уже в прошлом.
        val next = ScheduleTransitions.nextMoment(
            data,
            LocalDateTime.of(tuesday.plusDays(1), LocalTime.MIDNIGHT),
        )

        assertNull(next)
    }

    @Test
    fun `day without lessons still schedules midnight`() {
        val weekend = ScheduleData(
            updatedAt = 0L,
            days = listOf(DaySchedule(date = monday, weekdayTitle = "", lessons = emptyList())),
        )

        assertEquals(
            LocalDateTime.of(tuesday, LocalTime.of(0, 0)),
            ScheduleTransitions.nextMoment(weekend, LocalDateTime.of(monday, LocalTime.of(12, 0))),
        )
    }

    @Test
    fun `moments include both starts and ends of every lesson`() {
        val moments = ScheduleTransitions.moments(data)

        // Понедельник: 10:10, 11:40, 12:00, 13:30 + полночь; вторник: 10:10, 11:40 + полночь.
        assertEquals(8, moments.size)
        assertEquals(LocalDateTime.of(monday, LocalTime.of(10, 10)), moments.min())
    }
}
