package ru.uust.vr11.schedule.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.data.ScheduleRepository
import ru.uust.vr11.schedule.data.SelectedGroup
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.data.matches
import ru.uust.vr11.schedule.data.sameSource
import ru.uust.vr11.schedule.model.Campus
import ru.uust.vr11.schedule.model.Faculty
import ru.uust.vr11.schedule.model.Group
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetFinish
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme

import ru.uust.vr11.schedule.model.glass.GlassMaterial
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings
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
    /** Оформление приложения: тема, параметры стекла, профили. */
    val themeSettings: ThemeSettings = ThemeSettings.Default,
    val campus: Campus = Campus.STERLITAMAK,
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

    private fun repository(campus: Campus) = ScheduleRepository(getApplication<Application>(), campus)
    private val settings = SettingsStore(application)

    private val _state = MutableStateFlow(SetupUiState())
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    /** Недели, которые уже загружаются: повторный жест не должен дублировать запрос. */
    private val loadingWeeks = mutableSetOf<Triple<Campus, String, Int>>()
    private var facultiesJob: Job? = null
    private var groupsJob: Job? = null
    private var scheduleJob: Job? = null

    /**
     * Область для записи изменений.
     *
     * Не `viewModelScope`: последнее изменение должно дописаться, даже если
     * экран закрыли сразу после того, как отпустили ползунок.
     */
    private val applyScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val writes = SettingsWriteQueue(applyScope) {
        WidgetUpdater.updateScheduleWidget(getApplication())
    }

    init {
        observeCampusGroup()
        observeWidgetSettings()
        observeThemeSettings()
    }

    private fun observeWidgetSettings() {
        viewModelScope.launch {
            settings.widgetSettings.distinctUntilChanged().collect { widgetSettings ->
                if (!writes.widgetPending) _state.update { it.copy(widgetSettings = widgetSettings) }
            }
        }
    }

    private fun observeThemeSettings() {
        viewModelScope.launch {
            settings.themeSettings.distinctUntilChanged().collect { theme ->
                if (!writes.themePending) _state.update { it.copy(themeSettings = theme) }
            }
        }
    }
    private fun observeCampusGroup() {
        viewModelScope.launch {
            var initial = true
            settings.campusGroupSelection.collect { selection ->
                val previous = _state.value
                val switched = selection.campus != previous.campus
                val group = selection.group
                val changed = previous.selectedGroup != group
                if (switched) {
                    facultiesJob?.cancel()
                    groupsJob?.cancel()
                }
                if (switched || changed) scheduleJob?.cancel()
                val cached = group?.let { selected ->
                    previous.schedule?.takeIf { it.matches(selected) } ?: repository(selection.campus).loadCached(selected)
                }
                _state.update { current ->
                    val state = if (switched) {
                        SetupUiState(
                            campus = selection.campus,
                            widgetSettings = current.widgetSettings,
                            themeSettings = current.themeSettings,
                        )
                    } else current
                    state.copy(selectedGroup = group, schedule = cached, scheduleLoading = false, message = null)
                }
                if (initial || switched) loadFaculties()
                if (group != null && (cached == null || (!initial && changed && !switched))) {
                    refresh(group)
                }
                if (!initial && (switched || changed)) {
                    viewModelScope.launch {
                        WidgetUpdater.updateScheduleWidget(getApplication())
                        if (group != null && (cached != null || switched)) {
                            ScheduleUpdateWorker.enqueueOnce(getApplication())
                        }
                    }
                }
                initial = false
            }
        }
    }

    fun selectCampus(campus: Campus) {
        if (!campus.supportsNativeSchedule || _state.value.campus == campus) return
        viewModelScope.launch { settings.setCampus(campus) }
    }

    fun loadFaculties() {
        val campus = _state.value.campus
        facultiesJob?.cancel()
        facultiesJob = viewModelScope.launch {
            _state.update { it.copy(facultiesLoading = true, facultiesError = null) }
            try {
                val faculties = repository(campus).loadFaculties()
                _state.update {
                    if (it.campus == campus) it.copy(
                        faculties = faculties,
                        facultiesLoading = false,
                        facultiesError = if (faculties.isEmpty()) "Факультеты не найдены" else null,
                    ) else it
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    if (it.campus == campus) it.copy(
                        facultiesLoading = false, facultiesError = "Не удалось загрузить список с сайта",
                    ) else it
                }
            }
        }
    }

    fun selectFaculty(faculty: Faculty) {
        val campus = _state.value.campus
        if (faculty !in _state.value.faculties) return
        groupsJob?.cancel()
        _state.update {
            it.copy(
                selectedFaculty = faculty, groups = emptyList(), groupsLoading = true,
                groupsError = null, query = "",
            )
        }
        groupsJob = viewModelScope.launch {
            try {
                val groups = repository(campus).loadGroups(faculty.id)
                _state.update {
                    if (it.campus == campus && it.selectedFaculty == faculty) it.copy(
                        groups = groups, groupsLoading = false,
                        groupsError = if (groups.isEmpty()) "Группы с опубликованным расписанием не найдены" else null,
                    ) else it
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    if (it.campus == campus && it.selectedFaculty == faculty) it.copy(
                        groupsLoading = false, groupsError = "Не удалось загрузить группы с сайта",
                    ) else it
                }
            }
        }
    }

    fun updateQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun selectGroup(group: Group) {
        val state = _state.value
        val faculty = state.selectedFaculty ?: return
        if (group !in state.groups) return
        val selected = SelectedGroup(
            id = group.id, name = group.name, facultyId = faculty.id, facultyName = faculty.name,
            campus = state.campus, sourceKey = group.sourceKey,
        )
        if (selected == state.selectedGroup) {
            refresh(selected)
        } else {
            viewModelScope.launch { repository(state.campus).saveGroup(selected) }
        }
    }

    fun refresh() {
        _state.value.selectedGroup?.let(::refresh)
    }

    private fun refresh(group: SelectedGroup) {
        scheduleJob?.cancel()
        scheduleJob = viewModelScope.launch {
            _state.update {
                if (group.sameSource(it.selectedGroup)) it.copy(scheduleLoading = true, message = null) else it
            }
            val result = repository(group.campus).refresh(group)
            _state.update {
                if (group.sameSource(it.selectedGroup)) it.copy(
                    schedule = result.data ?: it.schedule,
                    scheduleLoading = false,
                    message = when {
                        result.unpublished -> "На эту неделю на сайте ещё нет расписания этой группы"
                        !result.fromNetwork && group.campus == Campus.NEFTEKAMSK ->
                            "Не удалось обновить расписание на сайте"
                        !result.fromNetwork -> "Нет связи с сервером"
                        else -> null
                    },
                ) else it
            }
            WidgetUpdater.updateScheduleWidget(getApplication())
        }
    }

    /** Недели догружаются отдельно для конкретной группы и кампуса. */
    fun loadWeek(offset: Int) {
        val state = _state.value
        val group = state.selectedGroup ?: return
        if (state.schedule?.hasWeek(offset) == true) return
        val key = Triple(group.campus, group.sourceKey, offset)
        if (!loadingWeeks.add(key)) return
        viewModelScope.launch {
            try {
                val data = repository(group.campus).loadWeek(group, offset) ?: return@launch
                _state.update { if (group.sameSource(it.selectedGroup)) it.copy(schedule = data) else it }
                WidgetUpdater.updateScheduleWidget(getApplication())
            } finally {
                loadingWeeks.remove(key)
            }
        }
    }

    // ---- Настройки внешнего вида виджета ----

    fun setCornerRadius(value: Int) = updateWidgetSettings {
        it.copy(cornerRadius = WidgetSettings.snapCorner(value))
    }

    fun setBackgroundOpacity(value: Int) = updateWidgetSettings { it.withVisibleOpacity(value) }

    fun setWidgetFinish(finish: WidgetFinish) = updateWidgetSettings { it.copy(finish = finish) }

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
     * Каждое изменение настроек сразу видно в предпросмотре, а в DataStore и
     * виджет уходит с короткой паузой — так серия шагов ползунка не превращается
     * в очередь записей.
     */
    private fun updateWidgetSettings(transform: (WidgetSettings) -> WidgetSettings) {
        val updated = transform(_state.value.widgetSettings)
        // Оптимистично обновляем превью, не дожидаясь записи на диск.
        _state.update { it.copy(widgetSettings = updated) }
        writes.saveWidget { settings.saveWidgetSettings(updated) }
    }
    // ---- Оформление приложения ----

    /**
     * Единая точка применения любого изменения оформления.
     *
     * Обновление сразу уходит в состояние (предпросмотр реагирует мгновенно),
     * а запись в DataStore и перерисовка виджета выполняются после короткой паузы
     * или немедленно — см. [SettingsWriteQueue].
     *
     * @param flush `true` для дискретных действий: переключение темы, выбор
     *   профиля, сброс. Для ползунков — `false`, чтобы не писать на каждый шаг.
     */
    private fun updateTheme(
        flush: Boolean = false,
        transform: (ThemeSettings) -> ThemeSettings,
    ) {
        val updated = transform(_state.value.themeSettings).normalized()
        _state.update { it.copy(themeSettings = updated) }
        writes.saveTheme(flush) { settings.saveThemeSettings(updated) }
    }

    /** Переключение Material 3 ↔ Liquid Glass. */
    fun setThemeMode(mode: AppThemeMode) = updateTheme(flush = true) { it.copy(mode = mode) }

    /** Любое изменение параметров стекла — с ползунков и переключателей. */
    fun updateGlass(transform: (GlassSettings) -> GlassSettings) = updateTheme { current ->
        current.withGlass(transform(current.glass))
    }

    /**
     * Выбор материала.
     *
     * Ставит его заводские параметры и делает профиль активным: пользователь
     * выбрал готовый вариант и ждёт именно его. Дальше любые параметры можно
     * править вручную — профиль останется активным, но будет помечен как
     * изменённый.
     */
    fun applyMaterial(material: GlassMaterial) = updateTheme(flush = true) {
        it.copy(
            glass = GlassPresets.defaultsFor(material),
            activeProfileId = GlassPresets.idFor(material),
        )
    }

    fun applyQuickPreset(preset: GlassPresets.QuickPreset) =
        updateTheme(flush = true) { it.applyingQuickPreset(preset) }

    /** Применение готового или своего профиля целиком. */
    fun applyProfile(id: String) = updateTheme(flush = true) { it.applyingProfile(id) }

    /** Сохранение текущих параметров как нового профиля. */
    fun saveProfileAs(name: String) {
        updateTheme(flush = true) { it.withNewProfile(it.uniqueProfileId(newProfileId()), name) }
    }

    /** Переименование профиля. */
    fun renameProfile(id: String, name: String) =
        updateTheme(flush = true) { it.renamingProfile(id, name) }

    /** Дублирование профиля. */
    fun duplicateProfile(id: String) = updateTheme(flush = true) {
        it.duplicatingProfile(id, it.uniqueProfileId(newProfileId()))
    }

    /** Сохранить текущие параметры в выбранный профиль. */
    fun saveIntoProfile(id: String) = updateTheme(flush = true) {
        it.savingIntoProfile(id, it.uniqueProfileId(newProfileId()))
    }

    /** Удаление пользовательского профиля. */
    fun deleteProfile(id: String) = updateTheme(flush = true) { it.removingProfile(id) }

    /** Возврат исходных параметров профиля. */
    fun resetProfile(id: String) = updateTheme(flush = true) { it.restoringProfile(id) }

    /** Сброс всего оформления: Liquid Glass и заводской Crystal. */
    fun resetThemeToDefaults() = updateTheme(flush = true) { ThemeSettings.Default }

    /** Уникальная основа для идентификатора нового профиля. */
    private fun newProfileId(): String =
        "custom-" + System.currentTimeMillis().toString(36)
}
