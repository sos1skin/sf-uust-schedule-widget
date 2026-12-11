package ru.uust.vr11.schedule.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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

import ru.uust.vr11.schedule.model.glass.GlassMaterial
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings
import ru.uust.vr11.schedule.widget.ScheduleUpdateWorker
import ru.uust.vr11.schedule.widget.WidgetUpdater
import java.time.LocalDate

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

    /**
     * Отложенная запись оформления и перерисовка виджета.
     *
     * Одно перетаскивание ползунка присылает десятки изменений. Если на каждое
     * писать в DataStore и обновлять виджет, виджет отстаёт на секунды: записи
     * выстраиваются в очередь, каждая со сбросом на диск, и последняя доходит
     * до рабочего стола уже когда пользователь успел передумать. Поэтому
     * запись и обновление откладываются на [ApplyDelayMs], и выполняется только
     * последнее состояние.
     */
    private var applyJob: Job? = null

    /** Недели, которые уже загружаются: повторный жест не должен дублировать запрос. */
    private val loadingWeeks = mutableSetOf<Int>()
    /**
     * Область для записи изменений.
     *
     * Не `viewModelScope`: последнее изменение должно дописаться, даже если
     * экран закрыли сразу после того, как отпустили ползунок.
     */
    private val applyScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        observeSelectedGroup()
        observeWidgetSettings()
        observeThemeSettings()
        loadFaculties()
    }

    private fun observeWidgetSettings() {
        viewModelScope.launch {
            settings.widgetSettings.collect { widgetSettings ->
                _state.update { it.copy(widgetSettings = widgetSettings) }
            }
        }
    }

    private fun observeThemeSettings() {
        viewModelScope.launch {
            settings.themeSettings.collect { theme ->
                _state.update { it.copy(themeSettings = theme) }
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

    /**
     * Догружает неделю [offset] — при свайпе за пределы загруженного.
     *
     * Тихо: без индикатора загрузки и без сообщений. Жест не должен превращаться
     * в ожидание сети — если неделя уже в кэше, загрузка не нужна вовсе, а если
     * сеть не ответила, экран просто остаётся на месте. Индикатор поверх списка
     * здесь был бы хуже: он мигал бы на каждый переход между неделями.
     *
     * Повторный запрос той же недели не запускается: предзагрузка соседних
     * недель и сам жест могут попросить одну и ту же — нужен один ответ.
     *
     * @param offset смещение недели от текущей: `1` — следующая, `-1` — прошлая
     */
    fun loadWeek(offset: Int) {
        if (_state.value.schedule?.hasWeek(offset) == true) return
        // Все вызовы приходят с главного потока: `viewModelScope` запускает
        // корутину сразу, а `mutableSetOf` не потокобезопасен.
        if (!loadingWeeks.add(offset)) return

        viewModelScope.launch {
            try {
                val data = repository.loadWeek(offset) ?: return@launch
                _state.update { it.copy(schedule = data) }
                WidgetUpdater.updateScheduleWidget(getApplication())
            } finally {
                loadingWeeks.remove(offset)
            }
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
     * Каждое изменение настроек сразу видно в предпросмотре, а в DataStore и
     * виджет уходит с короткой паузой — так серия шагов ползунка не превращается
     * в очередь записей.
     */
    private fun updateWidgetSettings(
        flush: Boolean = false,
        transform: (WidgetSettings) -> WidgetSettings,
    ) {
        val updated = transform(_state.value.widgetSettings)
        // Оптимистично обновляем превью, не дожидаясь записи на диск.
        _state.update { it.copy(widgetSettings = updated) }
        apply(flush) { settings.updateWidgetSettings { updated } }
    }
    // ---- Оформление приложения ----

    /**
     * Единая точка применения любого изменения оформления.
     *
     * Обновление сразу уходит в состояние (предпросмотр реагирует мгновенно),
     * а запись в DataStore и перерисовка виджета выполняются через [ApplyDelayMs]
     * или немедленно — см. [apply].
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
        apply(flush) { settings.saveThemeSettings(updated) }
    }

    /**
     * Записывает изменения и обновляет виджет.
     *
     * @param flush выполнить немедленно, не дожидаясь паузы
     * @param persist запись в DataStore
     */
    private fun apply(flush: Boolean, persist: suspend () -> Unit) {
        applyJob?.cancel()
        applyJob = applyScope.launch {
            if (!flush) delay(ApplyDelayMs)
            persist()
            // Виджет перерисовывается сразу после записи: он читает то же
            // оформление из DataStore, поэтому задержки между экраном и
            // рабочим столом нет.
            WidgetUpdater.updateScheduleWidget(getApplication())
        }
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

    /** Сброс всего оформления: Material 3 и заводской Crystal. */
    fun resetThemeToDefaults() = updateTheme(flush = true) { ThemeSettings.Default }

    /** Уникальная основа для идентификатора нового профиля. */
    private fun newProfileId(): String =
        "custom-" + System.currentTimeMillis().toString(36)
}

/**
 * Пауза перед записью оформления и обновлением виджета.
 *
 * Достаточно мала, чтобы после отпускания ползунка виджет менялся «сразу», и
 * достаточно велика, чтобы серия шагов перетаскивания свернулась в одну запись.
 */
private const val ApplyDelayMs = 120L