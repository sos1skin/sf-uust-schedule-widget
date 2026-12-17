package ru.uust.vr11.schedule.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect as NativeRect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.model.glass.GlassSettings
import kotlin.math.roundToInt

/**
 * Палитра фона приложения.
 *
 * Liquid Glass требует, чтобы за стеклом что-то было: без подложки прозрачность
 * выглядит простым затемнением, и стекло перестаёт читаться. Фон рисуется один
 * раз на всё приложение, а стеклянные элементы берут из него уже размытый
 * фрагмент — именно это и есть backdrop blur, в отличие от размытия содержимого
 * самого элемента.
 */
@Immutable
data class GlassBackdropColors(
    val top: Color,
    val bottom: Color,
    val accents: List<AccentBlob>,
) {
    /**
     * Одно мягкое цветовое пятно поверх градиента.
     *
     * @param x центр по горизонтали, доля ширины 0..1
     * @param y центр по вертикали, доля высоты 0..1
     * @param radius радиус, доля меньшей стороны 0..1
     */
    @Immutable
    data class AccentBlob(
        val x: Float,
        val y: Float,
        val radius: Float,
        val color: Color,
    )
}

/**
 * Размытая копия фона в уменьшенном масштабе.
 *
 * Копия строится один раз на размер экрана и палитру, поэтому размытие не
 * попадает в кадр. Дальше каждый стеклянный элемент просто копирует из неё
 * нужный прямоугольник — это одна операция `drawBitmap`, сравнимая по цене с
 * обычной заливкой.
 *
 * @param bitmap уменьшенный и уже размытый фон
 * @param scale во сколько раз копия меньше экрана
 */
@Immutable
class BlurredBackdrop(
    val bitmap: Bitmap,
    val scale: Float,
) {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
        isAntiAlias = true
    }
    private val src = NativeRect()
    private val dst = RectF()

    /**
     * Копирует участок фона, который оказался бы под элементом, в текущий
     * `DrawScope`.
     *
     * @param origin положение элемента относительно корня фона
     * @param size размер элемента
     * @param zoom увеличение фрагмента — имитация линзы стекла
     * @param alpha непрозрачность подложки
     * @param destination положение результата внутри текущего элемента, не в корне экрана
     */
    fun drawSlice(
        drawScope: DrawScope,
        origin: Offset,
        size: Size,
        zoom: Float,
        alpha: Float,
        destination: Offset = Offset.Zero,
    ) {
        if (size.width <= 0.5f || size.height <= 0.5f) return
        val bw = bitmap.width
        val bh = bitmap.height
        if (bw <= 0 || bh <= 0) return

        val z = 1f + zoom.coerceIn(0f, 0.25f)
        val fullW = size.width / scale
        val fullH = size.height / scale
        val w = (fullW / z).coerceAtMost(bw.toFloat()).coerceAtLeast(1f)
        val h = (fullH / z).coerceAtMost(bh.toFloat()).coerceAtLeast(1f)

        val cx = origin.x / scale + fullW / 2f
        val cy = origin.y / scale + fullH / 2f
        val left = (cx - w / 2f).coerceIn(0f, (bw - w).coerceAtLeast(0f))
        val top = (cy - h / 2f).coerceIn(0f, (bh - h).coerceAtLeast(0f))

        src.set(
            left.roundToInt(),
            top.roundToInt(),
            (left + w).roundToInt().coerceAtMost(bw),
            (top + h).roundToInt().coerceAtMost(bh),
        )
        if (src.width() <= 0 || src.height() <= 0) return

        // Источник и назначение находятся в разных системах координат.
        // Картинка выбирается в корне фона, но Canvas уже привязан к элементу.
        dst.set(destination.x, destination.y, destination.x + size.width, destination.y + size.height)
        paint.alpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()

        drawScope.drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawBitmap(bitmap, src, dst, paint)
        }
    }
}

/**
 * Геометрия корня фона: где он находится на экране и какой участок занимает.
 *
 * Нужна, чтобы элемент любой вложенности мог перевести своё положение в
 * координаты размытой копии.
 */
@Immutable
data class GlassBackdropFrame(
    val button: BlurredBackdrop?,
    val panel: BlurredBackdrop?,
    val dialog: BlurredBackdrop?,
    val rootInRoot: Offset,
    val sizePx: Size,
) {
    fun forLevel(level: GlassLevel): BlurredBackdrop? = when (level) {
        GlassLevel.BUTTON -> button
        GlassLevel.PANEL -> panel
        GlassLevel.DIALOG -> dialog
        GlassLevel.CARD, GlassLevel.ELEMENT -> null
    }

    companion object {
        val Empty = GlassBackdropFrame(null, null, null, Offset.Zero, Size.Zero)
    }
}

@Immutable
data class GlassBlurRadii(val button: Int, val panel: Int, val dialog: Int) {
    companion object {
        internal fun from(settings: GlassSettings, density: Float): GlassBlurRadii {
            fun radius(level: GlassLevel): Int =
                (settings.blurRadiusFor(level) * density / DOWNSCALE).roundToInt()
            return GlassBlurRadii(
                button = radius(GlassLevel.BUTTON),
                panel = radius(GlassLevel.PANEL),
                dialog = radius(GlassLevel.DIALOG),
            )
        }
    }
}

/** Корень фона текущего экрана. Вне [GlassBackdropHost] эффект отключается. */
val LocalGlassBackdrop = staticCompositionLocalOf { GlassBackdropFrame.Empty }

/**
 * Корень стеклянного оформления.
 *
 * Рисует фон приложения и строит его размытую копию. Всё, что находится внутри,
 * видит её через [LocalGlassBackdrop] и берёт фрагмент ровно под собой.
 *
 * @param colors палитра фона; null в Material 3, чтобы не менять дерево экрана
 * @param radii радиусы в пикселях уменьшенной копии фона
 * @param paintBackdrop `false` — фон не рисуется, но размытая копия всё равно
 *   строится. Нужно предпросмотру: он занимает небольшую плитку, а не весь
 *   экран, и заливка фона ровно по её границам давала тёмный прямоугольник с
 *   прямыми углами посреди светлого экрана
 */
@Composable
fun GlassBackdropHost(
    colors: GlassBackdropColors?,
    radii: GlassBlurRadii,
    modifier: Modifier = Modifier,
    paintBackdrop: Boolean = true,
    content: @Composable () -> Unit,
) {
    var sizePx by remember { mutableStateOf(Size.Zero) }
    var rootPos by remember { mutableStateOf(Offset.Zero) }

    val source = remember(colors, sizePx) { colors?.let { buildBackdrop(it, sizePx) } }
    val button = remember(source, radii.button) { source?.withRadius(radii.button) }
    // Совпадающие радиусы используют один буфер; изменение одного ползунка
    // не переразмывает остальные роли с независимыми радиусами.
    val panel = if (radii.panel == radii.button) button else
        remember(source, radii.panel) { source?.withRadius(radii.panel) }
    val dialog = when (radii.dialog) {
        radii.button -> button
        radii.panel -> panel
        else -> remember(source, radii.dialog) { source?.withRadius(radii.dialog) }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned {
                val nextSize = Size(it.size.width.toFloat(), it.size.height.toFloat())
                if (nextSize != sizePx) sizePx = nextSize
                rootPos = it.positionInRoot()
            }
            .then(
                if (colors != null && paintBackdrop) Modifier.drawBehind { drawBackdrop(colors) } else Modifier,
            ),
    ) {
        CompositionLocalProvider(
            LocalGlassBackdrop provides GlassBackdropFrame(button, panel, dialog, rootPos, sizePx),
        ) {
            content()
        }
    }
}

/**
 * Смещение элемента относительно корня фона.
 *
 * Возвращает состояние, которое читается **внутри** `drawBehind`: тогда
 * прокрутка вызывает перерисовку без рекомпозиции карточки, и список
 * прокручивается без просадок.
 */
@Composable
fun rememberBackdropOffset(): androidx.compose.runtime.MutableState<Offset> =
    remember { mutableStateOf(Offset.Zero) }

/** Записывает положение элемента относительно корня фона в [state]. */
fun Modifier.trackBackdrop(
    state: androidx.compose.runtime.MutableState<Offset>,
    rootInRoot: Offset,
): Modifier = onGloballyPositioned { coordinates ->
    state.value = coordinates.positionInRoot() - rootInRoot
}

/** Рисует фон: вертикальный градиент и мягкие цветовые пятна. */
fun DrawScope.drawBackdrop(colors: GlassBackdropColors) {
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(colors.top, colors.bottom),
            start = Offset.Zero,
            end = Offset(size.width * 0.35f, size.height),
        ),
    )
    colors.accents.forEach { blob ->
        val radius = (blob.radius * size.minDimension).coerceAtLeast(1f)
        val center = Offset(blob.x * size.width, blob.y * size.height)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(blob.color, blob.color.copy(alpha = 0f)),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

/**
 * Строит общую уменьшенную копию фона.
 *
 * Работает на всех версиях от Android 8 и не зависит от поддержки эффектов
 * конкретной прошивкой. Размытие рабочих копий не меняет этот буфер.
 */
private fun buildBackdrop(
    colors: GlassBackdropColors,
    sizePx: Size,
): BlurredBackdrop? {
    if (sizePx.width <= 0f || sizePx.height <= 0f) return null

    return runCatching {
        val scale = DOWNSCALE
        val w = (sizePx.width / scale).roundToInt()
            .coerceIn(MIN_DIMENSION, sizePx.width.roundToInt().coerceAtLeast(MIN_DIMENSION))
        val h = (sizePx.height / scale).roundToInt()
            .coerceIn(MIN_DIMENSION, sizePx.height.roundToInt().coerceAtLeast(MIN_DIMENSION))

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val gradient = LinearGradient(
            0f,
            0f,
            w * 0.35f,
            h.toFloat(),
            intArrayOf(colors.top.toArgb(), colors.bottom.toArgb()),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = gradient
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        colors.accents.forEach { blob ->
            val radius = (blob.radius * minOf(w, h)).coerceAtLeast(1f)
            val blobPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val solid = blob.color.toArgb()
            blobPaint.shader = RadialGradient(
                blob.x * w,
                blob.y * h,
                radius,
                intArrayOf(solid, solid and 0x00FFFFFF),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(blob.x * w, blob.y * h, radius, blobPaint)
        }

        BlurredBackdrop(bitmap, scale)
    }.getOrNull()
}

private fun BlurredBackdrop.withRadius(radius: Int): BlurredBackdrop? {
    if (radius == 0) return this
    return runCatching {
        val copy = checkNotNull(bitmap.copy(Bitmap.Config.ARGB_8888, true))
        boxBlurInPlace(copy, radius)
        BlurredBackdrop(copy, scale)
    }.getOrNull()
}

/**
 * Box blur по пикселям копии (два прохода, горизонтальный и вертикальный).
 *
 * Работает на маленькой bitmap, поэтому обходится без RenderScript и
 * RenderEffect: одинаковый результат на любой версии Android, без риска, что
 * конкретная прошивка проигнорирует эффект.
 */
private fun boxBlurInPlace(bitmap: Bitmap, radius: Int) {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0 || radius <= 0) return

    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

    val temp = IntArray(w * h)
    horizontalBlur(pixels, temp, w, h, radius)
    verticalBlur(temp, pixels, w, h, radius)

    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
}

private fun horizontalBlur(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val window = radius * 2 + 1
    for (y in 0 until h) {
        val row = y * w
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val pixel = src[row + i.coerceIn(0, w - 1)]
            a += (pixel ushr 24) and 0xFF
            r += (pixel ushr 16) and 0xFF
            g += (pixel ushr 8) and 0xFF
            b += pixel and 0xFF
        }
        for (x in 0 until w) {
            dst[row + x] = ((a / window) shl 24) or
                ((r / window) shl 16) or
                ((g / window) shl 8) or
                (b / window)

            val incoming = src[row + (x + radius + 1).coerceAtMost(w - 1)]
            val outgoing = src[row + (x - radius).coerceAtLeast(0)]
            a += ((incoming ushr 24) and 0xFF) - ((outgoing ushr 24) and 0xFF)
            r += ((incoming ushr 16) and 0xFF) - ((outgoing ushr 16) and 0xFF)
            g += ((incoming ushr 8) and 0xFF) - ((outgoing ushr 8) and 0xFF)
            b += (incoming and 0xFF) - (outgoing and 0xFF)
        }
    }
}

private fun verticalBlur(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val window = radius * 2 + 1
    for (x in 0 until w) {
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val pixel = src[i.coerceIn(0, h - 1) * w + x]
            a += (pixel ushr 24) and 0xFF
            r += (pixel ushr 16) and 0xFF
            g += (pixel ushr 8) and 0xFF
            b += pixel and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = ((a / window) shl 24) or
                ((r / window) shl 16) or
                ((g / window) shl 8) or
                (b / window)

            val incoming = src[(y + radius + 1).coerceAtMost(h - 1) * w + x]
            val outgoing = src[(y - radius).coerceAtLeast(0) * w + x]
            a += ((incoming ushr 24) and 0xFF) - ((outgoing ushr 24) and 0xFF)
            r += ((incoming ushr 16) and 0xFF) - ((outgoing ushr 16) and 0xFF)
            g += ((incoming ushr 8) and 0xFF) - ((outgoing ushr 8) and 0xFF)
            b += (incoming and 0xFF) - (outgoing and 0xFF)
        }
    }
}

/**
 * Мягкие поля света за стеклом. Заводская подложка нейтральна:
 * тёмная схема почти чёрная, светлая — светло-серая. Пользовательский оттенок
 * действует только на само стекло.
 */
fun backdropColorsFor(settings: GlassSettings, dark: Boolean): GlassBackdropColors {
    val tint = Color(settings.tint)
    val cardTint = Color(settings.cardTint)
    val panelTint = Color(settings.panelTint)
    val strength = (settings.tintStrength / 100f * settings.tintSaturation / 100f).coerceAtMost(0.36f)
    fun blob(x: Float, y: Float, radius: Float, base: Color, tint: Color, alpha: Float) =
        GlassBackdropColors.AccentBlob(x, y, radius, mix(base, tint, strength).copy(alpha = alpha))

    return if (dark) {
        GlassBackdropColors(
            top = mix(Color(0xFF111112), tint, strength * 0.20f),
            bottom = mix(Color(0xFF09090A), panelTint, strength * 0.18f),
            accents = listOf(
                blob(0.10f, 0.02f, 1.08f, Color(0xFF414144), tint, 0.28f),
                blob(0.98f, 0.27f, 0.77f, Color(0xFF323235), panelTint, 0.22f),
                blob(0.48f, 1.02f, 0.93f, Color(0xFF363638), cardTint, 0.25f),
            ),
        )
    } else {
        GlassBackdropColors(
            top = mix(Color(0xFFFAFAFB), tint, strength * 0.45f),
            bottom = mix(Color(0xFFEBEBED), panelTint, strength * 0.55f),
            accents = listOf(
                blob(0.10f, 0.05f, 0.99f, Color(0xFFFDFDFE), tint, 0.76f),
                blob(0.97f, 0.27f, 0.83f, Color(0xFFD3D3D7), panelTint, 0.32f),
                blob(0.37f, 1.03f, 0.96f, Color(0xFFFCFCFD), cardTint, 0.63f),
            ),
        )
    }
}

/** Линейное смешивание двух цветов: [fraction] — доля [over]. */
internal fun mix(base: Color, over: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = base.red * (1f - f) + over.red * f,
        green = base.green * (1f - f) + over.green * f,
        blue = base.blue * (1f - f) + over.blue * f,
        alpha = 1f,
    )
}

/** Во сколько раз уменьшается копия фона перед размытием. */
private const val DOWNSCALE = 6f

/** Минимальный размер копии: меньше — теряется плавность градиента. */
private const val MIN_DIMENSION = 8