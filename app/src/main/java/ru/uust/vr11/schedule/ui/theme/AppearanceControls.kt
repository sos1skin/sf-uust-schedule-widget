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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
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
 * Шторка сразу открывает список настроек, который можно прокрутить. Высота
 * ограничена так, чтобы заголовок и кнопка закрытия оставались доступными.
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    // Закрываем через hide(): шторка должна уехать вниз, а не исчезнуть.
    val close: () -> Unit = {
        scope.launch {
            sheetState.hide()
            if (!sheetState.isVisible) onDismiss()
        }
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
                .imePadding()
                .heightIn(max = 600.dp)
                .padding(horizontal = 20.dp),
        ) {
            SheetHeader(title = title, hint = hint, onClose = close)

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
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
            onValueChange = { position ->
                val next = position.roundToInt().coerceIn(range.first, range.last)
                if (next != value) onChange(next)
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = steps,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

/**
 * Строка с переключателем.
 *
 * Вся строка — один элемент управления, а не два. Раньше `clickable` висел на
 * строке, а у самого `Switch` был свой `onCheckedChange`, и сервис чтения с
 * экрана останавливался на строке и на переключателе по отдельности: одна
 * настройка читалась дважды, причём первая остановка не говорила «включено».
 * Поэтому `Switch` получает `null` в `onCheckedChange` и только показывает
 * состояние, а роль и жест объявляет `toggleable` на строке.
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
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 48.dp)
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
        Switch(checked = checked, onCheckedChange = null)
    }
}

/**
 * Кнопка выбора одного из нескольких вариантов.
 *
 * Выбор читается движением, а не только цветом: чип приподнимается, а его фон
 * плавно перетекает из графита в акцент. Переход цвета идёт через
 * `animateColorAsState`, поэтому переключение не мигает.
 *
 * @param selected выбран ли вариант
 * @param role роль элемента для сервиса чтения с экрана: у пары
 *   взаимоисключающих чипов это [Role.RadioButton], у одиночной кнопки —
 *   `null` (тогда роль обычной кнопки). Разница не косметическая: с ролью
 *   радиокнопки TalkBack сообщает «выбрано» и подсказывает жест переключения,
 *   а без неё человек слышал просто «кнопка» и не знал, какой вариант активен.
 */
@Composable
fun ChoiceChip(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role? = null,
) {
    val reduceMotion = LocalMotionPreference.current.reduceMotion
    val background by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            NavBarGraphite
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
        label = "chipBg",
    )
    val color by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            TextPrimary
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
        label = "chipText",
    )

    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (reduceMotion) tween(0) else
            spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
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
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .clickable(
                interactionSource = interactions,
                indication = null,
                role = role,
                onClick = onClick,
            )
            // Чип — один элемент: название не должно читаться отдельным фокусом
            // от самой кнопки.
            .semantics(mergeDescendants = true) {
                if (role == Role.RadioButton) this.selected = selected
            }
            // Высота чипа не меньше 52 dp, а не «сколько вышло из текста».
            // С прежними отступами он выходил 50 dp и выглядел мелкой плашкой
            // рядом с крупным заголовком экрана: нажать в него на ходу было
            // заметно труднее, чем в строку списка под ним.
            .heightIn(min = 52.dp)
            .padding(horizontal = 18.dp, vertical = 14.dp),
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
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClickLabel = "Изменить цвет", onClick = onClick)
            .semantics(mergeDescendants = true) {}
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
        Box(
            modifier = Modifier.size(32.dp).background(CardGraphite, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(icon = AppIcon.PENCIL, size = 17.dp, tint = MaterialTheme.colorScheme.primary)
        }
    }
}