package ru.uust.vr11.schedule.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings

/*
 * Оформление приложения.
 *
 * Здесь живут две темы и точка выбора между ними:
 *
 * - [AppTheme] — единственная точка входа. Смотрит на сохранённый режим и
 *   включает либо существующую тему Material 3, либо Liquid Glass.
 * - [ScheduleTheme] — существующее оформление. Не изменено: те же цветовые
 *   схемы, тот же Material You на Android 12+.
 * - [GlassTheme] — параметры стекла и фон, доступные компонентам через
 *   [LocalGlassTheme].
 *
 * Экраны не ветвятся по теме: они используют `GlassCard`, `GlassButton` и
 * другие компоненты из `ui.glass`, а те сами решают, как выглядеть.
 */

// ---- Material 3: существующее оформление, без изменений ----

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6FEB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E4FF),
    onPrimaryContainer = Color(0xFF001B3D),
    background = Color(0xFFFBFBFC),
    onBackground = Color(0xFF111114),
    surface = Color(0xFFFBFBFC),
    onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFEFEFF2),
    onSurfaceVariant = Color(0xFF5A5A61),
    // Приподнятые поверхности задаются явно: у `lightColorScheme` по умолчанию
    // они сиреневые из базовой палитры Material, и на нейтральном фоне
    // выглядели посторонними. Навбар и невыбранный день берут именно их.
    surfaceContainer = Color(0xFFEFEFF2),
    surfaceContainerHigh = Color(0xFFF4F4F7),
    surfaceContainerHighest = Color(0xFFF4F4F7),
    outlineVariant = Color(0xFFC9CFDA),
)

/**
 * Тёмная схема без обоев.
 *
 * Фон — чистый чёрный: на OLED он не просто «темнее», а физически не светится,
 * и экран с расписанием выглядит как системное приложение. Карточки на шаг
 * светлее фона, иначе они сливаются с ним в одно чёрное поле.
 */
private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C7FF),
    onPrimary = Color(0xFF003063),
    primaryContainer = Color(0xFF00468C),
    onPrimaryContainer = Color(0xFFD7E4FF),
    background = OledBlack,
    onBackground = LabelWhite,
    surface = OledBlack,
    onSurface = LabelWhite,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = LabelGrey,
    surfaceContainer = GraphiteCard,
    surfaceContainerHigh = GraphiteRaised,
    surfaceContainerHighest = GraphiteRaised,
    outline = LabelGrey,
    outlineVariant = HairlineOnDark,
)

/**
 * Material You: на Android 12+ берём обои, иначе — собственные цвета.
 *
 * Акцент остаётся системным, а фон, поверхности и цвет текста заменяются на
 * собственные: динамическая схема даёт серо-фиолетовый фон `#1C1B1F`, и поверх
 * него чёрный интерфейс не собрать. Так баннер и переключатели подстраиваются
 * под обои, а остальное остаётся чёрным.
 */
@Composable
fun ScheduleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) {
                dynamicDarkColorScheme(context).oledDark()
            } else {
                dynamicLightColorScheme(context)
            }

        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(colorScheme = colorScheme, content = content)
}

/**
 * Накладывает чёрный фон и светлый текст на динамическую схему.
 *
 * Трогаем только роли фона и текста — `primary`, `primaryContainer` и прочие
 * акценты остаются из обоев: именно они делают баннер «системным».
 */
private fun ColorScheme.oledDark(): ColorScheme = copy(
    background = OledBlack,
    onBackground = LabelWhite,
    surface = OledBlack,
    onSurface = LabelWhite,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = LabelGrey,
    surfaceContainer = GraphiteCard,
    surfaceContainerHigh = GraphiteRaised,
    surfaceContainerHighest = GraphiteRaised,
    outlineVariant = HairlineOnDark,
    inverseSurface = LabelWhite,
    inverseOnSurface = OledBlack,
)

// ---- Liquid Glass ----

/**
 * Всё, что нужно стеклянным компонентам, в одном объекте.
 *
 * @param settings текущие параметры стекла
 * @param dark тёмная схема
 * @param backdrop палитра фона
 * @param blurRadiusPx радиус размытия фона в пикселях
 * @param animations включены ли анимации
 */
@Immutable
data class GlassTheme(
    val settings: GlassSettings,
    val dark: Boolean,
    val backdrop: GlassBackdropColors,
    val blurRadiusPx: Float,
    val animations: Boolean,
) {
    /** Скругление элемента роли из настроек геометрии. */
    fun cornerFor(level: GlassLevel): Dp = settings.cornerFor(level).dp

    /** Параметры отрисовки стекла для элемента роли. */
    fun paintFor(level: GlassLevel, backdrop: BlurredBackdrop?) = GlassPaint(
        settings = settings,
        level = level,
        dark = dark,
        backdrop = if (settings.blurEnabled) backdrop else null,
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
 * Material 3 остаётся ровно тем же, чем был: [MaterialTheme] с той же цветовой
 * схемой. Liquid Glass добавляет поверх собственные цвета и контекст фона, а
 * экраны остаются общими — переключение темы не требует правок на каждом.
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
    val motion = rememberMotionPreference()

    CompositionLocalProvider(LocalMotionPreference provides motion) {
        when (theme.mode) {
            AppThemeMode.MATERIAL3 -> {
                ScheduleTheme(darkTheme = darkTheme) {
                    CompositionLocalProvider(LocalGlassTheme provides null) {
                        content()
                    }
                }
            }

            AppThemeMode.LIQUID_GLASS -> {
                val settings = theme.glass
                val backdrop = backdropColorsFor(settings, darkTheme)
                val density = LocalDensity.current
                val blurPx = with(density) {
                    settings.blurRadiusFor(GlassLevel.PANEL).dp.toPx()
                }

            val glass = GlassTheme(
                settings = settings,
                dark = darkTheme,
                backdrop = backdrop,
                blurRadiusPx = blurPx,
                // Движение включается только если его не выключили ни в
                // приложении, ни в системе.
                animations = settings.animations && !motion.reduceMotion,
            )

                MaterialTheme(colorScheme = glassScheme(settings, darkTheme)) {
                    CompositionLocalProvider(LocalGlassTheme provides glass) {
                        GlassBackdropHost(
                            colors = backdrop,
                            blurRadiusPx = blurPx,
                            paintBackdrop = paintBackdrop,
                        ) {
                            content()
                        }
                    }
                }
            }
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

/**
 * Цветовая схема стеклянной темы.
 *
 * Акцент выводится из оттенка материала, чтобы кнопки и выделения сочетались со
 * стеклом, а не спорили с ним. Оттенки стекла почти нейтральные (иначе оно
 * выглядит пластиком), поэтому для акцента насыщенность поднимается
 * принудительно: иначе бледно-голубой оттенок давал на тёмной схеме серый
 * баннер и серую выделенную карточку вместо цветного акцента.
 *
 * Подписи на акцентных заливках подбираются по яркости фона, а не задаются
 * константой. Оттенок выбирает пользователь, и «светлый текст на подложке»
 * верно только для половины палитры: на жёлтом, зелёном и бирюзовом акценте
 * светлая подпись давала 2,7–3,3:1 вместо требуемых 4,5:1.
 */
private fun glassScheme(settings: GlassSettings, dark: Boolean): ColorScheme {
    val tint = Color(settings.tint)
    // Насыщенность поднимается принудительно: оттенки стекла намеренно бледные,
    // и в роли акцента тот же цвет превращался в серый баннер. В светлой схеме
    // акцент обязан читаться как текст, поэтому яркость там ещё и ограничена.
    val accent = vivid(tint, dark = dark, asText = !dark, value = if (dark) 0.95f else 0.72f)
    // Подложка баннера — тот же тон, но глубокий и насыщенный. Просто затемнить
    // акцент нельзя: на чёрном фоне он давал стальную плиту вместо цвета,
    // поэтому насыщенность задаётся отдельно, а не выводится из яркости.
    val container = if (dark) deepAccent(tint) else lighten(accent, 0.60f)
    // Подписи не «белые по умолчанию», а посчитанные от каждого фона.
    val onAccent = readableOn(accent)
    val onContainer = readableOn(container)

    return if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            // Баннер и выделенная карточка лежат на чёрном фоне: подложка
            // плотная и цветная, текст на ней — контрастный к ней.
            primaryContainer = container,
            onPrimaryContainer = onContainer,
            secondary = accent,
            onSecondary = onAccent,
            secondaryContainer = GraphiteCard,
            onSecondaryContainer = LabelWhite,
            tertiary = Color(0xFFB8C7DC),
            // Стекло лежит на чёрном фоне: серый фон под ним читался бы как
            // второй слой и ломал ощущение прозрачности.
            surface = OledBlack,
            onSurface = LabelWhite,
            surfaceVariant = GraphiteCard,
            onSurfaceVariant = LabelGrey,
            surfaceContainer = GraphiteCard,
            surfaceContainerHigh = GraphiteRaised,
            surfaceContainerHighest = GraphiteRaised,
            outline = LabelGrey,
            outlineVariant = HairlineOnDark,
            background = OledBlack,
            onBackground = LabelWhite,
            error = Color(0xFFF2B8B5),
            onError = Color(0xFF601410),
            errorContainer = Color(0xFF8C1D18),
            onErrorContainer = Color(0xFFF9DEDC),
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = lighten(accent, 0.60f),
            onPrimaryContainer = readableOn(lighten(accent, 0.60f)),
            secondary = darken(accent, 0.15f),
            onSecondary = readableOn(darken(accent, 0.15f)),
            secondaryContainer = Color(0xFFDCE3F0),
            onSecondaryContainer = Color(0xFF1A1C1E),
            tertiary = Color(0xFF4F6C8F),
            surface = Color(0xFFF7FAFF),
            onSurface = Color(0xFF11151C),
            surfaceVariant = Color(0xFFE3E9F4),
            onSurfaceVariant = Color(0xFF5A5A61),
            // Поверхности приподнятого слоя задаются явно: значения по умолчанию
            // у `lightColorScheme` — сиреневые из базовой темы Material, и на
            // голубом фоне они читались чужими пятнами.
            surfaceContainer = Color(0xFFE9EFFA),
            surfaceContainerHigh = Color(0xFFF4F7FD),
            surfaceContainerHighest = Color(0xFFF4F7FD),
            outline = Color(0xFF74777F),
            outlineVariant = Color(0xFFC9CFDA),
            background = Color(0xFFEEF3FC),
            onBackground = Color(0xFF11151C),
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B),
        )
    }
}

/** Светлая подпись для тёмных заливок. Не чистый белый: на цвете он «звенит». */
private val LabelLight = Color(0xFFF2F6FF)

/** Тёмная подпись для светлых заливок: тот же тон, что и основной текст. */
private val LabelDark = Color(0xFF0A1422)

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
    return if (light >= dark) LabelLight else LabelDark
}

/** Относительная яркость по WCAG. */
private fun luminanceOf(color: Color): Float {
    fun channel(c: Float): Float =
        if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).let { it * it * it * it }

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
        fraction += 0.02f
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

/**
 * Приводит оттенок стекла к пригодному для акцента виду.
 *
 * У стекла оттенки намеренно бледные: насыщенный цвет читается как пластик.
 * В роли акцента тот же цвет превращается в серый, поэтому насыщенность
 * задаётся здесь заново — тон (hue) при этом сохраняется, и акцент остаётся в
 * гамме выбранного материала.
 *
 * Яркость подбирается не «на глаз», а по назначению цвета. В тёмной схеме
 * акцент почти всегда лежит под подписью — он обязан её удержать. В светлой он
 * чаще сам работает как текст (ссылки, выбранный пункт, чип), и жёлтый акцент
 * на светлой карточке даёт 1,7:1: такой цвет есть в палитре, но текстом он быть
 * не может. Поэтому в светлой схеме яркость опускается до тех пор, пока акцент
 * не станет читаемым **на самой тёмной из светлых поверхностей**.
 *
 * @param dark тёмная схема: акцент должен быть ярким, а не глубоким
 * @param asText светлая схема: акцент будет использован как текст
 * @param value желаемая яркость; может быть понижена ради контраста
 */
private fun vivid(
    color: Color,
    dark: Boolean,
    asText: Boolean = false,
    value: Float = if (dark) 0.95f else 0.72f,
): Color {
    val hue = hueOf(color) ?: return if (dark) Color(0xFFA9C7FF) else Color(0xFF1F6FEB)
    val saturation = if (dark) 0.52f else 0.68f

    if (dark) {
        // Тёмная схема: акцент — заливка, подпись подбирается по readableOn. Достаточно
        // удержать вменяемую яркость, чтобы подпись вообще нашлась.
        return Color.hsv(hue, saturation, value.coerceIn(0f, 1f))
    }

    if (!asText) return Color.hsv(hue, saturation, value.coerceIn(0f, 1f))

    // Светлая схема, акцент как текст: опускаем яркость до 4,5:1 на самой
    // тёмной светлой поверхности. Шаг 0,02 — чтобы цвет не «прыгал» между
    // соседними оттенками при перетаскивании ползунка.
    var v = value.coerceIn(0f, 1f)
    while (v > 0.10f) {
        val candidate = Color.hsv(hue, saturation, v)
        if (contrastRatio(candidate, LightSurfaceFloor) >= 4.5f) return candidate
        v -= 0.02f
    }
    return Color.hsv(hue, saturation, 0.10f)
}

/** Самая тёмная из светлых поверхностей: по ней проверяется акцент-текст. */
private val LightSurfaceFloor = Color(0xFFE3E9F4)

/**
 * Глубокий оттенок для подложек: баннер, выделенная карточка.
 *
 * Затемнённый яркий акцент на чёрном фоне не даёт цвета — получается стальная
 * плита. Поэтому здесь высокая насыщенность и низкая яркость: тон остаётся
 * узнаваемым, а подложка — цветной, а не серой.
 *
 * Яркость ограничена сверху так, чтобы на подложке удержалась подпись.
 * Оттенок выбирает пользователь, и «тёмно-синий с белым текстом» — верно только
 * для половины палитры: на жёлтом (#99991F) белая подпись даёт 2,7:1, на
 * зелёном — 3,3:1. Предел считается один раз на тон, при разборе настроек, и
 * поэтому не стоит ничего в кадре.
 */
private fun deepAccent(color: Color): Color {
    val hue = hueOf(color) ?: return Color(0xFF1B3F73)

    var v = 0.60f
    while (v > 0.25f) {
        val candidate = Color.hsv(hue, 0.80f, v)
        if (maxOf(
                contrastRatio(LabelLight, candidate),
                contrastRatio(LabelDark, candidate),
            ) >= 4.5f
        ) {
            return candidate
        }
        v -= 0.02f
    }
    return Color.hsv(hue, 0.80f, 0.25f)
}

/** Тон цвета в градусах или `null`, если цвет серый и тона у него нет. */
private fun hueOf(color: Color): Float? {
    val max = maxOf(color.red, color.green, color.blue)
    val min = minOf(color.red, color.green, color.blue)
    val delta = max - min

    if (delta < 0.02f || max <= 0f) return null

    return when (max) {
        color.red -> 60f * (((color.green - color.blue) / delta) % 6f)
        color.green -> 60f * ((color.blue - color.red) / delta + 2f)
        else -> 60f * ((color.red - color.green) / delta + 4f)
    }.let { if (it < 0f) it + 360f else it }
}

/** Осветляет цвет в сторону белого. */
internal fun lighten(color: Color, amount: Float): Color = mix(color, Color.White, amount)

/** Затемняет цвет в сторону чёрного. */
internal fun darken(color: Color, amount: Float): Color = mix(color, Color.Black, amount)