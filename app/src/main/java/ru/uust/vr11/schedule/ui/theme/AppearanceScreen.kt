package ru.uust.vr11.schedule.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.model.glass.GlassMaterial
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassProfile
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.glass.LightDirection
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetFinish
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.ui.CircleIconButton
import ru.uust.vr11.schedule.ui.ScreenHeader
import ru.uust.vr11.schedule.ui.SettingsDivider
import ru.uust.vr11.schedule.ui.SettingsRow
import ru.uust.vr11.schedule.ui.WidgetPreviewFrame
import ru.uust.vr11.schedule.ui.widget.WidgetSchedulePreview
import ru.uust.vr11.schedule.widget.resolveWidgetAppearance

/**
 * Экран «Оформление».
 *
 * Предпросмотр закреплён над списком на высоких экранах. Выбор оформления,
 * материалы, детали и профили сгруппированы по назначению.
 *
 * Логика сохранения не меняется: каждое действие уходит в ViewModel, тот
 * пишет в DataStore и обновляет виджет.
 *
 * @param theme текущие настройки оформления
 * @param onModeChange переключение Material 3 или Liquid Glass
 * @param onGlassChange правка параметров стекла
 * @param onApplyMaterial выбор материала
 * @param onApplyProfile применение профиля
 * @param onSaveProfile сохранение текущих параметров как профиля
 * @param onRenameProfile переименование профиля
 * @param onDuplicateProfile дублирование профиля
 * @param onDeleteProfile удаление профиля
 * @param onResetProfile возврат исходных параметров профиля
 * @param onResetAll сброс всего оформления
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    theme: ThemeSettings,
    widgetSettings: WidgetSettings,
    schedule: ScheduleData?,
    onModeChange: (AppThemeMode) -> Unit,
    onGlassChange: ((GlassSettings) -> GlassSettings) -> Unit,
    onApplyMaterial: (GlassMaterial) -> Unit,
    onApplyQuickPreset: (GlassPresets.QuickPreset) -> Unit,
    onApplyProfile: (String) -> Unit,
    onSaveProfile: (String) -> Unit,
    onRenameProfile: (String, String) -> Unit,
    onDuplicateProfile: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onResetProfile: (String) -> Unit,
    onSaveIntoProfile: (String) -> Unit,
    onResetAll: () -> Unit,
) {
    val settings = theme.glass
    val glassMode = theme.mode == AppThemeMode.LIQUID_GLASS
    val haptics = ru.uust.vr11.schedule.ui.rememberHaptics()

    // Предпросмотр можно переключать отдельно от системной темы: смотреть
    // светлый вариант в тёмной системе — обычное дело при настройке.
    val systemDark = isSystemInDarkTheme()
    var previewDark by remember(systemDark) { mutableStateOf(systemDark) }

    var openSheet by remember { mutableStateOf<Sheet?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<GlassProfile?>(null) }
    var colorTarget by remember { mutableStateOf<ColorTarget?>(null) }

    var deleteTarget by remember { mutableStateOf<GlassProfile?>(null) }

    val preview: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            WidgetPreviewFrame(
                title = "Предпросмотр · 4×2",
                badge = {
                    ChoiceChip(
                        title = if (previewDark) "Тёмная" else "Светлая",
                        selected = false,
                        role = Role.Switch,
                        onClick = { previewDark = !previewDark },
                        modifier = Modifier.semantics {
                            contentDescription = "Схема предпросмотра виджета"
                            stateDescription = if (previewDark) "Тёмная" else "Светлая"
                        },
                    )
                },
            ) {
                PreviewTheme(settings = settings, dark = previewDark, forceGlass = glassMode) {
                    WidgetSchedulePreview(
                        settings = widgetSettings,
                        schedule = schedule,
                        glassSettings = resolveWidgetAppearance(theme).glass,
                        compact = true,
                        dark = previewDark,
                    )
                }
            }

            if (widgetSettings.finish == WidgetFinish.FROSTED_SMOKE) {
                Text(
                    text = "Для рабочего стола выбрано дымчатое стекло. Его плотность настраивается во вкладке «Виджет».",
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            if (widgetSettings.theme != WidgetTheme.SYSTEM) {
                Text(
                    text = "Тема виджета закреплена: " +
                        if (widgetSettings.theme == WidgetTheme.LIGHT) "светлая" else "тёмная",
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            } else if (previewDark != systemDark) {
                Text(
                    text = "Другая схема только для предпросмотра. Виджет следует теме Android.",
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Оформление",
            eyebrow = "СТИЛЬ",
            subtitle = "Тема приложения и вид виджета",
            action = {
                CircleIconButton(
                    icon = AppIcon.REFRESH,
                    contentDescription = "Сбросить оформление",
                    onClick = {
                        haptics.click()
                        showResetDialog = true
                    },
                )
            },
        )

        LazyColumn(modifier = Modifier.weight(1f)) {
            item { preview() }
            item {
                AppearanceGroup(
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp),
                    title = "Режим оформления",
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            listOf(AppThemeMode.MATERIAL3, AppThemeMode.LIQUID_GLASS)
                                .forEachIndexed { index, mode ->
                                    SegmentedButton(
                                        selected = theme.mode == mode,
                                        onClick = {
                                            if (theme.mode != mode) {
                                                haptics.click()
                                                onModeChange(mode)
                                            }
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                                        label = { Text(if (index == 0) "Material 3" else "Liquid Glass") },
                                    )
                                }
                        }
                        if (!glassMode) {
                            Text(
                                text = "Параметры стекла сохраняются и применяются в режиме Liquid Glass.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                            )
                        }
                    }
                }
            }
            // ---- сгруппированный список настроек ----
            item {
                Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                    AppearanceGroup(title = "Материал и цвет") {
                        SettingsRow(
                            title = "Пресеты стиля",
                            subtitle = activePresetName(settings),
                            icon = AppIcon.SPARKLE,
                            onClick = {
                                haptics.click()
                                openSheet = Sheet.PRESETS
                            },
                        )

                        SettingsDivider()

                        SettingsRow(
                            title = "Цветовая тема",
                            subtitle = "Оттенок стекла и насыщенность",
                            icon = AppIcon.PALETTE,
                            onClick = {
                                haptics.click()
                                openSheet = Sheet.COLORS
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    AppearanceGroup(title = "Параметры стекла") {
                        SettingsRow(
                            title = "Прозрачность и размытие",
                            subtitle = "Стекло, фон и уровни",
                            icon = AppIcon.DROPLET,
                            onClick = {
                                haptics.click()
                                openSheet = Sheet.TRANSPARENCY
                            },
                        )

                        SettingsDivider()

                        SettingsRow(
                            title = "Блики и обводка",
                            subtitle = "Свет, кромка и преломление",
                            icon = AppIcon.SPARKLE,
                            onClick = {
                                haptics.click()
                                openSheet = Sheet.LIGHTING
                            },
                        )

                        SettingsDivider()

                        SettingsRow(
                            title = "Геометрия и анимации",
                            subtitle = "Скругления и отклик",
                            icon = AppIcon.SLIDERS,
                            onClick = {
                                haptics.click()
                                openSheet = Sheet.GEOMETRY
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    AppearanceGroup(title = "Профили") {
                        theme.profiles.forEachIndexed { index, profile ->
                            if (index > 0) SettingsDivider()

                            val active = profile.id == theme.activeProfileId
                            SettingsRow(
                                title = profile.name,
                                subtitle = when {
                                    active && theme.activeProfileModified -> "Изменён вручную"
                                    active -> "Активен"
                                    profile.builtIn -> "Встроенный · " +
                                        GlassPresets.titleFor(profile.settings.material)
                                    else -> "Свой профиль"
                                },
                                onClick = {
                                    haptics.click()
                                    onApplyProfile(profile.id)
                                },
                                trailing = if (active) {
                                    {
                                        AppIcon(
                                            icon = AppIcon.CHECK,
                                            size = 18.dp,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                } else {
                                    null
                                },
                            )

                            // Действия над профилем — только у активного: иначе
                            // список превращается в набор из шести кнопок на строку.
                            if (active) {
                                ProfileActions(
                                    profile = profile,
                                    canDelete = theme.canRemoveProfile(profile.id),
                                    modified = theme.activeProfileModified,
                                    onRename = { renameTarget = profile },
                                    onDuplicate = { onDuplicateProfile(profile.id) },
                                    onReset = { onResetProfile(profile.id) },
                                    onSaveInto = { onSaveIntoProfile(profile.id) },
                                    onDelete = { deleteTarget = profile },
                                )
                            }
                        }

                        SettingsDivider()

                        SettingsRow(
                            title = "Сохранить как профиль",
                            subtitle = "Запомнить текущий вид",
                            icon = AppIcon.CHECK,
                            onClick = { showSaveDialog = true },
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    FilledTonalButton(
                        onClick = {
                            haptics.click()
                            showResetDialog = true
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) {
                        Text("Сбросить оформление")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    // ---- шторки ----
    // Шторка и текстовый пикер не должны конкурировать за фокус двух Dialog.
    // При возврате восстанавливаем тот же экран настроек и позицию прокрутки.
    val presentedSheet = openSheet.takeIf { colorTarget == null }
    val sheetContentState = rememberSaveableStateHolder()
    sheetContentState.SaveableStateProvider(presentedSheet?.name ?: "no-sheet") {
        when (presentedSheet) {
            Sheet.PRESETS -> SettingsSheet(
                title = "Пресеты стиля",
                hint = "Готовый набор параметров в один тап",
                onDismiss = { openSheet = null },
            ) {
                GlassPresets.quick.forEach { preset ->
                    PresetRow(
                        name = preset.name,
                        description = presetDescription(preset.id),
                        selected = preset.settings == settings &&
                            theme.activeProfileId == GlassPresets.idFor(preset.settings.material),
                        onClick = { onApplyQuickPreset(preset) },
                    )
                }

                SheetSectionTitle("Материал")
                GlassMaterial.entries.forEach { material ->
                    PresetRow(
                        name = GlassPresets.titleFor(material),
                        description = GlassPresets.descriptionFor(material),
                        selected = settings == GlassPresets.defaultsFor(material) &&
                            theme.activeProfileId == GlassPresets.idFor(material),
                        onClick = { onApplyMaterial(material) },
                    )
                }
            }

            Sheet.TRANSPARENCY -> SettingsSheet(
                title = "Прозрачность и размытие",
                hint = "Насколько виден фон сквозь стекло",
                onDismiss = { openSheet = null },
            ) {
                OpticsPreview(settings)
                SheetSectionTitle("Прозрачность")
                GlassSlider(
                    label = "Общая",
                    value = settings.transparency,
                    range = 0..100,
                    onChange = { value -> onGlassChange { it.withMasterTransparency(value) } },
                )
                GlassSlider(
                    label = "Карточки",
                    value = settings.cardTransparency,
                    range = 0..100,
                    onChange = { value -> onGlassChange { it.copy(cardTransparency = value) } },
                )
                GlassSlider(
                    label = "Панели",
                    value = settings.panelTransparency,
                    range = 0..100,
                    onChange = { value -> onGlassChange { it.copy(panelTransparency = value) } },
                )
                GlassSlider(
                    label = "Кнопки",
                    value = settings.buttonTransparency,
                    range = 0..100,
                    onChange = { value -> onGlassChange { it.copy(buttonTransparency = value) } },
                )
                SheetSectionTitle("Размытие")
                GlassSwitchRow(
                    label = "Размытие фона",
                    checked = settings.blurEnabled,
                    onCheckedChange = { value -> onGlassChange { it.copy(blurEnabled = value) } },
                    description = "Выключение убирает размытие полностью",
                )
                if (settings.blurEnabled) {
                    GlassSlider(
                        label = "Общее",
                        value = settings.blur,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.withMasterBlur(value) } },
                    )
                    GlassSlider(
                        label = "Кнопки управления",
                        value = settings.cardBlur,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(cardBlur = value) } },
                    )
                    GlassSlider(
                        label = "Панели",
                        value = settings.panelBlur,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(panelBlur = value) } },
                    )
                    GlassSlider(
                        label = "Диалоги",
                        value = settings.dialogBlur,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(dialogBlur = value) } },
                    )
                }
            }

            Sheet.LIGHTING -> SettingsSheet(
                title = "Блики и обводка",
                hint = "Свет, кромка и оптические эффекты",
                onDismiss = { openSheet = null },
            ) {
                OpticsPreview(settings)
                GlassSwitchRow(
                    label = "Блик и подсветка",
                    checked = settings.lightingEnabled,
                    onCheckedChange = { value -> onGlassChange { it.copy(lightingEnabled = value) } },
                    description = "Выключение гасит световые эффекты",
                )

                if (settings.lightingEnabled) {
                    GlassSlider(
                        label = "Блик",
                        value = settings.highlight,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(highlight = value) } },
                    )
                    GlassSlider(
                        label = "Кромка",
                        value = settings.rimLight,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(rimLight = value) } },
                    )
                    GlassSlider(
                        label = "Отражения",
                        value = settings.reflection,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(reflection = value) } },
                    )
                    GlassSlider(
                        label = "Мягкость",
                        value = settings.highlightSoftness,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(highlightSoftness = value) } },
                    )

                    SheetSectionTitle("Направление света")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LightDirection.entries.forEach { direction ->
                            ChoiceChip(
                                title = directionLabel(direction),
                                selected = settings.lightDirection == direction,
                                onClick = { onGlassChange { it.copy(lightDirection = direction) } },
                                role = Role.RadioButton,
                            )
                        }
                    }

                    ColorSampleRow(
                        label = "Цвет света",
                        color = settings.lightColor,
                        onClick = { colorTarget = ColorTarget.LIGHT },
                    )
                }

                SheetSectionTitle("Преломление")
                GlassSwitchRow(
                    label = "Преломление",
                    checked = settings.refractionEnabled,
                    onCheckedChange = { value -> onGlassChange { it.copy(refractionEnabled = value) } },
                )
                if (settings.refractionEnabled) {
                    GlassSlider(
                        label = "Сила",
                        value = settings.refraction,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(refraction = value) } },
                    )
                    GlassSlider(
                        label = "Толщина кромки",
                        value = settings.edgeThickness,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(edgeThickness = value) } },
                    )
                    GlassSlider(
                        label = "Искажение",
                        value = settings.distortion,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(distortion = value) } },
                    )
                    GlassSlider(
                        label = "Переливы",
                        value = settings.shimmer,
                        range = 0..100,
                        onChange = { value -> onGlassChange { it.copy(shimmer = value) } },
                    )
                }
            }

            Sheet.COLORS -> SettingsSheet(
                title = "Цветовая тема",
                hint = "Оттенок стекла и его насыщенность",
                onDismiss = { openSheet = null },
            ) {
                OpticsPreview(settings)
                ColorSampleRow(
                    label = "Основной оттенок",
                    color = settings.tint,
                    onClick = { colorTarget = ColorTarget.TINT },
                )
                ColorSampleRow(
                    label = "Оттенок карточек",
                    color = settings.cardTint,
                    onClick = { colorTarget = ColorTarget.CARD_TINT },
                )
                ColorSampleRow(
                    label = "Оттенок панелей",
                    color = settings.panelTint,
                    onClick = { colorTarget = ColorTarget.PANEL_TINT },
                )

                SheetSectionTitle("Насыщенность")
                GlassSlider(
                    label = "Насыщенность",
                    value = settings.tintSaturation,
                    range = 0..100,
                    onChange = { value -> onGlassChange { it.copy(tintSaturation = value) } },
                )
                GlassSlider(
                    label = "Сила оттенка",
                    value = settings.tintStrength,
                    range = 0..100,
                    onChange = { value -> onGlassChange { it.copy(tintStrength = value) } },
                )
            }

            Sheet.GEOMETRY -> SettingsSheet(
                title = "Геометрия и анимации",
                hint = "Скругления, рамка и отклик",
                onDismiss = { openSheet = null },
            ) {
                OpticsPreview(settings)
                SheetSectionTitle("Скругления")
                GlassSlider(
                    label = "Карточки",
                    value = settings.cardCorner,
                    range = GlassSettings.CORNER_MIN..GlassSettings.CORNER_MAX,
                    suffix = " dp",
                    onChange = { value -> onGlassChange { it.copy(cardCorner = value) } },
                )
                GlassSlider(
                    label = "Кнопки",
                    value = settings.buttonCorner,
                    range = GlassSettings.CORNER_MIN..GlassSettings.CORNER_MAX,
                    suffix = " dp",
                    onChange = { value -> onGlassChange { it.copy(buttonCorner = value) } },
                )
                GlassSlider(
                    label = "Панели",
                    value = settings.panelCorner,
                    range = GlassSettings.CORNER_MIN..GlassSettings.CORNER_MAX,
                    suffix = " dp",
                    onChange = { value -> onGlassChange { it.copy(panelCorner = value) } },
                )

                SheetSectionTitle("Рамка")
                GlassSlider(
                    label = "Толщина рамки",
                    value = settings.borderWidth,
                    range = GlassSettings.BORDER_MIN..GlassSettings.BORDER_MAX,
                    suffix = " dp",
                    onChange = { value -> onGlassChange { it.copy(borderWidth = value) } },
                )
                GlassSlider(
                    label = "Прозрачность рамки",
                    value = settings.borderOpacity,
                    range = 0..100,
                    onChange = { value -> onGlassChange { it.copy(borderOpacity = value) } },
                )
                GlassSlider(
                    label = "Внешнее свечение",
                    value = settings.outerGlow,
                    range = 0..100,
                    onChange = { value -> onGlassChange { it.copy(outerGlow = value) } },
                )

                SheetSectionTitle("Анимации")
                GlassSwitchRow(
                    label = "Анимации",
                    checked = settings.animations,
                    onCheckedChange = { value -> onGlassChange { it.copy(animations = value) } },
                    description = "Выключение делает интерфейс мгновенным",
                )
            }

            null -> Unit
        }
    }

    // ---- диалоги ----
    if (showResetDialog) {
        AppearanceConfirmDialog(
            title = "Сбросить оформление?",
            message = "Вернутся Liquid Glass и заводской профиль Crystal. Ваши профили будут удалены.",
            action = "Сбросить",
            onDismiss = { showResetDialog = false },
            onConfirm = {
                showResetDialog = false
                onResetAll()
            },
        )
    }

    deleteTarget?.let { profile ->
        AppearanceConfirmDialog(
            title = "Удалить профиль?",
            message = "«${profile.name}» исчезнет из списка. Текущее оформление не изменится.",
            action = "Удалить",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                onDeleteProfile(profile.id)
            },
        )
    }

    if (showSaveDialog) {
        ProfileNameDialog(
            title = "Имя профиля",
            initial = "Мой профиль",
            confirm = "Сохранить",
            onConfirm = { name ->
                showSaveDialog = false
                onSaveProfile(name)
            },
            onDismiss = { showSaveDialog = false },
        )
    }

    renameTarget?.let { target ->
        ProfileNameDialog(
            title = "Переименовать профиль",
            initial = target.name,
            confirm = "Переименовать",
            onConfirm = { name ->
                renameTarget = null
                onRenameProfile(target.id, name)
            },
            onDismiss = { renameTarget = null },
        )
    }

    colorTarget?.let { target ->
        GlassColorPickerDialog(
            title = target.title,
            initial = target.current(settings),
            onConfirm = { color ->
                colorTarget = null
                onGlassChange { target.update(it, color) }
            },
            onDismiss = { colorTarget = null },
        )
    }
}

/** Какая шторка открыта. */
private enum class Sheet {
    PRESETS,
    TRANSPARENCY,
    LIGHTING,
    COLORS,
    GEOMETRY,
}

/**
 * Строка пресета: название, пояснение и галочка у выбранного.
 *
 * Роль [Role.RadioButton] и объединение подписей: пресеты взаимоисключают друг
 * друга, и сервис чтения с экрана должен сообщать «выбрано» и читать название
 * вместе с пояснением одним фокусом, а не тремя.
 *
 * @param selected совпадают ли текущие параметры с пресетом
 */
@Composable
private fun PresetRow(
    name: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            } else {
                NavBarGraphite
            })
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
        if (selected) {
            Spacer(modifier = Modifier.width(10.dp))
            AppIcon(
                icon = AppIcon.CHECK,
                size = 18.dp,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * Кнопки действий над активным профилем.
 *
 * Строка переносится, а не сжимается. Действий бывает пять («Имя», «Копия»,
 * «Записать», «Сброс», «Удалить»), и в одну строку они не помещались: на узком
 * экране последняя кнопка уезжала за край, а на широком всё выглядело нормально
 * — то есть дефект проявлялся только у части людей. Перенос решает это без
 * горизонтальной прокрутки, которая на такой короткой строке читается как
 * «здесь что-то спрятано».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileActions(
    profile: GlassProfile,
    canDelete: Boolean,
    modified: Boolean,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onReset: () -> Unit,
    onSaveInto: () -> Unit,
    onDelete: () -> Unit,
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!profile.builtIn) ProfileAction("Переименовать", onRename)
        ProfileAction("Дублировать", onDuplicate)
        if (modified) {
            ProfileAction(if (profile.builtIn) "Сохранить копию" else "Сохранить изменения", onSaveInto)
            ProfileAction(if (profile.builtIn) "Вернуть заводское" else "Вернуть сохранённое", onReset)
        }
        if (canDelete) ProfileAction("Удалить", onDelete)
    }
}

/**
 * Компактная кнопка действия профиля.
 *
 * Высота 44 dp — не «компактно, чтобы влезло», а минимальная цель нажатия.
 * Видимая плашка при этом остаётся небольшой: растёт только область нажатия.
 */
@Composable
private fun ProfileAction(label: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
    }
}

/** Диалог имени профиля. */
@Composable
private fun ProfileNameDialog(
    title: String,
    initial: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = {
            FilledTonalButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text(confirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )) { Text("Отмена") }
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(48) },
                singleLine = true,
                label = { Text("Название") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Маленький образец оптики приложения: Glance сам по себе не размывает обои. */
@Composable
private fun OpticsPreview(settings: GlassSettings) {
    val dark = AppGlassTheme.current?.dark ?: isSystemInDarkTheme()
    val colors = remember(dark) {
        GlassBackdropColors(
            top = if (dark) Color(0xFF22211F) else Color(0xFFEFEDE7),
            bottom = if (dark) Color(0xFF121110) else Color(0xFFE0DCD1),
            accents = List(18) { i ->
                GlassBackdropColors.AccentBlob(
                    x = (i + 0.5f) / 18f, y = 0.5f, radius = 0.24f,
                    color = (if (dark) Color.White else Color(0xFF3A3733))
                        .copy(alpha = if (dark) 0.38f else 0.27f),
                )
            },
        )
    }
    val radii = GlassBlurRadii.from(settings, LocalDensity.current.density)
    val glass = GlassTheme(settings, dark, colors, animations = false)
    Column {
        Text(
            text = "Живое стекло",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        GlassBackdropHost(
            colors = colors,
            radii = radii,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    GlassLevel.BUTTON to "Кнопка",
                    GlassLevel.PANEL to "Панель",
                    GlassLevel.DIALOG to "Диалог",
                    GlassLevel.CARD to "Карточка",
                ).forEach { (level, label) ->
                    val frame = LocalGlassBackdrop.current
                    val offset = rememberBackdropOffset()
                    Box(
                        modifier = Modifier.weight(1f)
                            .height(43.dp)
                            .trackBackdrop(offset, frame.rootInRoot)
                            .glass(glass.paintFor(level, frame), RoundedCornerShape(glass.cornerFor(level)), offset),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.padding(horizontal = 2.dp),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            color = if (dark) Color.White else Color(0xFF201F1D),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceConfirmDialog(
    title: String,
    message: String,
    action: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            FilledTonalButton(
                onClick = onConfirm,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer,
                ),
            ) { Text(action) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = ButtonDefaults.textButtonColors(
                contentColor = colors.onSurfaceVariant,
            )) { Text("Отмена") }
        },
        containerColor = colors.surfaceContainerHigh,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurfaceVariant,
    )
}

@Composable
private fun AppearanceGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceContainer,
            contentColor = colors.onSurface,
        ) {
            Column(content = content)
        }
    }
}

/** Какой цвет сейчас выбирается: от этого зависит заголовок и куда писать. */
private enum class ColorTarget(val title: String) {
    LIGHT("Цвет света"),
    TINT("Основной оттенок"),
    CARD_TINT("Оттенок карточек"),
    PANEL_TINT("Оттенок панелей"),
    ;

    fun current(settings: GlassSettings): Long = when (this) {
        LIGHT -> settings.lightColor
        TINT -> settings.tint
        CARD_TINT -> settings.cardTint
        PANEL_TINT -> settings.panelTint
    }

    fun update(settings: GlassSettings, color: Long): GlassSettings = when (this) {
        LIGHT -> settings.copy(lightColor = color)
        TINT -> settings.copy(tint = color)
        CARD_TINT -> settings.copy(cardTint = color)
        PANEL_TINT -> settings.copy(panelTint = color)
    }
}

/** Название активного пресета или материала — подпись строки «Пресеты стиля». */
private fun activePresetName(settings: GlassSettings): String =
    GlassPresets.quick.firstOrNull { it.settings == settings }?.name
        ?: GlassPresets.titleFor(settings.material)

/** Пояснение к пресету: чем он отличается от соседей. */
private fun presetDescription(id: String): String = when (id) {
    "ice" -> "Прозрачное стекло, сильные блики"
    "frosted" -> "Плотная матовая подложка"
    "dark-gloss" -> "Тёмный графит с глянцем"
    "minimal" -> "Почти без эффектов"
    else -> ""
}

/** Направление освещения стрелкой — подпись кнопки. */
private fun directionLabel(direction: LightDirection): String = when (direction) {
    LightDirection.TOP_LEFT -> "\u2196"
    LightDirection.TOP -> "\u2191"
    LightDirection.TOP_RIGHT -> "\u2197"
    LightDirection.BOTTOM_LEFT -> "\u2199"
    LightDirection.BOTTOM -> "\u2193"
    LightDirection.BOTTOM_RIGHT -> "\u2198"
}
