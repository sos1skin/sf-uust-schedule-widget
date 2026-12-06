package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceTheme
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme

/**
 * Готовые цвета для отрисовки виджета.
 *
 * Палитра собирается один раз: для системной темы цвета Material You берутся
 * из [GlanceTheme] и разрешаются в обычные [Color] через переданный [context],
 * для светлой и тёмной — из собственных констант. Фон уже содержит
 * нужную прозрачность.
 */
data class WidgetPalette(
    val background: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    /** Цвет тонких обводок: рамка виджета и внутренних карточек. */
    val outlineVariant: Color,
)

/** Светлая палитра — читаемая на любых обоях. */
private val LightPalette = WidgetPalette(
    background = Color(0xFFFDFCFF),
    surface = Color(0xFFFDFCFF),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE7E8EC),
    onSurfaceVariant = Color(0xFF44474E),
    primary = Color(0xFF1F6FEB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7E4FF),
    onPrimaryContainer = Color(0xFF001B3D),
    secondaryContainer = Color(0xFFDCE3F0),
    onSecondaryContainer = Color(0xFF1A1C1E),
    outlineVariant = Color(0xFF74777F),
)

/** Тёмная палитра. */
private val DarkPalette = WidgetPalette(
    background = Color(0xFF16181C),
    surface = Color(0xFF16181C),
    onSurface = Color(0xFFE3E2E6),
    surfaceVariant = Color(0xFF2A2D33),
    onSurfaceVariant = Color(0xFFB6BAC4),
    primary = Color(0xFFA9C7FF),
    onPrimary = Color(0xFF003063),
    primaryContainer = Color(0xFF00468C),
    onPrimaryContainer = Color(0xFFD7E4FF),
    secondaryContainer = Color(0xFF3A3F47),
    onSecondaryContainer = Color(0xFFE3E2E6),
    outlineVariant = Color(0xFF8E9199),
)

/**
 * Палитра с учётом выбранной темы и прозрачности фона.
 *
 * @param settings настройки внешнего вида
 * @param context контекст для разрешения цветов Material You;
 *   должен вызываться внутри [GlanceTheme]
 */
@androidx.compose.runtime.Composable
fun widgetPalette(settings: WidgetSettings, context: Context): WidgetPalette {
    val base = when (settings.theme) {
        WidgetTheme.LIGHT -> LightPalette
        WidgetTheme.DARK -> DarkPalette
        WidgetTheme.SYSTEM -> systemPalette(context)
    }

    val alpha = settings.opacityFactor
    return if (alpha >= 1f) base else base.copy(background = base.background.copy(alpha = alpha))
}

/** Материал You: цвета берём у GlanceTheme и превращаем в обычные [Color]. */
@androidx.compose.runtime.Composable
private fun systemPalette(context: Context): WidgetPalette {
    val scheme = GlanceTheme.colors

    return WidgetPalette(
        background = scheme.widgetBackground.getColor(context),
        surface = scheme.surface.getColor(context),
        onSurface = scheme.onSurface.getColor(context),
        surfaceVariant = scheme.surfaceVariant.getColor(context),
        onSurfaceVariant = scheme.onSurfaceVariant.getColor(context),
        primary = scheme.primary.getColor(context),
        onPrimary = scheme.onPrimary.getColor(context),
        primaryContainer = scheme.primaryContainer.getColor(context),
        onPrimaryContainer = scheme.onPrimaryContainer.getColor(context),
        secondaryContainer = scheme.secondaryContainer.getColor(context),
        onSecondaryContainer = scheme.onSecondaryContainer.getColor(context),
        // Glance не отдаёт outlineVariant — берём ближайший системный контур.
        outlineVariant = scheme.outline.getColor(context),
    )
}
