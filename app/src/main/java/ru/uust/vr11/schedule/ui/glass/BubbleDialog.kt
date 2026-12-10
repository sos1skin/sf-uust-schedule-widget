package ru.uust.vr11.schedule.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.HairlineLight
import ru.uust.vr11.schedule.ui.theme.LocalGlassBackdrop
import ru.uust.vr11.schedule.ui.theme.glass
import ru.uust.vr11.schedule.ui.theme.rememberBackdropOffset
import ru.uust.vr11.schedule.ui.theme.trackBackdrop
import kotlin.math.roundToInt

/**
 * Диалог, который «вырастает» из нажатой кнопки.
 *
 * Обычное модальное окно появляется из ниоткуда: глазу не за что зацепиться, и
 * переход читается как подмена кадра. Здесь между кнопкой и окном есть
 * непрерывность — кнопка уезжает в центр экрана и раздувается в панель, а
 * содержимое проявляется уже внутри неё. Такой переход называют container
 * transform: конечная точка задана не константами, а фактическими границами
 * содержимого, поэтому панель с любым числом строк садится точно.
 *
 * Окно — настоящий `Dialog`, а не `Box` поверх экрана. Причина в навигационной
 * капсуле: она рисуется после содержимого вкладки, и затемнение диалога просто
 * не закрыло бы её. Отдельное окно лежит выше всего, что есть в активити.
 *
 * Из этого следует требование к [anchor]: границы кнопки должны быть получены
 * через `boundsInWindow`, а не `boundsInRoot`. Окно диалога растянуто на весь
 * экран и начинается в том же месте, что и окно активити, поэтому координаты
 * совпадают.
 *
 * @param anchor границы кнопки: откуда растёт пузырь
 * @param onDismissRequest запрос на закрытие после обратной анимации
 * @param title заголовок окна
 * @param buttons кнопки внизу; получают функцию закрытия, чтобы анимация
 *   сворачивания шла до фактического закрытия
 * @param content тело окна
 */
@Composable
fun BubbleDialog(
    anchor: Rect,
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    buttons: @Composable RowScope.(close: () -> Unit) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BubbleDialogContent(
            anchor = anchor,
            onDismissRequest = onDismissRequest,
            title = title,
            buttons = buttons,
            content = content,
        )
    }
}

/** Содержимое окна: затемнение, пузырь и сам текст. */
@Composable
private fun BubbleDialogContent(
    anchor: Rect,
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    buttons: @Composable RowScope.(close: () -> Unit) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // Куда пузырь приедет: фактические границы содержимого. Пустые до первого
    // измерения — до этого момента рисуется кнопка на своём месте.
    var target by remember { mutableStateOf(Rect.Zero) }
    var closing by remember { mutableStateOf(false) }

    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                // Обратный ход бодрее прямого: закрытие не должно заставлять
                // ждать, но обрывать «пузырь» на середине тоже нельзя.
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                )
                onDismissRequest()
            }
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            // Слегка недодемпфированная пружина: панель чуть проскакивает и
            // садится — это и есть «bubble» в переходе.
            animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        )
    }

    val p = progress.value.coerceIn(0f, 1f)

    Box(modifier = Modifier.fillMaxSize()) {
        // Затемнение появляется вместе с пузырём: не должно включаться раньше,
        // иначе экран мигнёт серым до начала движения. Плотность выше, чем у
        // обычного диалога: под пузырём лежит сам интерфейс с кнопками, и при
        // слабом затемнении их подписи читались сквозь панель.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f * p))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = close,
                ),
        )

        // Содержимое проявляется, когда пузырь уже почти развернулся: тексту
        // незачем растягиваться вместе с панелью.
        val contentAlpha = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)

        // Пузырь рисуется первым, содержимое — поверх него: к концу движения
        // границы совпадают ровно, поэтому стык не виден.
        if (!target.isEmpty) {
            BubbleSurface(anchor = anchor, target = target, progress = p)
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .onGloballyPositioned { target = it.boundsInWindow() }
                .alpha(contentAlpha)
                .padding(20.dp),
        ) {
            // Цвет содержимого задаётся явно: в стеклянной теме корневой
            // `LocalContentColor` чёрный, и текст окна на тёмной панели
            // пропадал бы.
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
                ) {
                    buttons(close)
                }
            }
        }
    }
}

/**
 * Геометрия пузыря: прямоугольник едет от кнопки к панели и одновременно
 * растёт, а скругление интерполируется отдельно — иначе масштабирование
 * превратило бы круг в прямоугольник с прямыми углами.
 *
 * @param anchor границы кнопки
 * @param target границы содержимого
 * @param progress ход перехода: 0 — кнопка, 1 — панель
 */
@Composable
private fun BubbleSurface(anchor: Rect, target: Rect, progress: Float) {
    val density = LocalDensity.current
    val left = anchor.left + (target.left - anchor.left) * progress
    val top = anchor.top + (target.top - anchor.top) * progress
    val width = anchor.width + (target.width - anchor.width) * progress
    val height = anchor.height + (target.height - anchor.height) * progress

    // Из «капсулы» в скруглённый прямоугольник: у кнопки радиус равен
    // половине высоты, у панели — общий для всех стеклянных панелей.
    val fromRadius = anchor.height / 2f
    val toRadius = with(density) { DialogCorner.toPx() }
    val corner = fromRadius + (toRadius - fromRadius) * progress

    val glass = AppGlassTheme.current
    val surface = if (glass == null) {
        val shape = RoundedCornerShape(with(density) { corner.toDp() })
        Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface, shape)
            .border(width = 0.8.dp, color = HairlineLight, shape = shape)
    } else {
        val backdrop = LocalGlassBackdrop.current
        val offset = rememberBackdropOffset()
        val shape = RoundedCornerShape(with(density) { corner.toDp() })
        val paint = glass.paintFor(GlassLevel.DIALOG, backdrop.backdrop)
        Modifier
            .trackBackdrop(offset, backdrop.rootInRoot)
            .glass(paint, shape, offset = offset)
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
            .size(
                width = with(density) { width.toDp() },
                height = with(density) { height.toDp() },
            )
            .then(surface),
    )
}

/** Скругление развёрнутого диалога: то же, что у остальных стеклянных панелей. */
private val DialogCorner = 28.dp