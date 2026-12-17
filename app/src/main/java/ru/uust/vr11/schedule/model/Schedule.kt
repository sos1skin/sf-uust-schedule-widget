package ru.uust.vr11.schedule.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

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
    /** Группы преподавательской пары. Для студенческого расписания не заполняются. */
    val groups: List<String> = emptyList(),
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
 * Всё, что лежит в кэше: время последней загрузки, группа и её недели.
 *
 * Недели хранятся по смещению от текущей: `0` — эта неделя, `1` — следующая,
 * `-1` — прошлая. Плоский список дней не подходил: он не говорил, какая
 * неделя уже скачана, и листание упиралось в «дальше пусто» вместо загрузки.
 *
 * @param weeks смещение недели → её дни; ключи появляются по мере листания
 */
data class ScheduleData(
    val updatedAt: Long,
    val weeks: Map<Int, List<DaySchedule>>,
    val groupId: Int = 0,
    val groupName: String = "",
    val campus: Campus = Campus.STERLITAMAK,
    val groupKey: String = groupId.toString(),
    val referenceMonday: LocalDate? = null,
) {
    /**
     * Одна неделя как набор дней — удобно для тестов и для мест, где неделя
     * ровно одна. Все дни попадают в неделю `0`.
     */
    constructor(
        updatedAt: Long,
        days: List<DaySchedule>,
        groupId: Int = 0,
        groupName: String = "",
        campus: Campus = Campus.STERLITAMAK,
        groupKey: String = groupId.toString(),
    ) : this(
        updatedAt = updatedAt,
        weeks = if (days.isEmpty()) emptyMap() else mapOf(0 to days),
        groupId = groupId,
        groupName = groupName,
        campus = campus,
        groupKey = groupKey,
    )

    /** Все загруженные дни, по возрастанию даты. */
    val days: List<DaySchedule> by lazy {
        weeks.values.flatten().distinctBy { it.date }.sortedBy { it.date }
    }

    fun dayFor(date: LocalDate): DaySchedule? = days.firstOrNull { it.date == date }

    /** Кэш может жить дольше календарной недели. Пустые недели тоже сдвигаются. */
    internal fun relativeTo(reference: LocalDate): ScheduleData {
        val old = referenceMonday ?: return this
        if (old == reference) return this
        val shift = WeekOffset.of(old, reference)
        return copy(weeks = weeks.mapKeys { (offset, _) -> offset + shift }, referenceMonday = reference)
    }

    /** Загружена ли неделя [offset]. */
    fun hasWeek(offset: Int): Boolean = weeks.containsKey(offset)

    /**
     * Оставляет не больше [max] недель, ближайших к [focus].
     *
     * Листание бесконечное, а кэш — это один JSON в `SharedPreferences`,
     * который целиком лежит в памяти и переписывается при каждом свайпе. Без
     * ограничения он рос бы вместе с любопытством пользователя. Неделя [focus]
     * только что загружена и всегда остаётся: именно её сейчас видно.
     */
    fun trimmed(max: Int, focus: Int): ScheduleData =
        if (weeks.size <= max) {
            this
        } else {
            copy(
                weeks = weeks.entries
                    .sortedBy { kotlin.math.abs(it.key - focus) }
                    .take(max)
                    .associate { it.key to it.value },
            )
        }
}

/**
 * Смещение недели от текущей.
 *
 * Считается по понедельникам, а не по «номеру недели в году»: пользователю
 * важно, что следующая неделя — ровно одна, а не что она сменила номер.
 */
object WeekOffset {

    /** Понедельник текущей недели. */
    fun current(today: LocalDate = LocalDate.now()): LocalDate =
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Смещение недели, в которую попадает [date], относительно [reference]. */
    fun of(date: LocalDate, reference: LocalDate): Int {
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (ChronoUnit.WEEKS.between(reference, monday)).toInt()
    }

    /** Понедельник недели со смещением [offset] от [reference]. */
    fun mondayOf(offset: Int, reference: LocalDate): LocalDate =
        reference.plusWeeks(offset.toLong())
}
