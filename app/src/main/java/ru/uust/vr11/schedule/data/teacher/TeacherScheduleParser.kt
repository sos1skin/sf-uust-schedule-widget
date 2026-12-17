package ru.uust.vr11.schedule.data.teacher

import org.jsoup.Jsoup
import ru.uust.vr11.schedule.data.ScheduleParser
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.teacher.TeacherRef
import java.time.LocalDate

internal data class TeacherEntry(val date: LocalDate, val lesson: Lesson)
internal data class ParsedTeacherWeek(val lessons: List<TeacherEntry>, val partial: Boolean)

internal object TeacherScheduleParser {
    private val letterCall = Regex("""showPreps\(\s*(\d+)\s*\)""")
    private val teacherCall = Regex("""getShedule\(\s*\d+\s*,\s*1\s*,\s*(\d+)\s*,\s*-?\d+\s*\)""")

    fun letters(html: String): List<String> = Jsoup.parse(html).select("[id=letter][onclick]")
        .mapNotNull { letterCall.matchEntire(it.attr("onclick").trim())?.groupValues?.get(1) }.distinct()

    fun teachers(html: String): List<TeacherRef> = Jsoup.parse(html).select(".prep_name[onclick]")
        .mapNotNull { node ->
            val id = teacherCall.matchEntire(node.attr("onclick").trim())?.groupValues?.get(1)
                ?: return@mapNotNull null
            node.text().takeIf { it.isNotBlank() }?.let { TeacherRef(id, it) }
        }.distinctBy { it.key }

    // Корректная разметка без заполненных строк означает неделю без занятий.
    fun parse(html: String, monday: LocalDate, teacher: TeacherRef): ParsedTeacherWeek? {
        val days = Jsoup.parse(html).select("div.day")
        if (days.isEmpty()) return null
        var partial = false
        val seenDates = mutableSetOf<LocalDate>()
        val entries = buildList {
            for (day in days) {
                val date = ScheduleParser.parseDate(day.selectFirst("h2")?.text().orEmpty()) ?: return null
                if (date < monday || date >= monday.plusWeeks(1) || !seenDates.add(date)) return null
                if (day.selectFirst("ul") == null) return null
                for (row in day.select("ul > li.lesson.add_background")) {
                    val groups = row.select(".prep a").map { it.text() }
                        .filter { it.isNotBlank() && it != "-" }.distinct().sorted()
                    val time = row.selectFirst(".time")?.text().orEmpty()
                    val range = ScheduleParser.parseTimeRange(time)
                    val subject = row.selectFirst(".name")?.text().orEmpty()
                    if (range == null || subject.isBlank()) {
                        partial = true
                        continue
                    }
                    val rooms = row.select(".cab li").map { it.text() }.filter { it.isNotBlank() }
                        .distinct().sorted().joinToString(", ")
                    add(TeacherEntry(date, Lesson(
                        number = row.selectFirst(".number")?.text().orEmpty().trimEnd('.', ' '),
                        type = row.selectFirst(".type")?.ownText().orEmpty(),
                        cabinet = rooms, time = time, subject = subject, teacher = teacher.name,
                        start = range.first, end = range.second, groups = groups,
                    )))
                }
            }
        }
        if (partial && entries.isEmpty()) return null
        return ParsedTeacherWeek(entries, partial)
    }
}

class TeacherWeek internal constructor(
    val monday: LocalDate,
    val updatedAt: Long,
    val partial: Boolean,
    internal val teacherKey: String,
    internal val entries: List<TeacherEntry>,
) {

    fun daysFor(teacher: TeacherRef): List<DaySchedule> {
        if (teacher.key != teacherKey) return emptyList()
        val byDate = entries.groupBy { it.date }
        return (0L..5L).map { monday.plusDays(it) }.plus(
            byDate.keys.filter { it == monday.plusDays(6) },
        ).map { date ->
            val lessons = byDate[date].orEmpty().map { it.lesson }
                .groupBy { listOf(it.start, it.end, it.subject, it.type, it.cabinet) }
                .values.map { joint ->
                    joint.first().copy(groups = joint.flatMap { it.groups }.distinct().sorted())
                }.sortedWith(compareBy({ it.start }, { it.end }, { it.subject }))
            DaySchedule(date, ru.uust.vr11.schedule.domain.ScheduleLogic.formatShortWeekday(date), lessons)
        }
    }
}
