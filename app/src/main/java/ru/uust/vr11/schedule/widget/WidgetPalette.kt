package ru.uust.vr11.schedule.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import ru.uust.vr11.schedule.model.WidgetFinish
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.model.glass.GlassSettings

/**
 * Готовые цвета для отрисовки виджета.
 *
 * Палитра собирается один раз: для системной темы цвета Material You берутся
 * из тех же ресурсов платформы, что читает Glance, для светлой и тёмной — из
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
    val smoke: WidgetSmoke? = null,
) {
    /** Включён ли стеклянный режим. */
    val isGlass: Boolean get() = glass != null || smoke != null
}

/** Минимальная плотность под текстом у дымчатой поверхности. */
data class WidgetSmoke(val readingOpacity: Float)

/** Закреплённые варианты не наследуют оттенки обоев и не навязывают синий. */
private val LightPalette = WidgetPalette(
    background = Color(0xFFFAF9F6),
    surface = Color(0xFFFAF9F6),
    onSurface = Color(0xFF1A1A18),
    surfaceVariant = Color(0xFFECEAE4),
    onSurfaceVariant = Color(0xFF484743),
    primary = Color(0xFF393832),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2DFD5),
    onPrimaryContainer = Color(0xFF24231D),
    secondaryContainer = Color(0xFFEDEAE3),
    onSecondaryContainer = Color(0xFF30302D),
    outlineVariant = Color(0xFF74716B),
)

private val DarkPalette = WidgetPalette(
    background = Color(0xFF1B1A18),
    surface = Color(0xFF1B1A18),
    onSurface = Color(0xFFF4F2ED),
    surfaceVariant = Color(0xFF36332F),
    onSurfaceVariant = Color(0xFFCCC8C0),
    primary = Color(0xFFE3DED2),
    onPrimary = Color(0xFF2A2822),
    primaryContainer = Color(0xFF49443E),
    onPrimaryContainer = Color(0xFFF4F2ED),
    secondaryContainer = Color(0xFF373530),
    onSecondaryContainer = Color(0xFFF1EEE5),
    outlineVariant = Color(0xFF939089),
)

/** Прозрачность обводки в оформлении Material 3. */
const val M3_BORDER_ALPHA = 0.25f

/**
 * Палитра с учётом выбранной темы, прозрачности фона и оформления приложения.
 *
 * Чистая функция: системные цвета читаются из ресурсов платформы, а не из
 * композиции. Это важно для предпросмотра — он должен считать ту же палитру,
 * что и виджет, не находясь внутри Glance-дерева.
 *
 * @param settings настройки внешнего вида виджета
 * @param context контекст для разрешения цветов Material You
 * @param glass параметры Liquid Glass; `null` — оформление Material 3
 */
fun widgetPalette(
    settings: WidgetSettings,
    context: Context,
    glass: GlassSettings? = null,
): WidgetPalette = paletteWithAppearance(
    base = baseWidgetPalette(settings.theme, systemWidgetPalette(context, isNightMode(context))),
    settings = settings,
    glass = glass,
)

/**
 * Та же палитра, но с явно заданной схемой — для предпросмотра.
 *
 * Нужна потому, что предпросмотр умеет показывать светлый вариант в тёмной
 * системе: переключатель схемы на экране оформления задаёт `dark` сам, а
 * `isNightMode(context)` вернул бы системное значение и переключатель не
 * работал бы.
 *
 * @param dark какая схема подставляется для [WidgetTheme.SYSTEM]
 */
fun widgetPaletteForPreview(
    settings: WidgetSettings,
    context: Context,
    dark: Boolean,
    glass: GlassSettings? = null,
): WidgetPalette = paletteWithAppearance(
    base = baseWidgetPalette(settings.theme, systemWidgetPalette(context, dark)),
    settings = settings,
    glass = glass,
)

/**
 * Базовая палитра выбранной темы виджета — без прозрачности и стекла.
 *
 * @param theme выбранная пользователем тема виджета
 * @param system палитра Material You: нужна только для [WidgetTheme.SYSTEM]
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
 * Общие исходные цвета для виджета и миниатюры. Полупрозрачные слои
 * смешиваются с той подложкой, над которой их отображает хост.
 */
fun paletteWithAppearance(
    base: WidgetPalette,
    settings: WidgetSettings,
    glass: GlassSettings? = null,
): WidgetPalette {
    if (settings.finish == WidgetFinish.FROSTED_SMOKE) return base.toSmokePalette(settings)
    // Liquid Glass добавляет настройки материала к плотности виджета.
    if (glass != null) return base.toGlassPalette(settings, glass)

    val alpha = settings.opacityFactor
    return base.copy(
        background = if (alpha >= 1f) base.background else base.background.copy(alpha = alpha),
        cardFill = base.surfaceVariant.copy(alpha = 0.6f),
        cardBorder = base.outlineVariant.copy(alpha = M3_BORDER_ALPHA),
        glass = null,
    )
}

/** Neutral smoke over the real background; never samples the user's wallpaper. */
private fun WidgetPalette.toSmokePalette(settings: WidgetSettings): WidgetPalette {
    val dark = luminance(onSurface) > 0.5f
    val density = settings.smokeOpacity.coerceIn(20, 100) / 100f
    // Даже при 20% текст остаётся на мягкой защитной дымке. Пустые зоны
    // используют выбранную плотность и заметнее пропускают реальные обои.
    val reading = maxOf(density, 0.59f + 0.20f * density)
    val neutral = if (dark) Color(0xFF171613) else Color(0xFFF5F4F0)
    val ink = if (dark) Color(0xFFFBFAF7) else Color(0xFF181815)
    val secondaryInk = if (dark) Color(0xFFF0EDE7) else Color(0xFF292821)
    val chip = if (dark) Color(0xFF2E2B27) else Color(0xFFE6E3DE)
    return copy(
        background = neutral.copy(alpha = density),
        surface = neutral.copy(alpha = reading),
        onSurface = ink,
        surfaceVariant = Color.Transparent,
        onSurfaceVariant = secondaryInk,
        primary = ink,
        onPrimary = neutral,
        primaryContainer = chip,
        onPrimaryContainer = ink,
        secondaryContainer = chip,
        onSecondaryContainer = ink,
        outlineVariant = if (dark) Color.White.copy(alpha = 0.17f) else Color.White.copy(alpha = 0.28f),
        muted = secondaryInk,
        cardFill = Color.Transparent,
        cardBorder = Color.Transparent,
        glass = null,
        smoke = WidgetSmoke(reading),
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
    // Под RemoteViews нет размытия обоев. Даже при максимальной
    // прозрачности нейтральная подложка должна отделять текст от обоев.
    val widgetDensity = ((settings.opacityFactor - 0.2f) / 0.8f).coerceIn(0f, 1f)
    val glassDensity = 1f - glass.transparencyFor(GlassLevel.PANEL)
    val alpha = 0.86f + 0.14f * widgetDensity * (0.60f + 0.40f * glassDensity)

    val dark = luminance(onSurface) > 0.5f
    val tint = Color(glass.tintFor(GlassLevel.PANEL))
    val tintAmount = (glass.tintAmount * (0.35f + glass.tintSaturation / 100f * 0.45f))
        .coerceIn(0f, 0.12f)
    val highlightColor = Color(glass.lightColor)

    // Подложка почти нейтральная: тёмное стекло — чуть светлее чёрного, светлое —
    // чуть плотнее белого. Оттенок материала добавляет только характер.
    val surfaceBase = if (dark) Color(0xFF1D1C19) else Color(0xFFFAF8F3)
    val blended = blend(surfaceBase, tint, tintAmount)

    // Кромка одна: белая с прозрачностью из настроек, но не ярче 45 % — иначе
    // на тёмных обоях она читается как рамка, а не как край стекла.
    val borderAlpha = (glass.borderOpacity / 100f).coerceIn(0f, 1f) * 0.45f

    val ink = if (dark) Color(0xFFFAF8F3) else Color(0xFF211F1B)
    val secondaryInk = if (dark) Color(0xFFE8E4DA) else Color(0xFF49463F)
    val accent = if (dark) Color(0xFFFAF8F3) else Color(0xFF393731)
    val accentInk = if (dark) Color(0xFF211F1B) else Color(0xFFFAF8F3)

    // Не наследуем динамические Material You роли в режиме стекла.
    return copy(
        background = blended.copy(alpha = alpha),
        surface = blended,
        surfaceVariant = if (dark) Color(0xFF36342F) else Color(0xFFEDEAE3),
        onSurface = ink,
        onSurfaceVariant = secondaryInk,
        muted = secondaryInk,
        primary = accent,
        onPrimary = accentInk,
        primaryContainer = if (dark) Color(0xFF49463F) else Color(0xFFE9E5DC),
        onPrimaryContainer = ink,
        secondaryContainer = if (dark) Color(0xFF3B3832) else Color(0xFFF1EEE7),
        onSecondaryContainer = ink,
        cardFill = if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFF211F1B).copy(alpha = 0.035f),
        outlineVariant = highlightColor.copy(alpha = borderAlpha),
        cardBorder = Color.Transparent,
        highlight = highlightColor,
        glass = glass,
    )
}

/**
 * Линейное смешивание: [fraction] — доля [over].
 */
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

/**
 * Системная палитра Material You — из тех же ресурсов платформы, что читает Glance.
 *
 * Виджет на рабочем столе берёт цвета не из схемы приложения, а из обоев: Glance
 * по умолчанию подставляет `DynamicThemeColorProviders`, а те разрешаются в
 * `@android:color/system_accent1_*` и `system_neutral*`. Предпросмотр раньше
 * строился по `MaterialTheme.colorScheme` — то есть по схеме приложения, — и при
 * теме виджета «как в системе» показывал не то, что окажется на обоях: другой
 * акцент, другой фон, другая подложка.
 *
 * Виджет и превью читают одинаковые ресурсы для одной конфигурации.
 *
 * @param dark нужен ли тёмный вариант. Передаётся явно, а не берётся из
 *   конфигурации: на экране оформления схему предпросмотра можно переключить
 *   независимо от системной, и она должна соблюдаться.
 */
private fun systemWidgetPalette(context: Context, dark: Boolean): WidgetPalette {
    // Android до 12 не публикует роли Material You. Для обеих поверхностей
    // берём ту же нейтральную схему, что и при закреплении светлой или тёмной.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return if (dark) DarkPalette else LightPalette
    }

    // День и ночь различаются не квалификатором конфигурации, а самим
    // ресурсом: у Glance в `values-v31` стоит `system_accent1_600`, а в
    // `values-night-v31` — `system_accent1_200`. Поэтому вариант выбирается
    // здесь явно, и тёмное превью при светлой системе покажет тёмные цвета.
    fun color(id: Int): Color = Color(ContextCompat.getColor(context, id))

    return WidgetPalette(
        // Подложка виджета у Glance — отдельная роль `widgetBackground`
        // (`system_accent2_50` днём и `system_accent2_800` ночью), а не
        // `background`. Разница заметна: на светлой теме подложка голубоватая,
        // и превью с `background` выглядело серым рядом с виджетом.
        background = color(android.R.color.system_accent2_50.orNight(dark, night = android.R.color.system_accent2_800)),
        surface = color(android.R.color.system_neutral1_10.orNight(dark, night = android.R.color.system_neutral1_900)),
        onSurface = color(android.R.color.system_neutral1_900.orNight(dark, night = android.R.color.system_neutral1_100)),
        surfaceVariant = color(android.R.color.system_neutral2_100.orNight(dark, night = android.R.color.system_neutral2_700)),
        onSurfaceVariant = color(android.R.color.system_neutral2_700.orNight(dark, night = android.R.color.system_neutral2_200)),
        primary = color(android.R.color.system_accent1_600.orNight(dark, night = android.R.color.system_accent1_200)),
        onPrimary = color(android.R.color.system_accent1_0.orNight(dark, night = android.R.color.system_accent1_800)),
        primaryContainer = color(android.R.color.system_accent1_100.orNight(dark, night = android.R.color.system_accent1_700)),
        onPrimaryContainer = color(android.R.color.system_accent1_900.orNight(dark, night = android.R.color.system_accent1_100)),
        secondaryContainer = color(android.R.color.system_accent2_100.orNight(dark, night = android.R.color.system_accent2_700)),
        onSecondaryContainer = color(android.R.color.system_accent2_900.orNight(dark, night = android.R.color.system_accent2_100)),
        // Glance не отдаёт outlineVariant — берём ближайший системный контур.
        outlineVariant = color(android.R.color.system_neutral2_500.orNight(dark, night = android.R.color.system_neutral2_400)),
    )
}

/** Выбор дневного или ночного ресурса по флагу [dark]. */
private fun Int.orNight(dark: Boolean, night: Int): Int = if (dark) night else this

/** Тёмная ли система — для виджета, который живёт вне композиции приложения. */
private fun isNightMode(context: Context): Boolean =
    (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
