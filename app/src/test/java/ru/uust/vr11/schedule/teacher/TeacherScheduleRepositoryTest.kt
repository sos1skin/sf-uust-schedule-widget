package ru.uust.vr11.schedule.teacher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ru.uust.vr11.schedule.data.teacher.TeacherScheduleCache
import ru.uust.vr11.schedule.data.teacher.TeacherScheduleParser
import ru.uust.vr11.schedule.data.teacher.TeacherScheduleRepository
import ru.uust.vr11.schedule.data.teacher.TeacherSource
import ru.uust.vr11.schedule.model.teacher.TeacherRef
import java.io.IOException
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class TeacherScheduleRepositoryTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private val teacher = TeacherRef("55", "Фёдорова А.Б.")

    @Test
    fun catalogParsesNumericLetterAndPreservesSameNameIds() {
        val letters = TeacherScheduleParser.letters(
            """<div id="letter" onclick="showPreps(5)">Д</div><div id="letter" onclick="showPreps(6)">Е</div>""",
        )
        assertEquals(listOf("5", "6"), letters)
        val entries = TeacherScheduleParser.teachers(catalogRow(55) + catalogRow(56) + catalogRow(55))
        assertEquals(listOf("55", "56"), entries.map { it.key })
        assertTrue(entries.all { it.matches("федорова а. б") })
        assertFalse(entries.first().matches("Иванов"))
    }

    @Test
    fun parsesPublicTeacherRowsWithoutLosingJointGroupsOrRooms() = runBlocking {
        val source = FixtureSource(day(lesson("ГР-11") + lesson("ГР-12")))
        val repo = repository(source)
        val result = repo.loadWeek(teacher, monday)
        val data = checkNotNull(result.week)
        val lesson = data.daysFor(teacher).first().lessons.single()
        assertFalse(result.refreshFailed)
        assertEquals("Лек", lesson.type)
        assertEquals("Анализ", lesson.subject)
        assertEquals("09:00", lesson.startLabel)
        assertEquals("10:30", lesson.endLabel)
        assertEquals("201-К2, 305-К1", lesson.cabinet)
        assertEquals(listOf("ГР-11", "ГР-12"), lesson.groups)
        assertTrue(data.daysFor(teacher.copy(key = "56")).isEmpty())
    }

    @Test
    fun validEmptyWeekAndMalformedResponseAreDifferent() = runBlocking {
        val source = FixtureSource(day("<li class='lesson'></li>"))
        val repo = repository(source)
        val empty = repo.loadWeek(teacher, monday)
        assertTrue(checkNotNull(empty.week).daysFor(teacher).all { it.lessons.isEmpty() })
        assertFalse(empty.refreshFailed)
        val other = repo.loadWeek(teacher.copy(key = "88"), monday.plusWeeks(1))
        assertTrue(other.refreshFailed)
        assertNull(other.week)
    }

    @Test
    fun readsPersistedWeekWithoutNetworkAndKeepsItOnFailedRefresh() = runBlocking {
        val source = FixtureSource(day(lesson("ГР-11")))
        val context = ApplicationProvider.getApplicationContext<Context>()
        var now = 10_000L
        val repo = TeacherScheduleRepository(TeacherScheduleCache(context), source, { monday }, { now })
        assertNotNull(repo.loadWeek(teacher, monday).week)
        assertNotNull(repo.loadWeek(teacher, monday, force = true).week)
        assertEquals(1, source.weekCalls)
        now += 4 * 60 * 60_000L
        source.html = "<html>error</html>"
        val offline = TeacherScheduleRepository(TeacherScheduleCache(context), source, { monday }, { now })
        assertTrue(offline.loadCachedSchedule(teacher).isStale)
        assertEquals(1, source.weekCalls)
        val failed = offline.loadWeek(teacher, monday, force = true)
        assertTrue(failed.refreshFailed)
        assertEquals("Анализ", checkNotNull(failed.week).daysFor(teacher).first().lessons.single().subject)
        assertTrue(offline.loadWeek(teacher, monday, force = true).refreshFailed)
        assertEquals(2, source.weekCalls)
    }

    @Test
    fun malformedRowFlagsPartialWeekWithoutDroppingOtherLessons() = runBlocking {
        val source = FixtureSource(day(lesson("ГР-11") + "<li class='lesson add_background'></li>"))
        val selection = teacher.copy(key = "315")
        val repo = repository(source)
        val result = repo.loadWeek(selection, monday)
        assertTrue(result.refreshFailed)
        val week = checkNotNull(result.week)
        assertTrue(week.partial)
        assertEquals(1, week.daysFor(selection).first().lessons.size)
        assertTrue(repo.loadCachedSchedule(selection).partial)
        assertTrue(repo.loadWeek(selection, monday).refreshFailed)
        assertEquals(1, source.weekCalls)
    }

    @Test
    fun catalogAndWeeksAreIndependentAndCatalogFallsBackOffline() = runBlocking {
        val source = FixtureSource("")
        val context = ApplicationProvider.getApplicationContext<Context>()
        var now = 1L
        val repo = TeacherScheduleRepository(TeacherScheduleCache(context), source, { monday }, { now })
        assertEquals(listOf(teacher), repo.loadTeachers())
        assertEquals(0, source.weekCalls)
        now += 100_000L
        source.offline = true
        assertEquals(listOf(teacher), repo.loadTeachers(force = true))
        assertNull(repo.loadCachedWeek(teacher, monday))
    }

    private fun repository(source: FixtureSource) = TeacherScheduleRepository(
        TeacherScheduleCache(ApplicationProvider.getApplicationContext<Context>()),
        source, { monday },
    )

    private class FixtureSource(var html: String) : TeacherSource {
        var offline = false
        var weekCalls = 0
        override suspend fun letters(): String {
            if (offline) throw IOException("offline")
            return """<div id="letter" onclick="showPreps(20)">Ф</div>"""
        }
        override suspend fun teachers(letter: String): String = catalogRow(55)
        override suspend fun week(id: String, offset: Int): String {
            weekCalls += 1
            return html
        }
    }

    private companion object {
        fun catalogRow(id: Int) = """<div class="prep_name" onclick="getShedule(1, 1, $id, 0)">Фёдорова А.Б.</div>"""
        fun day(rows: String) = """<div class="day"><h2>Понедельник 14/12/2026</h2><ul>$rows</ul></div>"""
        fun lesson(group: String) = """
            <li class="lesson add_background">
                <div class="number">1.</div>
                <div class="type"><div style="display:none">123</div>Лек</div>
                <div class="cab"><ul><li>305-К1</li><li>201-К2</li></ul></div>
                <div class="time">09:00 - 10:30</div><div class="name">Анализ</div>
                <div class="prep"><ul><li><a onclick="getShedule(1, 2, 52, 0)">$group</a></li></ul></div>
            </li>
        """.trimIndent()
    }
}
