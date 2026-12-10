package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import ru.uust.vr11.schedule.MainActivity
import ru.uust.vr11.schedule.data.ScheduleRepository
import ru.uust.vr11.schedule.data.SettingsStore

/**
 * Сам виджет. Группа берётся из DataStore, расписание — из локального кэша,
 * поэтому первый кадр рисуется мгновенно и без интернета.
 */
class ScheduleWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            // Самые маленькие ячейки: OxygenOS / ColorOS считают ячейку как ~56–60 dp,
            // поэтому 2 столбца там могут дать всего 110–120 dp по ширине.
            DpSize(56.dp, 56.dp),
            DpSize(80.dp, 80.dp),
            // 2×2 — одна колонка
            DpSize(90.dp, 90.dp),
            DpSize(110.dp, 110.dp),
            DpSize(140.dp, 140.dp),
            DpSize(180.dp, 110.dp),
            // Широкий формат: с этих размеров включается двухколоночная вёрстка
            DpSize(220.dp, 90.dp),
            DpSize(260.dp, 110.dp),
            DpSize(300.dp, 140.dp),
            // Широкая ячейка на экранах OnePlus / OxygenOS (4 столбца)
            DpSize(360.dp, 160.dp),
            // 4×3 и крупнее
            DpSize(250.dp, 180.dp),
            DpSize(250.dp, 260.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = ScheduleRepository(context)
        val store = SettingsStore(context)
        val settings = store.widgetSettingsOnce()
        // Оформление читается из того же DataStore, что и тема приложения:
        // виджет и приложение не могут разойтись.
        val appearance = resolveWidgetAppearance(store.themeSettingsOnce())
        val group = repository.selectedGroup()

        val state: WidgetUiState
        if (group == null) {
            // Группа не выбрана — показываем кнопку перехода на главный экран.
            state = WidgetUiState.noGroup(settings)
            // Обновлять по расписанию нечего — снимаем возможный будильник.
            LessonAlarmScheduler.scheduleNext(context, null)
        } else {
            val cached = repository.loadCached()?.takeIf { it.groupId == group.id }

            // Кэша нет или он устарел — просим фоновую загрузку, не блокируя отрисовку.
            if (cached == null || repository.isStale(cached)) {
                ScheduleUpdateWorker.enqueueOnce(context)
            }
            state = buildWidgetState(group.name, cached, settings)

            // Точное локальное обновление: каждая отрисовка заново ставит будильник
            // на ближайшую границу пары, поэтому виджет переключается сразу после
            // звонка, а не ждёт WorkManager. Сети в этот момент не нужно.
            LessonAlarmScheduler.scheduleNext(context, cached)
        }

        provideContent {
            ScheduleWidgetContent(
                state = state,
                refreshAction = refreshAction(),
                chooseGroupAction = chooseGroupAction(),
                context = context,
                glass = appearance.glass,
                // Нажатие в любом месте открывает приложение: виджет — ярлык на
                // расписание, а не только кнопка выбора группы.
                openAppAction = chooseGroupAction(),
            )
        }
    }

    @Composable
    private fun refreshAction(): Action = actionRunCallback<RefreshAction>()

    @Composable
    private fun chooseGroupAction(): Action = actionStartActivity<MainActivity>()
}
