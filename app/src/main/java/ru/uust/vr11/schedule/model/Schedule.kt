package ru.uust.vr11.schedule.model

import java.time.LocalDate
import java.time.LocalTime

/**
 * Одна пара.
 *
 * @param number номер пары, например "2"
 * @param type тип занятия ("Пр", "Лаб", "Лек") — из ownText(), без скрытого id
 * @param cabinet аудитория, может быть пустой (например, физкультура)
 * @param time исходная строка времени, например "10:10 - 11:40"
 * @param subject название предмета
 * @param teacher преподаватель, может быть пустым (день самостоятельной работы)
 */
data class Lesson(
    val number: String,
    val type: String,
    val cabinet: String,
    val time: String,
    val subject: String,
    val teacher: String,
    val start: LocalTime,
    val end: LocalTime,
) {
    val startLabel: String get() = formatTime(start)
    val endLabel: String get() = formatTime(end)

    private fun formatTime(value: LocalTime): String =
        "%02d:%02d".format(value.hour, value.minute)
}

/** Расписание одного дня. */
data class DaySchedule(
    val date: LocalDate,
    val weekdayTitle: String,
    val lessons: List<Lesson>,
)

/**
 * Всё, что лежит в кэше: время последней загрузки, группа и её дни
 * (текущая и, при необходимости, следующая неделя).
 */
data class ScheduleData(
    val updatedAt: Long,
    val days: List<DaySchedule>,
    val groupId: Int = 0,
    val groupName: String = "",
) {
    fun dayFor(date: LocalDate): DaySchedule? = days.firstOrNull { it.date == date }
}
