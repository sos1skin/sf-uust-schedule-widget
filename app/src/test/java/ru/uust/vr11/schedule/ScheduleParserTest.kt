package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.uust.vr11.schedule.data.ScheduleParser
import java.time.LocalDate
import java.time.LocalTime

class ScheduleParserTest {

    private val html = """
        <html><body>
        <div class="day">
            <h2>Понедельник 30/11/2026</h2>
            <ul>
                <li class="lesson">
                    <div class="number">1.</div>
                    <div class="time">08:30 - 10:00</div>
                </li>
                <li class="lesson add_background">
                    <div class="number">2.</div>
                    <div class="type">Пр<div style="display: none;">263389</div></div>
                    <div class="cab"><ul><li>305-ФМИТ</li></ul></div>
                    <div class="time">10:10 - 11:40</div>
                    <div class="name">Математика для разработчиков игр</div>
                    <div class="prep"><a href="#">Иванов И. И.</a></div>
                </li>
                <li class="lesson add_background">
                    <div class="number">3.</div>
                    <div class="type">Лаб<div style="display: none;">263390</div></div>
                    <div class="cab"><ul><li></li></ul></div>
                    <div class="time">11:50 - 13:20</div>
                    <div class="name">Физическая культура</div>
                    <div class="prep"></div>
                </li>
            </ul>
        </div>
        <div class="day">
            <h2>Вторник 01/12/2026</h2>
            <ul>
                <li class="lesson">
                    <div class="number">1.</div>
                    <div class="time">08:30 - 10:00</div>
                </li>
            </ul>
        </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `parses days and skips empty lessons`() {
        val days = ScheduleParser.parse(html)

        assertEquals(2, days.size)
        assertEquals(LocalDate.of(2026, 11, 30), days[0].date)
        assertEquals("Понедельник", days[0].weekdayTitle)
        assertEquals(2, days[0].lessons.size)
        assertEquals(0, days[1].lessons.size)
    }

    @Test
    fun `type uses ownText without hidden id`() {
        val lessons = ScheduleParser.parse(html)[0].lessons

        assertEquals("Пр", lessons[0].type)
        assertEquals("Лаб", lessons[1].type)
    }

    @Test
    fun `parses all lesson fields`() {
        val lesson = ScheduleParser.parse(html)[0].lessons[0]

        assertEquals("2", lesson.number)
        assertEquals("305-ФМИТ", lesson.cabinet)
        assertEquals("10:10 - 11:40", lesson.time)
        assertEquals("Математика для разработчиков игр", lesson.subject)
        assertEquals("Иванов И. И.", lesson.teacher)
        assertEquals(LocalTime.of(10, 10), lesson.start)
        assertEquals(LocalTime.of(11, 40), lesson.end)
    }

    @Test
    fun `allows empty cabinet and teacher`() {
        val lesson = ScheduleParser.parse(html)[0].lessons[1]

        assertEquals("", lesson.cabinet)
        assertEquals("", lesson.teacher)
    }

    @Test
    fun `parses date and time range`() {
        assertEquals(LocalDate.of(2026, 11, 30), ScheduleParser.parseDate("Понедельник 30/11/2026"))
        assertNull(ScheduleParser.parseDate("Понедельник"))

        val range = ScheduleParser.parseTimeRange("10:10 - 11:40")
        assertEquals(LocalTime.of(10, 10), range?.first)
        assertEquals(LocalTime.of(11, 40), range?.second)
        assertNull(ScheduleParser.parseTimeRange(""))
    }
}
