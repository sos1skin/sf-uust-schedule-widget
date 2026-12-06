package ru.uust.vr11.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.widget.buildWidgetState
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Блок «Настройки внешнего вида виджета»: живое превью и элементы управления.
 *
 * Никакого отдельного «Применить» нет — каждое изменение сразу уходит
 * в ViewModel, сохраняется в DataStore и обновляет виджет.
 *
 * @param schedule расписание выбранной группы, если оно уже загружено:
 *   превью показывает реальные пары вместо заглушек.
 */
@Composable
fun WidgetSettingsSection(
    settings: WidgetSettings,
    onCornerRadius: (Int) -> Unit,
    onOpacity: (Int) -> Unit,
    onTheme: (WidgetTheme) -> Unit,
    onShowTeacher: (Boolean) -> Unit,
    onShowNumbers: (Boolean) -> Unit,
    schedule: ScheduleData? = null,
) {
    val haptics = rememberHaptics()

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

        WidgetPreview(settings = settings, schedule = schedule)

        Spacer(modifier = Modifier.height(16.dp))

        CornerRadiusSetting(
            settings = settings,
            onChange = onCornerRadius,
            haptics = haptics,
        )

        Spacer(modifier = Modifier.height(12.dp))

        OpacitySetting(
            settings = settings,
            onChange = onOpacity,
            haptics = haptics,
        )

        Spacer(modifier = Modifier.height(16.dp))

        ThemeSetting(
            settings = settings,
            onChange = onTheme,
            haptics = haptics,
        )

        Spacer(modifier = Modifier.height(12.dp))

        ToggleSetting(
            title = "Показывать ФИО преподавателя",
            checked = settings.showTeacher,
            onChange = onShowTeacher,
            haptics = haptics,
        )

        ToggleSetting(
            title = "Показывать номера пар",
            subtitle = "Например, «2. 10:10–11:40»",
            checked = settings.showLessonNumbers,
            onChange = onShowNumbers,
            haptics = haptics,
        )
    }
}

/**
 * Миниатюра виджета: те же цвета, радиусы и правила, что и на рабочем столе.
 *
 * Если расписание уже загружено, берём реальную главную пару и реальный список
 * «дальше» — ровно то, что увидит пользователь на рабочем столе.
 */
@Composable
private fun WidgetPreview(settings: WidgetSettings, schedule: ScheduleData?) {
    // Цвета превью повторяют палитру виджета.
    val colors = previewPalette(settings)
    val outerRadius = settings.cornerRadius.dp
    val cardRadius = settings.cardCornerRadius.dp.coerceAtLeast(0.dp)

    // Единая точка правды: то же состояние, что строит сам виджет.
    val state = remember(schedule, settings) {
        schedule?.let { buildWidgetState(groupName = it.groupName, data = it, settings = settings) }
    }
    val focus = state?.focusLesson ?: PREVIEW_LESSONS[0]
    val upcoming = state?.nextLessons?.takeIf { it.isNotEmpty() } ?: PREVIEW_NEXT
    val capsHeader = state?.capsHeader ?: "СЛЕДУЮЩАЯ ПАРА"
    val groupName = state?.groupName?.takeIf { it.isNotBlank() } ?: "VR11"
    val dayLabel = state?.relativeDayLabel?.takeIf { it.isNotBlank() } ?: "Сегодня"
    val dotCount = state?.lessons?.size?.takeIf { it > 0 } ?: 4
    val brightDots = state?.brightDots ?: 2

    Box(
        modifier = Modifier
            .fillMaxWidth()
            // Чуть выше, чем настоящая ячейка 4×2: время внизу не обрезается.
            .height(175.dp)
            // Имитация обоев, чтобы была видна прозрачность фона.
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(outerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        // Внешняя «стеклянная» обводка — как у настоящего виджета.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .background(
                    color = colors.outlineVariant.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(outerRadius),
                )
                .padding(1.dp)
                .background(
                    color = colors.background.copy(alpha = settings.opacityFactor),
                    shape = RoundedCornerShape((outerRadius - 1.dp).coerceAtLeast(0.dp)),
                )
                .padding(12.dp),
        ) {
            // Левая колонка ~46 % — как в виджете 4×2.
            Column(modifier = Modifier.weight(0.46f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$capsHeader · $groupName",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "↻",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = focus.subject,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(4.dp))

                PreviewBadge(
                    text = previewBadge(focus),
                    palette = colors,
                    cardRadius = cardRadius,
                )

                if (settings.showTeacher && focus.teacher.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = focus.teacher,
                        fontSize = 9.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // Крупное время — без номера пары, чтобы считывалось сразу.
                Text(
                    text = previewTime(focus),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Подпись дня и точки прогресса в одной строке — как в виджете.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = dayLabel,
                        modifier = Modifier.weight(1f),
                        fontSize = 10.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                    PreviewDots(count = dotCount, bright = brightDots, palette = colors)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Правая карточка ~54 % — как в виджете, без заголовка «ДАЛЬШЕ».
            Column(
                modifier = Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
                    .background(
                        color = colors.outlineVariant.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(cardRadius),
                    )
                    .padding(1.dp)
                    .background(
                        color = colors.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape((cardRadius - 1.dp).coerceAtLeast(0.dp)),
                    )
                    .padding(8.dp),
            ) {
                upcoming.forEach { lesson ->
                    // Один элемент списка — один Column с отступами по вертикали,
                    // как NextLessonItem в виджете (разделителей нет).
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 4.dp, end = 6.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = lesson.startLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = lesson.cabinet,
                                fontSize = 10.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = lesson.subject,
                            modifier = Modifier.fillMaxWidth(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** «Пр • 305-ФМИТ» — та же плашка, что и в виджете. */
@Composable
private fun PreviewBadge(
    text: String,
    palette: PreviewPalette,
    cardRadius: androidx.compose.ui.unit.Dp,
) {
    if (text.isBlank()) return

    Box(
        modifier = Modifier
            .background(
                color = palette.primaryContainer,
                shape = RoundedCornerShape(
                    if (cardRadius > 6.dp) 6.dp else cardRadius.coerceAtLeast(0.dp),
                ),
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
    if (count <= 0) return

    val dots = count.coerceAtMost(8)
    val brightCount = bright.coerceIn(0, dots)

    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(dots) { index ->
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(
                        color = if (index < brightCount) palette.primary
                        else palette.onSurfaceVariant.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(50),
                    ),
            )
            if (index != dots - 1) {
                Spacer(modifier = Modifier.width(3.dp))
            }
        }
    }
}

/** Время пары. Номер не выводится: в широком виджете его нет намеренно. */
private fun previewTime(lesson: Lesson): String =
    "${lesson.startLabel} – ${lesson.endLabel}"

/** «Пр • 305-ФМИТ» — как badgeText в виджете. */
private fun previewBadge(lesson: Lesson): String =
    listOf(lesson.type, lesson.cabinet)
        .filter { it.isNotBlank() }
        .joinToString(" • ")

/** Заглушки, пока расписание не загружено. */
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

/** Пары для правой колонки превью, когда расписание ещё не загружено. */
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

/** Палитра превью — повторяет [WidgetPalette] виджета. */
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
            val scheme = MaterialTheme.colorScheme
            PreviewPalette(
                background = scheme.background,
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

/**
 * Ползунок скругления с шагом 1 dp и ручным вводом точного значения:
 * плашка справа — кликабельный чип с иконкой карандаша, открывающий диалог ввода.
 */
@Composable
private fun CornerRadiusSetting(
    settings: WidgetSettings,
    onChange: (Int) -> Unit,
    haptics: Haptics,
) {
    val values = WidgetSettings.CORNER_VALUES
    val index = values.indexOf(settings.cornerRadius).coerceIn(values.indices)
    var editing by rememberSaveable { mutableStateOf(false) }

    SettingHeader(
        title = "Скругление углов",
        value = "${settings.cornerRadius} dp",
        onValueClick = {
            haptics.click()
            editing = true
        },
    )

    Slider(
        value = index.toFloat(),
        onValueChange = { raw ->
            val next = values[raw.roundToInt().coerceIn(values.indices)]
            // Тик — только когда ступень действительно сменилась: иначе вибрация
            // сливалась бы в непрерывное гудение при ведении пальцем.
            if (next != settings.cornerRadius) haptics.tick()
            onChange(next)
        },
        valueRange = 0f..(values.size - 1).toFloat(),
        // 29 ступеней (0…28 dp) → 27 промежуточных шагов.
        steps = (values.size - 2).coerceAtLeast(0),
        modifier = Modifier.fillMaxWidth(),
    )

    if (editing) {
        NumberInputDialog(
            title = "Скругление углов",
            initial = settings.cornerRadius,
            min = WidgetSettings.CORNER_MIN,
            max = WidgetSettings.CORNER_MAX,
            suffix = "dp",
            haptics = haptics,
            onConfirm = { value ->
                // Клампим в 0..28 перед сохранением: в DataStore и виджет
                // не должно попасть значение вне диапазона.
                onChange(WidgetSettings.snapCorner(value))
                editing = false
            },
            onDismiss = { editing = false },
        )
    }
}

@Composable
private fun OpacitySetting(
    settings: WidgetSettings,
    onChange: (Int) -> Unit,
    haptics: Haptics,
) {
    val values = WidgetSettings.OPACITY_VALUES
    val index = values.indexOf(settings.backgroundOpacity).coerceIn(values.indices)

    SettingHeader(
        title = "Прозрачность фона",
        value = "${settings.backgroundOpacity}%",
    )
    Slider(
        value = index.toFloat(),
        onValueChange = { raw ->
            val next = values[raw.roundToInt().coerceIn(values.indices)]
            if (next != settings.backgroundOpacity) haptics.tick()
            onChange(next)
        },
        valueRange = 0f..(values.size - 1).toFloat(),
        steps = (values.size - 2).coerceAtLeast(0),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Диалог ручного ввода числа.
 *
 * Значение клампится в [min]..[max] при подтверждении, поэтому ввести «7» в поле
 * для прозрачности (20…100) можно — оно превратится в 20, а не будет отвергнуто.
 */
@Composable
private fun NumberInputDialog(
    title: String,
    initial: Int,
    min: Int,
    max: Int,
    suffix: String,
    haptics: Haptics,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial.toString()) }
    val parsed = text.trim().toIntOrNull()
    // Клампим сразу для подсказки: подтверждение доступно, пока в поле есть цифры.
    val clamped = parsed?.coerceIn(min, max)
    val outOfRange = parsed != null && clamped != parsed

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { input ->
                        // Только цифры: минус, точка и пробел в этом поле бессмысленны.
                        text = input.filter { it.isDigit() }.take(3)
                    },
                    singleLine = true,
                    label = { Text("От $min до $max $suffix") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    keyboardActions = KeyboardActions(
                        onDone = { clamped?.let(onConfirm) },
                    ),
                )
                if (outOfRange) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Будет сохранено как $clamped $suffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    clamped?.let {
                        haptics.click()
                        onConfirm(it)
                    }
                },
                enabled = clamped != null,
            ) { Text("Готово") }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    onDismiss()
                },
            ) { Text("Отмена") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSetting(
    settings: WidgetSettings,
    onChange: (WidgetTheme) -> Unit,
    haptics: Haptics,
) {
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
                onClick = {
                    haptics.click()
                    if (theme != settings.theme) onChange(theme)
                },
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
    haptics: Haptics,
    subtitle: String? = null,
) {
    // Вся строка кликабельна: попасть по переключателю на ходу проще.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.click()
                onChange(!checked)
            }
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
        Switch(
            checked = checked,
            onCheckedChange = { value ->
                haptics.click()
                onChange(value)
            },
        )
    }
}

/**
 * Заголовок настройки: название слева, значение справа.
 *
 * Если передан [onValueClick], значение становится интерактивным чипом —
 * с мягкой подложкой, тонкой рамкой и иконкой карандаша, чтобы было видно,
 * что по нему можно нажать и ввести точное число.
 */
@Composable
private fun SettingHeader(
    title: String,
    value: String?,
    onValueClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
        if (value == null) return@Row

        if (onValueClick == null) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        } else {
            Row(
                modifier = Modifier
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                    )
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable(onClick = onValueClick)
                    .padding(start = 10.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.width(4.dp))
                // Карандаш: подсказывает, что значение можно ввести вручную.
                Text(
                    text = "✎",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                )
            }
        }
    }
}
