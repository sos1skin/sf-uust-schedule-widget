package ru.uust.vr11.schedule.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.CardCorner
import ru.uust.vr11.schedule.ui.theme.GlassTheme
import ru.uust.vr11.schedule.ui.theme.LocalGlassBackdrop
import ru.uust.vr11.schedule.ui.theme.TextPrimary
import ru.uust.vr11.schedule.ui.theme.TextSecondary
import ru.uust.vr11.schedule.ui.theme.glass
import ru.uust.vr11.schedule.ui.theme.readableMuted
import ru.uust.vr11.schedule.ui.theme.rememberBackdropOffset
import ru.uust.vr11.schedule.ui.theme.trackBackdrop

/**
 * Переиспользуемые поверхности и контролы для двух тем.
 *
 * Каждый компонент сам решает, как выглядеть: в Material 3 он рисует привычный
 * `Card` / `TextButton` / `Surface`, в Liquid Glass — стеклянную поверхность
 * с размытым фоном под ней. Экраны используют только эти компоненты, поэтому
 * смена одной настройки стекла не требует правок в десятках мест.
 *
 * Уровень элемента задаётся через [GlassLevel]: от него зависят прозрачность,
 * размытие и скругление, то есть одна настройка управляет сразу всеми
 * карточками или сразу всеми панелями приложения.
 */

/** Общая стеклянная обёртка: геометрия, слои и отступы в одном месте. */
@Composable
private fun GlassBox(
    glass: GlassTheme,
    level: GlassLevel,
    modifier: Modifier,
    accentColor: Color?,
    selected: Boolean,
    cornerOverride: Dp?,
    contentPadding: Dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = LocalGlassBackdrop.current
    val offset = rememberBackdropOffset()
    val corner = cornerOverride ?: glass.cornerFor(level)
    val shape = RoundedCornerShape(corner)
    val paint = glass.paintFor(level, backdrop)

    val highlight = accentColor ?: if (selected) MaterialTheme.colorScheme.primary else null

    // Тот же приём, что и у кнопки: цвет содержимого задаётся явно, иначе в
    // стеклянной теме он наследуется чёрным из корня и текст на тёмном стекле
    // становится нечитаемым.
    CompositionLocalProvider(LocalContentColor provides glassContentColor()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .trackBackdrop(offset, backdrop.rootInRoot)
                .glass(paint, shape, offset = offset, highlightTint = highlight)
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Карточка: занятие в расписании, строка списка, любая плитка.
 *
 * В Material 3 — поверхность карточек учебного журнала, в Liquid Glass —
 * стеклянная поверхность уровня [GlassLevel.CARD].
 * Сигнатура одна, поэтому экраны не ветвятся по теме.
 *
 * @param cornerOverride своё скругление: у карточек пар оно меньше общего
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color? = null,
    cornerOverride: Dp? = null,
    contentPadding: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = AppGlassTheme.current
    if (glass == null) {
        val shape = RoundedCornerShape(cornerOverride ?: CardCorner)
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.cardColors(
                // Выделенная карточка (идёт пара) подсвечивается системным
                // акцентом: это единственный цветной элемент списка.
                containerColor = when {
                    accentColor != null -> accentColor
                    selected -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
            ),
        ) {
            Box(modifier = Modifier.padding(contentPadding), content = content)
        }
        return
    }

    GlassBox(
        glass = glass,
        level = GlassLevel.CARD,
        modifier = modifier,
        accentColor = accentColor,
        selected = selected,
        cornerOverride = cornerOverride,
        contentPadding = contentPadding,
        content = content,
    )
}

/**
 * Верхняя и нижняя панели, панель навигации.
 *
 * Прозрачность и размытие панелей настраиваются отдельно от карточек, поэтому
 * здесь используется [GlassLevel.PANEL].
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = AppGlassTheme.current
    if (glass == null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
        return
    }

    val backdrop = LocalGlassBackdrop.current
    val offset = rememberBackdropOffset()
    val shape = RoundedCornerShape(glass.cornerFor(GlassLevel.PANEL))
    val paint = glass.paintFor(GlassLevel.PANEL, backdrop)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .trackBackdrop(offset, backdrop.rootInRoot)
            .glass(paint, shape, offset = offset)
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Кнопка.
 *
 * Второстепенное действие может лежать на прозрачном стекле. Основное всегда
 * получает сплошную заливку: блики и пользовательская прозрачность не должны
 * менять читаемость его подписи.
 *
 * @param primary основное действие с системным акцентом
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    shape: Shape? = null,
    horizontalPadding: Dp = 20.dp,
    verticalPadding: Dp = 12.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val glass = AppGlassTheme.current

    val colors = MaterialTheme.colorScheme
    if (primary) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            enabled = enabled,
            shape = shape ?: RoundedCornerShape(glass?.cornerFor(GlassLevel.BUTTON) ?: 14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = verticalPadding),
            content = content,
        )
        return
    }
    if (glass == null) {
        TextButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            enabled = enabled,
            content = content,
        )
        return
    }

    val backdrop = LocalGlassBackdrop.current
    val offset = rememberBackdropOffset()
    val actualShape = shape ?: RoundedCornerShape(glass.cornerFor(GlassLevel.BUTTON))

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val duration = if (glass.animations) 140 else 0
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = duration),
        label = "glassButtonPress",
    )

    val highlight = Color(glass.settings.lightColor).copy(alpha = 0.35f + press * 0.65f)
    val paint = glass.paintFor(GlassLevel.BUTTON, backdrop)
    val labelColor = colors.onSurface

    CompositionLocalProvider(LocalContentColor provides labelColor) {
        Row(
            modifier = modifier
                .alpha(if (enabled) 1f else 0.45f)
                .trackBackdrop(offset, backdrop.rootInRoot)
                .glass(
                    paint = paint,
                    shape = actualShape,
                    offset = offset,
                    highlightTint = highlight,
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                // Минимум 48 dp по высоте: с прежними отступами кнопка выходила
                // 38 dp — ниже порога, после которого промах пальцем перестаёт
                // быть случайностью.
                .heightIn(min = 48.dp)
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * Стеклянный диалог.
 *
 * В Material 3 — обычный `AlertDialog`; в Liquid Glass — затемнение под окном
 * и стеклянная панель. Размытие фона диалога настраивается отдельно, потому
 * что за модальным окном его видно лучше всего.
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = AppGlassTheme.current

    if (glass == null) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            title = title,
            text = { Column(content = content) },
            confirmButton = { Row(horizontalArrangement = Arrangement.End, content = buttons) },
        )
        return
    }

    // `usePlatformDefaultWidth = false` — не украшение. По умолчанию `Dialog`
    // ограничивает окно шириной платформы (~320 dp), и слой затемнения внутри
    // него обрезался по этой ширине: экран темнел узкой полосой по центру, а по
    // краям оставался прежний интерфейс. Собственный фон окна при этом
    // отключён, поэтому затемнять нужно весь экран, а не окно.
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val backdrop = LocalGlassBackdrop.current
        val offset = rememberBackdropOffset()
        val shape = RoundedCornerShape(glass.cornerFor(GlassLevel.DIALOG))
        val paint = glass.paintFor(GlassLevel.DIALOG, backdrop)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = DialogScrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = modifier
                    .padding(24.dp)
                    .trackBackdrop(offset, backdrop.rootInRoot)
                    .glass(paint, shape, offset = offset)
                    // Клик по самому окну не должен закрывать диалог.
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(20.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides glassContentColor()) {
                    ProvideTextStyle(MaterialTheme.typography.titleMedium) { title() }
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(content = content)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        content = buttons,
                    )
                }
            }
        }
    }
}

/**
 * Плотность затемнения под диалогом.
 *
 * 0,46 мало: диалог открывается поверх карточек, и просвечивающие заголовки пар
 * спорили с текстом окна. Значение держит разницу между «фоном» и «окном»
 * заметной, не превращая экран в чёрный прямоугольник.
 */
private const val DialogScrimAlpha = 0.60f

/**
 * Основной цвет текста на стекле.
 *
 * Берётся из схемы, а не из литерала: стекло бывает и светлым. Раньше здесь
 * стояла константа белого, и в светлой схеме подпись на стеклянной карточке
 * давала 1,07:1 — то есть не читалась совсем.
 */
@Composable
private fun glassTextColor(): Color = MaterialTheme.colorScheme.onSurface

/**
 * Второстепенный цвет текста на стекле.
 *
 * Не константа с прозрачностью: раньше он выводился как «тот же серый, но 85 %»,
 * а на стеклянной подложке `#26303F` это давало 4,0:1 — ниже порога. Здесь цвет
 * сначала смешивается с фактическим фоном до 4,5:1, и только потом используется.
 * Умножать его ещё раз через `alpha` в местах вызова больше не нужно.
 */
@Composable
private fun glassMutedColor(): Color {
    // Основа — тот же цвет схемы, что и у остального второстепенного текста.
    // Дальше он смешивается с фоном до 4,5:1 на случай, если стекло затемнило
    // подложку сильнее, чем предполагает схема.
    val base = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface
    return readableMuted(base, surface)
}

/**
 * Цвет основного текста для стекла.
 *
 * Раньше здесь стояла развилка «белый или `#11151C`» по признаку тёмной схемы.
 * Развилки больше нет: цвет приходит из схемы, а схема уже построена под
 * светлую или тёмную тему. Дублировать это решение здесь значило бы завести
 * второй источник правды, который разойдётся с первым.
 */
@Composable
internal fun glassContentColor(): Color = MaterialTheme.colorScheme.onSurface

/**
 * Текст с цветом, читаемым и на стекле, и в Material 3.
 *
 * @param maxLines ограничение строк: длинные названия предметов должны
 *   переноситься, а не уезжать за границу карточки
 */
@Composable
fun GlassText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val resolved = if (color != Color.Unspecified) color else glassContentColor()
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = resolved,
        maxLines = maxLines,
        overflow = overflow,
    )
}

/** Второстепенный текст: подписи, время, аудитория. */
@Composable
fun GlassSubText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelSmall,
) {
    Text(text = text, modifier = modifier, style = style, color = glassMutedColor())
}

/** Тонкий разделитель: линия в Material 3, светлая кромка в стекле. */
@Composable
fun GlassDivider(modifier: Modifier = Modifier) {
    val glass = AppGlassTheme.current
    val color = if (glass == null) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        Color(glass.settings.lightColor).copy(alpha = 0.18f)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color),
    )
}
