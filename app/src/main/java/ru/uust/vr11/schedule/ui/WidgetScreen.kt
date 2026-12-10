package ru.uust.vr11.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.ui.glass.GlassButton
import ru.uust.vr11.schedule.ui.glass.GlassDialog
import ru.uust.vr11.schedule.ui.glass.GlassSubText
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.CardCorner
import ru.uust.vr11.schedule.ui.theme.NavBarContentInset
import ru.uust.vr11.schedule.ui.theme.TextPrimary
import ru.uust.vr11.schedule.ui.theme.TextSecondary
import ru.uust.vr11.schedule.widget.WidgetPalette
import ru.uust.vr11.schedule.widget.buildWidgetState
import ru.uust.vr11.schedule.widget.widgetPaletteFromScheme
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Экран «Виджет».
 *
 * Сверху крупный заголовок, под ним предпросмотр виджета, ниже — одна
 * сгруппированная карточка со всеми настройками. Никакого отдельного
 * «Применить» нет: каждое изменение сразу уходит в ViewModel, сохраняется в
 * DataStore и перерисовывает виджет на рабочем столе.
 *
 * @param viewModel состояние и действия
 * @param onAddWidget запрос на добавление виджета на рабочий стол
 */
@Composable
fun WidgetScreen(
    viewModel: SetupViewModel,
    onAddWidget: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val settings = state.widgetSettings

    LazyColumn(modifier = Modifier.fillMaxWidth()) {
        item { ScreenHeader(title = "Виджет") }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                WidgetPreview(settings = settings, schedule = state.schedule)

                Spacer(modifier = Modifier.height(12.dp))

                GlassButton(
                    onClick = {
                        haptics.click()
                        onAddWidget()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    primary = true,
                    verticalPadding = 12.dp,
                ) {
                    Text("Добавить на рабочий стол")
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                // Одна карточка на все настройки виджета: так экран читается
                // сверху вниз, а не как набор отдельных блоков.
                SettingsGroupCard(title = "Настройки виджета") {
                    CornerRadiusRow(
                        settings = settings,
                        onChange = viewModel::setCornerRadius,
                        haptics = haptics,
                    )

                    SettingsDivider(startPadding = 16.dp)

                    OpacityRow(
                        settings = settings,
                        onChange = viewModel::setBackgroundOpacity,
                        haptics = haptics,
                    )

                    SettingsDivider(startPadding = 16.dp)

                    ThemeRow(
                        settings = settings,
                        onChange = viewModel::setWidgetTheme,
                        haptics = haptics,
                    )

                    SettingsDivider(startPadding = 16.dp)

                    ToggleRow(
                        title = "Показывать ФИО преподавателя",
                        checked = settings.showTeacher,
                        onChange = viewModel::setShowTeacher,
                        haptics = haptics,
                    )

                    SettingsDivider(startPadding = 16.dp)

                    ToggleRow(
                        title = "Показывать номера пар",
                        subtitle = "Например, «2. 10:10–11:40»",
                        checked = settings.showLessonNumbers,
                        onChange = viewModel::setShowLessonNumbers,
                        haptics = haptics,
                    )
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Spacer(modifier = Modifier.height(20.dp))
                BatteryOptimizationHint()
            }
        }

        item { Spacer(modifier = Modifier.height(NavBarContentInset)) }
    }
}

/**
 * Миниатюра виджета: те же цвета, радиусы и правила, что и на рабочем столе.
 *
 * Высота не фиксирована: окно растягивается по содержимому, поэтому при
 * крупном системном шрифте время и нижняя строка не вылезают за границу и не
 * обрезаются. Заглушки показываются только пока расписание не загружено.
 *
 * @param settings настройки внешнего вида виджета
 * @param schedule расписание выбранной группы, если уже загружено
 */
@Composable
private fun WidgetPreview(settings: WidgetSettings, schedule: ScheduleData?) {
    val glass = AppGlassTheme.current != null

    // Цвета берутся из той же функции, что и у настоящего виджета: превью не
    // может разойтись с рабочим столом.
    val colors = widgetPaletteFromScheme(
        settings = settings,
        scheme = MaterialTheme.colorScheme,
        glass = AppGlassTheme.current?.settings,
    )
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
            // Подложка — мягкое пятно света из центра, без видимого края.
            // Ровная заливка давала вокруг виджета вторую рамку, и превью
            // читалось как коробка в коробке. На чёрном фоне пятно всё равно
            // нужно: без него не видно, что именно виджет затемняет.
            .background(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF343B4A),
                        0.50f to Color(0xFF14161C),
                        1.00f to Color.Transparent,
                    ),
                ),
                shape = RoundedCornerShape(CardCorner),
            )
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // В стекле кромка градиентная: блик в левом верхнем углу гаснет
                // к правому нижнему. В Material 3 — прежняя ровная рамка.
                .then(
                    if (glass) {
                        Modifier.border(
                            width = 0.8.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.40f),
                                    Color.White.copy(alpha = 0.16f),
                                    Color.White.copy(alpha = 0.05f),
                                ),
                                start = Offset.Zero,
                                end = Offset.Infinite,
                            ),
                            shape = RoundedCornerShape(outerRadius),
                        )
                    } else {
                        Modifier.background(colors.cardBorder, RoundedCornerShape(outerRadius))
                    },
                )
                .padding(1.dp)
                .background(colors.background, RoundedCornerShape(outerRadius))
                .padding(10.dp),
        ) {
            // Левая колонка ~46 % — как в виджете 4×2.
            Column(modifier = Modifier.weight(0.46f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = capsHeader,
                        modifier = Modifier.weight(1f),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = groupName,
                        fontSize = 7.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(text = "↻", fontSize = 10.sp, color = colors.primary)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = focus.subject,
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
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
                        // Яркий белый: поверх полупрозрачной подложки серый
                        // оттенок терялся и ФИО не читалось.
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = previewTime(focus),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                )

                Spacer(modifier = Modifier.height(2.dp))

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

            // Правая карточка ~54 % — как в виджете. В стекле у неё нет своей
            // рамки: снаружи уже есть кромка, и вторая линия рядом с ней
            // читалась как ошибка вёрстки. Вместо рамки — лёгкая подложка.
            val cardModifier = if (glass) {
                Modifier.background(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(cardRadius),
                )
            } else {
                Modifier
                    .background(colors.cardBorder, RoundedCornerShape(cardRadius))
                    .padding(1.dp)
                    .background(
                        colors.cardFill,
                        RoundedCornerShape((cardRadius - 1.dp).coerceAtLeast(0.dp)),
                    )
            }

            Column(
                modifier = Modifier
                    .weight(0.54f)
                    .then(cardModifier)
                    .padding(7.dp),
            ) {
                upcoming.forEach { lesson ->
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
    palette: WidgetPalette,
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
private fun PreviewDots(count: Int, bright: Int, palette: WidgetPalette) {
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

// ---- строки настроек ----

/** Скругление углов: ползунок по фиксированным ступеням плюс ручной ввод. */
@Composable
private fun CornerRadiusRow(
    settings: WidgetSettings,
    onChange: (Int) -> Unit,
    haptics: Haptics,
) {
    val values = WidgetSettings.CORNER_VALUES
    val index = values.indexOf(settings.cornerRadius).coerceIn(values.indices)
    var editing by rememberSaveable { mutableStateOf(false) }

    SliderRow(
        title = "Скругление углов",
        value = "${settings.cornerRadius} dp",
        onValueClick = {
            haptics.click()
            editing = true
        },
    ) {
        Slider(
            value = index.toFloat(),
            onValueChange = { raw ->
                val next = values[raw.roundToInt().coerceIn(values.indices)]
                // Тик — только при смене ступени: иначе вибрация сливается в
                // непрерывное гудение при ведении пальцем.
                if (next != settings.cornerRadius) haptics.tick()
                onChange(next)
            },
            valueRange = 0f..(values.size - 1).toFloat(),
            steps = (values.size - 2).coerceAtLeast(0),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (editing) {
        NumberInputDialog(
            title = "Скругление углов",
            initial = settings.cornerRadius,
            min = WidgetSettings.CORNER_MIN,
            max = WidgetSettings.CORNER_MAX,
            suffix = "dp",
            haptics = haptics,
            onConfirm = { value ->
                onChange(WidgetSettings.snapCorner(value))
                editing = false
            },
            onDismiss = { editing = false },
        )
    }
}

/** Прозрачность фона виджета. */
@Composable
private fun OpacityRow(
    settings: WidgetSettings,
    onChange: (Int) -> Unit,
    haptics: Haptics,
) {
    val values = WidgetSettings.OPACITY_VALUES
    val index = values.indexOf(settings.backgroundOpacity).coerceIn(values.indices)

    SliderRow(
        title = "Прозрачность фона",
        value = "${settings.backgroundOpacity}%",
    ) {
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
}

/** Цветовая тема виджета: системная, тёмная, светлая. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeRow(
    settings: WidgetSettings,
    onChange: (WidgetTheme) -> Unit,
    haptics: Haptics,
) {
    val themes = listOf(
        WidgetTheme.SYSTEM to "Системная",
        WidgetTheme.DARK to "Тёмная",
        WidgetTheme.LIGHT to "Светлая",
    )
    val selectedIndex = themes.indexOfFirst { it.first == settings.theme }.coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(
            text = "Цветовая тема",
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            themes.forEachIndexed { index, (theme, label) ->
                SegmentedButton(
                    selected = index == selectedIndex,
                    onClick = {
                        haptics.click()
                        if (theme != settings.theme) onChange(theme)
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = themes.size),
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
}

/** Строка с переключателем. */
@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    haptics: Haptics,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // Вся строка кликабельна: попасть по переключателю на ходу проще.
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
                maxLines = 2,
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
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
 * Строка «название — значение» с ползунком под ней.
 *
 * @param onValueClick `null` — значение не редактируется вручную
 */
@Composable
private fun SliderRow(
    title: String,
    value: String,
    onValueClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
            )
            Row(
                modifier = if (onValueClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .clickable(onClick = onValueClick)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                } else {
                    Modifier
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (onValueClick != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "✎",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    )
                }
            }
        }
        content()
    }
}

/**
 * Диалог ручного ввода числа.
 *
 * Значение клампится в [min]..[max] при подтверждении: ввести «7» для
 * прозрачности (20…100) можно — оно превратится в 20, а не будет отвергнуто.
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
    val clamped = parsed?.coerceIn(min, max)
    val outOfRange = parsed != null && clamped != parsed

    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        buttons = {
            GlassButton(
                onClick = {
                    haptics.click()
                    onDismiss()
                },
            ) { Text("Отмена") }
            Spacer(modifier = Modifier.width(8.dp))
            GlassButton(
                onClick = {
                    clamped?.let {
                        haptics.click()
                        onConfirm(it)
                    }
                },
                enabled = clamped != null,
                primary = true,
            ) { Text("Готово") }
        },
    ) {
        Column {
            OutlinedTextField(
                value = text,
                onValueChange = { input ->
                    // Только цифры: минус, точка и пробел здесь бессмысленны.
                    text = input.filter { it.isDigit() }.take(3)
                },
                singleLine = true,
                label = { Text("От $min до $max $suffix") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                keyboardActions = KeyboardActions(onDone = { clamped?.let(onConfirm) }),
            )
            if (outOfRange) {
                Spacer(modifier = Modifier.height(6.dp))
                GlassSubText(
                    text = "Будет сохранено как $clamped $suffix",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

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