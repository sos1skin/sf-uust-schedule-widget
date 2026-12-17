package ru.uust.vr11.schedule.teacher

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescriptionEqualTo
import androidx.glance.testing.unit.hasTextEqualTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.uust.vr11.schedule.MainActivity
import ru.uust.vr11.schedule.data.ActiveWidgetSchedule
import ru.uust.vr11.schedule.data.ScheduleMode
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.widget.RefreshAction
import ru.uust.vr11.schedule.widget.ScheduleWidgetContent
import ru.uust.vr11.schedule.widget.teacher.buildTeacherWidgetState
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TeacherWidgetRenderTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val monday = LocalDate.of(2026, 12, 14)
    private val settings = WidgetSettings(showTeacher = false)
    private val selected = "Петрова Ю. В."
    private val first = Lesson(
        number = "1", type = "Лек", cabinet = "201-К2", time = "09:00 - 10:30",
        subject = "Геометрия", teacher = selected,
        start = LocalTime.of(9, 0), end = LocalTime.of(10, 30), groups = listOf("ПИ-11", "ПИ-12"),
    )
    private val second = first.copy(
        number = "2", cabinet = "305-ФМИТ", time = "10:40 - 12:10",
        subject = "Анализ", start = LocalTime.of(10, 40), end = LocalTime.of(12, 10),
        groups = listOf("ПИ-21"),
    )
    private val snapshot = ActiveWidgetSchedule(
        mode = ScheduleMode.TEACHER,
        name = selected,
        data = ScheduleData(0, listOf(DaySchedule(monday, "Понедельник", listOf(first, second)))),
    )

    @Test
    fun `wide teacher widget renders the current and next classes with their groups and locations`() =
        runGlanceAppWidgetUnitTest {
            setAppWidgetSize(DpSize(300.dp, 140.dp))
            provideComposable {
                ScheduleWidgetContent(
                    state = buildTeacherWidgetState(snapshot, settings, monday.atTime(9, 10)),
                    refreshAction = actionRunCallback<RefreshAction>(),
                    chooseGroupAction = actionStartActivity<MainActivity>(),
                    context = context,
                )
            }

            onAllNodes(hasTextEqualTo(selected)).assertCountEquals(1)
            onNode(hasTextEqualTo("Геометрия")).assertExists()
            onNode(hasTextEqualTo("ПИ-11, ПИ-12")).assertExists()
            onNode(hasTextEqualTo("Лек • 201-К2")).assertExists()
            onNode(hasTextEqualTo("09:00 – 10:30")).assertExists()
            onNode(hasTextEqualTo("Анализ")).assertExists()
            onNode(hasTextEqualTo("10:40–12:10")).assertExists()
            onNode(hasTextEqualTo("ПИ-21 • 305-ФМИТ")).assertExists()
            onNode(hasContentDescriptionEqualTo("Обновить расписание")).assertExists()
        }

    @Test
    fun `square teacher widget keeps one pair with its own room and group`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(110.dp, 110.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = buildTeacherWidgetState(snapshot, settings, monday.atTime(9, 10)),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }
        onNode(hasTextEqualTo("Геометрия")).assertExists()
        onNode(hasTextEqualTo("09:00–10:30")).assertExists()
        onNode(hasTextEqualTo("ПИ-11, ПИ-12")).assertExists()
        onNode(hasTextEqualTo("201-К2")).assertExists()
        onNode(hasTextEqualTo("Анализ")).assertDoesNotExist()
    }

    @Test
    fun `a week that ended does not show a past lesson as upcoming`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(150.dp, 150.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = buildTeacherWidgetState(snapshot, settings, monday.plusDays(6).atTime(9, 10)),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }
        onNode(hasTextEqualTo("Геометрия")).assertDoesNotExist()
        onNode(hasTextEqualTo("Пар нет")).assertExists()
    }

    @Test
    fun `teacher mode does not prompt for a student group`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(150.dp, 150.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = buildTeacherWidgetState(ActiveWidgetSchedule(ScheduleMode.TEACHER), settings),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }
        onNode(hasTextEqualTo("Выбрать преподавателя")).assertExists()
        onNode(hasTextEqualTo("Выбрать группу")).assertDoesNotExist()
    }
}
