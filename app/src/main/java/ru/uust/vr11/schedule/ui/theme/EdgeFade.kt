package ru.uust.vr11.schedule.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Растворяет верхнюю кромку прокручиваемого содержимого.
 *
 * Список, начинающийся под закреплённой шапкой, обрезает первую карточку ровной
 * линией: она «въезжает» из ниоткуда, и шов читается как край отдельной панели.
 * Гашение убирает этот шов — карточка проявляется из фона, как у края экрана в
 * системных приложениях. Тот же приём, что и у затемнения под навбаром, только
 * наоборот и короче.
 *
 * Сила гашения приходит лямбдой и читается в фазе отрисовки: при прокрутке
 * меняется только она, а лишняя рекомпозиция списка на каждый кадр здесь ни к
 * чему.
 *
 * @param color цвет фона, в который растворяется содержимое
 * @param strength сила гашения 0f..1f; 0 — кромка не тронута
 * @param height длина перехода от плотного к прозрачному
 */
fun Modifier.fadeTopEdge(
    color: Color,
    strength: () -> Float,
    height: Dp = 28.dp,
): Modifier = drawWithContent {
    drawContent()

    val alpha = strength()
    if (alpha <= 0.01f) return@drawWithContent

    // Половина высоты — предел: иначе на низком списке от содержимого
    // осталась бы только нижняя половина.
    val fade = height.toPx().coerceAtMost(size.height * 0.5f)
    if (fade <= 0f) return@drawWithContent

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(color.copy(alpha = alpha), Color.Transparent),
            startY = 0f,
            endY = fade,
        ),
        size = Size(size.width, fade),
    )
}
