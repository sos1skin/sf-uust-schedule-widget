package ru.uust.vr11.schedule.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.data.ScheduleRepository
import ru.uust.vr11.schedule.data.SelectedGroup
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.model.Faculty
import ru.uust.vr11.schedule.model.Group
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.widget.ScheduleUpdateWorker
import ru.uust.vr11.schedule.widget.WidgetUpdater

/** Состояние экрана настройки. */
data class SetupUiState(
    val faculties: List<Faculty> = emptyList(),
    val facultiesLoading: Boolean = false,
    val facultiesError: String? = null,
    val selectedFaculty: Faculty? = null,
    val groups: List<Group> = emptyList(),
    val groupsLoading: Boolean = false,
    val groupsError: String? = null,
    val query: String = "",
    val selectedGroup: SelectedGroup? = null,
    val schedule: ScheduleData? = null,
    val scheduleLoading: Boolean = false,
    val message: String? = null,
    val widgetSettings: WidgetSettings = WidgetSettings(),
) {
    /** Группы, отфильтрованные по введённому тексту. */
    val filteredGroups: List<Group>
        get() = if (query.isBlank()) {
            groups
        } else {
            groups.filter { it.name.contains(query.trim(), ignoreCase = true) }
        }
}

class SetupViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ScheduleRepository(application)
    private val settings = SettingsStore(application)

    private val _state = MutableStateFlow(SetupUiState())
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    init {
        observeSelectedGroup()
        observeWidgetSettings()
        loadFaculties()
    }

    private fun observeWidgetSettings() {
        viewModelScope.launch {
            settings.widgetSettings.collect { widgetSettings ->
                _state.update { it.copy(widgetSettings = widgetSettings) }
            }
        }
    }

    private fun observeSelectedGroup() {
        viewModelScope.launch {
            settings.selectedGroup.collect { group ->
                _state.update { current ->
                    if (group == null) {
                        current.copy(selectedGroup = null)
                    } else {
                        current.copy(
                            selectedGroup = group,
                            schedule = current.schedule?.takeIf { it.groupId == group.id }
                                ?: repository.loadCached()?.takeIf { it.groupId == group.id },
                        )
                    }
                }
            }
        }
    }

    fun loadFaculties() {
        viewModelScope.launch {
            _state.update { it.copy(facultiesLoading = true, facultiesError = null) }
            runCatching { repository.loadFaculties() }
                .onSuccess { faculties ->
                    _state.update {
                        it.copy(
                            faculties = faculties,
                            facultiesLoading = false,
                            facultiesError = if (faculties.isEmpty()) "Факультеты не найдены" else null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            facultiesLoading = false,
                            facultiesError = "Не удалось загрузить факультеты: ${error.message}",
                        )
                    }
                }
        }
    }

    fun selectFaculty(faculty: Faculty) {
        _state.update {
            it.copy(
                selectedFaculty = faculty,
                groups = emptyList(),
                groupsError = null,
                query = "",
            )
        }
        loadGroups(faculty.id)
    }

    private fun loadGroups(facultyId: Int) {
        viewModelScope.launch {
            _state.update { it.copy(groupsLoading = true, groupsError = null) }
            runCatching { repository.loadGroups(facultyId) }
                .onSuccess { groups ->
                    _state.update {
                        it.copy(
                            groups = groups,
                            groupsLoading = false,
                            groupsError = if (groups.isEmpty()) "Группы не найдены" else null,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            groupsLoading = false,
                            groupsError = "Не удалось загрузить группы: ${error.message}",
                        )
                    }
                }
        }
    }

    fun updateQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    /**
     * Выбор группы: сохраняем в DataStore, сразу грузим расписание
     * и принудительно обновляем виджет.
     */
    fun selectGroup(group: Group) {
        val faculty = _state.value.selectedFaculty ?: return
        val selected = SelectedGroup(
            id = group.id,
            name = group.name,
            facultyId = faculty.id,
            facultyName = faculty.name,
        )

        viewModelScope.launch {
            _state.update { it.copy(scheduleLoading = true, message = null) }
            repository.saveGroup(selected)

            val result = repository.loadForGroup(selected)
            _state.update {
                it.copy(
                    schedule = result.data,
                    scheduleLoading = false,
                    message = if (result.fromNetwork) null else "Нет связи с сервером",
                )
            }

            WidgetUpdater.updateScheduleWidget(getApplication())
            ScheduleUpdateWorker.enqueueOnce(getApplication())
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(scheduleLoading = true, message = null) }
            val result = repository.refresh()
            _state.update {
                it.copy(
                    schedule = result.data ?: it.schedule,
                    scheduleLoading = false,
                    message = if (result.fromNetwork) null else "Нет связи с сервером",
                )
            }
            WidgetUpdater.updateScheduleWidget(getApplication())
        }
    }

    // ---- Настройки внешнего вида виджета ----

    fun setCornerRadius(value: Int) = updateWidgetSettings {
        it.copy(cornerRadius = WidgetSettings.snapCorner(value))
    }

    fun setBackgroundOpacity(value: Int) = updateWidgetSettings {
        it.copy(backgroundOpacity = WidgetSettings.snapOpacity(value))
    }

    fun setWidgetTheme(theme: WidgetTheme) = updateWidgetSettings {
        it.copy(theme = theme)
    }

    fun setShowTeacher(value: Boolean) = updateWidgetSettings {
        it.copy(showTeacher = value)
    }

    fun setShowLessonNumbers(value: Boolean) = updateWidgetSettings {
        it.copy(showLessonNumbers = value)
    }

    /**
     * Каждое изменение настроек сразу пишется в DataStore и применяется
     * к виджету — пользователь видит результат без перезапуска приложения.
     */
    private fun updateWidgetSettings(transform: (WidgetSettings) -> WidgetSettings) {
        val updated = transform(_state.value.widgetSettings)
        // Оптимистично обновляем превью, не дожидаясь записи на диск.
        _state.update { it.copy(widgetSettings = updated) }

        viewModelScope.launch {
            settings.updateWidgetSettings { updated }
            WidgetUpdater.updateScheduleWidget(getApplication())
        }
    }
}
