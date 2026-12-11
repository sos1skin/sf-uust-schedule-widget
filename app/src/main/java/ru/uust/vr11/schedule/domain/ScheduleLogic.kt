package ru.uust.vr11.schedule.domain

import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** День, выбранный для показа в виджете. */
data class SelectedDay(
    val day: DaySchedule,
    val isToday: Boolean,
)

object ScheduleLogic {

    private val WEEKDAYS = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    private val MONTHS = listOf(
        "янв", "фев", "мар", "апр", "мая", "июн",
        "июл", "авг", "сен", "окт", "ноя", "дек",
    )

    /** Дни недели в винительном падеже — для подписи «В понедельник». */
    private val WEEKDAYS_ACCUSATIVE = listOf(
        "понедельник", "вторник", "среду", "четверг", "пятницу", "субботу", "воскресенье",
    )

    /** Годится ли сегодняшний день для показа: не воскресенье, пары есть и ещё не кончились. */
    fun isTodayUsable(data: ScheduleData, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val today = now.toLocalDate()
        val time = now.toLocalTime()
        val todayDay = data.dayFor(today) ?: return false
        return today.dayOfWeek != DayOfWeek.SUNDAY &&
            todayDay.lessons.isNotEmpty() &&
            time <= todayDay.lessons.maxOf { it.end }
    }

    /** Ближайший день после сегодня, в котором есть пары (в пределах загруженных данных). */
    fun nextStudyDay(data: ScheduleData, now: LocalDateTime = LocalDateTime.now()): DaySchedule? {
        val today = now.toLocalDate()
        return data.days.firstOrNull { it.date > today && it.lessons.isNotEmpty() }
    }

    /**
     * Соседний учебный день в направлении [step].
     *
     * Учебная неделя — понедельник–суббота, воскресенья в расписании нет. Поэтому
     * шаг в один календарный день упирался бы в воскресенье и свайп после субботы
     * просто не срабатывал. Здесь перебираются календарные дни вперёд или назад,
     * а воскресенья пропускаются: после субботы сразу идёт понедельник следующей
     * недели.
     *
     * Пустой день без пар не пропускается: если в расписании он есть, показать его
     * нужно — «Пар нет» это тоже ответ.
     *
     * Поиск идёт только по загруженным дням. Если нужного дня нет, вызывающая
     * сторона узнаёт, какую неделю догрузить, через [weekToLoadFor] — сама эта
     * функция в сеть не ходит и остаётся чистой.
     *
     * @param from день, от которого шагаем
     * @param step -1 назад, +1 вперёд
     * @return день или `null`, если в загруженных данных его нет
     */
    fun neighbourDay(data: ScheduleData, from: LocalDate, step: Int): DaySchedule? {
        if (step == 0) return null
        val direction = if (step > 0) 1L else -1L
        var probe = from

        repeat(MAX_NEIGHBOUR_STEPS) {
            probe = probe.plusDays(direction)
            if (probe.dayOfWeek == DayOfWeek.SUNDAY) return@repeat
            data.dayFor(probe)?.let { return it }
        }
        return null
    }

    /**
     * Какую неделю догрузить, чтобы шаг [step] от дня [from] стал возможен.
     *
     * Смещение считается от текущей недели, потому что именно в этих координатах
     * сервер и отдаёт расписание. Возвращается `null`, если догружать нечего:
     * нужная неделя уже есть в кэше, но дня в ней нет (например, каникулы).
     *
     * @param reference понедельник текущей недели
     */
    fun weekToLoadFor(
        data: ScheduleData,
        from: LocalDate,
        step: Int,
        reference: LocalDate,
    ): Int? {
        if (step == 0) return null
        val target = from.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .plusWeeks(if (step > 0) 1L else -1L)
        val offset = (ChronoUnit.WEEKS.between(reference, target)).toInt()
        // Уже загружена — значит дальше просто нет дней, и листать некуда.
        return offset.takeIf { !data.hasWeek(it) }
    }

    /** Сколько календарных дней перебирать в поисках соседа. */
    private const val MAX_NEIGHBOUR_STEPS = 21

    /**
     * Умный выбор дня:
     * 1. сегодня — если это не воскресенье, пары есть и последняя ещё не закончилась;
     * 2. иначе ближайший следующий день, в котором есть пары;
     * 3. иначе сегодняшний/последний известный день (пустой или выходной).
     */
    fun selectDay(data: ScheduleData, now: LocalDateTime = LocalDateTime.now()): SelectedDay? {
        if (data.days.isEmpty()) return null
        val today = now.toLocalDate()

        if (isTodayUsable(data, now)) {
            return SelectedDay(data.dayFor(today)!!, isToday = true)
        }

        nextStudyDay(data, now)?.let { return SelectedDay(it, isToday = false) }

        data.dayFor(today)?.let { return SelectedDay(it, isToday = true) }
        return data.days.firstOrNull { it.date > today }
            ?.let { SelectedDay(it, isToday = false) }
            ?: data.days.last().let { SelectedDay(it, isToday = false) }
    }

    /**
     * Индекс пары для подсветки: идущая прямо сейчас, иначе ближайшая следующая.
     * Для будущих дней подсветки нет.
     */
    fun highlightIndex(lessons: List<Lesson>, now: LocalDateTime, isToday: Boolean): Int? {
        if (!isToday) return null
        val time = now.toLocalTime()
        lessons.forEachIndexed { index, lesson ->
            if (!time.isBefore(lesson.start) && !time.isAfter(lesson.end)) return index
        }
        return lessons.indexOfFirst { time.isBefore(it.start) }.takeIf { it >= 0 }
    }

    /** Пара уже прошла — её можно приглушить. */
    fun isPast(lesson: Lesson, now: LocalDateTime, isToday: Boolean): Boolean =
        isToday && now.toLocalTime().isAfter(lesson.end)

    /** Идёт ли прямо сейчас какая-нибудь пара (для заголовка «СЕЙЧАС ИДЁТ»). */
    fun isOngoing(lessons: List<Lesson>, now: LocalDateTime, isToday: Boolean): Boolean {
        if (!isToday) return false
        val time = now.toLocalTime()
        return lessons.any { !time.isBefore(it.start) && !time.isAfter(it.end) }
    }

    /** 30.11.2026 → "Пн, 30 ноя". */
    fun formatDayLabel(date: LocalDate): String =
        "${WEEKDAYS[date.dayOfWeek.value - 1]}, ${date.dayOfMonth} ${MONTHS[date.monthValue - 1]}"

    /** 30.11.2026 → "Пн" — для компактной шапки виджета 2×2. */
    fun formatShortWeekday(date: LocalDate): String = WEEKDAYS[date.dayOfWeek.value - 1]

    /** «Сегодня» / «Завтра» / «В понедельник» — подпись дня под временем пары. */
    fun formatRelativeDay(date: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, date)
        return when (days) {
            0L -> "Сегодня"
            1L -> "Завтра"
            -1L -> "Вчера"
            else -> "В ${WEEKDAYS_ACCUSATIVE[date.dayOfWeek.value - 1]}"
        }
    }

    /** Время последнего обновления кэша в формате ЧЧ:мм. */
    fun formatUpdatedAt(updatedAt: Long): String {
        if (updatedAt <= 0L) return ""
        val time = Instant.ofEpochMilli(updatedAt).atZone(ZoneId.systemDefault()).toLocalTime()
        return "%02d:%02d".format(time.hour, time.minute)
    }
}
