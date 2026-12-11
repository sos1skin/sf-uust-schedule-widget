package ru.uust.vr11.schedule.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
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
    // Прозрачность панели: 100 — совсем прозрачно.
    //
    // Нижняя граница — 0,80, и это посчитано, а не выбрано на глаз. Виджет
    // лежит на обоях, а RemoteViews не размывает фон, поэтому контраст зависит
    // от картинки под ним. При прежней границе 0,40 на белых обоях подложка
    // выходила `#B5B7BB`, и светлый текст на ней давал 2,2:1 — виджет
    // становился нечитаемым именно у тех, у кого светлые обои, то есть у
    // большинства. 0,80 держит 7,6:1 для основного текста и 4,7:1 для
    // второстепенного на самом светлом обоях и 15:1 на чёрных.
    val density = (1f - glass.transparencyFor(GlassLevel.PANEL)) *
        settings.opacityFactor.coerceIn(0.2f, 1f)
    val alpha = (0.80f + density * 0.15f).coerceIn(0.80f, 0.95f)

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
        // Второстепенный текст в стекле светлее, чем в Material 3, и это не
        // вкусовое решение. Виджет лежит на обоях, которые мы не контролируем:
        // на белых обоях подложка получается `#3D4046`, а внутренняя карточка
        // поверх неё — `#4D4F55`. Прежний `#B8BFCB` давал на ней 4,4:1, то есть
        // впритык и ниже порога. `#CED3DB` держит 5,5:1 на карточке и 5,4:1 на
        // подложке в самом худшем случае и остаётся заметно тише основного
        // текста (9,1:1).
        onSurfaceVariant = if (dark) Color(0xFFCED3DB) else Color(0xFF4A5464),
        muted = if (dark) Color(0xFFCED3DB) else Color(0xFF7A8494),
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
 * Здесь читаются ровно те же ресурсы, поэтому расхождение невозможно по
 * построению: и виджет, и превью вызывают эту функцию.
 *
 * @param dark нужен ли тёмный вариант. Передаётся явно, а не берётся из
 *   конфигурации: на экране оформления схему предпросмотра можно переключить
 *   независимо от системной, и она должна соблюдаться.
 */
private fun systemWidgetPalette(context: Context, dark: Boolean): WidgetPalette {
    // До Android 12 системных ролей Material You не существует. Glance в этом
    // случае берёт собственные константы из своих `values`/`values-night` —
    // повторяем их, иначе на старых версиях виджет и превью разошлись бы.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return if (dark) GlanceBaselineDark else GlanceBaselineLight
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

/**
 * Базовые цвета Material 3 на Android ниже 12 — те же, что Glance держит в
 * собственных ресурсах. Повторяются здесь потому, что `system_*` появились
 * только в API 31.
 */
private val GlanceBaselineLight = WidgetPalette(
    background = Color(0xFFE0F3FF),
    surface = Color(0xFFFFFBFE),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454F),
    primary = Color(0xFF6750A4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    outlineVariant = Color(0xFF79747E),
)

private val GlanceBaselineDark = WidgetPalette(
    background = Color(0xFF20333D),
    surface = Color(0xFF1C1B1F),
    onSurface = Color(0xFFE6E1E5),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4D0),
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    outlineVariant = Color(0xFF938F99),
)