package ru.uust.vr11.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.uust.vr11.schedule.model.WidgetFinish
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.ui.glass.GlassButton
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.glass.GlassDialog
import ru.uust.vr11.schedule.ui.glass.GlassSubText
import ru.uust.vr11.schedule.ui.theme.TextPrimary
import ru.uust.vr11.schedule.ui.theme.TextSecondary
import ru.uust.vr11.schedule.ui.widget.WidgetSchedulePreview
import ru.uust.vr11.schedule.widget.resolveWidgetAppearance
import kotlin.math.roundToInt

/**
 * Экран «Виджет».
 *
 * Предпросмотр и установка находятся над группами внешнего вида и содержимого. Никакого отдельного
 * «Применить» нет: каждое изменение сразу уходит в ViewModel, сохраняется в
 * DataStore и перерисовывает виджет на рабочем столе.
 *
 * @param viewModel состояние и действия
 */
@Composable
fun WidgetScreen(
    viewModel: SetupViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val settings = state.widgetSettings
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var pinResult by remember { mutableStateOf<WidgetPinResult?>(null) }

    LazyColumn(modifier = Modifier.fillMaxWidth()) {
        item {
            ScreenHeader(
                title = "Виджет",
                eyebrow = "РАБОЧИЙ СТОЛ",
                subtitle = "Расписание на главном экране телефона",
            )
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                WidgetPreviewFrame(title = "Предпросмотр · 4×2") {
                    WidgetSchedulePreview(
                        settings = settings, schedule = state.schedule,
                        glassSettings = resolveWidgetAppearance(state.themeSettings).glass,
                    )
                }
                if (state.themeSettings.isGlass || settings.opacityFactor < 1f) {
                    Text(
                        text = "Полупрозрачный фон на рабочем столе смешивается с обоями.",
                        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        haptics.click()
                        pinResult = requestScheduleWidgetPin(context)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Добавить на рабочий стол", color = colors.onPrimary)
                }

                pinResult?.let { result ->
                    Spacer(modifier = Modifier.height(8.dp))
                    WidgetPinHelp(result)
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                SettingsGroupCard(title = "Внешний вид") {
                    WidgetFinishRow(
                        selected = settings.finish,
                        onSelect = viewModel::setWidgetFinish,
                        haptics = haptics,
                    )

                    SettingsDivider(startPadding = 16.dp)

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
                        glass = state.themeSettings.isGlass,
                    )

                    SettingsDivider(startPadding = 16.dp)

                    ThemeRow(
                        settings = settings,
                        onChange = viewModel::setWidgetTheme,
                        haptics = haptics,
                    )

                }

                Spacer(modifier = Modifier.height(16.dp))

                SettingsGroupCard(title = "Содержимое") {
                    ToggleRow(
                        title = "Показывать ФИО преподавателя",
                        subtitle = "В широком виджете в режиме «Группы»",
                        checked = settings.showTeacher,
                        onChange = viewModel::setShowTeacher,
                        haptics = haptics,
                    )

                    SettingsDivider(startPadding = 16.dp)

                    ToggleRow(
                        title = "Показывать номера пар",
                        subtitle = "В компактном виджете 2×2, например «2. 10:10–11:40»",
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

        item { Spacer(modifier = Modifier.height(20.dp)) }
    }
}

@Composable
private fun WidgetPinHelp(result: WidgetPinResult) {
    val status = when (result) {
        WidgetPinResult.REQUESTED -> "Запрос отправлен. Подтвердите добавление на главном экране."
        WidgetPinResult.UNSUPPORTED -> "Главный экран не поддерживает добавление из приложения."
        WidgetPinResult.NOT_ACCEPTED -> "Главный экран не принял запрос на добавление."
        WidgetPinResult.ERROR -> "Не удалось открыть окно добавления."
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Чтобы добавить вручную, удерживайте свободное место на главном экране, " +
                    "откройте «Виджеты» и выберите «Расписание УУНиТ».",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Обрамление предпросмотра в приложении, независимо от оформления виджета. */
@Composable
internal fun WidgetPreviewFrame(
    title: String,
    modifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    GlassCard(modifier = modifier.fillMaxWidth(), contentPadding = 8.dp) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                badge?.invoke()
            }
            content()
        }
    }
}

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

/** Оформление применяется к плитке, а не к текущей теме приложения. */
@Composable
private fun WidgetFinishRow(
    selected: WidgetFinish,
    onSelect: (WidgetFinish) -> Unit,
    haptics: Haptics,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text("Стиль виджета", style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
        Text(
            "Только для виджета на рабочем столе",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            listOf(
                WidgetFinish.APP_THEME to "Как в приложении",
                WidgetFinish.FROSTED_SMOKE to "Дымчатое стекло",
            ).forEach { (finish, label) ->
                val active = finish == selected
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .selectable(selected = active, role = Role.RadioButton, onClick = {
                            if (!active) {
                                haptics.click()
                                onSelect(finish)
                            }
                        })
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected = active, onClick = null)
                    Text(
                        label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface,
                    )
                }
            }
        }
    }
}

/** Непрозрачность фона виджета. */
@Composable
private fun OpacityRow(
    settings: WidgetSettings,
    onChange: (Int) -> Unit,
    haptics: Haptics,
    glass: Boolean,
) {
    val values = WidgetSettings.OPACITY_VALUES
    val opacity = settings.visibleOpacity
    val smoked = settings.finish == WidgetFinish.FROSTED_SMOKE
    val index = values.indexOf(opacity).coerceIn(values.indices)

    SliderRow(
        title = if (smoked) "Плотность дымки" else "Плотность фона",
        value = "$opacity%",
        hint = when {
            smoked -> "Чем ниже плотность, тем заметнее цвета обоев."
            glass -> "Стекло сохраняет подложку для читаемости текста."
            else -> null
        },
    ) {
        Slider(
            value = index.toFloat(),
            onValueChange = { raw ->
                val next = values[raw.roundToInt().coerceIn(values.indices)]
                if (next != opacity) {
                    haptics.tick()
                    onChange(next)
                }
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
            // Вся строка — один переключатель, а не подпись плюс отдельный
            // `Switch`. Раньше кликабельным был только сам переключатель, и
            // сервис чтения с экрана останавливался на подписи без состояния, а
            // затем на узле `NAF="true"` без названия: одна настройка читалась
            // двумя остановками, и ни одна не говорила «включено».
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = {
                    haptics.click()
                    onChange(it)
                },
            )
            .semantics(mergeDescendants = true) {}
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
        // `null`: состояние показывает, но жест объявляет строка выше — иначе
        // переключатель стал бы второй остановкой с тем же действием.
        Switch(checked = checked, onCheckedChange = null)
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
    hint: String? = null,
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
                        // Кнопка-значение: подпись «18 dp» рядом со значком
                        // карандаша — это не текст, а действие. Без роли и
                        // площади нажатия сервис чтения с экрана объявлял её
                        // просто «кнопка», а палец попадал в плашку высотой
                        // около 26 dp.
                        .minimumInteractiveComponentSize()
                        .clickable(
                            role = Role.Button,
                            onClick = onValueClick,
                        )
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$title: $value. Изменить"
                        }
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
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
