package ru.uust.vr11.schedule.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.AppIcon
import ru.uust.vr11.schedule.ui.theme.DividerLight
import ru.uust.vr11.schedule.ui.theme.LocalGlassBackdrop
import ru.uust.vr11.schedule.ui.theme.NavBarGraphite
import ru.uust.vr11.schedule.ui.theme.TextPrimary
import ru.uust.vr11.schedule.ui.theme.TextSecondary
import ru.uust.vr11.schedule.ui.theme.glass
import ru.uust.vr11.schedule.ui.theme.rememberBackdropOffset
import ru.uust.vr11.schedule.ui.theme.trackBackdrop

/**
 * Элементы интерфейса в духе системных приложений.
 *
 * Общая идея: вместо россыпи отдельных ползунков и кнопок — сгруппированные
 * карточки со строками. Строка отвечает на вопрос «что настраивается», а не
 * показывает сразу число; подробности открываются по нажатию. Так экран
 * настроек читается сверху вниз за пару секунд.
 */

/**
 * Круглая кнопка-иконка.
 *
 * В Material 3 — графитовый круг с тонкой обводкой, в Liquid Glass — круглое
 * стекло. Один компонент на все экраны, чтобы кнопки не разъезжались по цвету.
 *
 * @param icon значок
 * @param onClick действие
 * @param diameter диаметр круга
 * @param containerColor фон круга; по умолчанию графит
 */
@Composable
fun CircleIconButton(
    icon: AppIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 44.dp,
    containerColor: Color = NavBarGraphite,
    tint: Color = TextPrimary,
    enabled: Boolean = true,
) {
    val glass = AppGlassTheme.current
    val shape = CircleShape

    val surface = if (glass == null) {
        Modifier
            .size(diameter)
            .clip(shape)
            .background(containerColor)
            .border(width = 0.8.dp, color = DividerLight, shape = shape)
    } else {
        val backdrop = LocalGlassBackdrop.current
        val offset = rememberBackdropOffset()
        val paint = glass.paintFor(GlassLevel.BUTTON, backdrop.backdrop)
        Modifier
            .size(diameter)
            .trackBackdrop(offset, backdrop.rootInRoot)
            .glass(paint, shape, offset = offset)
    }

    Box(
        modifier = modifier
            .then(surface)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(icon = icon, size = diameter * 0.45f, tint = tint)
    }
}

/**
 * Сгруппированная карточка настроек.
 *
 * Скругление 24 dp и графитовый фон — как у карточек пар: экраны выглядят
 * собранными из одного набора деталей. Строки внутри разделяются тонкими
 * линиями, поэтому границы строк видны без отдельных карточек на каждую.
 *
 * @param title необязательный заголовок группы над карточкой
 * @param content строки настроек
 */
@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title.uppercase(),
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
            )
        }

        // Карточка идёт через GlassCard: в Material 3 это графит `#161618`, в
        // Liquid Glass — стекло. Отдельная заливка сломала бы вторую тему.
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 0.dp,
        ) {
            Column(content = content)
        }
    }
}

/** Тонкий разделитель между строками: 8 % белого, с отступом от иконки. */
@Composable
fun SettingsDivider(modifier: Modifier = Modifier, startPadding: Dp = 20.dp) {
    val glass = AppGlassTheme.current
    val color = if (glass == null) {
        DividerLight
    } else {
        Color(glass.settings.lightColor).copy(alpha = 0.14f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startPadding)
            .height(1.dp)
            .background(color),
    )
}

/**
 * Строка настройки со значком и стрелкой.
 *
 * Нажатие читается двумя движениями: значок чуть увеличивается, а стрелка
 * сдвигается вправо — как будто строка «провалилась» под пальцем и ведёт
 * дальше. Оба идут в фазе отрисовки, поэтому прокрутка списка по-прежнему не
 * пересобирает строки.
 *
 * @param title название настройки
 * @param subtitle текущее значение или пояснение
 * @param icon значок слева
 * @param onClick открыть подробности
 * @param showChevron показывать ли стрелку: у строк-переключателей она лишняя
 * @param trailing произвольный элемент справа вместо стрелки
 */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: AppIcon? = null,
    onClick: (() -> Unit)? = null,
    showChevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "rowPress",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactions,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    .graphicsLayer {
                        // Значок «оживает» первым: он ближе к пальцу, чем текст.
                        val scale = 1f + press * 0.10f
                        scaleX = scale
                        scaleY = scale
                    },
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(icon = icon, size = 17.dp, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        } else if (showChevron && onClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            AppIcon(
                icon = AppIcon.CHEVRON_RIGHT,
                size = 18.dp,
                tint = TextSecondary,
                modifier = Modifier.graphicsLayer {
                    // Стрелка уезжает вправо — намёк, что строка «ведёт» дальше.
                    translationX = press * 4.dp.toPx()
                    alpha = 0.7f + press * 0.3f
                },
            )
        }
    }
}

/**
 * Заголовок внутри шторки: название группы настроек и кнопка закрытия.
 *
 * @param title название группы
 * @param hint короткое пояснение под названием
 * @param onClose закрыть шторку
 */
@Composable
fun SheetHeader(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )
            if (hint != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
        CircleIconButton(icon = AppIcon.CLOSE, onClick = onClose, diameter = 36.dp)
    }
}