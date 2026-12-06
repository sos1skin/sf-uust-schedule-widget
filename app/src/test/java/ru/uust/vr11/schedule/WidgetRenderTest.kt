package ru.uust.vr11.schedule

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
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.widget.RefreshAction
import ru.uust.vr11.schedule.widget.ScheduleWidgetContent
import ru.uust.vr11.schedule.widget.WidgetUiState
import java.time.LocalTime

/**
 * Проверка вёрстки виджета без устройства: Glance-узлы собираются в тесте
 * и проверяется наличие нужных текстов и кнопок в обоих режимах.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WidgetRenderTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val lesson = Lesson(
        number = "2",
        type = "Пр",
        cabinet = "305-ФМИТ",
        time = "10:10 - 11:40",
        subject = "Математика для разработчиков игр",
        teacher = "Иванов И. И.",
        start = LocalTime.of(10, 10),
        end = LocalTime.of(11, 40),
    )

    private val secondLesson = Lesson(
        number = "3",
        type = "Лаб",
        cabinet = "412-ФМИТ",
        time = "12:00 - 13:30",
        subject = "Физика",
        teacher = "Петров П. П.",
        start = LocalTime.of(12, 0),
        end = LocalTime.of(13, 30),
    )

    private fun state(
        lessons: List<Lesson> = listOf(lesson, secondLesson),
        highlightIndex: Int? = 0,
        settings: WidgetSettings = WidgetSettings(),
    ) = WidgetUiState(
        groupName = "VR11",
        shortDayLabel = "Пн",
        dayLabel = "Пн, 30 ноя",
        statusLabel = "Сегодня · 09:30",
        lessons = lessons,
        highlightIndex = highlightIndex,
        pastIndexes = emptySet(),
        hasData = true,
        settings = settings,
    )

    @Test
    fun `wide widget renders header, all lessons and refresh button`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(250.dp, 260.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("VR11")).assertExists()
        onNode(hasTextEqualTo("Пн, 30 ноя")).assertExists()
        onNode(hasTextEqualTo("10:10")).assertExists()
        onNode(hasTextEqualTo("11:40")).assertExists()
        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
        onNode(hasTextEqualTo("Иванов И. И.")).assertExists()
        onNode(hasTextEqualTo("Пр")).assertExists()
        onNode(hasTextEqualTo("305-ФМИТ")).assertExists()
        // В расширенном режиме видна и вторая пара.
        onNode(hasTextEqualTo("Физика")).assertExists()
        onNode(hasContentDescriptionEqualTo("Обновить расписание")).assertExists()
    }

    @Test
    fun `compact 2x2 widget shows single nearest lesson`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(110.dp, 110.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        // Шапка: группа и короткий день в одной строке.
        onNode(hasTextEqualTo("VR11 • Пн")).assertExists()
        onNode(hasTextEqualTo("10:10–11:40")).assertExists()
        onNode(hasTextEqualTo("305-ФМИТ")).assertExists()
        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
        onNode(hasContentDescriptionEqualTo("Обновить расписание")).assertExists()

        // Компактно: вторая пара не показана.
        onNode(hasTextEqualTo("Физика")).assertDoesNotExist()
    }

    @Test
    fun `tiny cell 56dp shows only time and subject`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(56.dp, 56.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        // Самое необходимое: время начала и предмет.
        onNode(hasTextEqualTo("10:10")).assertExists()
        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
        // Декоративные элементы на такой ячейке не помещаются.
        onNode(hasTextEqualTo("VR11 • Пн")).assertDoesNotExist()
        onNode(hasTextEqualTo("305-ФМИТ")).assertDoesNotExist()
    }

    @Test
    fun `tiny cell 80dp stays in tiny mode`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(80.dp, 80.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("10:10")).assertExists()
        onNode(hasTextEqualTo("VR11 • Пн")).assertDoesNotExist()
    }

    @Test
    fun `compact widget without teacher setting hides teacher`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(140.dp, 140.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(settings = WidgetSettings(showTeacher = false)),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("Иванов И. И.")).assertDoesNotExist()
    }

    @Test
    fun `compact widget with teacher setting shows teacher`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(140.dp, 140.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(settings = WidgetSettings(showTeacher = true)),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("Иванов И. И.")).assertExists()
    }

    @Test
    fun `lesson numbers setting adds number prefix`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(110.dp, 110.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(settings = WidgetSettings(showLessonNumbers = true)),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("2. 10:10–11:40")).assertExists()
    }

    @Test
    fun `custom theme and transparency render without system colors`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(250.dp, 260.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(
                    settings = WidgetSettings(
                        theme = WidgetTheme.DARK,
                        backgroundOpacity = 60,
                        cornerRadius = 28,
                    ),
                ),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("VR11")).assertExists()
        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
    }

    @Test
    fun `compact widget picks highlighted lesson over first one`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(180.dp, 110.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(highlightIndex = 1),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("12:00–13:30")).assertExists()
        onNode(hasTextEqualTo("Физика")).assertExists()
        onNode(hasTextEqualTo("10:10–11:40")).assertDoesNotExist()
    }

    @Test
    fun `renders choose group prompt when no group selected`() = runGlanceAppWidgetUnitTest {
        provideComposable {
            ScheduleWidgetContent(
                state = WidgetUiState.noGroup(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("Группа не выбрана")).assertExists()
        onNode(hasTextEqualTo("Выбрать группу")).assertExists()
    }

    @Test
    fun `renders empty state for selected group`() = runGlanceAppWidgetUnitTest {
        provideComposable {
            ScheduleWidgetContent(
                state = WidgetUiState.empty("VR11"),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("VR11")).assertExists()
        onNode(hasTextEqualTo("Нет данных. Нажмите ↻")).assertExists()
    }
}
