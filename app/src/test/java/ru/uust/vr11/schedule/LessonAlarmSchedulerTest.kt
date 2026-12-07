package ru.uust.vr11.schedule

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.widget.LessonAlarmScheduler
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Проверка, что будильник ставится ровно на границу пары и корректно снимается.
 *
 * Здесь важен реальный `AlarmManager` (через Robolectric): если перепутать
 * единицы времени или тип будильника, виджет будет переключаться не по звонку,
 * а когда получится.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LessonAlarmSchedulerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private val monday = LocalDate.of(2026, 11, 30)

    private val data = ScheduleData(
        updatedAt = 0L,
        days = listOf(
            DaySchedule(
                date = monday,
                weekdayTitle = "Понедельник",
                lessons = listOf(
                    Lesson(
                        number = "2",
                        type = "Пр",
                        cabinet = "305-ФМИТ",
                        time = "10:10 - 11:40",
                        subject = "Математика",
                        teacher = "Иванов И. И.",
                        start = LocalTime.of(10, 10),
                        end = LocalTime.of(11, 40),
                    ),
                ),
            ),
        ),
    )

    private fun triggerAt(moment: LocalDateTime): Long =
        moment.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `schedules exact alarm at the end of the ongoing lesson`() {
        LessonAlarmScheduler.scheduleNext(
            context,
            data,
            now = LocalDateTime.of(monday, LocalTime.of(10, 30)),
        )

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(
            triggerAt(LocalDateTime.of(monday, LocalTime.of(11, 40))),
            alarms.first().triggerAtTime,
        )
        assertEquals(AlarmManager.RTC_WAKEUP, alarms.first().type)
    }

    @Test
    fun `does not crash when exact alarms are forbidden`() {
        // Android 14 не выдаёт SCHEDULE_EXACT_ALARM по умолчанию: вызов
        // setExactAndAllowWhileIdle бросил бы SecurityException, поэтому
        // планировщик обязан откатиться на неточный вариант.
        ShadowAlarmManager.setCanScheduleExactAlarms(false)

        LessonAlarmScheduler.scheduleNext(
            context,
            data,
            now = LocalDateTime.of(monday, LocalTime.of(10, 30)),
        )

        assertEquals(1, shadowOf(alarmManager).scheduledAlarms.size)
    }

    @Test
    fun `null schedule cancels the pending alarm`() {
        LessonAlarmScheduler.scheduleNext(
            context,
            data,
            now = LocalDateTime.of(monday, LocalTime.of(10, 30)),
        )
        assertEquals(1, shadowOf(alarmManager).scheduledAlarms.size)

        // Расписание пропало (сменили группу) — будильник больше не нужен.
        LessonAlarmScheduler.scheduleNext(context, data = null)

        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
    }

    @Test
    fun `explicit cancel removes the pending alarm`() {
        LessonAlarmScheduler.scheduleNext(
            context,
            data,
            now = LocalDateTime.of(monday, LocalTime.of(10, 30)),
        )

        LessonAlarmScheduler.cancel(context)

        assertTrue(shadowOf(alarmManager).scheduledAlarms.isEmpty())
    }

    @Test
    fun `repeated scheduling replaces the previous alarm instead of stacking`() {
        // Виджет перерисовывается часто; будильники не должны копиться.
        repeat(3) {
            LessonAlarmScheduler.scheduleNext(
                context,
                data,
                now = LocalDateTime.of(monday, LocalTime.of(10, 30)),
            )
        }

        assertEquals(1, shadowOf(alarmManager).scheduledAlarms.size)
    }
}
