package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceTheme
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.model.glass.GlassSettings

/**
 * Готовые цвета для отрисовки виджета.
 *
 * Палитра собирается один раз: для системной темы цвета Material You берутся
 * из [GlanceTheme] и разрешаются в обычные [Color], для светлой и тёмной — из
 * собственных констант. Фон уже содержит нужную прозрачность.
 *
 * В оформлении Liquid Glass палитра получает прозрачность, оттенок и параметры
 * кромки из [GlassSettings]. Glance работает на RemoteViews и не умеет размывать
 * фон, поэтому стекло на рабочем столе строится из того, что система рисует
 * штатно: полупрозрачные слои, градиент блика и тонкая обводка. Размытие здесь
 * было бы имитацией — под виджетом обои, а не содержимое приложения.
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
    /** Цвет блика: верхняя светлая кромка «стекла». */
    val highlight: Color = Color.White,
    /** Приглушённый цвет для прошедших пар. */
    val muted: Color = onSurfaceVariant,
    /** Подложка внутренних карточек. */
    val cardFill: Color = surfaceVariant,
    /** Обводка внутренних карточек. */
    val cardBorder: Color = outlineVariant,
    /** Параметры Liquid Glass; `null` — оформление Material 3. */
    val glass: GlassSettings? = null,
) {
    /** Включён ли стеклянный режим. */
    val isGlass: Boolean get() = glass != null
}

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

/** Прозрачность обводки в оформлении Material 3. */
const val M3_BORDER_ALPHA = 0.25f

/**
 * Палитра с учётом выбранной темы, прозрачности фона и оформления приложения.
 *
 * @param settings настройки внешнего вида виджета
 * @param context контекст для разрешения цветов Material You;
 *   должен вызываться внутри [GlanceTheme]
 * @param glass параметры Liquid Glass; `null` — оформление Material 3
 */
@Composable
fun widgetPalette(
    settings: WidgetSettings,
    context: Context,
    glass: GlassSettings? = null,
): WidgetPalette = paletteWithAppearance(
    base = baseWidgetPalette(settings.theme, systemPalette(context)),
    settings = settings,
    glass = glass,
)

/**
 * Базовая палитра выбранной темы виджета — без прозрачности и стекла.
 *
 * @param theme выбранная пользователем тема виджета
 * @param system палитра Material You: нужна только для [WidgetTheme.SYSTEM],
 *   потому что её можно получить лишь внутри [GlanceTheme]
 */
fun baseWidgetPalette(theme: WidgetTheme, system: WidgetPalette): WidgetPalette =
    when (theme) {
        WidgetTheme.LIGHT -> LightPalette
        WidgetTheme.DARK -> DarkPalette
        WidgetTheme.SYSTEM -> system
    }

/**
 * Накладывает прозрачность и оформление на базовую палитру.
 *
 * Чистая функция — её использует и сам виджет, и превью настроек, поэтому
 * миниатюра в приложении не может разойтись с виджетом по цветам.
 */
fun paletteWithAppearance(
    base: WidgetPalette,
    settings: WidgetSettings,
    glass: GlassSettings? = null,
): WidgetPalette {
    // Liquid Glass задаёт прозрачность и оттенок сам: его значения приоритетнее
    // ползунка Material 3, иначе виджет не совпадёт с приложением.
    if (glass != null) return base.toGlassPalette(settings, glass)

    val alpha = settings.opacityFactor
    return base.copy(
        background = if (alpha >= 1f) base.background else base.background.copy(alpha = alpha),
        cardFill = base.surfaceVariant.copy(alpha = 0.6f),
        cardBorder = base.outlineVariant.copy(alpha = M3_BORDER_ALPHA),
        glass = null,
    )
}

/**
 * Переводит обычную палитру в стеклянную.
 *
 * Прозрачность берётся из настроек стекла для панели: виджет по площади
 * сопоставим с панелью, и именно её прозрачность пользователь настраивает
 * в предпросмотре. Значение ползунка Material 3 при этом сохраняется как
 * дополнительный множитель — уже выставленная прозрачность не теряется.
 *
 * Glance рисует только поверх обоев, без размытия, поэтому «стеклянность»
 * держится на двух вещах: почти нейтральной полупрозрачной подложке и одной
 * тонкой светлой кромке. Плотная цветная заливка здесь была бы ошибкой — она
 * превращает виджет в матовую пластиковую плитку.
 */
private fun WidgetPalette.toGlassPalette(
    settings: WidgetSettings,
    glass: GlassSettings,
): WidgetPalette {
    // Прозрачность панели: 100 — совсем прозрачно. Ниже 0.40 не опускаемся:
    // RemoteViews не размывает обои, и на пёстрой картинке текст пропадёт.
    val density = (1f - glass.transparencyFor(GlassLevel.PANEL)) *
        settings.opacityFactor.coerceIn(0.2f, 1f)
    val alpha = (0.40f + density * 0.55f).coerceIn(0.40f, 0.95f)

    val dark = luminance(onSurface) > 0.5f
    val tint = Color(glass.tintFor(GlassLevel.PANEL))
    val tintAmount = (glass.tintAmount * (0.35f + glass.tintSaturation / 100f * 0.45f))
        .coerceIn(0f, 0.28f)
    val highlightColor = Color(glass.lightColor)

    // Подложка почти нейтральная: тёмное стекло — чуть светлее чёрного, светлое —
    // чуть плотнее белого. Оттенок материала добавляет только характер.
    val surfaceBase = if (dark) Color(0xFF1B1E25) else Color(0xFFF8FAFF)
    val blended = blend(surfaceBase, tint, tintAmount)

    // Кромка одна: белая с прозрачностью из настроек, но не ярче 45 % — иначе
    // на тёмных обоях она читается как рамка, а не как край стекла.
    val borderAlpha = (0.12f + glass.borderOpacity / 100f * 0.33f).coerceIn(0.05f, 0.45f)

    return copy(
        background = blended.copy(alpha = alpha),
        surface = blended,
        // Внутренние карточки светлее подложки ровно настолько, чтобы отделиться.
        cardFill = if (dark) {
            Color.White.copy(alpha = 0.10f)
        } else {
            Color.White.copy(alpha = 0.55f)
        },
        onSurface = if (dark) Color(0xFFEDF0F6) else Color(0xFF11151C),
        onSurfaceVariant = if (dark) Color(0xFFB8BFCB) else Color(0xFF4A5464),
        muted = if (dark) Color(0xFF9AA3B1) else Color(0xFF7A8494),
        primary = blend(primary, tint, tintAmount * 0.3f),
        primaryContainer = blend(primaryContainer, tint, tintAmount * 0.4f),
        secondaryContainer = blend(secondaryContainer, tint, tintAmount * 0.3f),
        outlineVariant = highlightColor.copy(alpha = borderAlpha),
        cardBorder = Color.Transparent,
        highlight = highlightColor,
        glass = glass,
    )
}

/**
 * Палитра виджета из цветовой схемы Compose.
 *
 * Нужна превью настроек: оно рисуется обычным Compose, а не Glance, но должно
 * показывать те же цвета, что и виджет на рабочем столе. Поэтому базовая
 * палитра строится здесь же, а не копируется в экран настроек.
 *
 * @param scheme текущая схема Material 3
 * @param glass параметры Liquid Glass; `null` — оформление Material 3
 */
@Composable
fun widgetPaletteFromScheme(
    settings: WidgetSettings,
    scheme: ColorScheme,
    glass: GlassSettings? = null,
): WidgetPalette = paletteWithAppearance(
    base = baseWidgetPalette(
        theme = settings.theme,
        system = WidgetPalette(
            background = scheme.background,
            surface = scheme.surface,
            onSurface = scheme.onSurface,
            surfaceVariant = scheme.surfaceVariant,
            onSurfaceVariant = scheme.onSurfaceVariant,
            primary = scheme.primary,
            onPrimary = scheme.onPrimary,
            primaryContainer = scheme.primaryContainer,
            onPrimaryContainer = scheme.onPrimaryContainer,
            secondaryContainer = scheme.secondaryContainer,
            onSecondaryContainer = scheme.onSecondaryContainer,
            outlineVariant = scheme.outlineVariant,
        ),
    ),
    settings = settings,
    glass = glass,
)

/** Линейное смешивание: [fraction] — доля [over]. */
private fun blend(base: Color, over: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = base.red * (1f - f) + over.red * f,
        green = base.green * (1f - f) + over.green * f,
        blue = base.blue * (1f - f) + over.blue * f,
        alpha = base.alpha,
    )
}

/** Относительная яркость — по ней определяется, тёмная палитра или светлая. */
private fun luminance(color: Color): Float =
    0.299f * color.red + 0.587f * color.green + 0.114f * color.blue

/** Материал You: цвета берём у GlanceTheme и превращаем в обычные [Color]. */
@Composable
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