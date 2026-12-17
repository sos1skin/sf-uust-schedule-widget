package ru.uust.vr11.schedule.data.neftekamsk

import org.jsoup.Jsoup
import ru.uust.vr11.schedule.data.ScheduleParser
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Group
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.WeekOffset
import java.time.LocalDate

internal object NeftekamskScheduleParser {
    const val INDEX = "https://nf.uust.ru/timetable/fulltime/"
    private val period = Regex("""(\d{2}\.\d{2}\.\d{2}(?:\d{2})?)\s*[-–—]\s*(\d{2}\.\d{2}\.\d{2}(?:\d{2})?)""")
    private val groupCall = Regex("""color2\(\s*['"]([^'"]+)['"]\s*\)\s*;?""")
    private val time = Regex("""\d{1,2}[.:]\d{2}\s*[-–—]\s*\d{1,2}[.:]\d{2}""")
    private val kind = Regex("""(?iu),\s*(лек\.|пр\.|лаб\.|экзамен\b|зач[её]т\.?|консультация\b)""")
    private val room = Regex("""(?iu)(?:УК\s*№\s*\d+[,\s]+)?(?:ауд(?:итория)?\.?\s+\S+.*|ЭИОС.*|онлайн\b.*)""")

    fun publications(html: String): Map<LocalDate, List<String>> {
        val entries = Jsoup.parse(html, INDEX).select("a[href]").mapNotNull { anchor ->
            val url = anchor.absUrl("href")
            if (!url.startsWith(INDEX + "files/") || !url.endsWith(".html", ignoreCase = true)) {
                return@mapNotNull null
            }
            val found = period.find(anchor.text()) ?: return@mapNotNull null
            val start = date(found.groupValues[1]) ?: return@mapNotNull null
            val end = date(found.groupValues[2]) ?: return@mapNotNull null
            check(end >= start && end <= WeekOffset.current(start).plusDays(6)) { "Непонятный диапазон расписания" }
            WeekOffset.current(start) to url
        }
        return entries.groupBy({ it.first }, { it.second }).mapValues { it.value.distinct() }
    }

    fun groups(html: String): List<Group> = Jsoup.parse(html).select("td[onclick]").mapNotNull { cell ->
        val key = groupCall.matchEntire(cell.attr("onclick").trim())?.groupValues?.get(1)
            ?: return@mapNotNull null
        val name = cell.text().trim()
        if (name.isEmpty() || cell.id() != key) return@mapNotNull null
        Group(id = (key.hashCode() and Int.MAX_VALUE).coerceAtLeast(1), name = name, sourceKey = key)
    }.distinctBy { it.sourceKey }

    fun groupsWithoutExactTimes(html: String): Set<String> = Jsoup.parse(html)
        .select("td[para][data][day][id]")
        .filter { cell ->
            val subject = cell.text().trim()
            hasLesson(subject) && exactTime(cell.attr("para")) == null
        }.map { it.id() }.toSet()

    private fun hasLesson(text: String) = text.isNotBlank() && text !in listOf("-", "—", "–")

    private fun exactTime(raw: String) = time.find(raw)?.value?.replace('.', ':')
        ?.let(ScheduleParser::parseTimeRange)?.takeIf { (start, end) -> start < end }

    fun week(html: String, key: String, monday: LocalDate): List<DaySchedule>? {
        if (groups(html).none { it.sourceKey == key }) return null
        val cells = Jsoup.parse(html).select("td[para][data][day]")
        check(cells.isNotEmpty()) { "Не найдены строки опубликованного расписания" }
        val days = linkedMapOf<LocalDate, String>()
        val lessons = linkedMapOf<LocalDate, MutableList<Lesson>>()
        for (cell in cells) {
            val date = date(cell.attr("data")) ?: continue
            if (date < monday || date >= monday.plusWeeks(1)) continue
            days.putIfAbsent(date, cell.attr("day"))
            if (key != cell.id() && key !in cell.classNames()) continue
            val details = cell.text().trim()
            if (!hasLesson(details)) continue
            val slot = cell.attr("para")
            val range = exactTime(slot) ?: error("В опубликованном занятии не найдено время")
            val type = kind.find(details)
            val teacher = cell.select("span[class]").filter { span ->
                span.classNames().any { it.startsWith("prepod") }
            }.map { it.text() }.filter(String::isNotBlank).distinct().joinToString(", ")
            val cabinet = room.find(details)?.value.orEmpty()
            val fallback = if (cabinet.isBlank()) details else details.substringBefore(cabinet).trim()
            val title = type?.let { details.substring(0, it.range.first).trim() } ?: fallback
            val sub = cell.attr("subgr").toIntOrNull()?.takeIf { it > 0 }
            lessons.getOrPut(date) { mutableListOf() } += Lesson(
                number = slot.substringBefore(' ').trim(),
                type = type?.groupValues?.get(1).orEmpty().trimEnd('.'),
                cabinet = cabinet,
                time = range.first.toString() + " – " + range.second.toString(),
                subject = if (sub == null) title else "$title · $sub подгр.",
                teacher = teacher,
                start = range.first,
                end = range.second,
            )
        }
        check(days.isNotEmpty()) { "Даты таблицы не совпадают с опубликованной неделей" }
        if (lessons.isEmpty()) return emptyList()
        return days.toSortedMap().map { (day, title) ->
            DaySchedule(day, title, lessons[day].orEmpty().distinct().sortedBy { it.start })
        }
    }

    private fun date(raw: String): LocalDate? {
        val parts = raw.trim().split('.').map { it.toIntOrNull() ?: return null }
        if (parts.size != 3) return null
        return runCatching { LocalDate.of(if (parts[2] < 100) 2000 + parts[2] else parts[2], parts[1], parts[0]) }
            .getOrNull()
    }
}
