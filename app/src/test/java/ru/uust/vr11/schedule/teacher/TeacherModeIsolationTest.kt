package ru.uust.vr11.schedule.teacher

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import ru.uust.vr11.schedule.data.SelectedGroup
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.data.teacher.TeacherScheduleCache
import ru.uust.vr11.schedule.data.teacher.TeacherScheduleRepository
import ru.uust.vr11.schedule.data.teacher.TeacherSource
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WeekOffset
import ru.uust.vr11.schedule.model.teacher.TeacherRef
import ru.uust.vr11.schedule.widget.LessonAlarmScheduler
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TeacherModeIsolationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `current mode controls both displayed cache and the single bell alarm`() = runBlocking {
        val group = SelectedGroup(111, "VR11", 7, "ФМИТ")
        val store = SettingsStore(context)
        store.saveGroup(group)
        val monday = WeekOffset.current()
        val groupLesson = Lesson(
            number = "1", type = "Пр", cabinet = "305-ФМИТ", time = "09:00–10:00",
            subject = "Групповая пара", teacher = "Федоров И. И.",
            start = LocalTime.of(9, 0), end = LocalTime.of(10, 0),
        )
        val groupData = ScheduleData(System.currentTimeMillis(),
            listOf(DaySchedule(monday, "Понедельник", listOf(groupLesson))), group.id, group.name)
        val groupCache = ScheduleCache(context)
        groupCache.save(groupData)

        val teacher = TeacherRef("21901", "Петрова Ю. В.")
        store.saveTeacher(teacher)
        val fixture = FakeTeacherSource(
            """<div class="day"><h2>Понедельник ${monday.format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))}</h2>
                <ul><li class="lesson add_background">
                  <div class="number">2.</div><div class="type">Лек</div>
                  <div class="cab"><ul><li>201-К2</li></ul></div>
                  <div class="time">10:10 - 11:40</div><div class="name">Лекция преподавателя</div>
                  <div class="prep"><a>ПИ-11</a></div>
                </li></ul></div>""",
        )
        val teacherRepository = TeacherScheduleRepository(TeacherScheduleCache(context), fixture)
        assertFalse(teacherRepository.loadWeek(teacher, monday).refreshFailed)
        assertEquals(1, fixture.weekCalls)

        val source = ActiveScheduleSource(context)
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        val now = monday.atTime(8, 0)
        fun assertAlarmAt(time: LocalTime) {
            assertEquals(1, alarms.scheduledAlarms.size)
            assertEquals(
                monday.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                alarms.scheduledAlarms.single().triggerAtTime,
            )
        }

        val before = source.loadCached()
        assertEquals(ScheduleMode.GROUP, before.mode)
        assertEquals(groupData, before.data)
        LessonAlarmScheduler.scheduleNext(context, before.data, now)
        assertAlarmAt(groupLesson.start)

        store.setScheduleMode(ScheduleMode.TEACHER)
        val selectedTeacher = source.loadCached()
        assertEquals("Петрова Ю. В.", selectedTeacher.name)
        assertEquals(listOf("ПИ-11"), selectedTeacher.data?.dayFor(monday)?.lessons?.single()?.groups)
        LessonAlarmScheduler.scheduleNext(context, selectedTeacher.data, now)
        assertAlarmAt(LocalTime.of(10, 10))
        assertEquals(groupData, groupCache.load())

        // Другой ID, даже при том же ФИО, не должен взять чужие пары или звонок.
        store.saveTeacher(teacher.copy(key = "21902"))
        val withoutCache = source.loadCached()
        assertTrue(withoutCache.stale)
        assertNull(withoutCache.data)
        LessonAlarmScheduler.scheduleNext(context, withoutCache.data, now)
        assertTrue(alarms.scheduledAlarms.isEmpty())

        SettingsStore(context).setScheduleMode(ScheduleMode.GROUP)
        val restored = source.loadCached()
        assertEquals(groupData, restored.data)
        LessonAlarmScheduler.scheduleNext(context, restored.data, now)
        assertAlarmAt(groupLesson.start)
        assertNotNull(teacherRepository.loadCachedWeek(teacher, monday))
        assertEquals(1, fixture.weekCalls)
    }

    private class FakeTeacherSource(private val html: String) : TeacherSource {
        var weekCalls = 0
        override suspend fun letters(): String = error("Каталог не нужен")
        override suspend fun teachers(letter: String): String = error("Каталог не нужен")
        override suspend fun week(id: String, offset: Int): String {
            weekCalls++
            return html
        }
    }
}
