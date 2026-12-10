package ru.uust.vr11.schedule.widget

import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings

/**
 * Оформление виджета, посчитанное из темы приложения.
 *
 * @param glass параметры стекла, если активен Liquid Glass; `null` — Material 3
 */
data class WidgetAppearance(
    val glass: GlassSettings? = null,
) {
    /** Включён ли стеклянный режим. */
    val isGlass: Boolean get() = glass != null
}

/**
 * Считает оформление виджета по глобальной теме приложения.
 *
 * Чистая функция: её использует и отрисовка виджета, и тесты, поэтому виджет
 * и приложение не могут разойтись по оформлению — оба читают одну и ту же
 * запись из DataStore.
 */
fun resolveWidgetAppearance(theme: ThemeSettings): WidgetAppearance = WidgetAppearance(
    glass = if (theme.mode == AppThemeMode.LIQUID_GLASS) theme.glass else null,
)