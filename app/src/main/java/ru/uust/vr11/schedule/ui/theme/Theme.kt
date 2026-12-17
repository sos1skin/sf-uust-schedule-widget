package ru.uust.vr11.schedule.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings
import kotlin.math.pow

/** Material 3 читает выбранную палитру Android 12+; более ранние версии нейтральны. */
internal fun androidColorScheme(context: Context, dark: Boolean) =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        journalColorScheme(dark)
    }

@Composable
private fun rememberAndroidColorScheme(dark: Boolean): ColorScheme {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration, dark) { androidColorScheme(context, dark) }
}
@Composable
fun ScheduleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = rememberAndroidColorScheme(darkTheme),
        typography = JournalTypography,
        shapes = JournalShapes,
        content = content,
    )
}

// ---- Liquid Glass ----

/**
 * Всё, что нужно стеклянным компонентам, в одном объекте.
 *
 * @param settings текущие параметры стекла
 * @param dark тёмная схема
 * @param backdrop палитра фона
 * @param animations включены ли анимации
 */
@Immutable
data class GlassTheme(
    val settings: GlassSettings,
    val dark: Boolean,
    val backdrop: GlassBackdropColors,
    val animations: Boolean,
) {
    /** Скругление элемента роли из настроек геометрии. */
    fun cornerFor(level: GlassLevel): Dp = settings.cornerFor(level).dp

    /** Параметры отрисовки стекла для элемента роли. */
    fun paintFor(level: GlassLevel, frame: GlassBackdropFrame) = GlassPaint(
        settings = settings,
        level = level,
        dark = dark,
        backdrop = frame.forLevel(level),
    )
}

/** Текущая стеклянная тема. В теме Material 3 равна `null`. */
val LocalGlassTheme = staticCompositionLocalOf<GlassTheme?> { null }

/** Доступ к оформлению из любого composable. */
object AppGlassTheme {

    /**
     * Текущая стеклянная тема.
     *
     * `null` в Material 3 — тогда компоненты рисуются обычными средствами.
     * Это единственный признак активной темы: отдельного «режима» не нужно,
     * и разойтись они не могут.
     */
    val current: GlassTheme?
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassTheme.current
}

/**
 * Корневая тема приложения.
 *
 * Обе темы разделяют типографику и сетку. Liquid Glass оставляет поверхности
 * нейтральными и использует системный акцент для навигации и действий.
 *
 * Системная настройка «убрать анимации» применяется здесь, один раз на всё
 * дерево: она гасит и переходы вкладок, и пружины чипов, и нажатия кнопок.
 * Раздавать её по компонентам пришлось бы в каждом, и рано или поздно где-то
 * забыли бы.
 *
 * @param theme настройки оформления из DataStore
 * @param darkTheme тёмная схема; по умолчанию системная
 */
@Composable
fun AppTheme(
    theme: ThemeSettings,
    darkTheme: Boolean = isSystemInDarkTheme(),
    paintBackdrop: Boolean = true,
    content: @Composable () -> Unit,
) {
    val systemMotion = rememberMotionPreference()
    val motion = systemMotion.copy(
        reduceMotion = systemMotion.reduceMotion || (theme.isGlass && !theme.glass.animations),
    )

    val system = rememberAndroidColorScheme(darkTheme)
    val glass = if (theme.isGlass) {
        GlassTheme(
            settings = theme.glass,
            dark = darkTheme,
            backdrop = backdropColorsFor(theme.glass, darkTheme),
            animations = !motion.reduceMotion,
        )
    } else {
        null
    }
    val blurRadii = if (glass == null) {
        GlassBlurRadii(0, 0, 0)
    } else {
        GlassBlurRadii.from(glass.settings, LocalDensity.current.density)
    }

    // Меняется материал, а не точка входа дочернего дерева. Иначе Compose
    // удалит состояние вкладки, прокрутки и открытых настроек при смене темы.
    CompositionLocalProvider(
        LocalMotionPreference provides motion,
        LocalGlassTheme provides glass,
    ) {
        MaterialTheme(
            colorScheme = if (glass != null) glassColorScheme(darkTheme, system) else system,
            typography = JournalTypography,
            shapes = JournalShapes,
        ) {
            GlassBackdropHost(
                colors = glass?.backdrop,
                radii = blurRadii,
                paintBackdrop = paintBackdrop,
                content = content,
            )
        }
    }
}

/**
 * Тема для экрана предпросмотра.
 *
 * Отдельный вход нужен, чтобы предпросмотр показывал и светлое, и тёмное
 * оформление независимо от системной темы — и при этом использовал те же
 * компоненты и тот же контекст фона, что и настоящее приложение, а не
 * отдельную имитацию.
 *
 * @param settings параметры стекла
 * @param dark какая схема показывается
 * @param forceGlass `true` — стекло, `false` — Material 3
 * @param paintBackdrop `false` — не заливать фон под содержимым
 */
@Composable
fun PreviewTheme(
    settings: GlassSettings,
    dark: Boolean,
    forceGlass: Boolean = true,
    paintBackdrop: Boolean = false,
    content: @Composable () -> Unit,
) {
    AppTheme(
        theme = ThemeSettings(
            mode = if (forceGlass) AppThemeMode.LIQUID_GLASS else AppThemeMode.MATERIAL3,
            glass = settings,
        ),
        darkTheme = dark,
        paintBackdrop = paintBackdrop,
        content = content,
    )
}

/** Светлая подпись для тёмных заливок. Не чистый белый: на цвете он «звенит». */
private val LabelLight = Color(0xFFFAFAFB)

/** Тёмная подпись для светлых заливок: тот же тон, что и основной текст. */
private val LabelDark = Color(0xFF19191A)

/**
 * Подпись, читаемая на произвольной заливке.
 *
 * Выбирается из двух полярных тонов по фактическому контрасту, поэтому правило
 * работает на любом оттенке, который выберет пользователь, а не только на
 * синем. Порог 4,5:1 — нижняя граница WCAG AA для обычного текста.
 */
internal fun readableOn(background: Color): Color {
    val light = contrastRatio(LabelLight, background)
    val dark = contrastRatio(LabelDark, background)
    if (maxOf(light, dark) >= 4.5f) {
        return if (light >= dark) LabelLight else LabelDark
    }
    // У мягкого белого и почти чёрного возможен узкий промежуток,
    // в котором не проходит ни один из них. Чистые тона закрывают его.
    return if (contrastRatio(Color.White, background) >= contrastRatio(Color.Black, background)) {
        Color.White
    } else {
        Color.Black
    }
}

/** Относительная яркость по WCAG. */
private fun luminanceOf(color: Color): Float {
    fun channel(c: Float): Float =
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

    return 0.2126f * channel(color.red) +
        0.7152f * channel(color.green) +
        0.0722f * channel(color.blue)
}

/** Контраст двух цветов по WCAG: от 1:1 до 21:1. */
internal fun contrastRatio(a: Color, b: Color): Float {
    val la = luminanceOf(a)
    val lb = luminanceOf(b)
    val hi = maxOf(la, lb)
    val lo = minOf(la, lb)
    return (hi + 0.05f) / (lo + 0.05f)
}

/**
 * Приглушённый текст, который всё ещё читается на заданном фоне.
 *
 * Приглушение делается не альфой, а подмешиванием: у альфы есть побочный
 * эффект — цвет начинает зависеть от того, что под ним окажется. На стекле под
 * подписью может быть и чёрный фон приложения, и светлое пятно акцента, и один
 * и тот же «серый на 85 %» даёт то 4,9:1, то 4,0:1.
 *
 * Функция только повышает контраст и никогда не понижает его: если исходный
 * цвет уже проходит порог, он возвращается без изменений. Иначе цвет подмешивается
 * к полярной подписи ровно настолько, чтобы дойти до 4,5:1 — то есть подпись
 * остаётся настолько тихой, насколько это возможно без потери читаемости.
 *
 * @param base желаемый цвет подписи
 * @param surface фактический фон под подписью
 */
internal fun readableMuted(base: Color, surface: Color): Color {
    if (contrastRatio(base, surface) >= 4.5f) return base

    val anchor = readableOn(surface)
    // Шаг 0,02: цвет меняется плавно, без заметных ступенек между соседними
    // значениями ползунка прозрачности.
    var fraction = 0f
    while (fraction < 1f) {
        fraction = (fraction + 0.02f).coerceAtMost(1f)
        val candidate = lerp(base, anchor, fraction)
        if (contrastRatio(candidate, surface) >= 4.5f) return candidate
    }
    return anchor
}

/** Линейное смешение двух цветов: `fraction = 0` — [from], `1` — [to]. */
private fun lerp(from: Color, to: Color, fraction: Float): Color = Color(
    red = from.red + (to.red - from.red) * fraction,
    green = from.green + (to.green - from.green) * fraction,
    blue = from.blue + (to.blue - from.blue) * fraction,
    alpha = from.alpha,
)

/**
 * Подпись, читаемая на заданной заливке, без потери её «служебности».
 *
 * [readableOn] отдаёт полярный тон; здесь он ещё и приглушается — но только до
 * той границы, где контраст остаётся 4,5:1. Смешивание идёт с фоном, а не
 * альфой: полупрозрачная подпись на стекле меняет контраст от кадра к кадру,
 * потому что под ней оказывается то чёрный фон, то пятно акцента.
 */
internal fun readableMutedOn(background: Color): Color {
    val base = readableOn(background)
    return readableMuted(base, background)
}

/** Осветляет цвет в сторону белого. */
internal fun lighten(color: Color, amount: Float): Color = mix(color, Color.White, amount)

/** Затемняет цвет в сторону чёрного. */
internal fun darken(color: Color, amount: Float): Color = mix(color, Color.Black, amount)
