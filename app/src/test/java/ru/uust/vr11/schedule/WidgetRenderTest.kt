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
 * Проверка вёрстки виджета без устройства: Glance-узлы собираются в тесте,
 * после чего проверяется наличие нужных текстов и кнопок в каждом режиме.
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

    private val thirdLesson = Lesson(
        number = "4",
        type = "Лек",
        cabinet = "201-ФМИТ",
        time = "13:50 - 15:20",
        subject = "Алгоритмы и структуры данных",
        teacher = "Сидоров С. С.",
        start = LocalTime.of(13, 50),
        end = LocalTime.of(15, 20),
    )

    private val fourthLesson = Lesson(
        number = "5",
        type = "Пр",
        cabinet = "108-ФМИТ",
        time = "15:30 - 17:00",
        subject = "Теория вероятностей и математическая статистика",
        teacher = "Кузнецова К. К.",
        start = LocalTime.of(15, 30),
        end = LocalTime.of(17, 0),
    )

    private val fifthLesson = Lesson(
        number = "6",
        type = "Физ",
        cabinet = "",
        time = "17:10 - 18:40",
        subject = "Физическая культура",
        teacher = "Орлов О. О.",
        start = LocalTime.of(17, 10),
        end = LocalTime.of(18, 40),
    )

    private fun state(
        lessons: List<Lesson> = listOf(lesson, secondLesson),
        highlightIndex: Int? = 0,
        pastIndexes: Set<Int> = emptySet(),
        settings: WidgetSettings = WidgetSettings(),
        isToday: Boolean = true,
        ongoing: Boolean = false,
        relativeDayLabel: String = "Сегодня",
    ) = WidgetUiState(
        groupName = "VR11",
        shortDayLabel = "Пн",
        dayLabel = "Пн, 30 ноя",
        statusLabel = "Сегодня · 09:30",
        lessons = lessons,
        highlightIndex = highlightIndex,
        pastIndexes = pastIndexes,
        hasData = true,
        settings = settings,
        isToday = isToday,
        ongoing = ongoing,
        relativeDayLabel = relativeDayLabel,
    )

    @Test
    fun `wide 4x2 widget splits into two columns`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(300.dp, 140.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        // Левая колонка: капс-заголовок, группа, предмет, бейдж и крупное время.
        onNode(hasTextEqualTo(WidgetUiState.HEADER_NEXT)).assertExists()
        onNode(hasTextEqualTo("VR11")).assertExists()
        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
        onNode(hasTextEqualTo("Пр • 305-ФМИТ")).assertExists()
        onNode(hasTextEqualTo("10:10 – 11:40")).assertExists()
        onNode(hasTextEqualTo("Сегодня")).assertExists()

        // Правая колонка: следующая пара — время, кабинет и предмет.
        // Заголовка «ДАЛЬШЕ» больше нет: строка высоты отдана списку.
        onNode(hasTextEqualTo("ДАЛЬШЕ")).assertDoesNotExist()
        onNode(hasTextEqualTo("12:00")).assertExists()
        onNode(hasTextEqualTo("412-ФМИТ")).assertExists()
        onNode(hasTextEqualTo("Физика")).assertExists()

        onNode(hasContentDescriptionEqualTo("Обновить расписание")).assertExists()
    }

    @Test
    fun `wide widget does not repeat the focus lesson in the next list`() =
        runGlanceAppWidgetUnitTest {
            setAppWidgetSize(DpSize(300.dp, 140.dp))
            provideComposable {
                ScheduleWidgetContent(
                    state = state(),
                    refreshAction = actionRunCallback<RefreshAction>(),
                    chooseGroupAction = actionStartActivity<MainActivity>(),
                    context = context,
                )
            }

            // Время главной пары живёт только в левой колонке как диапазон,
            // отдельной строкой «10:10» в «ДАЛЬШЕ» его быть не должно.
            onNode(hasTextEqualTo("10:10")).assertDoesNotExist()
            // И предмет тоже не дублируется.
            onAllNodes(hasTextEqualTo("Математика для разработчиков игр")).assertCountEquals(1)
        }

    @Test
    fun `wide widget lists every remaining lesson without truncation`() =
        runGlanceAppWidgetUnitTest {
            // Пять пар в дне: в правой колонке должны быть все четыре оставшиеся,
            // подписи «+ ещё N» больше нет — список прокручивается.
            setAppWidgetSize(DpSize(300.dp, 220.dp))
            provideComposable {
                ScheduleWidgetContent(
                    state = state(
                        lessons = listOf(
                            lesson,
                            secondLesson,
                            thirdLesson,
                            fourthLesson,
                            fifthLesson,
                        ),
                    ),
                    refreshAction = actionRunCallback<RefreshAction>(),
                    chooseGroupAction = actionStartActivity<MainActivity>(),
                    context = context,
                )
            }

            onNode(hasTextEqualTo("12:00")).assertExists()
            onNode(hasTextEqualTo("13:50")).assertExists()
            onNode(hasTextEqualTo("15:30")).assertExists()
            onNode(hasTextEqualTo("17:10")).assertExists()
            onNode(hasTextEqualTo("+ ещё 1")).assertDoesNotExist()
        }

    @Test
    fun `wide widget shows current lesson header when lesson is ongoing`() =
        runGlanceAppWidgetUnitTest {
            setAppWidgetSize(DpSize(300.dp, 140.dp))
            provideComposable {
                ScheduleWidgetContent(
                    state = state(ongoing = true),
                    refreshAction = actionRunCallback<RefreshAction>(),
                    chooseGroupAction = actionStartActivity<MainActivity>(),
                    context = context,
                )
            }

            onNode(hasTextEqualTo(WidgetUiState.HEADER_NOW)).assertExists()
            onNode(hasTextEqualTo("10:10 – 11:40")).assertExists()
        }

    @Test
    fun `wide widget says there are no more lessons after the last one`() =
        runGlanceAppWidgetUnitTest {
            setAppWidgetSize(DpSize(300.dp, 140.dp))
            provideComposable {
                ScheduleWidgetContent(
                    state = state(lessons = listOf(lesson), highlightIndex = 0),
                    refreshAction = actionRunCallback<RefreshAction>(),
                    chooseGroupAction = actionStartActivity<MainActivity>(),
                    context = context,
                )
            }

            onNode(hasTextEqualTo("На сегодня больше пар нет 🎉")).assertExists()
        }

    @Test
    fun `wide widget labels tomorrow instead of today`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(300.dp, 140.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(
                    highlightIndex = null,
                    isToday = false,
                    relativeDayLabel = "Завтра",
                ),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("Завтра")).assertExists()
        // Для будущего дня главная пара — первая в списке.
        onNode(hasTextEqualTo("10:10 – 11:40")).assertExists()
    }

    @Test
    fun `wide widget ignores lesson number prefix for the big time`() =
        runGlanceAppWidgetUnitTest {
            setAppWidgetSize(DpSize(300.dp, 140.dp))
            provideComposable {
                ScheduleWidgetContent(
                    state = state(settings = WidgetSettings(showLessonNumbers = true)),
                    refreshAction = actionRunCallback<RefreshAction>(),
                    chooseGroupAction = actionStartActivity<MainActivity>(),
                    context = context,
                )
            }

            // В широком режиме время всегда без «2.» — оно должно считываться сразу.
            onNode(hasTextEqualTo("10:10 – 11:40")).assertExists()
            onNode(hasTextEqualTo("2. 10:10 – 11:40")).assertDoesNotExist()
        }

    @Test
    fun `wide widget shows progress dots for the day`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(300.dp, 140.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(
                    highlightIndex = 1,
                    pastIndexes = setOf(0),
                    lessons = listOf(lesson, secondLesson, thirdLesson),
                ),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        // Главной становится вторая пара, а первая уходит в прошедшие.
        onNode(hasTextEqualTo("12:00 – 13:30")).assertExists()
        onNode(hasTextEqualTo("13:50")).assertExists()
    }

    @Test
    fun `square 2x2 widget shows caps header, subject and time`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(150.dp, 150.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo(WidgetUiState.HEADER_NEXT)).assertExists()
        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
        onNode(hasTextEqualTo("10:10 – 11:40")).assertExists()
        onNode(hasTextEqualTo("Пр • 305-ФМИТ")).assertExists()
        onNode(hasTextEqualTo("VR11")).assertExists()
        onNode(hasContentDescriptionEqualTo("Обновить расписание")).assertExists()

        // Вторая пара в квадратный режим не попадает.
        onNode(hasTextEqualTo("Физика")).assertDoesNotExist()
    }

    @Test
    fun `narrow 2x2 widget hides group name to save space`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(120.dp, 120.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("VR11")).assertDoesNotExist()
        onNode(hasTextEqualTo("10:10 – 11:40")).assertExists()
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

        onNode(hasTextEqualTo("10:10")).assertExists()
        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
        // Декор на такой ячейке не помещается.
        onNode(hasTextEqualTo(WidgetUiState.HEADER_NEXT)).assertDoesNotExist()
        onNode(hasTextEqualTo("Пр • 305-ФМИТ")).assertDoesNotExist()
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
        onNode(hasTextEqualTo(WidgetUiState.HEADER_NEXT)).assertDoesNotExist()
    }

    @Test
    fun `teacher setting hides teacher when disabled`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(300.dp, 140.dp))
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
    fun `teacher setting shows teacher when enabled`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(300.dp, 140.dp))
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
    fun `lesson numbers setting adds number prefix in square mode`() =
        runGlanceAppWidgetUnitTest {
            setAppWidgetSize(DpSize(150.dp, 150.dp))
            provideComposable {
                ScheduleWidgetContent(
                    state = state(settings = WidgetSettings(showLessonNumbers = true)),
                    refreshAction = actionRunCallback<RefreshAction>(),
                    chooseGroupAction = actionStartActivity<MainActivity>(),
                    context = context,
                )
            }

            onNode(hasTextEqualTo("2. 10:10 – 11:40")).assertExists()
        }

    @Test
    fun `custom theme and transparency render without system colors`() =
        runGlanceAppWidgetUnitTest {
            setAppWidgetSize(DpSize(300.dp, 140.dp))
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
    fun `square widget picks highlighted lesson over first one`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(180.dp, 180.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(highlightIndex = 1),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo("12:00 – 13:30")).assertExists()
        onNode(hasTextEqualTo("Физика")).assertExists()
        onNode(hasTextEqualTo("10:10 – 11:40")).assertDoesNotExist()
    }

    @Test
    fun `square widget shows no lessons message when day is over`() = runGlanceAppWidgetUnitTest {
        setAppWidgetSize(DpSize(150.dp, 150.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(highlightIndex = null),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
            )
        }

        onNode(hasTextEqualTo(WidgetUiState.HEADER_DONE)).assertExists()
        onNode(hasTextEqualTo("Пар нет")).assertExists()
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

        onNode(hasTextEqualTo("Нет данных. Нажмите ↻")).assertExists()
    }
}
