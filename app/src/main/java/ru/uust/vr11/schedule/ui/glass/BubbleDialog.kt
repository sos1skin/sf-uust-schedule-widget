package ru.uust.vr11.schedule.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.HairlineLight
import ru.uust.vr11.schedule.ui.theme.LocalGlassBackdrop
import ru.uust.vr11.schedule.ui.theme.LocalMotionPreference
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

    val reduceMotion = LocalMotionPreference.current.reduceMotion
    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                // Обратный ход бодрее прямого: закрытие не должно заставлять
                // ждать, но обрывать «пузырь» на середине тоже нельзя.
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = if (reduceMotion) tween(0) else
                        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                )
                onDismissRequest()
            }
        }
    }

    // Морфинг от кнопки к окну — это движение и изменение формы сразу, то есть
    // ровно тот случай, который системная настройка «убрать анимации»
    // отключает в первую очередь. При выключенных анимациях окно появляется
    // сразу в конечном виде: подмены кадра нет, потому что затемнение и панель
    // встают одним кадром.

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            // Слегка недодемпфированная пружина: панель чуть проскакивает и
            // садится — это и есть «bubble» в переходе. Затухание поднято с 0,74
            // до 0,86: на полном ходе перелёт был слишком заметным и окно
            // «качалось» уже после того, как человек начал читать текст.
            animationSpec = if (reduceMotion) {
                tween(durationMillis = 0)
            } else {
                spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
            },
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
        // незачем растягиваться вместе с панелью. Порог сдвинут к концу не
        // случайно — содержимое обрезано по растущему пузырю, и при раннем
        // проявлении подписи выглядели бы разрезанными надвое.
        val contentAlpha = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)

        // Пузырь рисуется первым, содержимое — поверх него: к концу движения
        // границы совпадают ровно, поэтому стык не виден.
        if (!target.isEmpty) {
            BubbleSurface(anchor = anchor, target = target, progress = p)
        }

        // Содержимое обрезается по растущему пузырю. Без этого текст лежал на
        // своём финальном месте ещё в начале перехода, когда пузырь был ростом
        // с кнопку, и подписи с кнопками торчали за его пределами — на середине
        // морфинга окно выглядело сломанным. Обрезка идёт в координатах самого
        // содержимого, поэтому из геометрии пузыря вычитается его левый край.
        val clipShape = if (target.isEmpty) {
            RectangleShape
        } else {
            BubbleClipShape(
                rect = bubbleRect(anchor, target, p),
                corner = bubbleCorner(anchor, p, LocalDensity.current),
                origin = target.topLeft,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .onGloballyPositioned { target = it.boundsInWindow() }
                .clip(clipShape)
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
    val rect = bubbleRect(anchor, target, progress)
    val corner = bubbleCorner(anchor, progress, density)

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
        val paint = glass.paintFor(GlassLevel.DIALOG, backdrop)
        Modifier
            .trackBackdrop(offset, backdrop.rootInRoot)
            .glass(paint, shape, offset = offset)
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
            .size(
                width = with(density) { rect.width.toDp() },
                height = with(density) { rect.height.toDp() },
            )
            .then(surface),
    )
}

/** Где пузырь на этом шаге перехода: от кнопки к панели. */
private fun bubbleRect(anchor: Rect, target: Rect, progress: Float): Rect = Rect(
    left = anchor.left + (target.left - anchor.left) * progress,
    top = anchor.top + (target.top - anchor.top) * progress,
    right = anchor.right + (target.right - anchor.right) * progress,
    bottom = anchor.bottom + (target.bottom - anchor.bottom) * progress,
)

/**
 * Скругление пузыря: от «капсулы» кнопки к общему радиусу панелей.
 *
 * Радиусы разные по величине, поэтому интерполируются отдельно от размера:
 * масштабирование прямоугольника с постоянным радиусом превратило бы круг в
 * квадрат с острыми углами.
 */
private fun bubbleCorner(anchor: Rect, progress: Float, density: Density): Float {
    val from = anchor.height / 2f
    val to = with(density) { DialogCorner.toPx() }
    return from + (to - from) * progress
}

/**
 * Форма обрезки содержимого по растущему пузырю.
 *
 * @param rect текущие границы пузыря в координатах окна
 * @param corner текущее скругление в пикселях
 * @param origin левый верхний угол содержимого: от него отсчитываются координаты
 */
private class BubbleClipShape(
    private val rect: Rect,
    private val corner: Float,
    private val origin: Offset,
) : Shape {

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        // Всё в координатах содержимого: пузырь сдвигается на величину своего
        // левого верхнего угла относительно содержимого.
        val local = Rect(
            left = rect.left - origin.x,
            top = rect.top - origin.y,
            right = rect.right - origin.x,
            bottom = rect.bottom - origin.y,
        )
        return Outline.Rounded(
            RoundRect(
                rect = local,
                cornerRadius = CornerRadius(corner, corner),
            ),
        )
    }
}

/** Скругление развёрнутого диалога: то же, что у остальных стеклянных панелей. */
private val DialogCorner = 28.dp