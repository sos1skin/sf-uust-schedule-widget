package ru.uust.vr11.schedule.widget

import ru.uust.vr11.schedule.domain.ScheduleLogic
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import java.time.LocalDateTime

/**
 * Собирает [WidgetUiState] из закэшированного расписания.
 *
 * Функция чистая (кроме [now]) и не тянет Compose, поэтому её использует и сам
 * виджет при отрисовке, и живое превью в приложении — оба показывают одну и ту
 * же пару и один и тот же список «дальше».
 */
fun buildWidgetState(
    groupName: String,
    data: ScheduleData?,
    settings: WidgetSettings,
    now: LocalDateTime = LocalDateTime.now(),
): WidgetUiState {
    if (data == null) return WidgetUiState.empty(groupName, settings)

    val selected = ScheduleLogic.selectDay(data, now)
        ?: return WidgetUiState.empty(groupName, settings)

    val lessons = selected.day.lessons
    val highlight = ScheduleLogic.highlightIndex(lessons, now, selected.isToday)
    val past = lessons.indices
        .filter { ScheduleLogic.isPast(lessons[it], now, selected.isToday) }
        .toSet()

    // Пара идёт прямо сейчас — заголовок «СЕЙЧАС ИДЁТ».
    val ongoing = ScheduleLogic.isOngoing(lessons, now, selected.isToday)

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
        lessons = lessons,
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
