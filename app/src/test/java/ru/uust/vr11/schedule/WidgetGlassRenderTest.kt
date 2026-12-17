package ru.uust.vr11.schedule

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasTextEqualTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.model.glass.GlassMaterial
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings
import ru.uust.vr11.schedule.widget.RefreshAction
import ru.uust.vr11.schedule.widget.ScheduleWidgetContent
import ru.uust.vr11.schedule.widget.WidgetAppearance
import ru.uust.vr11.schedule.widget.WidgetUiState
import ru.uust.vr11.schedule.widget.resolveWidgetAppearance
import java.time.LocalTime
import kotlin.time.Duration.Companion.seconds

/**
 * Виджет в оформлении Liquid Glass.
 *
 * Проверяется главное: тема доезжает до виджета, стеклянные параметры не ломают
 * вёрстку на всех трёх форматах, а тексты остаются прежними — расписание
 * читается так же, как и в Material 3.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WidgetGlassRenderTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /**
     * Запас по времени для тестов рендера.
     *
     * Стандартные 2 секунды рассчитаны на настоящий рендер Glance. Здесь же под
     * Robolectric дополнительно строится Bitmap стеклянного фона во всех
     * размерах виджета, и на загруженной машине это иногда не укладывается —
     * тест падал по таймауту, хотя вёрстка была верной.
     */
    private val RENDER_TIMEOUT = 30.seconds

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
        type = "Лек",
        cabinet = "412-ФМИТ",
        time = "12:00 - 13:30",
        subject = "Физика",
        teacher = "Петров П. П.",
        start = LocalTime.of(12, 0),
        end = LocalTime.of(13, 30),
    )

    private fun state(
        settings: WidgetSettings = WidgetSettings(),
        highlightIndex: Int? = 0,
    ) = WidgetUiState(
        groupName = "VR11",
        shortDayLabel = "Пн",
        dayLabel = "Пн, 30 ноя",
        statusLabel = "Сегодня",
        lessons = listOf(lesson, secondLesson),
        highlightIndex = highlightIndex,
        pastIndexes = emptySet(),
        hasData = true,
        settings = settings,
        isToday = true,
        ongoing = false,
        relativeDayLabel = "Сегодня",
    )

    @Test
    fun `glass widget follows the app theme`() {
        val glassTheme = ThemeSettings.Default.copy(mode = AppThemeMode.LIQUID_GLASS)

        val appearance = resolveWidgetAppearance(glassTheme)

        assertTrue(appearance.isGlass)
        assertNotNull(appearance.glass)
        assertEquals(GlassPresets.Crystal, appearance.glass)
    }

    @Test
    fun `material 3 app theme keeps the widget in material 3`() {
        val appearance = resolveWidgetAppearance(ThemeSettings.Default.copy(mode = AppThemeMode.MATERIAL3))

        assertFalse(appearance.isGlass)
        assertNull(appearance.glass)
    }

    @Test
    fun `widget uses the exact glass parameters from the app theme`() {
        val custom = GlassPresets.Prism.copy(transparency = 27, borderWidth = 3)
        val appearance = resolveWidgetAppearance(
            ThemeSettings.Default.copy(mode = AppThemeMode.LIQUID_GLASS, glass = custom),
        )

        assertEquals(27, appearance.glass?.transparency)
        assertEquals(3, appearance.glass?.borderWidth)
    }

    @Test
    fun `wide glass widget keeps the same texts as material 3`() =
        runGlanceAppWidgetUnitTest(timeout = RENDER_TIMEOUT) {
            setAppWidgetSize(DpSize(300.dp, 140.dp))
            provideComposable {
                ScheduleWidgetContent(
                    state = state(),
                    refreshAction = actionRunCallback<RefreshAction>(),
                    chooseGroupAction = actionStartActivity<MainActivity>(),
                    context = context,
                    glass = GlassPresets.Crystal,
                )
            }

            onNode(hasTextEqualTo(WidgetUiState.HEADER_NEXT)).assertExists()
            onNode(hasTextEqualTo("VR11")).assertExists()
            onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
            onNode(hasTextEqualTo("10:10 – 11:40")).assertExists()
            onNode(hasTextEqualTo("12:00")).assertExists()
            onNode(hasTextEqualTo("Физика")).assertExists()
        }

    @Test
    fun `square glass widget renders subject and time`() = runGlanceAppWidgetUnitTest(timeout = RENDER_TIMEOUT) {
        setAppWidgetSize(DpSize(180.dp, 180.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
                glass = GlassPresets.Frosted,
            )
        }

        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
        onNode(hasTextEqualTo("10:10 – 11:40")).assertExists()
    }

    @Test
    fun `tiny glass widget stays readable`() = runGlanceAppWidgetUnitTest(timeout = RENDER_TIMEOUT) {
        setAppWidgetSize(DpSize(80.dp, 80.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
                glass = GlassPresets.Lite,
            )
        }

        onNode(hasTextEqualTo("10:10")).assertExists()
        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
    }

    @Test
    fun `glass widget works when the group is not selected`() = runGlanceAppWidgetUnitTest(timeout = RENDER_TIMEOUT) {
        setAppWidgetSize(DpSize(180.dp, 180.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = WidgetUiState.noGroup(WidgetSettings()),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
                glass = GlassPresets.Prism,
            )
        }

        onNode(hasTextEqualTo("Группа не выбрана")).assertExists()
        onNode(hasTextEqualTo("Выбрать группу")).assertExists()
    }

    @Test
    fun `glass widget renders with blur and lighting disabled`() = runGlanceAppWidgetUnitTest(timeout = RENDER_TIMEOUT) {
        setAppWidgetSize(DpSize(300.dp, 140.dp))
        provideComposable {
            ScheduleWidgetContent(
                state = state(),
                refreshAction = actionRunCallback<RefreshAction>(),
                chooseGroupAction = actionStartActivity<MainActivity>(),
                context = context,
                glass = GlassSettings(
                    material = GlassMaterial.CRYSTAL,
                    blurEnabled = false,
                    lightingEnabled = false,
                    refractionEnabled = false,
                    borderWidth = 0,
                    animations = false,
                ),
            )
        }

        onNode(hasTextEqualTo("VR11")).assertExists()
        onNode(hasTextEqualTo("10:10 – 11:40")).assertExists()
    }

    @Test
    fun `glass widget renders on a dark custom theme`() = runGlanceAppWidgetUnitTest(timeout = RENDER_TIMEOUT) {
        setAppWidgetSize(DpSize(260.dp, 110.dp))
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
                glass = GlassPresets.Prism,
            )
        }

        onNode(hasTextEqualTo("VR11")).assertExists()
        onNode(hasTextEqualTo("Математика для разработчиков игр")).assertExists()
    }

    @Test
    fun `appearance value reports glass presence`() {
        assertTrue(WidgetAppearance(glass = GlassPresets.Crystal).isGlass)
        assertFalse(WidgetAppearance(glass = null).isGlass)
    }
}