package ru.uust.vr11.schedule.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.WidgetSettings
import kotlin.math.roundToInt

/** Общее оформление для закреплённого виджета и его предпросмотра. */
internal data class WidgetSkin(
    val outerRadius: Dp,
    val cardRadius: Dp,
    val borderWidth: Dp,
    val borderColor: Color,
    val cardBorderColor: Color,
    val cardFill: Color,
    val cardBorderWidth: Dp,
) {
    companion object {
        fun of(settings: WidgetSettings, palette: WidgetPalette): WidgetSkin {
            val glass = palette.glass
            return WidgetSkin(
                outerRadius = settings.cornerRadius.dp,
                cardRadius = settings.cardCornerRadius.dp,
                borderWidth = when {
                    palette.smoke != null -> 0.75.dp
                    glass == null -> 1.dp
                    else -> glass.borderWidth.coerceIn(0, 6).dp
                },
                borderColor = if (palette.isGlass) palette.outlineVariant else palette.cardBorder,
                cardBorderColor = palette.cardBorder,
                cardFill = palette.cardFill,
                cardBorderWidth = if (palette.isGlass) 0.dp else 1.dp,
            )
        }
    }
}

/** Где заканчивается текст в правой части широкой плитки. */
internal data class WidgetSmokeLayout(val splitAt: Float, val rightTextBottom: Float)

internal fun widgetSmokeLayout(
    layoutWidth: Dp,
    skin: WidgetSkin,
    wide: Boolean,
    hasData: Boolean,
    nextLessons: Int,
    teacherMode: Boolean,
): WidgetSmokeLayout? {
    if (!wide || !hasData) return null
    val split = 12.dp + skin.borderWidth + wideLeftWidth(wideLayoutWidth(layoutWidth, 12.dp)) +
        (WIDE_GAP_DP / 2f).dp
    val height = if (nextLessons == 0) 48f else {
        24f + nextLessons * if (teacherMode) 76f else 56f
    }
    return WidgetSmokeLayout(split.value, height)
}

internal fun widgetFrameFallback(palette: WidgetPalette): Color =
    palette.smoke?.let { palette.background.copy(alpha = it.readingOpacity) } ?: palette.background

@Composable
internal fun rememberWidgetFrame(
    size: DpSize,
    density: Float,
    palette: WidgetPalette,
    skin: WidgetSkin,
    smokeLayout: WidgetSmokeLayout? = null,
): Bitmap? = remember(size, density, palette, skin, smokeLayout) {
    runCatching { drawWidgetFrame(size, density, palette, skin, smokeLayout) }.getOrNull()
}

/**
 * Одна заливка и отдельно штрих рамки: прозрачный край не становится второй
 * подложкой на всю площадь. Тот же Bitmap видит Compose и передаёт Glance.
 * Ограничиваем разрешение подложки, чтобы набор адаптивных размеров виджета
 * не отправлял лаунчеру двенадцать полноразмерных Bitmap на плотных экранах.
 */
internal fun drawWidgetFrame(
    size: DpSize,
    density: Float,
    palette: WidgetPalette,
    skin: WidgetSkin,
    smokeLayout: WidgetSmokeLayout? = null,
): Bitmap {
    val widthDp = size.width.value.coerceAtLeast(1f)
    val heightDp = size.height.value.coerceAtLeast(1f)
    val scale = minOf(density.coerceAtLeast(0.75f), 1.5f, 512f / maxOf(widthDp, heightDp))
    val width = (widthDp * scale).roundToInt().coerceAtLeast(1)
    val height = (heightDp * scale).roundToInt().coerceAtLeast(1)
    val w = width.toFloat()
    val h = height.toFloat()
    val r = (skin.outerRadius.value * scale).coerceIn(0f, minOf(w, h) / 2)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val bounds = RectF(0f, 0f, w, h)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val smoke = palette.smoke
    if (smoke != null) {
        paint.isFilterBitmap = true
        paint.shader = smokeShader(palette.background, smoke, smokeLayout, widthDp, heightDp, w, h)
    } else {
        paint.color = palette.background.toArgb()
    }
    canvas.drawRoundRect(bounds, r, r, paint)
    paint.shader = null

    val glass = palette.glass
    // Цвет кисти не должен повторно умножать альфу градиента на альфу заливки.
    paint.alpha = 255
    val fromX = (1 + (glass?.lightDirection?.x ?: -1f)) * w / 2
    val fromY = (1 + (glass?.lightDirection?.y ?: -1f)) * h / 2
    val toX = w - fromX
    val toY = h - fromY
    val dx = toX - fromX
    val dy = toY - fromY

    fun gradient(
        x0: Float, y0: Float, x1: Float, y1: Float,
        colors: IntArray, positions: FloatArray,
    ) {
        paint.shader = LinearGradient(x0, y0, x1, y1, colors, positions, Shader.TileMode.CLAMP)
    }

    if (glass?.lightingEnabled == true) {
        val primaryLight = (glass.highlight / 100f).coerceIn(0f, 1f)
        val reflection = (glass.rimLight / 100f).coerceIn(0f, 1f)
        val light = palette.highlight
        if (primaryLight > 0f) {
            gradient(
                fromX, fromY, fromX + dx * 0.75f, fromY + dy * 0.75f,
                intArrayOf(light.alphaArgb(primaryLight * 0.30f), light.alphaArgb(primaryLight * 0.08f), light.alphaArgb(0f)),
                floatArrayOf(0f, 0.35f, 1f),
            )
            canvas.drawRoundRect(bounds, r, r, paint)
        }
        if (reflection > 0f) {
            gradient(
                toX, toY, toX - dx * 0.40f, toY - dy * 0.40f,
                intArrayOf(light.alphaArgb(reflection * 0.10f), light.alphaArgb(0f)),
                floatArrayOf(0f, 1f),
            )
            canvas.drawRoundRect(bounds, r, r, paint)
        }
        paint.shader = null
    }

    val stroke = (skin.borderWidth.value * scale).coerceAtMost(minOf(w, h) / 2f)
    if (stroke > 0f && skin.borderColor.alpha > 0f) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        val edge = skin.borderColor
        if (smoke != null) {
            paint.alpha = 255
            gradient(
                0f, 0f, w, h,
                intArrayOf(edge.toArgb(), edge.alphaArgb(edge.alpha * 0.52f), edge.alphaArgb(edge.alpha * 0.19f)),
                floatArrayOf(0f, 0.51f, 1f),
            )
        } else if (glass?.lightingEnabled == true) {
            paint.alpha = 255
            gradient(
                fromX, fromY, toX, toY,
                intArrayOf(edge.alphaArgb(edge.alpha * 1.35f), edge.toArgb(), edge.alphaArgb(edge.alpha * 0.30f)),
                floatArrayOf(0f, 0.45f, 1f),
            )
        } else {
            paint.color = edge.toArgb()
        }
        val inset = stroke / 2
        bounds.inset(inset, inset)
        val inner = (r - inset).coerceAtLeast(0f)
        canvas.drawRoundRect(bounds, inner, inner, paint)
    }
    return bitmap
}

/**
 * One sampled alpha field, not two overlapping cards. Lower alpha stays
 * visible around the text and in the empty part of the right column. Only
 * 32×24 samples: the native Canvas filters them when drawing the frame.
 */
private fun smokeShader(
    color: Color,
    smoke: WidgetSmoke,
    layout: WidgetSmokeLayout?,
    widthDp: Float,
    heightDp: Float,
    width: Float,
    height: Float,
): BitmapShader {
    val samplesX = 32
    val samplesY = 24
    val pixels = IntArray(samplesX * samplesY)
    for (row in 0 until samplesY) {
        val y = (row + 0.5f) / samplesY * heightDp
        for (col in 0 until samplesX) {
            val x = (col + 0.5f) / samplesX * widthDp
            val inner = smoothEdge(minOf(x, widthDp - x), 1f, 6f) *
                smoothEdge(minOf(y, heightDp - y), 1f, 5.5f)
            val mask = if (layout == null) {
                inner
            } else {
                val left = 1f - smoothEdge(x, layout.splitAt + 1f, layout.splitAt + 13f)
                val right = smoothEdge(x, layout.splitAt - 11f, layout.splitAt + 2f) *
                    (1f - smoothEdge(y, layout.rightTextBottom, layout.rightTextBottom + 21f))
                inner * maxOf(left, right)
            }
            val alpha = color.alpha + (smoke.readingOpacity - color.alpha) * mask
            pixels[row * samplesX + col] = color.alphaArgb(alpha)
        }
    }
    val field = Bitmap.createBitmap(pixels, samplesX, samplesY, Bitmap.Config.ARGB_8888)
    return BitmapShader(field, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(Matrix().apply { setScale(width / samplesX, height / samplesY) })
    }
}

private fun smoothEdge(value: Float, start: Float, end: Float): Float {
    val t = ((value - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun Color.alphaArgb(alpha: Float): Int =
    copy(alpha = alpha.coerceIn(0f, 1f)).toArgb()
