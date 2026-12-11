package ru.uust.vr11.schedule.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.glass.GlassMaterial
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassProfile
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.glass.LightDirection
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.ui.CircleIconButton
import ru.uust.vr11.schedule.ui.ScreenHeader
import ru.uust.vr11.schedule.ui.SettingsDivider
import ru.uust.vr11.schedule.ui.SettingsGroupCard
import ru.uust.vr11.schedule.ui.SettingsRow
import ru.uust.vr11.schedule.ui.glass.BubbleDialog
import ru.uust.vr11.schedule.ui.glass.GlassButton
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.glass.GlassDialog
import ru.uust.vr11.schedule.ui.glass.GlassText
import ru.uust.vr11.schedule.ui.widget.WidgetSchedulePreview

/**
 * Экран «Оформление».
 *
 * Устроен как настройки системного приложения, а не как пульт:
 *
 * 1. Крупный заголовок и круглая кнопка сброса.
 * 2. Предпросмотр материала — на настоящих компонентах темы.
 * 3. Переключатель режима Material 3 ↔ Liquid Glass.
 * 4. Одна сгруппированная карточка со строками: пресеты, прозрачность и
 *    размытие, блики и обводка, цветовая тема, профили. Каждая строка со
 *    стрелкой открывает шторку снизу с ползунками.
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
@Composable
fun AppearanceScreen(
    theme: ThemeSettings,
    widgetSettings: WidgetSettings,
    schedule: ScheduleData?,
    onModeChange: (AppThemeMode) -> Unit,
    onGlassChange: ((GlassSettings) -> GlassSettings) -> Unit,
    onApplyMaterial: (GlassMaterial) -> Unit,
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
    var previewDark by remember { mutableStateOf(systemDark) }

    var openSheet by remember { mutableStateOf<Sheet?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<GlassProfile?>(null) }
    var colorTarget by remember { mutableStateOf<ColorTarget?>(null) }

    // Границы двух кнопок, из которых «вырастает» диалог сброса: круглой в
    // заголовке и широкой в конце списка. Пузырь стартует из той, по которой
    // попали. Кнопка в списке живёт в `LazyColumn` и может быть не измерена
    // (уехала за экран) — тогда используется заголовочная.
    var headerResetAnchor by remember { mutableStateOf(Rect.Zero) }
    var listResetAnchor by remember { mutableStateOf(Rect.Zero) }

    // Диалог может расти и из кнопки в списке: заголовочная кнопка почти всегда
    // на месте, поэтому выбор запоминается отдельным флагом.
    var resetFromList by remember { mutableStateOf(false) }

    val resetAnchor = if (resetFromList) listResetAnchor else headerResetAnchor

    // Подтверждение сброса отложено до конца анимации закрытия: если применить
    // его сразу, стекло исчезнет прямо под ползущим пузырём и он мигнёт серой
    // плашкой Material 3.
    var pendingReset by remember { mutableStateOf(false) }

    // Прокрутка списка: от неё зависит, насколько «уезжает» предпросмотр.
    val listState = rememberLazyListState()
    val scrollFraction by remember {
        derivedStateOf {
            // Пройденный путь — индекс первого видимого элемента плюс смещение
            // внутри него. Точность здесь не нужна: интересует только «начало —
            // середина — конец» одного движения.
            val travelled = listState.firstVisibleItemIndex * 200 +
                listState.firstVisibleItemScrollOffset
            (travelled / 380f).coerceIn(0f, 1f)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Оформление",
            action = {
                CircleIconButton(
                    icon = AppIcon.REFRESH,
                    contentDescription = "Сбросить оформление",
                    onClick = {
                        haptics.click()
                        resetFromList = false
                        showResetDialog = true
                    },
                    modifier = Modifier.onGloballyPositioned {
                        headerResetAnchor = it.boundsInWindow()
                    },
                )
            },
        )

        // Предпросмотр закреплён над списком, а не лежит в нём: шторка
        // закрывает нижнюю половину экрана, и правку ползунка видно только
        // если пример остаётся на месте.
        //
        // При прокрутке он не стоит намертво: уезжает вверх и чуть
        // уменьшается, уступая место списку. Движение маленькое (не больше
        // [PreviewParallax]), но именно оно отделяет «закреплённую шапку» от
        // «мёртвой картинки» — экран перестаёт казаться склеенным из двух
        // половин.
        //
        // Отступ сверху равен ходу параллакса: без него предпросмотр уезжал бы
        // под шапку, и переключатель схемы наезжал на круглую кнопку сброса.
        Spacer(modifier = Modifier.height(PreviewParallax))

        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .graphicsLayer {
                    translationY = -scrollFraction * PreviewParallax.toPx()
                    val scale = 1f - scrollFraction * 0.035f
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - scrollFraction * 0.22f
                },
        ) {
            // Переключатель схемы — в заголовке блока, а не отдельной строкой:
            // вертикального места над списком мало, и лишний ряд кнопок
            // отнимал бы его у самих настроек.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Виджет на рабочем столе",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                )
                ChoiceChip(
                    title = if (previewDark) "Тёмная" else "Светлая",
                    selected = false,
                    role = Role.Switch,
                    onClick = { previewDark = !previewDark },
                    modifier = Modifier.semantics {
                        // Подпись на чипе — это текущее состояние, а не действие.
                        // Сервис чтения с экрана читал «Тёмная, кнопка» и было
                        // непонятно, что нажатие переключит. Здесь состояние
                        // называется прямо, а роль переключателя добавляет
                        // «двойное нажатие, чтобы переключить».
                        contentDescription = "Схема предпросмотра виджета"
                        stateDescription = if (previewDark) "Тёмная" else "Светлая"
                    },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            // Превью — сам виджет, а не образец материала.
            //
            // Раньше здесь лежала плитка из карточек расписания: она показывала
            // прозрачность и кромку, но не показывала главного результата
            // настройки. Человек крутил ползунок стекла и не видел, как это
            // отразится на виджете — а виджет лежит на обоях, где контраст
            // зависит от картинки под ним. Теперь превью собирается теми же
            // `buildWidgetState` и `widgetPaletteForPreview`, что и настоящий
            // виджет на Glance, поэтому разойтись с рабочим столом не может.
            //
            // Своей подложки у превью больше нет: [WidgetSchedulePreview] сам
            // кладёт пятно света под виджет и делает это по текущей схеме. Вторая
            // рамка вокруг него давала «коробку в коробке», а в светлой теме
            // тёмное пятно вокруг светлого виджета читалось как обрезанный
            // фрагмент другого экрана.
            PreviewTheme(
                settings = settings,
                dark = previewDark,
                forceGlass = glassMode,
            ) {
                WidgetSchedulePreview(
                    settings = widgetSettings,
                    schedule = schedule,
                    compact = true,
                    dark = previewDark,
                )
            }

            // У виджета своя тема. Если она закреплена (не «как в системе»),
            // переключатель выше меняет только стекло вокруг него — без этой
            // строки казалось бы, что переключатель не работает.
            if (widgetSettings.theme != WidgetTheme.SYSTEM) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Тема виджета закреплена: " +
                        if (widgetSettings.theme == WidgetTheme.LIGHT) "светлая" else "тёмная",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ---- режим ----
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(
                    title = "Material 3",
                    selected = !glassMode,
                    role = Role.RadioButton,
                    onClick = {
                        haptics.click()
                        onModeChange(AppThemeMode.MATERIAL3)
                    },
                    modifier = Modifier.weight(1f),
                )
                ChoiceChip(
                    title = "Liquid Glass",
                    selected = glassMode,
                    role = Role.RadioButton,
                    onClick = {
                        haptics.click()
                        onModeChange(AppThemeMode.LIQUID_GLASS)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Список прокручивается под предпросмотром, и его верхняя кромка
        // обрывалась ровной линией: карточка «въезжала» из ниоткуда. Тонкая
        // полоса гашения поверх содержимого делает край мягким — тот же приём,
        // что и у навбара снизу, только короче: здесь хватает пары десятков
        // пикселей, чтобы срез перестал читаться.
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fadeTopEdge(
                    // Тот же цвет, что реально лежит за списком. В стеклянной
                    // теме это верх фона с цветным пятном, а
                    // `colorScheme.background` там чёрный: гашение в чёрный
                    // давало серую полосу поверх голубого градиента, то есть
                    // ровно тот шов, который этот приём должен убирать.
                    color = AppGlassTheme.current?.backdrop?.top
                        ?: MaterialTheme.colorScheme.background,
                    // Гашение растёт вместе с прокруткой: у начала списка его
                    // нет, иначе первая карточка выглядела бы притемнённой.
                    // Множитель подобран так, чтобы полная плотность наступала
                    // уже на трети пути — срез виден сразу, а не после рывка.
                    strength = { (scrollFraction * 2.2f).coerceAtMost(0.92f) },
                ),
            state = listState,
        ) {
            // ---- сгруппированный список настроек ----
            item {
                Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
                    SettingsGroupCard(title = "Стиль") {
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
                            title = "Цветовая тема",
                            subtitle = "Оттенок стекла и насыщенность",
                            icon = AppIcon.PALETTE,
                            onClick = {
                                haptics.click()
                                openSheet = Sheet.COLORS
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

                    SettingsGroupCard(title = "Профили") {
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
                                    onRename = { renameTarget = profile },
                                    onDuplicate = { onDuplicateProfile(profile.id) },
                                    onReset = { onResetProfile(profile.id) },
                                    onSaveInto = { onSaveIntoProfile(profile.id) },
                                    onDelete = { onDeleteProfile(profile.id) },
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

                    if (!glassMode) {
                        // В Material 3 параметры стекла ни на что не влияют:
                        // показывать мёртвые ползунки нечестно.
                        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                GlassText(
                                    text = "Параметры стекла доступны после выбора Liquid Glass.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    GlassButton(
                        onClick = {
                            haptics.click()
                            resetFromList = true
                            showResetDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            // Диалог вырастет из этой кнопки, а не из иконки в
                            // шапке: пузырь должен стартовать там, где палец.
                            .onGloballyPositioned { listResetAnchor = it.boundsInWindow() },
                    ) {
                        Text("Сбросить оформление")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(NavBarContentInset)) }
        }
    }

    // ---- шторки ----
    when (openSheet) {
        Sheet.PRESETS -> SettingsSheet(
            title = "Пресеты стиля",
            hint = "Готовый набор параметров в один тап",
            onDismiss = { openSheet = null },
        ) {
            GlassPresets.quick.forEach { preset ->
                PresetRow(
                    name = preset.name,
                    description = presetDescription(preset.id),
                    selected = preset.settings == settings,
                    onClick = { onGlassChange { preset.settings } },
                )
            }

            SheetSectionTitle("Материал")
            GlassMaterial.entries.forEach { material ->
                PresetRow(
                    name = GlassPresets.titleFor(material),
                    description = GlassPresets.descriptionFor(material),
                    selected = settings.material == material,
                    onClick = { onApplyMaterial(material) },
                )
            }
        }

        Sheet.TRANSPARENCY -> SettingsSheet(
            title = "Прозрачность и размытие",
            hint = "Насколько виден фон сквозь стекло",
            onDismiss = { openSheet = null },
        ) {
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
            GlassSlider(
                label = "Мелкие элементы",
                value = settings.elementTransparency,
                range = 0..100,
                onChange = { value -> onGlassChange { it.copy(elementTransparency = value) } },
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
                    label = "Карточки",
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

    // ---- диалоги ----
    if (showResetDialog) {
        // Окно растёт из кнопки «Сбросить оформление» в конце списка: пузырь
        // уезжает в центр и раздувается под диалог. Так переход читается как
        // одно движение, а не как подмена кадра.
        BubbleDialog(
            anchor = resetAnchor,
            onDismissRequest = {
                showResetDialog = false
                if (pendingReset) {
                    pendingReset = false
                    onResetAll()
                }
            },
            title = { Text("Сбросить оформление?") },
            buttons = { close ->
                GlassButton(onClick = close) { Text("Отмена") }
                Spacer(modifier = Modifier.width(8.dp))
                GlassButton(
                    onClick = {
                        pendingReset = true
                        close()
                    },
                    primary = true,
                ) { Text("Сбросить") }
            },
        ) {
            Text(
                text = "Вернётся тема Material 3 и заводские параметры Crystal. " +
                    "Созданные вами профили будут удалены.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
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
        ProfileAction("Имя", onRename)
        ProfileAction("Копия", onDuplicate)
        ProfileAction("Записать", onSaveInto)
        if (profile.builtIn) ProfileAction("Сброс", onReset)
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
    GlassButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 44.dp),
        horizontalPadding = 14.dp,
        verticalPadding = 6.dp,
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

    GlassDialog(
        onDismissRequest = onDismiss,
        title = { GlassText(text = title, style = MaterialTheme.typography.titleMedium) },
        buttons = {
            GlassButton(onClick = onDismiss) { Text("Отмена") }
            Spacer(modifier = Modifier.width(8.dp))
            GlassButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
                primary = true,
            ) { Text(confirm) }
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(48) },
            singleLine = true,
            label = { Text("Название") },
            modifier = Modifier.fillMaxWidth(),
        )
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

/**
 * Насколько предпросмотр уезжает вверх при прокрутке списка.
 *
 * Одна константа на две роли: и ход параллакса, и запас под шапкой. Держать их
 * порознь нельзя — если отступ окажется меньше хода, предпросмотр наедет на
 * кнопку в заголовке.
 */
private val PreviewParallax = 14.dp
