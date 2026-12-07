package ru.uust.vr11.schedule.domain

import ru.uust.vr11.schedule.model.ScheduleData
import java.time.LocalDateTime

/**
 * Моменты, в которые виджет обязан перерисоваться, чтобы не отставать от времени.
 *
 * Показываемая пара меняется не только в конце занятия: заголовок «СЕЙЧАС ИДЁТ»
 * появляется в начале пары, точки прогресса сдвигаются на каждом старте и финише,
 * а в полночь виджет переезжает на следующий день. Поэтому «событие» — это начало
 * и конец каждой пары плюс граница суток.
 *
 * Логика чистая и не знает про `AlarmManager`: её вызывает и планировщик будильника,
 * и тесты.
 */
object ScheduleTransitions {

    /**
     * Все моменты смены состояния по загруженным данным — без сортировки
     * и без отсечения прошедших.
     */
    fun moments(data: ScheduleData): List<LocalDateTime> = buildList {
        data.days.forEach { day ->
            // Полночь после этого дня: `selectDay` переключается на следующие сутки.
            add(day.date.plusDays(1).atStartOfDay())
            day.lessons.forEach { lesson ->
                add(day.date.atTime(lesson.start))
                add(day.date.atTime(lesson.end))
            }
        }
    }

    /**
     * Ближайший момент после [now], когда виджет должен обновиться.
     *
     * `null` — впереди нет ни одной пары: данные кончились, и перерисовывать
     * по таймеру нечего (свежие данные подтянет обычный WorkManager).
     */
    fun nextMoment(data: ScheduleData, now: LocalDateTime): LocalDateTime? =
        moments(data).filter { it.isAfter(now) }.minOrNull()
}
