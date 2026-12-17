package ru.uust.vr11.schedule.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.ui.glass.GlassText
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Выбор произвольного цвета.
 *
 * Собран из стандартных элементов Compose: горизонтальный слайдер оттенка и
 * двухмерное поле «насыщенность × яркость». Новых зависимостей не требуется,
 * а поведение одинаково на всех версиях Android от minSdk.
 *
 * Цвет хранится и возвращается как `Long` в формате `0xAARRGGBB` — в том же
 * виде, в котором он лежит в настройках оформления.
 */
@Composable
fun GlassColorPickerDialog(
    title: String,
    initial: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialHsv = remember(initial) { argbToHsv(initial) }
    var hue by rememberSaveable(title, initial) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by rememberSaveable(title, initial) { mutableFloatStateOf(initialHsv[1]) }
    var value by rememberSaveable(title, initial) { mutableFloatStateOf(initialHsv[2]) }

    // Ручной ввод hex: позволяет вставить точный цвет из макета.
    var hex by rememberSaveable(title, initial) { mutableStateOf(argbToHex(initial)) }
    val parsedHex = parseHex(hex)
    val current = parsedHex ?: hsvToArgb(hue, saturation, value)

    fun selectColor(color: Long) {
        val hsv = argbToHsv(color)
        hue = hsv[0]
        saturation = hsv[1]
        value = hsv[2]
    }

    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        confirmButton = {
            FilledTonalButton(
                onClick = { parsedHex?.let(onConfirm) },
                enabled = parsedHex != null,
            ) { Text("Применить") }
        },
        containerColor = colors.surfaceContainerHigh,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurfaceVariant,
        text = {
            Column(modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                // Предпросмотр и текущее значение.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(current))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        GlassText(text = argbToHex(current), style = MaterialTheme.typography.bodyMedium)
                        GlassText(
                            text = "Нажмите на поле, чтобы выбрать цвет",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Поле насыщенности и яркости.
                SaturationValueField(
                    hue = hue,
                    saturation = saturation,
                    value = value,
                    onChange = { s, v ->
                        saturation = s
                        value = v
                        hex = argbToHex(hsvToArgb(hue, s, v))
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(text = "Оттенок", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = hue,
                    onValueChange = {
                        hue = it
                        hex = argbToHex(hsvToArgb(it, saturation, value))
                    },
                    valueRange = 0f..360f,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Готовые оттенки: у настройки цвета тонкая задача — «сделать чуть
                // холоднее», и подбирать её ползунками каждый раз долго.
                ColorSwatchRow(
                    selected = current,
                    onPick = { picked ->
                        selectColor(picked)
                        hex = argbToHex(picked)
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = hex,
                    onValueChange = { input ->
                        hex = input.trim().uppercase().take(32)
                        parseHex(hex)?.let(::selectColor)
                    },
                    singleLine = true,
                    label = { Text("HEX") },
                    isError = parsedHex == null,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (parsedHex == null) {
                    GlassText(
                        text = "Формат: #RRGGBB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
    )
}

/**
 * Двухмерное поле выбора: по горизонтали насыщенность, по вертикали яркость.
 *
 * Работает и перетаскиванием, и одиночным нажатием — на маленьком экране так
 * проще попасть в нужный оттенок.
 */
@Composable
private fun SaturationValueField(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (Float, Float) -> Unit,
) {
    val pureHue = Color(hsvToArgb(hue, 1f, 1f))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(hue) {
                detectTapGestures { position ->
                    onChange(
                        (position.x / size.width).coerceIn(0f, 1f),
                        1f - (position.y / size.height).coerceIn(0f, 1f),
                    )
                }
            }
            .pointerInput(hue) {
                detectDragGestures { change, _ ->
                    onChange(
                        (change.position.x / size.width).coerceIn(0f, 1f),
                        1f - (change.position.y / size.height).coerceIn(0f, 1f),
                    )
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
            // Белый → чистый оттенок по горизонтали.
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.White, pureHue),
                    startX = 0f,
                    endX = size.width,
                ),
                size = Size(size.width, size.height),
            )
            // Прозрачный → чёрный по вертикали: это и есть яркость.
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = size.height,
                ),
                size = Size(size.width, size.height),
            )

            // Маркер выбранного цвета.
            val marker = Offset(
                x = saturation.coerceIn(0f, 1f) * size.width,
                y = (1f - value.coerceIn(0f, 1f)) * size.height,
            )
            drawCircle(color = Color.White, radius = 9f, center = marker)
            drawCircle(color = Color.Black, radius = 9f, center = marker, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
        }
    }
}

/** Быстрый выбор готовых оттенков — чтобы не открывать поле ради базового цвета. */
@Composable
fun ColorSwatchRow(
    selected: Long,
    onPick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PRESET_SWATCHES.forEach { color ->
            val argb = color.argb().toLong() and 0xFFFFFFFFL
            val isSelected = selected == argb
            Box(
                modifier = Modifier.size(48.dp)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onPick(argb) })
                    .semantics { contentDescription = argbToHex(argb) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier.size(28.dp).clip(CircleShape).background(color).border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else
                            MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape,
                    ),
                )
            }
        }
    }
}

/** Готовые оттенки для быстрого выбора. */
private val PRESET_SWATCHES = listOf(
    Color(0xFF7FB4FF),
    Color(0xFF9CC2FF),
    Color(0xFF6FA6F0),
    Color(0xFFB8A6FF),
    Color(0xFFFF9EC4),
    Color(0xFF7AE0FF),
    Color(0xFF9FE8C8),
    Color(0xFFF2F5FA),
    Color(0xFF3A4356),
    Color(0xFF15181F),
)

/** Compose-цвет в ARGB для быстрых оттенков. */
private fun Color.argb(): Int = toArgb()

// ---- Преобразования HSV ↔ ARGB ----

/**
 * ARGB → [оттенок 0..360, насыщенность 0..1, яркость 0..1].
 *
 * Альфа отбрасывается: в оформлении она задаётся отдельной прозрачностью.
 */
internal fun argbToHsv(argb: Long): FloatArray {
    val r = ((argb shr 16) and 0xFF).toFloat() / 255f
    val g = ((argb shr 8) and 0xFF).toFloat() / 255f
    val b = (argb and 0xFF).toFloat() / 255f

    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min

    val hue = when {
        delta == 0f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    val normalizedHue = if (hue < 0f) hue + 360f else hue
    val saturation = if (max == 0f) 0f else delta / max
    return floatArrayOf(normalizedHue, saturation, max)
}

/** [оттенок, насыщенность, яркость] → непрозрачный ARGB. */
internal fun hsvToArgb(hue: Float, saturation: Float, value: Float): Long {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)

    val c = v * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = v - c

    val (r, g, b) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }

    val ri = ((r + m) * 255f).roundToInt().coerceIn(0, 255)
    val gi = ((g + m) * 255f).roundToInt().coerceIn(0, 255)
    val bi = ((b + m) * 255f).roundToInt().coerceIn(0, 255)

    return (0xFFL shl 24) or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong()
}

/** ARGB → строка `#RRGGBB`. */
internal fun argbToHex(argb: Long): String =
    "#%02X%02X%02X".format(
        (argb shr 16) and 0xFF,
        (argb shr 8) and 0xFF,
        argb and 0xFF,
    )

/**
 * Разбирает `#RRGGBB` или `RRGGBB`.
 *
 * @return непрозрачный ARGB или `null`, если строка не похожа на цвет
 */
internal fun parseHex(text: String): Long? {
    val clean = text.trim().removePrefix("#")
    if (clean.length != 6) return null
    // `toLongOrNull(16)` пропускает знак: «-12ABF» разобрался бы в
    // отрицательное число и дал мусорный цвет. Поэтому проверяем сами знаки.
    if (!clean.all { it.isHexDigit() }) return null
    val value = clean.toLongOrNull(16) ?: return null
    return (0xFFL shl 24) or value
}

/** Шестнадцатеричная цифра — то, что вообще допустимо в записи цвета. */
private fun Char.isHexDigit(): Boolean =
    this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'