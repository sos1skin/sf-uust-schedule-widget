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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ru.uust.vr11.schedule.data.theme.ThemeJson
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings
import java.io.IOException

/** Выбранная пользователем группа. */
data class SelectedGroup(
    val id: Int,
    val name: String,
    val facultyId: Int,
    val facultyName: String,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Настройки приложения в DataStore: выбранная группа и внешний вид виджета.
 * Виджет читает их при каждой отрисовке.
 */
class SettingsStore(context: Context) {

    private val store = context.applicationContext.dataStore

    val selectedGroup: Flow<SelectedGroup?> = store.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { preferences -> preferences.toSelectedGroup() }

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

    suspend fun saveGroup(group: SelectedGroup) {
        store.edit { preferences ->
            preferences[KEY_GROUP_ID] = group.id
            preferences[KEY_GROUP_NAME] = group.name
            preferences[KEY_FACULTY_ID] = group.facultyId
            preferences[KEY_FACULTY_NAME] = group.facultyName
        }
    }

    suspend fun clearGroup() {
        store.edit { preferences ->
            preferences.remove(KEY_GROUP_ID)
            preferences.remove(KEY_GROUP_NAME)
            preferences.remove(KEY_FACULTY_ID)
            preferences.remove(KEY_FACULTY_NAME)
        }
    }

    /** Сохраняет настройки внешнего вида целиком. */
    suspend fun saveWidgetSettings(settings: WidgetSettings) {
        store.edit { preferences ->
            preferences[KEY_CORNER_RADIUS] = WidgetSettings.snapCorner(settings.cornerRadius)
            preferences[KEY_OPACITY] = WidgetSettings.snapOpacity(settings.backgroundOpacity)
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
        store.edit { it[KEY_OPACITY] = WidgetSettings.snapOpacity(value) }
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

    private fun Preferences.toSelectedGroup(): SelectedGroup? {
        val id = this[KEY_GROUP_ID] ?: return null
        val name = this[KEY_GROUP_NAME] ?: return null
        return SelectedGroup(
            id = id,
            name = name,
            facultyId = this[KEY_FACULTY_ID] ?: 0,
            facultyName = this[KEY_FACULTY_NAME].orEmpty(),
        )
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
        )
    }

    private companion object {
        val KEY_GROUP_ID = intPreferencesKey("group_id")
        val KEY_GROUP_NAME = stringPreferencesKey("group_name")
        val KEY_FACULTY_ID = intPreferencesKey("faculty_id")
        val KEY_FACULTY_NAME = stringPreferencesKey("faculty_name")

        val KEY_CORNER_RADIUS = intPreferencesKey("widget_corner_radius")
        val KEY_OPACITY = intPreferencesKey("widget_opacity")
        val KEY_THEME = stringPreferencesKey("widget_theme")
        val KEY_SHOW_TEACHER = booleanPreferencesKey("widget_show_teacher")
        val KEY_SHOW_NUMBERS = booleanPreferencesKey("widget_show_numbers")

        /** Оформление приложения одним JSON: тема, профили, параметры стекла. */
        val KEY_THEME_SETTINGS = stringPreferencesKey("theme_settings")
    }
}
