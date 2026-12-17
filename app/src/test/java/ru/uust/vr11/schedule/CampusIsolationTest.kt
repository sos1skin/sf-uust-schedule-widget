package ru.uust.vr11.schedule

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.uust.vr11.schedule.data.ActiveScheduleSource
import ru.uust.vr11.schedule.data.ScheduleCache
import ru.uust.vr11.schedule.data.ScheduleMode
import ru.uust.vr11.schedule.data.ScheduleRepository
import ru.uust.vr11.schedule.data.ScheduleSelection
import ru.uust.vr11.schedule.data.SelectedGroup
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.data.neftekamsk.NeftekamskScheduleApi
import ru.uust.vr11.schedule.data.neftekamsk.NeftekamskScheduleParser
import ru.uust.vr11.schedule.model.Campus
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WeekOffset
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.teacher.TeacherRef
import ru.uust.vr11.schedule.widget.LessonAlarmScheduler
import ru.uust.vr11.schedule.widget.buildWidgetState
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CampusIsolationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val sf = SelectedGroup(17, "СФ-17", 1, "Факультет")
    private val nf = sf.copy(name = "НФ-17", campus = Campus.NEFTEKAMSK)
    private val monday = WeekOffset.current()

    @After
    fun resetPreferences() = runBlocking {
        // Robolectric может переиспользовать процесс и DataStore между классами.
        val store = SettingsStore(context)
        store.setCampus(Campus.NEFTEKAMSK)
        store.clearGroup()
        store.setCampus(Campus.STERLITAMAK)
        store.setScheduleMode(ScheduleMode.GROUP)
        store.clearGroup()
    }

    @Test
    fun `identical group keys never mix campus data or bell moments`() = runBlocking {
        val store = SettingsStore(context)
        store.setCampus(Campus.STERLITAMAK)
        store.setScheduleMode(ScheduleMode.GROUP)
        store.saveGroup(sf)
        store.saveGroup(nf)
        val sfCache = ScheduleCache(context, sf.campus)
        val nfCache = ScheduleCache(context, nf.campus)
        val sfData = fixture(sf, "Пара СФ", 9)
        val nfData = fixture(nf, "Пара НФ", 11)
        sfCache.save(sfData)
        nfCache.save(nfData)
        assertNull(sfCache.loadFor(nf))
        assertNull(nfCache.loadFor(sf))

        val source = ActiveScheduleSource(context)
        val now = monday.atTime(8, 0)
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        suspend fun assertActive(group: SelectedGroup, data: ScheduleData, hour: Int) {
            val snapshot = source.loadCached()
            assertEquals(group.campus, snapshot.campus)
            assertEquals(group.name, snapshot.name)
            assertEquals(data, snapshot.data)
            LessonAlarmScheduler.scheduleNext(context, snapshot.data, now)
            assertEquals(
                monday.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                alarms.scheduledAlarms.single().triggerAtTime,
            )
        }
        assertActive(sf, sfData, 9)
        store.setCampus(Campus.NEFTEKAMSK)
        assertActive(nf, nfData, 11)
        store.setCampus(Campus.STERLITAMAK)
        assertActive(sf, sfData, 9)
    }

    @Test
    fun `switch restores teacher mode and rejected external source does not mutate it`() = runBlocking {
        val store = SettingsStore(context)
        store.setCampus(Campus.STERLITAMAK)
        store.saveGroup(sf)
        val teacher = TeacherRef("teacher-17", "Пример А. Б.")
        store.saveTeacher(teacher)
        store.setScheduleMode(ScheduleMode.TEACHER)
        assertEquals(ScheduleSelection.Teacher(teacher), store.activeScheduleSelection.first())

        store.setCampus(Campus.NEFTEKAMSK)
        store.saveGroup(nf)
        store.setScheduleMode(ScheduleMode.TEACHER, expectedCampus = Campus.STERLITAMAK)
        store.saveTeacher(teacher.copy(key = "ignored"), expectedCampus = Campus.STERLITAMAK)
        assertEquals(ScheduleSelection.Group(nf), store.activeScheduleSelection.first())
        assertEquals("https://schedule.uust.ru/", Campus.UFA.scheduleUrl)
        assertFalse(Campus.UFA.supportsNativeSchedule)
        assertTrue(runCatching { store.setCampus(Campus.UFA) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals(ScheduleSelection.Group(nf), store.activeScheduleSelection.first())

        store.setCampus(Campus.STERLITAMAK)
        assertEquals(ScheduleSelection.Teacher(teacher), store.activeScheduleSelection.first())
        assertEquals(sf, store.selectedGroup.first())
    }

    @Test
    fun `legacy SF payload is still readable and absent from NF`() {
        val legacy = """{"updatedAt":1, "groupId":17, "groupName":"СФ-17", "weeks":{"0":[]}}"""
        context.getSharedPreferences("schedule_cache", Context.MODE_PRIVATE)
            .edit().putString("payload", legacy).apply()
        val restored = ScheduleCache(context).loadFor(sf)
        assertEquals(sf.campus, restored?.campus)
        assertEquals(sf.sourceKey, restored?.groupKey)
        assertEquals(emptyList<DaySchedule>(), restored?.weeks?.get(0))
        assertNull(ScheduleCache(context, nf.campus).loadFor(nf))
    }

    @Test
    fun `calendar rollover preserves cached empty week under its new offset`() {
        val cache = ScheduleCache(context, nf.campus)
        cache.save(
            fixture(nf, "Прошлая неделя", 11).copy(
                weeks = mapOf(0 to emptyList(), 1 to emptyList()),
                referenceMonday = monday.minusWeeks(1),
            ),
        )
        val cached = requireNotNull(cache.loadFor(nf))
        assertTrue(cached.hasWeek(-1))
        assertTrue(cached.hasWeek(0))
        assertFalse(cached.hasWeek(1))
    }

    @Test
    fun `NF widget never introduces a past class as upcoming or treats unpublished as empty`() {
        val past = fixture(nf, "Прошлая пара", 11).let { cached ->
            cached.copy(weeks = mapOf(-1 to cached.days.map { it.copy(date = monday.minusWeeks(1)) }))
        }
        val now = monday.atTime(8, 0)
        val settings = WidgetSettings()
        val unpublished = buildWidgetState(nf.name, past, settings, now)
        assertFalse(unpublished.hasData)
        assertTrue(unpublished.lessons.isEmpty())
        val emptyWeek = buildWidgetState(nf.name, past.copy(weeks = past.weeks + (0 to emptyList())), settings, now)
        assertTrue(emptyWeek.hasData)
        assertTrue(emptyWeek.lessons.isEmpty())
        assertTrue(emptyWeek.isToday)
    }

    @Test
    fun `withdrawn NF week is not refreshed as if its old lessons were published`() = runBlocking {
        val settings = SettingsStore(context)
        settings.setCampus(nf.campus)
        settings.saveGroup(nf)
        val cache = ScheduleCache(context, nf.campus)
        val withdrawn = fixture(nf, "Снятая с сайта пара", 11)
        cache.save(withdrawn)

        val formatter = DateTimeFormatter.ofPattern("dd.MM.uu")
        val next = monday.plusWeeks(1)
        val start = next.format(formatter)
        val end = next.plusDays(5).format(formatter)
        val api = NeftekamskScheduleApi({ url ->
            if (url == NeftekamskScheduleParser.INDEX) {
                """<a href="files/one.html">$start-$end</a>"""
            } else {
                """<table><tr><td id="17" onclick="color2('17');">НФ-17</td></tr>
                    <tr><td id="17" para="1 пара 08.00-09.35" data="$start" day="Понедельник">
                    Новая пара, лек. ауд. 101</td></tr></table>"""
            }
        }, { monday })
        val repo = ScheduleRepository(context, nf.campus) { api }
        val result = repo.refresh(nf)
        assertTrue(result.fromNetwork)
        assertTrue(result.unpublished)
        val data = requireNotNull(result.data)
        assertFalse(data.hasWeek(0))
        assertEquals("Новая пара", data.weeks.getValue(1).single().lessons.single().subject)
        assertEquals(data, cache.loadFor(nf))

        cache.save(withdrawn)
        val offline = NeftekamskScheduleApi({ throw java.io.IOException("HTTP 503") }, { monday })
        val failure = ScheduleRepository(context, nf.campus) { offline }.refresh(nf)
        assertFalse(failure.fromNetwork)
        assertFalse(failure.unpublished)
        assertEquals(withdrawn, failure.data)
        assertEquals(withdrawn, cache.loadFor(nf))
    }

    private fun fixture(group: SelectedGroup, subject: String, hour: Int): ScheduleData {
        val lesson = Lesson(
            "1", "Лек", "101", "${hour}:00 – ${hour + 1}:00",
            subject, "", LocalTime.of(hour, 0), LocalTime.of(hour + 1, 0),
        )
        return ScheduleData(
            updatedAt = System.currentTimeMillis(),
            weeks = mapOf(0 to listOf(DaySchedule(monday, "Понедельник", listOf(lesson)))),
            groupId = group.id, groupName = group.name, campus = group.campus, groupKey = group.sourceKey,
            referenceMonday = monday,
        )
    }
}
