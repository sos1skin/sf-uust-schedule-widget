package ru.uust.vr11.schedule.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.ui.CircleIconButton
import ru.uust.vr11.schedule.ui.SheetHeader
import ru.uust.vr11.schedule.ui.glass.GlassSubText
import ru.uust.vr11.schedule.ui.glass.GlassText

/**
 * Элементы экрана оформления.
 *
 * Все они работают в обеих темах: цвета берутся из [MaterialTheme], а в
 * Liquid Glass схема уже подстроена под оттенок стекла.
 */

/**
 * Шторка с подробными настройками.
 *
 * Раньше все ползунки лежали на одном экране простынёй в несколько экранов, и,
 * дойдя до последнего, пользователь уже не помнил, как выглядел первый. Теперь
 * экран оформления — список пунктов, а каждая группа открывается снизу.
 * Шторка занимает примерно половину высоты: предпросмотр остаётся виден, и
 * результат правки читается сразу.
 *
 * @param title название группы
 * @param hint пояснение под названием
 * @param onDismiss закрыть шторку
 * @param content ползунки и переключатели группы
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    title: String,
    onDismiss: () -> Unit,
    hint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()

    // Закрываем через hide(): шторка должна уехать вниз, а не исчезнуть.
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardGraphite,
        scrimColor = Color.Black.copy(alpha = 0.5f),
        shape = RoundedCornerShape(topStart = CardCorner, topEnd = CardCorner),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Половина экрана — ориентир, а не жёсткая высота: длинная
                // группа дорастает, короткая не оставляет пустоты.
                .heightIn(min = 240.dp, max = 600.dp)
                .padding(horizontal = 20.dp),
        ) {
            SheetHeader(title = title, hint = hint, onClose = close)

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content,
            )
        }
    }
}

/**
 * Ползунок с подписью и текущим значением.
 *
 * @param label название параметра
 * @param value текущее значение
 * @param range допустимый диапазон
 * @param suffix единица измерения для подписи
 */
@Composable
fun GlassSlider(
    label: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String = "%",
    steps: Int = 0,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
            )
            Text(
                text = if (suffix.isEmpty()) "$value" else "$value$suffix",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt().coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = steps,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Строка с переключателем.
 *
 * @param description необязательное пояснение под названием
 */
@Composable
fun GlassSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Плитка предпросмотра материала.
 *
 * Показывает не картинку, а настоящие компоненты темы: так видно и
 * прозрачность, и кромку, и блик. Отдельного «примера» из нарисованных
 * прямоугольников здесь нет — он неизбежно разошёлся бы с реальным видом.
 *
 * @param settings текущие параметры стекла
 * @param dark какая схема показывается
 * @param glassMode включён ли Liquid Glass
 */
@Composable
fun MaterialPreview(
    settings: ru.uust.vr11.schedule.model.glass.GlassSettings,
    dark: Boolean,
    glassMode: Boolean,
    modifier: Modifier = Modifier,
) {
    GlassPreview(
        settings = settings,
        dark = dark,
        mode = if (glassMode) {
            ru.uust.vr11.schedule.model.theme.AppThemeMode.LIQUID_GLASS
        } else {
            ru.uust.vr11.schedule.model.theme.AppThemeMode.MATERIAL3
        },
        modifier = modifier,
    )
}

/**
 * Кнопка выбора одного из нескольких вариантов.
 *
 * Выбор читается движением, а не только цветом: чип приподнимается, а его фон
 * плавно перетекает из графита в акцент. Переход цвета идёт через
 * `animateColorAsState`, поэтому переключение не мигает.
 *
 * @param selected выбран ли вариант
 */
@Composable
fun ChoiceChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            NavBarGraphite
        },
        animationSpec = tween(durationMillis = 220),
        label = "chipBg",
    )
    val color by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            TextPrimary
        },
        animationSpec = tween(durationMillis = 220),
        label = "chipText",
    )

    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "chipPress",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                // Нажатие «вжимает» чип, а выбранный поднимается: два состояния
                // не спорят, потому что нажатие всегда сильнее.
                val lift = (if (selected) 1f else 0f) * (1f - press)
                translationY = -lift * 1.5.dp.toPx() + press * 1.5.dp.toPx()
                val scale = 1f - press * 0.04f
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(
                interactionSource = interactions,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = color,
            maxLines = 1,
        )
    }
}

/** Заголовок группы ползунков внутри шторки. */
@Composable
fun SheetSectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        modifier = Modifier.padding(top = 6.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = TextSecondary,
    )
}

/** Пояснение под заголовком: что именно меняет настройка. */
@Composable
fun SheetHint(text: String) {
    GlassSubText(text = text, style = MaterialTheme.typography.bodySmall)
}

/** Превью цвета: образец, название и значение в hex. */
@Composable
fun ColorSampleRow(
    label: String,
    color: Long,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NavBarGraphite)
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(color)),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            GlassText(text = label, style = MaterialTheme.typography.bodyMedium)
            GlassSubText(text = argbToHex(color), style = MaterialTheme.typography.labelSmall)
        }
        CircleIconButton(
            icon = AppIcon.PENCIL,
            onClick = onClick,
            diameter = 32.dp,
            containerColor = CardGraphite,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}