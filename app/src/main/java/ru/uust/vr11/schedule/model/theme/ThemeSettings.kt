package ru.uust.vr11.schedule.model.theme

import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassProfile
import ru.uust.vr11.schedule.model.glass.GlassSettings

/** Какое оформление сейчас активно. */
enum class AppThemeMode {
    /** Тональное оформление Material 3. */
    MATERIAL3,

    /** Новое оформление Liquid Glass. */
    LIQUID_GLASS,
    ;

    companion object {
        /** Разбор сохранённого значения; неизвестное — Material 3. */
        fun parse(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: MATERIAL3
    }
}

/**
 * Полная модель оформления приложения.
 *
 * @param mode активная тема; Liquid Glass для новых установок
 * @param glass текущие «живые» параметры стекла — именно они участвуют в отрисовке
 * @param activeProfileId профиль, из которого пришли текущие параметры; после
 *   ручной правки ползунком он остаётся, но параметры с ним уже расходятся
 * @param profiles все профили: четыре встроенных плюс пользовательские
 */
data class ThemeSettings(
    val mode: AppThemeMode = AppThemeMode.LIQUID_GLASS,
    val glass: GlassSettings = GlassPresets.Crystal,
    val activeProfileId: String = GlassPresets.defaultProfile.id,
    val profiles: List<GlassProfile> = GlassPresets.builtIn,
) {

    val activeProfile: GlassProfile?
        get() = profiles.firstOrNull { it.id == activeProfileId }

    /** Параметры разошлись с исходными у активного профиля. */
    val activeProfileModified: Boolean
        get() = activeProfile?.settings != glass

    /** Только пользовательские профили — для раздела «Мои профили». */
    val customProfiles: List<GlassProfile>
        get() = profiles.filter { !it.builtIn }

    /** Встроенные профили в порядке показа. */
    val builtInProfiles: List<GlassProfile>
        get() = profiles.filter { it.builtIn }

    /** Активна ли тема Liquid Glass. */
    val isGlass: Boolean get() = mode == AppThemeMode.LIQUID_GLASS

    /**
     * Приводит список профилей к корректному состоянию.
     *
     * 1. Четыре встроенных профиля присутствуют всегда — даже если старая
     *    версия приложения их не сохранила.
     * 2. У встроенных профилей параметры берутся из кода: так обновление
     *    пресетов доезжает до пользователя.
     * 3. Дубли по идентификатору отбрасываются.
     * 4. Активный профиль гарантированно существует.
     */
    fun normalized(): ThemeSettings {
        val custom = profiles
            .filterNot { it.builtIn }
            .distinctBy { it.id }
            .map { it.copy(settings = it.settings.clamped()) }

        val merged = GlassPresets.builtIn + custom
        val active = if (merged.any { it.id == activeProfileId }) {
            activeProfileId
        } else {
            GlassPresets.defaultProfile.id
        }
        return copy(
            profiles = merged,
            activeProfileId = active,
            // Живые параметры тоже приводятся в диапазон: испорченное значение
            // из старой записи не должно дойти до отрисовки.
            glass = glass.clamped(),
        )
    }

    /** Быстрый пресет опирается на исходный заводской профиль своего материала. */
    fun applyingQuickPreset(preset: GlassPresets.QuickPreset): ThemeSettings = copy(
        glass = preset.settings.clamped(),
        activeProfileId = GlassPresets.idFor(preset.settings.material),
    )

    fun profileById(id: String): GlassProfile? = profiles.firstOrNull { it.id == id }

    /** Меняет параметры стекла, не трогая профили. */
    fun withGlass(settings: GlassSettings): ThemeSettings =
        copy(glass = settings.clamped())

    /**
     * Применяет профиль целиком: и параметры, и идентификатор.
     * Если профиля с таким id нет, настройки не меняются.
     */
    fun applyingProfile(id: String): ThemeSettings {
        val profile = profiles.firstOrNull { it.id == id } ?: return this
        return copy(glass = profile.settings.clamped(), activeProfileId = id)
    }

    /**
     * Добавляет пользовательский профиль из текущих параметров.
     *
     * Профиль не активируется: текущие параметры и так совпадают с ним.
     */
    fun withNewProfile(id: String, name: String): ThemeSettings {
        val profile = GlassProfile(
            id = id,
            name = name.trim().ifBlank { "Мой профиль" },
            builtIn = false,
            settings = glass,
        )
        return copy(profiles = profiles + profile)
    }

    /** Переименовывает профиль: параметры не меняются. */
    fun renamingProfile(id: String, name: String): ThemeSettings {
        val clean = name.trim()
        if (clean.isEmpty()) return this
        return copy(
            profiles = profiles.map { if (it.id == id) it.copy(name = clean) else it },
        )
    }

    /**
     * Дублирует профиль.
     *
     * Встроенный тоже можно скопировать и затем свободно править — так
     * пользователь получает свою версию Crystal, не теряя исходную.
     */
    fun duplicatingProfile(id: String, newId: String): ThemeSettings {
        val source = profiles.firstOrNull { it.id == id } ?: return this
        val copy = source.copy(id = newId, name = source.name + " (копия)", builtIn = false)
        return copy(profiles = profiles + copy)
    }

    /**
     * Сохраняет текущие параметры в профиль.
     *
     * Встроенный профиль намеренно не перезаписывается: иначе вернуть заводские
     * настройки было бы нечем. Для него создаётся пользовательская копия.
     */
    fun savingIntoProfile(id: String, newId: String): ThemeSettings {
        val target = profiles.firstOrNull { it.id == id } ?: return this
        return if (target.builtIn) {
            val copy = target.copy(
                id = newId,
                name = target.name + " (мой)",
                builtIn = false,
                settings = glass,
            )
            copy(profiles = profiles + copy)
        } else {
            copy(profiles = profiles.map { if (it.id == id) it.copy(settings = glass) else it })
        }
    }

    /**
     * Можно ли удалить профиль.
     *
     * Встроенные профили не удаляются никогда: они — точка возврата к
     * заводскому виду. Свой профиль удалить можно всегда.
     */
    fun canRemoveProfile(id: String): Boolean {
        val target = profiles.firstOrNull { it.id == id } ?: return false
        return !target.builtIn
    }
    /** Удаляет пользовательский профиль; встроенный удалить нельзя. */
    fun removingProfile(id: String): ThemeSettings {
        val target = profiles.firstOrNull { it.id == id } ?: return this
        if (target.builtIn) return this
        return copy(
            profiles = profiles.filterNot { it.id == id },
            // Если удалён активный профиль, параметры остаются как есть,
            // а активным становится Crystal: сбрасывать внешний вид нельзя.
            activeProfileId = if (activeProfileId == id) {
                GlassPresets.defaultProfile.id
            } else {
                activeProfileId
            },
        )
    }

    /**
     * Возвращает исходные параметры профиля.
     *
     * Встроенный профиль возвращается к заводским значениям материала,
     * пользовательский — к последнему сохранению.
     */
    fun restoringProfile(id: String): ThemeSettings {
        val target = profiles.firstOrNull { it.id == id } ?: return this
        val restored = if (target.builtIn) {
            GlassPresets.defaultsFor(target.settings.material)
        } else {
            target.settings
        }
        return copy(
            profiles = profiles.map { if (it.id == id) it.copy(settings = restored) else it },
            glass = if (id == activeProfileId) restored else glass,
        )
    }

    /**
     * Проверяет, что идентификатор свободен.
     *
     * Новые id строятся от текущего времени, поэтому теоретически могут
     * совпасть с существующим — тогда к нему добавляется счётчик.
     */
    fun uniqueProfileId(base: String): String {
        if (profiles.none { it.id == base }) return base
        var index = 2
        while (profiles.any { it.id == "$base-$index" }) index++
        return "$base-$index"
    }

    companion object {
        /** Настройки по умолчанию: Material 3 и Crystal с заводскими параметрами. */
        val Default = ThemeSettings()
    }
}