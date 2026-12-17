package ru.uust.vr11.schedule.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ru.uust.vr11.schedule.data.theme.ThemeJson
import ru.uust.vr11.schedule.model.Campus
import ru.uust.vr11.schedule.model.WidgetFinish
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings
import ru.uust.vr11.schedule.model.teacher.TeacherRef
import java.io.IOException

/** Источник расписания на экране приложения и виджете. */
enum class ScheduleMode { GROUP, TEACHER }

internal sealed interface ScheduleSelection {
    val campus: Campus
    data class Group(
        val group: SelectedGroup?,
        override val campus: Campus = group?.campus ?: Campus.STERLITAMAK,
    ) : ScheduleSelection
    data class Teacher(
        val teacher: TeacherRef?,
        override val campus: Campus = Campus.STERLITAMAK,
    ) : ScheduleSelection
}

internal data class CampusGroupSelection(val campus: Campus, val group: SelectedGroup?)

/** Выбранная пользователем группа. */
data class SelectedGroup(
    val id: Int,
    val name: String,
    val facultyId: Int,
    val facultyName: String,
    val campus: Campus = Campus.STERLITAMAK,
    val sourceKey: String = id.toString(),
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Настройки приложения в DataStore: выбранная группа и внешний вид виджета.
 * Виджет читает их при каждой отрисовке.
 */
class SettingsStore(context: Context) {

    private val store = context.applicationContext.dataStore

    private val schedulePreferences = store.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }

    val campus: Flow<Campus> = schedulePreferences.map { it.toCampus() }.distinctUntilChanged()

    internal val campusGroupSelection: Flow<CampusGroupSelection> = schedulePreferences.map { preferences ->
        val campus = preferences.toCampus()
        CampusGroupSelection(campus, preferences.toSelectedGroup(campus))
    }.distinctUntilChanged()

    val selectedGroup: Flow<SelectedGroup?> = campusGroupSelection.map { it.group }.distinctUntilChanged()

    internal fun groupForCampus(campus: Campus): Flow<SelectedGroup?> =
        schedulePreferences.map { it.toSelectedGroup(campus) }.distinctUntilChanged()

    val scheduleMode: Flow<ScheduleMode> = schedulePreferences.map { it.toScheduleMode(it.toCampus()) }
        .distinctUntilChanged()

    val selectedTeacher: Flow<TeacherRef?> = schedulePreferences.map { it.toSelectedTeacher(it.toCampus()) }
        .distinctUntilChanged()

    /** Кампус, режим и выбор читаются одним снимком из DataStore. */
    internal val activeScheduleSelection: Flow<ScheduleSelection> = schedulePreferences.map { preferences ->
        val campus = preferences.toCampus()
        when (preferences.toScheduleMode(campus)) {
            ScheduleMode.GROUP -> ScheduleSelection.Group(preferences.toSelectedGroup(campus), campus)
            ScheduleMode.TEACHER -> ScheduleSelection.Teacher(preferences.toSelectedTeacher(campus), campus)
        }
    }.distinctUntilChanged()

    suspend fun setCampus(campus: Campus) {
        require(campus.supportsNativeSchedule)
        store.edit { it[KEY_CAMPUS] = campus.key }
    }

    suspend fun setScheduleMode(mode: ScheduleMode, expectedCampus: Campus? = null) {
        store.edit { preferences ->
            val campus = preferences.toCampus()
            if ((expectedCampus == null || expectedCampus == campus) && campus.supportsTeachers) {
                preferences[keys(campus).mode] = mode.name
            }
        }
    }

    suspend fun saveTeacher(teacher: TeacherRef, expectedCampus: Campus? = null) {
        store.edit { preferences ->
            val campus = preferences.toCampus()
            if ((expectedCampus == null || expectedCampus == campus) && campus.supportsTeachers) {
                preferences[keys(campus).teacherKey] = teacher.key
                preferences[keys(campus).teacherName] = teacher.name
            }
        }
    }

    /**
     * Оформление приложения: активная тема, параметры стекла и профили.
     *
     * Живёт в том же DataStore, что группа и настройки виджета: второго
     * хранилища не создаётся, а виджет читает оформление тем же путём.
     */
    val themeSettings: Flow<ThemeSettings> = store.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { preferences ->
            // Битый JSON не должен ломать запуск: подставляем оформление
            // по умолчанию (Material 3), как будто настроек ещё нет.
            ThemeJson.parse(preferences[KEY_THEME_SETTINGS]) ?: ThemeSettings.Default
        }

    /** Однократное чтение оформления — для отрисовки виджета. */
    suspend fun themeSettingsOnce(): ThemeSettings = themeSettings.first()

    /** Сохраняет оформление целиком. */
    suspend fun saveThemeSettings(settings: ThemeSettings) {
        val normalized = settings.normalized()
        store.edit { preferences ->
            preferences[KEY_THEME_SETTINGS] = ThemeJson.encode(normalized)
        }
    }

    /** Точечное изменение оформления от органов управления. */
    suspend fun updateThemeSettings(transform: (ThemeSettings) -> ThemeSettings) {
        saveThemeSettings(transform(themeSettingsOnce()))
    }

    /** Переключает активную тему приложения. */
    suspend fun setThemeMode(mode: AppThemeMode) {
        updateThemeSettings { it.copy(mode = mode) }
    }

    /** Настройки внешнего вида виджета. */
    val widgetSettings: Flow<WidgetSettings> = store.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { preferences -> preferences.toWidgetSettings() }

    /** Однократное чтение настроек — для отрисовки виджета. */
    suspend fun widgetSettingsOnce(): WidgetSettings = widgetSettings.first()

    suspend fun saveGroup(group: SelectedGroup, onlyIfActive: Boolean = false) {
        require(group.campus.supportsNativeSchedule)
        val fields = keys(group.campus)
        store.edit { preferences ->
            if (onlyIfActive && preferences.toCampus() != group.campus) return@edit
            preferences[fields.groupId] = group.id
            preferences[fields.groupName] = group.name
            preferences[fields.facultyId] = group.facultyId
            preferences[fields.facultyName] = group.facultyName
            preferences[fields.groupKey] = group.sourceKey
        }
    }

    suspend fun clearGroup() {
        store.edit { preferences ->
            val fields = keys(preferences.toCampus())
            preferences.remove(fields.groupId)
            preferences.remove(fields.groupName)
            preferences.remove(fields.facultyId)
            preferences.remove(fields.facultyName)
            preferences.remove(fields.groupKey)
        }
    }

    /** Сохраняет настройки внешнего вида целиком. */
    suspend fun saveWidgetSettings(settings: WidgetSettings) {
        store.edit { preferences ->
            preferences[KEY_CORNER_RADIUS] = WidgetSettings.snapCorner(settings.cornerRadius)
            preferences[KEY_OPACITY] = WidgetSettings.snapOpacity(settings.backgroundOpacity)
            preferences[KEY_SMOKE_OPACITY] = WidgetSettings.snapOpacity(settings.smokeOpacity)
            preferences[KEY_WIDGET_FINISH] = settings.finish.name
            preferences[KEY_THEME] = settings.theme.name
            preferences[KEY_SHOW_TEACHER] = settings.showTeacher
            preferences[KEY_SHOW_NUMBERS] = settings.showLessonNumbers
        }
    }

    /** Точечное обновление одного поля — с ползунка приходит поток изменений. */
    suspend fun updateWidgetSettings(transform: (WidgetSettings) -> WidgetSettings) {
        saveWidgetSettings(transform(widgetSettingsOnce()))
    }

    suspend fun setCornerRadius(value: Int) {
        store.edit { it[KEY_CORNER_RADIUS] = WidgetSettings.snapCorner(value) }
    }

    suspend fun setBackgroundOpacity(value: Int) {
        store.edit {
            val key = if (it[KEY_WIDGET_FINISH] == WidgetFinish.FROSTED_SMOKE.name) KEY_SMOKE_OPACITY else KEY_OPACITY
            it[key] = WidgetSettings.snapOpacity(value)
        }
    }

    suspend fun setTheme(theme: WidgetTheme) {
        store.edit { it[KEY_THEME] = theme.name }
    }

    suspend fun setShowTeacher(value: Boolean) {
        store.edit { it[KEY_SHOW_TEACHER] = value }
    }

    suspend fun setShowLessonNumbers(value: Boolean) {
        store.edit { it[KEY_SHOW_NUMBERS] = value }
    }

    private fun Preferences.toCampus(): Campus = Campus.fromPreference(this[KEY_CAMPUS])

    private fun Preferences.toScheduleMode(campus: Campus): ScheduleMode =
        if (campus.supportsTeachers && this[keys(campus).mode] == ScheduleMode.TEACHER.name) {
            ScheduleMode.TEACHER
        } else {
            ScheduleMode.GROUP
        }

    private fun Preferences.toSelectedTeacher(campus: Campus): TeacherRef? {
        if (!campus.supportsTeachers) return null
        val fields = keys(campus)
        val key = this[fields.teacherKey]?.takeIf { it.isNotBlank() } ?: return null
        val name = this[fields.teacherName]?.takeIf { it.isNotBlank() } ?: return null
        return TeacherRef(key, name)
    }

    private fun Preferences.toSelectedGroup(campus: Campus): SelectedGroup? {
        val fields = keys(campus)
        val id = this[fields.groupId] ?: return null
        val name = this[fields.groupName] ?: return null
        return SelectedGroup(
            id = id,
            name = name,
            facultyId = this[fields.facultyId] ?: 0,
            facultyName = this[fields.facultyName].orEmpty(),
            campus = campus,
            sourceKey = this[fields.groupKey] ?: id.toString(),
        )
    }

    private class CampusKeys(prefix: String) {
        val groupId = intPreferencesKey(prefix + "group_id")
        val groupName = stringPreferencesKey(prefix + "group_name")
        val groupKey = stringPreferencesKey(prefix + "group_source_key")
        val facultyId = intPreferencesKey(prefix + "faculty_id")
        val facultyName = stringPreferencesKey(prefix + "faculty_name")
        val mode = stringPreferencesKey(prefix + "schedule_mode")
        val teacherKey = stringPreferencesKey(prefix + "teacher_key")
        val teacherName = stringPreferencesKey(prefix + "teacher_name")
    }

    private fun Preferences.toWidgetSettings(): WidgetSettings {
        val defaults = WidgetSettings()
        return WidgetSettings(
            cornerRadius = this[KEY_CORNER_RADIUS]
                ?.let { WidgetSettings.snapCorner(it) }
                ?: defaults.cornerRadius,
            backgroundOpacity = this[KEY_OPACITY]
                ?.let { WidgetSettings.snapOpacity(it) }
                ?: defaults.backgroundOpacity,
            theme = this[KEY_THEME]
                ?.let { stored -> WidgetTheme.entries.firstOrNull { it.name == stored } }
                ?: defaults.theme,
            showTeacher = this[KEY_SHOW_TEACHER] ?: defaults.showTeacher,
            showLessonNumbers = this[KEY_SHOW_NUMBERS] ?: defaults.showLessonNumbers,
            finish = WidgetFinish.entries.firstOrNull { it.name == this[KEY_WIDGET_FINISH] } ?: defaults.finish,
            smokeOpacity = this[KEY_SMOKE_OPACITY]?.let { WidgetSettings.snapOpacity(it) } ?: defaults.smokeOpacity,
        )
    }

    private companion object {
        val KEY_CAMPUS = stringPreferencesKey("schedule_campus")
        val CAMPUS_KEYS = Campus.entries.associateWith { CampusKeys(it.preferencesPrefix) }
        fun keys(campus: Campus): CampusKeys = CAMPUS_KEYS.getValue(campus)

        val KEY_CORNER_RADIUS = intPreferencesKey("widget_corner_radius")
        val KEY_OPACITY = intPreferencesKey("widget_opacity")
        val KEY_SMOKE_OPACITY = intPreferencesKey("widget_smoke_opacity")
        val KEY_WIDGET_FINISH = stringPreferencesKey("widget_finish")
        val KEY_THEME = stringPreferencesKey("widget_theme")
        val KEY_SHOW_TEACHER = booleanPreferencesKey("widget_show_teacher")
        val KEY_SHOW_NUMBERS = booleanPreferencesKey("widget_show_numbers")

        /** Оформление приложения одним JSON: тема, профили, параметры стекла. */
        val KEY_THEME_SETTINGS = stringPreferencesKey("theme_settings")
    }
}
