package ru.uust.vr11.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Блок «Настройки внешнего вида виджета»: живое превью и элементы управления.
 *
 * Никакого отдельного «Применить» нет — каждое изменение сразу уходит
 * в ViewModel, сохраняется в DataStore и обновляет виджет.
 */
@Composable
fun WidgetSettingsSection(
    settings: WidgetSettings,
    onCornerRadius: (Int) -> Unit,
    onOpacity: (Int) -> Unit,
    onTheme: (WidgetTheme) -> Unit,
    onShowTeacher: (Boolean) -> Unit,
    onShowNumbers: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Настройки внешнего вида виджета",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Изменения применяются к виджету сразу",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(12.dp))

        WidgetPreview(settings = settings)

        Spacer(modifier = Modifier.height(16.dp))

        CornerRadiusSetting(settings = settings, onChange = onCornerRadius)

        Spacer(modifier = Modifier.height(12.dp))

        OpacitySetting(settings = settings, onChange = onOpacity)

        Spacer(modifier = Modifier.height(16.dp))

        ThemeSetting(settings = settings, onChange = onTheme)

        Spacer(modifier = Modifier.height(12.dp))

        ToggleSetting(
            title = "Показывать ФИО преподавателя",
            checked = settings.showTeacher,
            onChange = onShowTeacher,
        )

        ToggleSetting(
            title = "Показывать номера пар",
            subtitle = "Например, «2. 10:10–11:40»",
            checked = settings.showLessonNumbers,
            onChange = onShowNumbers,
        )
    }
}

/** Миниатюра виджета: те же цвета, радиусы и правила, что и на рабочем столе. */
@Composable
private fun WidgetPreview(settings: WidgetSettings) {
    // Цвета превью повторяют палитру виджета.
    val colors = previewPalette(settings)
    val outerRadius = settings.cornerRadius.dp
    val cardRadius = settings.cardCornerRadius.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(196.dp)
            // Имитация обоев, чтобы была видна прозрачность фона.
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(outerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        // Внешняя «стеклянная» обводка — как у настоящего виджета.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .background(
                    color = colors.outlineVariant.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(outerRadius),
                )
                .padding(1.dp)
                .background(
                    color = colors.background.copy(alpha = settings.opacityFactor),
                    shape = RoundedCornerShape(outerRadius - 1.dp),
                )
                .padding(12.dp),
        ) {
            // Левая колонка ~55 % — как в виджете 4×2.
            Column(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "СЛЕДУЮЩАЯ ПАРА · VR11",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        maxLines = 1,
                    )
                    Text(
                        text = "↻",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = PREVIEW_LESSONS[0].subject,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(4.dp))

                PreviewBadge(
                    text = "Пр • 305-ФМИТ",
                    palette = colors,
                    cardRadius = cardRadius,
                )

                if (settings.showTeacher) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = PREVIEW_LESSONS[0].teacher,
                        fontSize = 9.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // Крупное время — без номера пары, чтобы считывалось сразу.
                Text(
                    text = previewTime(PREVIEW_LESSONS[0]),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Подпись дня и точки прогресса в одной строке — как в виджете.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Сегодня",
                        modifier = Modifier.weight(1f),
                        fontSize = 10.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                    PreviewDots(count = 4, bright = 2, palette = colors)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Правая колонка ~45 % — «ДАЛЬШЕ» с собственной обводкой.
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .background(
                        color = colors.outlineVariant.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(cardRadius),
                    )
                    .padding(1.dp)
                    .background(
                        color = colors.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(cardRadius - 1.dp),
                    )
                    .padding(10.dp),
            ) {
                Text(
                    text = "ДАЛЬШЕ",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(6.dp))

                PREVIEW_NEXT.forEachIndexed { index, lesson ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = lesson.startLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                            maxLines = 1,
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        PreviewCabinetChip(text = lesson.cabinet, palette = colors)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = lesson.subject,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (index != PREVIEW_NEXT.lastIndex) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.outlineVariant.copy(alpha = 0.18f)),
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                    }
                }
            }
        }
    }
}

/** Компактный бейдж кабинета в «ДАЛЬШЕ» — как в виджете. */
@Composable
private fun PreviewCabinetChip(text: String, palette: PreviewPalette) {
    if (text.isBlank()) return

    Box(
        modifier = Modifier
            .background(
                color = palette.onSurfaceVariant.copy(alpha = 0.12f),
                shape = RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            fontSize = 8.sp,
            fontWeight = FontWeight.Medium,
            color = palette.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** «Пр • 305-ФМИТ» — та же плашка, что и в виджете. */
@Composable
private fun PreviewBadge(
    text: String,
    palette: PreviewPalette,
    cardRadius: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = Modifier
            .background(
                color = palette.primaryContainer,
                shape = RoundedCornerShape(if (cardRadius > 6.dp) 6.dp else cardRadius),
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = palette.onPrimaryContainer,
            maxLines = 1,
        )
    }
}

/** Точки-индикаторы пар — как в виджете. */
@Composable
private fun PreviewDots(count: Int, bright: Int, palette: PreviewPalette) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(
                        color = if (index < bright) palette.primary
                        else palette.onSurfaceVariant.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(50),
                    ),
            )
            if (index != count - 1) {
                Spacer(modifier = Modifier.width(3.dp))
            }
        }
    }
}

/** Время пары. Номер не выводится: в широком виджете его нет намеренно. */
private fun previewTime(lesson: Lesson): String =
    "${lesson.startLabel} – ${lesson.endLabel}"

private val PREVIEW_LESSONS = listOf(
    Lesson(
        number = "2",
        type = "Пр",
        cabinet = "305-ФМИТ",
        time = "10:10 - 11:40",
        subject = "Математика для разработчиков игр",
        teacher = "Иванов И. И.",
        start = LocalTime.of(10, 10),
        end = LocalTime.of(11, 40),
    ),
    Lesson(
        number = "3",
        type = "Лаб",
        cabinet = "412-ФМИТ",
        time = "12:00 - 13:30",
        subject = "Физика",
        teacher = "Петров П. П.",
        start = LocalTime.of(12, 0),
        end = LocalTime.of(13, 30),
    ),
)

/** Пары для правой колонки «ДАЛЬШЕ» в превью. */
private val PREVIEW_NEXT = listOf(
    PREVIEW_LESSONS[1],
    Lesson(
        number = "4",
        type = "Лек",
        cabinet = "201-ФМИТ",
        time = "14:10 - 15:40",
        subject = "Алгоритмы и структуры данных",
        teacher = "Сидоров С. С.",
        start = LocalTime.of(14, 10),
        end = LocalTime.of(15, 40),
    ),
)

/** Цвета превью — зеркало `WidgetPalette` без зависимости от Glance. */
private data class PreviewPalette(
    val background: androidx.compose.ui.graphics.Color,
    val surface: androidx.compose.ui.graphics.Color,
    val onSurface: androidx.compose.ui.graphics.Color,
    val surfaceVariant: androidx.compose.ui.graphics.Color,
    val onSurfaceVariant: androidx.compose.ui.graphics.Color,
    val primary: androidx.compose.ui.graphics.Color,
    val onPrimary: androidx.compose.ui.graphics.Color,
    val primaryContainer: androidx.compose.ui.graphics.Color,
    val onPrimaryContainer: androidx.compose.ui.graphics.Color,
    val secondaryContainer: androidx.compose.ui.graphics.Color,
    val onSecondaryContainer: androidx.compose.ui.graphics.Color,
    /** Цвет тонких обводок — как `outlineVariant` в `WidgetPalette`. */
    val outlineVariant: androidx.compose.ui.graphics.Color,
)

@Composable
private fun previewPalette(settings: WidgetSettings): PreviewPalette =
    when (settings.theme) {
        WidgetTheme.LIGHT -> LightPreview
        WidgetTheme.DARK -> DarkPreview
        WidgetTheme.SYSTEM -> {
            // Системная тема: берём цвета приложения — они уже Material You.
            val scheme = MaterialTheme.colorScheme
            PreviewPalette(
                background = scheme.surface,
                surface = scheme.surface,
                onSurface = scheme.onSurface,
                surfaceVariant = scheme.surfaceVariant,
                onSurfaceVariant = scheme.onSurfaceVariant,
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer,
                secondaryContainer = scheme.secondaryContainer,
                onSecondaryContainer = scheme.onSecondaryContainer,
                outlineVariant = scheme.outlineVariant,
            )
        }
    }

private val LightPreview = PreviewPalette(
    background = androidx.compose.ui.graphics.Color(0xFFFDFCFF),
    surface = androidx.compose.ui.graphics.Color(0xFFFDFCFF),
    onSurface = androidx.compose.ui.graphics.Color(0xFF1A1C1E),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE7E8EC),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF44474E),
    primary = androidx.compose.ui.graphics.Color(0xFF1F6FEB),
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = androidx.compose.ui.graphics.Color(0xFFD7E4FF),
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF001B3D),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFFDCE3F0),
    onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF1A1C1E),
    outlineVariant = androidx.compose.ui.graphics.Color(0xFF74777F),
)

private val DarkPreview = PreviewPalette(
    background = androidx.compose.ui.graphics.Color(0xFF16181C),
    surface = androidx.compose.ui.graphics.Color(0xFF16181C),
    onSurface = androidx.compose.ui.graphics.Color(0xFFE3E2E6),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF2A2D33),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFB6BAC4),
    primary = androidx.compose.ui.graphics.Color(0xFFA9C7FF),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF003063),
    primaryContainer = androidx.compose.ui.graphics.Color(0xFF00468C),
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD7E4FF),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFF3A3F47),
    onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFE3E2E6),
    outlineVariant = androidx.compose.ui.graphics.Color(0xFF8E9199),
)

@Composable
private fun CornerRadiusSetting(settings: WidgetSettings, onChange: (Int) -> Unit) {
    val values = WidgetSettings.CORNER_VALUES
    val index = values.indexOf(settings.cornerRadius).coerceAtLeast(0)

    SettingHeader(
        title = "Скругление углов",
        value = "${settings.cornerRadius} dp",
    )
    Slider(
        value = index.toFloat(),
        onValueChange = { raw -> onChange(values[raw.roundToInt().coerceIn(values.indices)]) },
        valueRange = 0f..(values.size - 1).toFloat(),
        steps = values.size - 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun OpacitySetting(settings: WidgetSettings, onChange: (Int) -> Unit) {
    val values = WidgetSettings.OPACITY_VALUES
    val index = values.indexOf(settings.backgroundOpacity).coerceAtLeast(0)

    SettingHeader(
        title = "Прозрачность фона",
        value = "${settings.backgroundOpacity}%",
    )
    Slider(
        value = index.toFloat(),
        onValueChange = { raw -> onChange(values[raw.roundToInt().coerceIn(values.indices)]) },
        valueRange = 0f..(values.size - 1).toFloat(),
        steps = values.size - 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSetting(settings: WidgetSettings, onChange: (WidgetTheme) -> Unit) {
    SettingHeader(title = "Цветовая тема виджета", value = null)

    val themes = listOf(
        WidgetTheme.SYSTEM to "Системная",
        WidgetTheme.DARK to "Тёмная",
        WidgetTheme.LIGHT to "Светлая",
    )
    val selectedIndex = themes.indexOfFirst { it.first == settings.theme }.coerceAtLeast(0)

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        themes.forEachIndexed { index, (theme, label) ->
            SegmentedButton(
                selected = index == selectedIndex,
                onClick = { onChange(theme) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = themes.size,
                ),
                icon = {},
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ToggleSetting(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingHeader(title: String, value: String?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
