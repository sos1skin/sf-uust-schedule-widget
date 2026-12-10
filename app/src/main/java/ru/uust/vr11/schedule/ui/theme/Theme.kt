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
    onBackground = TextPrimary,
    surface = OledBlack,
    onSurface = TextPrimary,
    surfaceVariant = CardGraphite,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = CardGraphite,
    surfaceContainerHigh = NavBarGraphite,
    surfaceContainerHighest = NavBarGraphite,
    outline = TextSecondary,
    outlineVariant = DividerLight,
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
    onBackground = TextPrimary,
    surface = OledBlack,
    onSurface = TextPrimary,
    surfaceVariant = CardGraphite,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = CardGraphite,
    surfaceContainerHigh = NavBarGraphite,
    surfaceContainerHighest = NavBarGraphite,
    outlineVariant = DividerLight,
    inverseSurface = TextPrimary,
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
 * @param theme настройки оформления из DataStore
 * @param darkTheme тёмная схема; по умолчанию системная
 */
@Composable
fun AppTheme(
    theme: ThemeSettings,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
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
                animations = settings.animations,
            )

            MaterialTheme(colorScheme = glassScheme(settings, darkTheme)) {
                CompositionLocalProvider(LocalGlassTheme provides glass) {
                    GlassBackdropHost(
                        colors = backdrop,
                        blurRadiusPx = blurPx,
                    ) {
                        content()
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
 */
@Composable
fun PreviewTheme(
    settings: GlassSettings,
    dark: Boolean,
    forceGlass: Boolean = true,
    content: @Composable () -> Unit,
) {
    AppTheme(
        theme = ThemeSettings(
            mode = if (forceGlass) AppThemeMode.LIQUID_GLASS else AppThemeMode.MATERIAL3,
            glass = settings,
        ),
        darkTheme = dark,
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
 */
private fun glassScheme(settings: GlassSettings, dark: Boolean): ColorScheme {
    val tint = Color(settings.tint)
    // Насыщенность поднимается принудительно: оттенки стекла намеренно бледные,
    // и в роли акцента тот же цвет превращался в серый баннер.
    val accent = vivid(tint, dark = dark)
    // Подложка баннера — тот же тон, но глубокий и насыщенный. Просто затемнить
    // акцент нельзя: на чёрном фоне он давал стальную плиту вместо цвета,
    // поэтому насыщенность задаётся отдельно, а не выводится из яркости.
    val container = if (dark) deepAccent(tint) else lighten(accent, 0.60f)

    return if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF04121F),
            // Баннер и выделенная карточка лежат на чёрном фоне: подложка
            // плотная и цветная, текст на ней — почти белый.
            primaryContainer = container,
            onPrimaryContainer = Color(0xFFEAF1FF),
            secondary = accent,
            onSecondary = Color(0xFF04121F),
            secondaryContainer = CardGraphite,
            onSecondaryContainer = TextPrimary,
            tertiary = Color(0xFFB8C7DC),
            // Стекло лежит на чёрном фоне: серый фон под ним читался бы как
            // второй слой и ломал ощущение прозрачности.
            surface = OledBlack,
            onSurface = TextPrimary,
            surfaceVariant = CardGraphite,
            onSurfaceVariant = TextSecondary,
            outline = TextSecondary,
            outlineVariant = DividerLight,
            background = OledBlack,
            onBackground = TextPrimary,
            error = Color(0xFFF2B8B5),
            onError = Color(0xFF601410),
            errorContainer = Color(0xFF8C1D18),
            onErrorContainer = Color(0xFFF9DEDC),
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = lighten(accent, 0.60f),
            onPrimaryContainer = Color(0xFF0A1B2E),
            secondary = darken(accent, 0.15f),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFDCE3F0),
            onSecondaryContainer = Color(0xFF1A1C1E),
            tertiary = Color(0xFF4F6C8F),
            surface = Color(0xFFF7FAFF),
            onSurface = Color(0xFF11151C),
            surfaceVariant = Color(0xFFE3E9F4),
            onSurfaceVariant = Color(0xFF5A5A61),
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

/**
 * Приводит оттенок стекла к пригодному для акцента виду.
 *
 * У стекла оттенки намеренно бледные: насыщенный цвет читается как пластик.
 * В роли акцента тот же цвет превращается в серый, поэтому насыщенность
 * задаётся здесь заново — тон (hue) при этом сохраняется, и акцент остаётся в
 * гамме выбранного материала.
 *
 * @param dark тёмная схема: акцент должен быть ярким, а не глубоким
 * @param value яркость результата
 */
private fun vivid(color: Color, dark: Boolean, value: Float = if (dark) 0.95f else 0.72f): Color {
    val hue = hueOf(color) ?: return if (dark) Color(0xFFA9C7FF) else Color(0xFF1F6FEB)
    val saturation = if (dark) 0.52f else 0.68f
    return Color.hsv(hue, saturation, value.coerceIn(0f, 1f))
}

/**
 * Глубокий оттенок для подложек: баннер, выделенная карточка.
 *
 * Затемнённый яркий акцент на чёрном фоне не даёт цвета — получается стальная
 * плита. Поэтому здесь высокая насыщенность и низкая яркость: тон остаётся
 * узнаваемым, а подложка — цветной, а не серой.
 */
private fun deepAccent(color: Color): Color {
    val hue = hueOf(color) ?: return Color(0xFF1B3F73)
    return Color.hsv(hue, 0.80f, 0.60f)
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