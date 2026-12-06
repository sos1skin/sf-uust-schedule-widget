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
import ru.uust.vr11.schedule.domain.ScheduleLogic
import ru.uust.vr11.schedule.domain.SelectedDay
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import java.time.LocalDateTime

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
        val settings = SettingsStore(context).widgetSettingsOnce()
        val group = repository.selectedGroup()

        val state: WidgetUiState
        if (group == null) {
            // Группа не выбрана — показываем кнопку перехода на главный экран.
            state = WidgetUiState.noGroup(settings)
        } else {
            val cached = repository.loadCached()?.takeIf { it.groupId == group.id }

            // Кэша нет или он устарел — просим фоновую загрузку, не блокируя отрисовку.
            if (cached == null || repository.isStale(cached)) {
                ScheduleUpdateWorker.enqueueOnce(context)
            }
            state = buildState(group.name, cached, settings)
        }

        provideContent {
            ScheduleWidgetContent(
                state = state,
                refreshAction = refreshAction(),
                chooseGroupAction = chooseGroupAction(),
                context = context,
            )
        }
    }

    @Composable
    private fun refreshAction(): Action = actionRunCallback<RefreshAction>()

    @Composable
    private fun chooseGroupAction(): Action = actionStartActivity<MainActivity>()

    private fun buildState(
        groupName: String,
        data: ScheduleData?,
        settings: WidgetSettings,
    ): WidgetUiState {
        if (data == null) return WidgetUiState.empty(groupName, settings)

        val now = LocalDateTime.now()
        val selected = ScheduleLogic.selectDay(data, now)
            ?: return WidgetUiState.empty(groupName, settings)

        val highlight = ScheduleLogic.highlightIndex(selected.day.lessons, now, selected.isToday)
        val past = selected.day.lessons.indices
            .filter { ScheduleLogic.isPast(selected.day.lessons[it], now, selected.isToday) }
            .toSet()

        // Пара идёт прямо сейчас — заголовок «СЕЙЧАС ИДЁТ».
        val ongoing = ScheduleLogic.isOngoing(selected.day.lessons, now, selected.isToday)

        val updatedLabel = ScheduleLogic.formatUpdatedAt(data.updatedAt)
        val statusLabel = buildString {
            append(if (selected.isToday) "Сегодня" else "Далее")
            if (updatedLabel.isNotBlank()) append(" · $updatedLabel")
        }

        return WidgetUiState(
            groupName = groupName,
            shortDayLabel = ScheduleLogic.formatShortWeekday(selected.day.date),
            dayLabel = ScheduleLogic.formatDayLabel(selected.day.date),
            statusLabel = statusLabel,
            lessons = selected.day.lessons,
            highlightIndex = highlight,
            pastIndexes = past,
            hasData = true,
            settings = settings,
            isToday = selected.isToday,
            ongoing = ongoing,
            relativeDayLabel = ScheduleLogic.formatRelativeDay(
                selected.day.date,
                now.toLocalDate(),
            ),
        )
    }
}
