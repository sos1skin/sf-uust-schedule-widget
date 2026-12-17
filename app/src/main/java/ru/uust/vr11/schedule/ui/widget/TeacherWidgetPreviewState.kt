package ru.uust.vr11.schedule.ui.widget

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.uust.vr11.schedule.data.ActiveWidgetSchedule
import ru.uust.vr11.schedule.data.ScheduleMode
import ru.uust.vr11.schedule.data.ScheduleSelection
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.data.teacher.TeacherScheduleRepository
import ru.uust.vr11.schedule.data.teacher.TeacherScheduleSnapshot

/** Превью читает тот же кэш, что Glance. Никаких запросов при настройке оформления. */
@Composable
internal fun rememberTeacherWidgetPreview(): ActiveWidgetSchedule? {
    val context = LocalContext.current.applicationContext
    val settings = remember(context) { SettingsStore(context) }
    val selection by settings.activeScheduleSelection.collectAsStateWithLifecycle(
        initialValue = ScheduleSelection.Group(null),
    )
    val teacherSelection = selection as? ScheduleSelection.Teacher ?: return null
    val teacher = teacherSelection.teacher ?: return ActiveWidgetSchedule(mode = ScheduleMode.TEACHER)
    return key(teacher.key) {
        val repository = remember(context) { TeacherScheduleRepository(context) }
        val revision by repository.cacheRevision.collectAsStateWithLifecycle()
        val snapshot by produceState<TeacherScheduleSnapshot?>(null, teacher, revision) {
            value = repository.loadCachedSchedule(teacher)
        }
        ActiveWidgetSchedule(
            mode = ScheduleMode.TEACHER,
            name = teacher.name,
            data = snapshot?.data,
            partial = snapshot?.partial == true,
        )
    }
}
