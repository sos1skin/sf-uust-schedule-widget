package ru.uust.vr11.schedule.widget.teacher

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ru.uust.vr11.schedule.data.ActiveWidgetSchedule
import ru.uust.vr11.schedule.domain.ScheduleLogic
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.widget.WidgetPalette
import ru.uust.vr11.schedule.widget.WidgetUiState
import ru.uust.vr11.schedule.widget.buildWidgetState
import java.time.LocalDateTime

/** Те же сутки, подсветка и переходы времени, но данные только выбранного преподавателя. */
internal fun buildTeacherWidgetState(
    snapshot: ActiveWidgetSchedule,
    settings: WidgetSettings,
    now: LocalDateTime = LocalDateTime.now(),
): WidgetUiState {
    val today = now.toLocalDate()
    val data = snapshot.data?.let { cached ->
        val remaining = cached.weeks.mapValues { (_, days) -> days.filter { !it.date.isBefore(today) } }
        // В воскресенье сервер может не прислать блок дня. Не выдаём прошлую
        // субботу за следующую пару, пока будущая неделя ещё не загружена.
        val weeks = if (remaining.values.all { it.isEmpty() }) {
            mapOf(0 to listOf(DaySchedule(today, ScheduleLogic.formatShortWeekday(today), emptyList())))
        } else remaining
        cached.copy(weeks = weeks)
    }
    return buildWidgetState(snapshot.name, data, settings, now).copy(
        groupSelected = snapshot.hasSelection,
        teacherMode = true,
        partial = snapshot.partial,
    )
}

internal fun teacherWidgetTitle(state: WidgetUiState): String = when {
    state.partial -> "Неполно · ${state.groupName}"
    !state.isToday && state.shortDayLabel.isNotBlank() -> "${state.shortDayLabel} · ${state.groupName}"
    else -> state.groupName
}

internal fun teacherWidgetEmptyLabel(state: WidgetUiState, tiny: Boolean = false): String = when {
    !state.groupSelected && tiny -> "Выбрать"
    !state.groupSelected -> "Выбрать преподавателя"
    state.partial -> "Данные неполные"
    else -> "Расписание не загружено"
}

internal fun teacherWidgetNoLessonsLabel(state: WidgetUiState): String =
    if (state.partial) "Данные неполные" else "Пар нет"

internal fun teacherWidgetGroups(lesson: Lesson): String = lesson.groups.joinToString(", ")

internal fun teacherWidgetDetails(lesson: Lesson): String =
    listOf(teacherWidgetGroups(lesson), lesson.cabinet)
        .filter { it.isNotBlank() }.joinToString(" • ")

internal fun teacherWidgetTime(lesson: Lesson): String = "${lesson.startLabel}–${lesson.endLabel}"

@Composable
internal fun TeacherWidgetPlaceholder(
    state: WidgetUiState,
    palette: WidgetPalette,
    tiny: Boolean,
    refresh: @Composable () -> Unit,
) {
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
            Text(
                text = teacherWidgetEmptyLabel(state, tiny),
                style = TextStyle(ColorProvider(palette.onSurface), fontSize = (if (tiny) 9 else 11).sp),
                maxLines = 2,
            )
            if (state.groupSelected && !tiny) {
                Spacer(modifier = GlanceModifier.height(4.dp))
                refresh()
            }
        }
    }
}

/** 2×2: одна пара и метаданные. В самом маленьком размере оставляем сводку в одну колонку. */
@Composable
internal fun TeacherWidgetCompact(
    state: WidgetUiState,
    palette: WidgetPalette,
    tiny: Boolean,
    header: @Composable () -> Unit = {},
) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        if (!tiny) {
            header()
            Spacer(modifier = GlanceModifier.height(2.dp))
        }
        val lesson = state.focusLesson
        if (lesson == null) {
            Text(
                text = teacherWidgetNoLessonsLabel(state),
                style = TextStyle(ColorProvider(palette.onSurfaceVariant), fontSize = 10.sp),
                maxLines = 2,
            )
        } else {
            val time = teacherWidgetTime(lesson)
            Text(
                text = when {
                    tiny -> lesson.startLabel
                    state.settings.showLessonNumbers && lesson.number.isNotBlank() -> "${lesson.number}. $time"
                    else -> time
                },
                style = TextStyle(
                    ColorProvider(palette.primary),
                    fontSize = (if (tiny) 10 else 12).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = lesson.subject,
                style = TextStyle(
                    ColorProvider(palette.onSurface),
                    fontSize = (if (tiny) 9 else 11).sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = if (tiny) 1 else 2,
            )
            if (tiny) {
                TeacherWidgetDetailText(teacherWidgetDetails(lesson), palette)
            } else {
                TeacherWidgetDetailText(teacherWidgetGroups(lesson), palette)
                TeacherWidgetDetailText(lesson.cabinet, palette)
            }
        }
    }
}

@Composable
internal fun TeacherWidgetDetailText(text: String, palette: WidgetPalette, maxLines: Int = 1) {
    if (text.isNotBlank()) {
        Text(
            text = text,
            style = TextStyle(ColorProvider(palette.onSurfaceVariant), fontSize = 9.sp),
            maxLines = maxLines,
        )
    }
}

/** Одна строка прокручиваемого списка: время, дисциплина, группы и аудитории. */
@Composable
internal fun TeacherWidgetUpcomingLesson(lesson: Lesson, palette: WidgetPalette) {
    Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp, end = 6.dp)) {
        Text(
            text = teacherWidgetTime(lesson),
            style = TextStyle(ColorProvider(palette.primary), fontSize = 11.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Text(
            text = lesson.subject,
            style = TextStyle(ColorProvider(palette.onSurface), fontSize = 11.sp, fontWeight = FontWeight.Medium),
            maxLines = 2,
        )
        TeacherWidgetDetailText(teacherWidgetDetails(lesson), palette, maxLines = 2)
    }
}
