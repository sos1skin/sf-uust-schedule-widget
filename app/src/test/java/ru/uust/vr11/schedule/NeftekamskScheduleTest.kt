package ru.uust.vr11.schedule

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.uust.vr11.schedule.data.neftekamsk.NeftekamskScheduleApi
import ru.uust.vr11.schedule.data.neftekamsk.NeftekamskScheduleParser
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime

class NeftekamskScheduleTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val next = monday.plusWeeks(1)

    @Test
    fun catalogAndWeeklyCellsRecognizeGroupsAndRealTimes() = runBlocking {
        val api = NeftekamskScheduleApi({ url ->
            when {
                url == NeftekamskScheduleParser.INDEX -> INDEX
                url.endsWith("/sample-a.html") -> TABLE
                url.endsWith("/sample-b.html") -> TABLE.replace("14.12.26", "21.12.26")
                else -> error("Unexpected URL")
            }
        }, { monday })
        val faculty = api.faculties().single()
        assertEquals(listOf("АЛ-101", "АЛ-102"), api.groups(faculty.id).map { it.name })
        val result = checkNotNull(api.week("АЛ-101_", monday))
        val lesson = result.single().lessons.single()
        assertEquals("Алгоритмы · 2 подгр.", lesson.subject)
        assertEquals("УК №2, ауд. 101", lesson.cabinet)
        assertEquals("Примеров А. Б.", lesson.teacher)
        assertEquals(LocalTime.of(8, 0), lesson.start)
        assertEquals(LocalTime.of(9, 35), lesson.end)
        assertEquals(next, api.week("АЛ-101_", next)?.single()?.date)
        assertEquals(emptyList<Any>(), api.week("АЛ-102_", monday))
        assertNull(api.week("НЕИЗВЕСТНО_", monday))
        assertNull(api.week("АЛ-101_", next.plusWeeks(1)))
    }

    @Test
    fun catalogOmitsGroupsWithUnconfirmedTimes() = runBlocking {
        val incomplete = TABLE.replace("1 пара 08.00-09.35", "1 пара")
        val api = NeftekamskScheduleApi({ url ->
            if (url == NeftekamskScheduleParser.INDEX) INDEX else incomplete
        }, { monday })
        assertEquals(listOf("АЛ-102"), api.groups(api.faculties().single().id).map { it.name })
    }

    @Test(expected = IOException::class)
    fun httpFailureDoesNotBecomeAnEmptyWeek() {
        runBlocking {
            val api = NeftekamskScheduleApi({ url ->
                if (url == NeftekamskScheduleParser.INDEX) INDEX else throw IOException("HTTP 503")
            }, { monday })
            api.week("АЛ-101_", monday)
        }
    }

    @Test(expected = IllegalStateException::class)
    fun changedTableStructureFailsRatherThanErasingExistingCache() {
        runBlocking {
            val api = NeftekamskScheduleApi({ url ->
                if (url == NeftekamskScheduleParser.INDEX) INDEX else "<h1>Временно недоступно</h1>"
            }, { monday })
            api.week("АЛ-101_", monday)
        }
    }

    private companion object {
        val INDEX = """
            <a href="files/sample-a.html">(16) 14.12.26-19.12.26 Синтетический раздел</a>
            <a href="files/sample-b.html">(17) 22.12.26-26.12.26 Синтетический раздел</a>
            <a href="https://example.net/timetable/fulltime/files/sample-a.html">14.12.26-19.12.26</a>
        """.trimIndent()
        val TABLE = """
            <table>
                <tr>
                    <td colspan="2" id="АЛ-101_" onclick="color2('АЛ-101_');">АЛ-101</td>
                    <td colspan="2" id="АЛ-102_" onclick="color2('АЛ-102_');">АЛ-102</td>
                </tr>
                <tr>
                    <td rowspan="3" subgr="2" para="1 пара 08.00-09.35" data="14.12.26"
                        day="Понедельник" id="АЛ-101_" class="АЛ-101_ prepod900nf">
                        Алгоритмы, пр. доц. <span class="prepod900nf">Примеров А. Б.</span> УК №2, ауд. 101
                    </td>
                    <td rowspan="3" para="1 пара" data="14.12.26" day="Понедельник"></td>
                </tr>
            </table>
        """.trimIndent()
    }
}
