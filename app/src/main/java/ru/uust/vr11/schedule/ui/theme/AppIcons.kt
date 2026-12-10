package ru.uust.vr11.schedule.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Иконки интерфейса.
 *
 * Нарисованы здесь же, а не взяты из `material-icons-extended`: ради десятка
 * значков подключать библиотеку на несколько мегабайт — плохая сделка. Все
 * контуры вписаны в сетку 24×24 и рисуются одной толщиной штриха, поэтому
 * выглядят как один набор.
 */
enum class AppIcon {
    CALENDAR,
    WIDGET,
    PALETTE,
    REFRESH,
    CHEVRON_RIGHT,
    DROPLET,
    SPARKLE,
    SLIDERS,
    STAR,
    CLOSE,
    CHECK,
    PENCIL,
    MOON,
}

/**
 * Рисует иконку набора.
 *
 * @param icon какой значок показать
 * @param size сторона квадрата
 * @param tint цвет штриха; по умолчанию — цвет основного текста темы
 */
@Composable
fun AppIcon(
    icon: AppIcon,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = Color.Unspecified,
) {
    val resolved = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint

    Canvas(modifier = modifier.size(size)) {
        // Вся геометрия задана в сетке 24×24 — масштабируем её под фактический
        // размер, чтобы иконка не «плыла» на разных экранах.
        val scale = this.size.minDimension / 24f
        val stroke = Stroke(
            width = 2f * scale,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        when (icon) {
            AppIcon.CALENDAR -> drawCalendar(resolved, stroke, scale)
            AppIcon.WIDGET -> drawWidget(resolved, stroke, scale)
            AppIcon.PALETTE -> drawPalette(resolved, stroke, scale)
            AppIcon.REFRESH -> drawRefresh(resolved, stroke, scale)
            AppIcon.CHEVRON_RIGHT -> drawPath(
                path = Path().apply {
                    moveTo(9f * scale, 5f * scale)
                    lineTo(16f * scale, 12f * scale)
                    lineTo(9f * scale, 19f * scale)
                },
                color = resolved,
                style = stroke,
            )

            AppIcon.DROPLET -> drawPath(
                path = Path().apply {
                    moveTo(12f * scale, 3f * scale)
                    cubicTo(
                        17f * scale, 9f * scale,
                        19f * scale, 12f * scale,
                        19f * scale, 15f * scale,
                    )
                    arcTo(
                        rect = Rect(
                            Offset(5f * scale, 8f * scale),
                            Size(14f * scale, 14f * scale),
                        ),
                        startAngleDegrees = 0f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false,
                    )
                    cubicTo(
                        5f * scale, 12f * scale,
                        7f * scale, 9f * scale,
                        12f * scale, 3f * scale,
                    )
                    close()
                },
                color = resolved,
                style = stroke,
            )

            AppIcon.SPARKLE, AppIcon.STAR -> drawSparkle(resolved, scale, filled = icon == AppIcon.STAR)
            AppIcon.SLIDERS -> drawSliders(resolved, stroke, scale)
            AppIcon.CLOSE -> {
                drawLine(
                    color = resolved,
                    start = Offset(6f * scale, 6f * scale),
                    end = Offset(18f * scale, 18f * scale),
                    strokeWidth = 2f * scale,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = resolved,
                    start = Offset(18f * scale, 6f * scale),
                    end = Offset(6f * scale, 18f * scale),
                    strokeWidth = 2f * scale,
                    cap = StrokeCap.Round,
                )
            }

            AppIcon.CHECK -> drawPath(
                path = Path().apply {
                    moveTo(5f * scale, 13f * scale)
                    lineTo(10f * scale, 18f * scale)
                    lineTo(19f * scale, 7f * scale)
                },
                color = resolved,
                style = stroke,
            )

            AppIcon.PENCIL -> drawPencil(resolved, stroke, scale)
            AppIcon.MOON -> drawMoon(resolved, scale)
        }
    }
}

private fun DrawScope.drawCalendar(color: Color, stroke: Stroke, scale: Float) {
    drawRoundRect(
        color = color,
        topLeft = Offset(3f * scale, 5f * scale),
        size = Size(18f * scale, 16f * scale),
        cornerRadius = CornerRadius(3f * scale, 3f * scale),
        style = stroke,
    )
    // Полка под шапкой и два «крючка» сверху — по ним календарь узнаётся сразу.
    drawLine(
        color = color,
        start = Offset(3f * scale, 9.5f * scale),
        end = Offset(21f * scale, 9.5f * scale),
        strokeWidth = stroke.width,
    )
    drawLine(
        color = color,
        start = Offset(8f * scale, 3f * scale),
        end = Offset(8f * scale, 6.5f * scale),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(16f * scale, 3f * scale),
        end = Offset(16f * scale, 6.5f * scale),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawWidget(color: Color, stroke: Stroke, scale: Float) {
    // Четыре плитки: большой левый блок и три поменьше — привычная схема виджета.
    val cells = listOf(
        Offset(3f, 3f) to Size(8f, 11f),
        Offset(13f, 3f) to Size(8f, 5f),
        Offset(13f, 10f) to Size(8f, 5f),
        Offset(3f, 16f) to Size(18f, 5f),
    )
    cells.forEach { (offset, size) ->
        drawRoundRect(
            color = color,
            topLeft = Offset(offset.x * scale, offset.y * scale),
            size = Size(size.width * scale, size.height * scale),
            cornerRadius = CornerRadius(2f * scale, 2f * scale),
            style = stroke,
        )
    }
}

private fun DrawScope.drawPalette(color: Color, stroke: Stroke, scale: Float) {
    drawCircle(
        color = color,
        radius = 9f * scale,
        center = Offset(12f * scale, 12f * scale),
        style = stroke,
    )
    // Три мазка внутри — палитра, а не просто круг.
    val dots = listOf(Offset(9f, 9f), Offset(15f, 9f), Offset(9f, 15f))
    dots.forEach { dot ->
        drawCircle(
            color = color,
            radius = 1.6f * scale,
            center = Offset(dot.x * scale, dot.y * scale),
            style = Fill,
        )
    }
}

private fun DrawScope.drawRefresh(color: Color, stroke: Stroke, scale: Float) {
    drawArc(
        color = color,
        startAngle = -60f,
        sweepAngle = 290f,
        useCenter = false,
        topLeft = Offset(4f * scale, 4f * scale),
        size = Size(16f * scale, 16f * scale),
        style = stroke,
    )
    // Наконечник стрелки на конце дуги — иначе круг читается как «прогресс».
    drawPath(
        path = Path().apply {
            moveTo(14.5f * scale, 1.5f * scale)
            lineTo(19.5f * scale, 4.5f * scale)
            lineTo(15.5f * scale, 7.5f * scale)
        },
        color = color,
        style = stroke,
    )
}

private fun DrawScope.drawSparkle(color: Color, scale: Float, filled: Boolean) {
    val path = Path().apply {
        moveTo(12f * scale, 2.5f * scale)
        lineTo(14.2f * scale, 9.8f * scale)
        lineTo(21.5f * scale, 12f * scale)
        lineTo(14.2f * scale, 14.2f * scale)
        lineTo(12f * scale, 21.5f * scale)
        lineTo(9.8f * scale, 14.2f * scale)
        lineTo(2.5f * scale, 12f * scale)
        lineTo(9.8f * scale, 9.8f * scale)
        close()
    }
    drawPath(
        path = path,
        color = color,
        style = if (filled) Fill else Stroke(width = 1.8f * scale, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawSliders(color: Color, stroke: Stroke, scale: Float) {
    // Три полосы с бегунками: универсальный значок «настроить параметры».
    val rows = listOf(
        7f to 9f,
        12f to 16f,
        17f to 11f,
    )
    rows.forEach { (y, knobX) ->
        drawLine(
            color = color.copy(alpha = 0.45f),
            start = Offset(3f * scale, y * scale),
            end = Offset(21f * scale, y * scale),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = color,
            radius = 2.4f * scale,
            center = Offset(knobX * scale, y * scale),
            style = Fill,
        )
    }
}

private fun DrawScope.drawPencil(color: Color, stroke: Stroke, scale: Float) {
    drawPath(
        path = Path().apply {
            moveTo(4f * scale, 20f * scale)
            lineTo(5f * scale, 15f * scale)
            lineTo(16f * scale, 4f * scale)
            lineTo(20f * scale, 8f * scale)
            lineTo(9f * scale, 19f * scale)
            close()
        },
        color = color,
        style = stroke,
    )
    drawLine(
        color = color,
        start = Offset(14f * scale, 6f * scale),
        end = Offset(18f * scale, 10f * scale),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawMoon(color: Color, scale: Float) {
    // Месяц: круг с вырезанной правой частью — так он остаётся узнаваемым
    // и в один цвет, без заливки фона под ним.
    val outer = Path().apply {
        addOval(
            Rect(
                Offset(3f * scale, 3f * scale),
                Size(18f * scale, 18f * scale),
            ),
        )
    }
    val cut = Path().apply {
        addOval(
            Rect(
                Offset(9f * scale, 1f * scale),
                Size(16f * scale, 16f * scale),
            ),
        )
    }
    drawPath(
        path = Path().apply {
            op(outer, cut, androidx.compose.ui.graphics.PathOperation.Difference)
        },
        color = color,
        style = Fill,
    )
}
