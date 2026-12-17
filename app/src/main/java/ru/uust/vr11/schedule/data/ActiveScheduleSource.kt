package ru.uust.vr11.schedule.data

import android.content.Context
import kotlinx.coroutines.flow.first
import ru.uust.vr11.schedule.data.teacher.TeacherScheduleRepository
import ru.uust.vr11.schedule.model.Campus
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WeekOffset
import java.time.LocalDateTime

/** Снимок только активного источника; используется и для отрисовки, и для будильника. */
internal data class ActiveWidgetSchedule(
    val mode: ScheduleMode,
    val name: String = "",
    val data: ScheduleData? = null,
    val stale: Boolean = false,
    val partial: Boolean = false,
    val campus: Campus = Campus.STERLITAMAK,
) {
    val hasSelection: Boolean get() = name.isNotBlank()
}

internal data class ActiveRefreshResult(
    val hasData: Boolean,
    val retry: Boolean,
    val showPartial: Boolean = false,
)

/**
 * Маршрутизация без общего кэша: сеть, выбор и данные группы и преподавателя
 * остаются независимыми. Все читатели виджета и будильника используют один маршрут.
 */
internal class ActiveScheduleSource(context: Context) {
    private val appContext = context.applicationContext
    private val settings = SettingsStore(appContext)
    private fun groups(campus: Campus) = ScheduleRepository(appContext, campus)
    private val teachers by lazy { TeacherScheduleRepository(appContext) }

    /** Только диск и настройки. Без сетевых запросов даже при устаревшем кэше. */
    suspend fun loadCached(): ActiveWidgetSchedule =
        when (val selection = settings.activeScheduleSelection.first()) {
            is ScheduleSelection.Group -> {
                val group = selection.group
                val repository = groups(selection.campus)
                val data = group?.let(repository::loadCached)
                ActiveWidgetSchedule(
                    mode = ScheduleMode.GROUP,
                    name = group?.name.orEmpty(),
                    data = data,
                    stale = group != null && (data == null || repository.isStale(data)),
                    campus = selection.campus,
                )
            }

            is ScheduleSelection.Teacher -> {
                val teacher = selection.teacher
                val snapshot = teacher?.let { teachers.loadCachedSchedule(it) }
                val data = snapshot?.data
                val needsNextWeek = data != null && !data.hasWeek(1) &&
                    !hasUpcomingLessons(data.days, LocalDateTime.now())
                ActiveWidgetSchedule(
                    mode = ScheduleMode.TEACHER,
                    name = teacher?.name.orEmpty(),
                    data = data,
                    stale = teacher != null && (snapshot == null || snapshot.isStale || needsNextWeek),
                    partial = snapshot?.partial == true,
                    campus = selection.campus,
                )
            }
        }

    suspend fun refresh(force: Boolean = false): ActiveRefreshResult =
        when (val selection = settings.activeScheduleSelection.first()) {
            is ScheduleSelection.Group -> if (selection.group == null) {
                ActiveRefreshResult(hasData = false, retry = false)
            } else {
                val result = groups(selection.campus).refresh(selection.group)
                ActiveRefreshResult(
                    hasData = result.data != null,
                    retry = !result.fromNetwork && !result.unpublished &&
                        settings.activeScheduleSelection.first() == selection,
                )
            }

            is ScheduleSelection.Teacher -> {
                val teacher = selection.teacher
                if (teacher == null) {
                    ActiveRefreshResult(hasData = false, retry = false)
                } else {
                    val now = LocalDateTime.now()
                    val monday = WeekOffset.current(now.toLocalDate())
                    val result = teachers.loadWeek(teacher, monday, force)
                    val week = result.week
                    // За концом текущей недели нужен максимум один соседний запрос.
                    val next = if (week != null && !result.refreshFailed &&
                        !hasUpcomingLessons(week.daysFor(teacher), now)
                    ) {
                        teachers.loadWeek(teacher, monday.plusWeeks(1), force)
                    } else null
                    ActiveRefreshResult(
                        hasData = week != null,
                        retry = result.refreshFailed || next?.refreshFailed == true,
                        showPartial = week?.partial == true || next?.week?.partial == true,
                    )
                }
            }
        }

    private fun hasUpcomingLessons(days: List<DaySchedule>, now: LocalDateTime): Boolean =
        days.any { day -> day.lessons.any { day.date.atTime(it.end).isAfter(now) } }
}
