package ru.uust.vr11.schedule.ui.teacher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.data.ScheduleMode
import ru.uust.vr11.schedule.data.ScheduleSelection
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.data.teacher.TeacherScheduleRepository
import ru.uust.vr11.schedule.data.teacher.TeacherWeek
import ru.uust.vr11.schedule.model.Campus
import ru.uust.vr11.schedule.model.WeekOffset
import ru.uust.vr11.schedule.model.teacher.TeacherRef
import ru.uust.vr11.schedule.widget.WidgetUpdater
import java.time.LocalDate

internal data class TeacherUiState(
    val monday: LocalDate = WeekOffset.current(),
    val teacherKey: String? = null,
    val week: TeacherWeek? = null,
    val loading: Boolean = false,
    val refreshFailed: Boolean = false,
)

internal data class TeacherCatalogState(
    val teachers: List<TeacherRef> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false,
    val loaded: Boolean = false,
)

internal class TeacherScheduleViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = SettingsStore(application)
    private val repository by lazy { TeacherScheduleRepository(application) }
    val mode = settings.scheduleMode.stateIn(viewModelScope, SharingStarted.Eagerly, ScheduleMode.GROUP)
    val selectedTeacher = settings.selectedTeacher.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val _state = MutableStateFlow(TeacherUiState())
    val state = _state.asStateFlow()
    private val _catalog = MutableStateFlow(TeacherCatalogState())
    val catalog = _catalog.asStateFlow()
    private var loadingJob: Job? = null
    private var catalogJob: Job? = null

    init {
        viewModelScope.launch {
            repository.cacheRevision.collect {
                val snapshot = _state.value
                val teacher = selectedTeacher.value
                if (teacher == null || teacher.key != snapshot.teacherKey || snapshot.loading) return@collect
                val week = repository.loadCachedWeek(teacher, snapshot.monday) ?: return@collect
                _state.update { current ->
                    if (current == snapshot && week.updatedAt > (current.week?.updatedAt ?: 0L)) {
                        current.copy(week = week, refreshFailed = false)
                    } else current
                }
            }
        }
    }

    fun changeMode(mode: ScheduleMode) {
        viewModelScope.launch {
            settings.setScheduleMode(mode, expectedCampus = Campus.STERLITAMAK)
            WidgetUpdater.updateScheduleWidget(getApplication())
        }
    }

    fun selectTeacher(teacher: TeacherRef) {
        viewModelScope.launch {
            settings.saveTeacher(teacher, expectedCampus = Campus.STERLITAMAK)
            WidgetUpdater.updateScheduleWidget(getApplication())
        }
    }

    suspend fun shouldOpenPickerFromWidget(): Boolean =
        (settings.activeScheduleSelection.first() as? ScheduleSelection.Teacher)?.let { it.teacher == null } == true

    fun open(teacher: TeacherRef?) {
        if (teacher == null) {
            loadingJob?.cancel()
            _state.value = TeacherUiState()
            return
        }
        val current = _state.value
        load(teacher, if (current.teacherKey == teacher.key && current.monday >= WeekOffset.current()) {
            current.monday
        } else WeekOffset.current())
    }

    fun moveWeek(teacher: TeacherRef, step: Long) = load(teacher, _state.value.monday.plusWeeks(step))

    fun refresh(teacher: TeacherRef) = load(teacher, _state.value.monday, force = true)

    fun openCatalog(force: Boolean = false) {
        if (catalogJob?.isActive == true) return
        catalogJob = viewModelScope.launch {
            _catalog.update { it.copy(loading = it.teachers.isEmpty(), failed = false) }
            try {
                _catalog.value = TeacherCatalogState(teachers = repository.loadTeachers(force), loaded = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _catalog.update { it.copy(loading = false, failed = true) }
            }
        }
    }

    private fun load(teacher: TeacherRef, monday: LocalDate, force: Boolean = false) {
        val current = _state.value
        val sameWeek = current.monday == monday && current.teacherKey == teacher.key
        if (loadingJob?.isActive == true && sameWeek) return
        loadingJob?.cancel()
        _state.value = TeacherUiState(monday, teacher.key, current.week.takeIf { sameWeek }, loading = true)
        loadingJob = viewModelScope.launch {
            try {
                val cached = repository.loadCachedWeek(teacher, monday)
                _state.update { it.copy(week = cached ?: it.week) }
                val result = repository.loadWeek(teacher, monday, force)
                _state.update { it.copy(week = result.week ?: it.week, loading = false, refreshFailed = result.refreshFailed) }
                if (monday == WeekOffset.current() && result.week != null) {
                    WidgetUpdater.updateScheduleWidget(getApplication())
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(loading = false, refreshFailed = true) }
            }
        }
    }
}
