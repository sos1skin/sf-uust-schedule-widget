package ru.uust.vr11.schedule.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import java.time.LocalDate
import java.time.LocalTime

/**
 * Парсер HTML-ответа getShedule.php.
 *
 * Сервер отдаёт набор блоков `<div class="day">`. Внутри — `<h2>` с датой
 * и `<ul>`, где заполненные пары помечены классом `add_background`,
 * а пустые окна — просто `li.lesson` (их пропускаем).
 */
object ScheduleParser {

    private val DATE_REGEX = Regex("""(\d{1,2})/(\d{1,2})/(\d{4})""")
    private val TIME_REGEX = Regex("""(\d{1,2}):(\d{2})\s*[-–—]\s*(\d{1,2}):(\d{2})""")

    fun parse(html: String): List<DaySchedule> =
        Jsoup.parse(html)
            .select("div.day")
            .mapNotNull { parseDay(it) }
            .sortedBy { it.date }

    private fun parseDay(dayElement: Element): DaySchedule? {
        val header = dayElement.selectFirst("h2")?.text()?.trim().orEmpty()
        val date = parseDate(header) ?: return null
        val weekdayTitle = header.replace(DATE_REGEX, "").trim()

        val lessons = dayElement
            .select("ul > li.lesson.add_background")
            .mapNotNull { parseLesson(it) }

        return DaySchedule(date = date, weekdayTitle = weekdayTitle, lessons = lessons)
    }

    private fun parseLesson(li: Element): Lesson? {
        val number = li.selectFirst(".number")?.text()?.trim().orEmpty().trimEnd('.', ' ')
        // ownText(), а не text(): внутри .type лежит скрытый <div style="display: none;">263389</div>
        val type = li.selectFirst(".type")?.ownText()?.trim().orEmpty()
        val cabinet = li.selectFirst(".cab li")?.text()?.trim().orEmpty()
        val time = li.selectFirst(".time")?.text()?.trim().orEmpty()
        val subject = li.selectFirst(".name")?.text()?.trim().orEmpty()
        val teacher = li.selectFirst(".prep a")?.text()?.trim().orEmpty()

        if (subject.isBlank() && time.isBlank()) return null
        val (start, end) = parseTimeRange(time) ?: return null

        return Lesson(
            number = number,
            type = type,
            cabinet = cabinet,
            time = time,
            subject = subject,
            teacher = teacher,
            start = start,
            end = end,
        )
    }

    /** "Понедельник 30/11/2026" → LocalDate(2026, 11, 30). */
    fun parseDate(header: String): LocalDate? {
        val match = DATE_REGEX.find(header) ?: return null
        val (day, month, year) = match.destructured
        return runCatching {
            LocalDate.of(year.toInt(), month.toInt(), day.toInt())
        }.getOrNull()
    }

    /** "10:10 - 11:40" → 10:10 .. 11:40. */
    fun parseTimeRange(raw: String): Pair<LocalTime, LocalTime>? {
        val match = TIME_REGEX.find(raw) ?: return null
        val (startHour, startMinute, endHour, endMinute) = match.destructured
        val start = runCatching { LocalTime.of(startHour.toInt(), startMinute.toInt()) }.getOrNull()
            ?: return null
        val end = runCatching { LocalTime.of(endHour.toInt(), endMinute.toInt()) }.getOrNull()
            ?: return null
        return start to end
    }
}
