package ru.uust.vr11.schedule.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.domain.ScheduleLogic
import ru.uust.vr11.schedule.domain.SelectedDay
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.WeekOffset
import ru.uust.vr11.schedule.ui.agenda.AgendaEmptyCard
import ru.uust.vr11.schedule.ui.agenda.GroupHomeHero
import ru.uust.vr11.schedule.ui.agenda.GroupHomeLessonRow
import ru.uust.vr11.schedule.ui.agenda.GroupHomeStats
import ru.uust.vr11.schedule.ui.agenda.AgendaSectionLabel
import ru.uust.vr11.schedule.ui.agenda.agendaLessonStatus
import ru.uust.vr11.schedule.ui.agenda.rememberAgendaClock
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.AppIcon
import ru.uust.vr11.schedule.ui.theme.LocalMotionPreference
import ru.uust.vr11.schedule.ui.theme.NavBarContentInset
import ru.uust.vr11.schedule.ui.theme.glassControlSurface
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.sign

/** Состояние и жесты расписания группы; видимое содержимое отдельно в [StudentAgenda]. */
@Composable
fun ScheduleScreen(
    viewModel: SetupViewModel,
    modeSelector: (@Composable () -> Unit)? = null,
    campusControl: (@Composable () -> Unit)? = null,
    campusLabel: String? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    var showPicker by rememberSaveable { mutableStateOf(false) }

    // День, выбранный вручную. Хранится как номер эпохи: LocalDate не
    // поддерживает сохранение в Bundle, а номер — обычное число.
    var manualDay by rememberSaveable { mutableStateOf<Long?>(null) }

    // Отложенный шаг: день и направление, которые не удалось показать сразу,
    // потому что нужная неделя ещё не загружена. Хранится именно пара «откуда и
    // куда», а не голый флаг: флаг применялся бы повторно и уводил на день
    // дальше нужного — после субботы экран открывался на вторнике.
    var pendingStep by remember { mutableStateOf<Pair<LocalDate, Int>?>(null) }

    val data = state.schedule
    // Картинка на открытом экране не должна оставаться на предыдущей паре
    // до следующей сетевой загрузки.
    val now by rememberAgendaClock()
    val auto = remember(data, now) { data?.let { ScheduleLogic.selectDay(it, now) } }
    val displayed: SelectedDay? = remember(auto, manualDay, data) {
        // Ручной выбор важнее автоматического, но только пока такой день есть
        // в загруженном расписании: после смены группы он может исчезнуть.
        val manual = manualDay?.let { epoch -> data?.dayFor(LocalDate.ofEpochDay(epoch)) }
        if (manual != null) {
            SelectedDay(manual, isToday = manual.date == now.toLocalDate())
        } else {
            auto
        }
    }

    // Переход к соседнему дню свайпом: двигаемся по учебным дням, а не по
    // списку загруженных дат. Так жест всегда понятен — «предыдущий/следующий
    // день», — даже если конкретный день отсутствует в расписании.
    //
    // Шаг считается через `neighbourDay`, а не «плюс один календарный день»:
    // воскресенья в расписании нет, и после субботы свайп упирался бы в пустоту
    // вместо понедельника следующей недели.
    //
    // Если соседа нет, это ещё не конец списка: возможно, неделя просто не
    // скачана. Тогда просим её и повторяем шаг, когда данные придут — раньше
    // жест упирался во вторую неделю и дальше не шёл.
    val reference = WeekOffset.current(now.toLocalDate())
    val stepDay: (Int) -> Unit = { step ->
        val current = displayed?.day?.date ?: now.toLocalDate()
        val next = data?.let { ScheduleLogic.neighbourDay(it, current, step) }
        if (next != null) {
            manualDay = next.date.toEpochDay()
        } else {
            val offset = data?.let { ScheduleLogic.weekToLoadFor(it, current, step, reference) }
            if (offset != null) {
                pendingStep = current to step
                viewModel.loadWeek(offset)
            }
        }
    }

    // Отложенный шаг: данные догрузились — доезжаем до нужного дня. Шаг считается
    // от сохранённого дня, а не от текущего выбранного: за время загрузки выбор
    // мог не измениться, и повторный расчёт от него же дал бы тот же день.
    LaunchedEffect(data, pendingStep, reference) {
        val (from, step) = pendingStep ?: return@LaunchedEffect
        val next = data?.let { ScheduleLogic.neighbourDay(it, from, step) }

        if (next == null) {
            // Неделя уже загружена, но дня в ней нет (каникулы, пустая неделя).
            // Держать запрос дальше незачем: иначе он выстрелил бы позже, когда
            // данные изменятся по другой причине.
            if (data != null && ScheduleLogic.weekToLoadFor(data, from, step, reference) == null) {
                pendingStep = null
            }
            return@LaunchedEffect
        }

        // Снимаем запрос до выбора дня: иначе `manualDay` вызовет этот же эффект
        // заново, и он шагнёт ещё раз.
        pendingStep = null
        manualDay = next.date.toEpochDay()
    }

    // Предзагрузка соседних недель: как только показанный день оказывается в
    // крайней загруженной неделе, следующая подтягивается заранее.
    //
    // Без этого листание в новую неделю всегда упиралось бы в ожидание сети —
    // жест отрабатывал бы, только когда ответит сервер. Ключ эффекта — набор
    // загруженных недель и показанная дата, поэтому повторно он не срабатывает:
    // один запрос на неделю, а не на кадр.
    LaunchedEffect(data?.weeks?.keys, displayed?.day?.date, reference) {
        val day = displayed?.day?.date ?: return@LaunchedEffect
        val loaded = data?.weeks?.keys.orEmpty()
        if (loaded.isEmpty()) return@LaunchedEffect

        val current = WeekOffset.of(day, reference)
        if (current <= loaded.min()) viewModel.loadWeek(current - 1)
        if (current >= loaded.max()) viewModel.loadWeek(current + 1)
    }

    StudentAgenda(
        state = state,
        selected = displayed,
        now = now,
        modeSelector = modeSelector,
        onRefresh = {
            haptics.click()
            viewModel.refresh()
        },
        onChooseGroup = {
            haptics.click()
            showPicker = true
        },
        onSelectDay = { day ->
            haptics.click()
            manualDay = day.date.toEpochDay()
        },
        onDayStep = stepDay,
        campusControl = campusControl,
        campusLabel = campusLabel,
    )

    if (showPicker) {
        GroupPickerSheet(
            state = state,
            onDismiss = { showPicker = false },
            onFacultySelected = { faculty ->
                haptics.click()
                viewModel.selectFaculty(faculty)
            },
            onQueryChange = viewModel::updateQuery,
            onGroupSelected = { group ->
                haptics.click()
                showPicker = false
                viewModel.selectGroup(group)
            },
            onRetry = {
                haptics.click()
                viewModel.loadFaculties()
            },
        )
    }
}

/** Контент расписания группы. Список целиком прокручивается на низких экранах. */
@Composable
internal fun StudentAgenda(
    state: SetupUiState,
    selected: SelectedDay?,
    now: LocalDateTime,
    modeSelector: (@Composable () -> Unit)? = null,
    onRefresh: () -> Unit,
    onChooseGroup: () -> Unit,
    onSelectDay: (DaySchedule) -> Unit,
    onDayStep: (Int) -> Unit,
    campusControl: (@Composable () -> Unit)? = null,
    campusLabel: String? = null,
) {
    val day = selected?.day
    val data = state.schedule
    val group = state.selectedGroup
    val colors = MaterialTheme.colorScheme
    val isToday = selected?.isToday == true
    val highlight = day?.let { ScheduleLogic.highlightIndex(it.lessons, now, isToday) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Главная",
            eyebrow = "",
            campusControl = campusControl,
            action = { JournalRefreshButton(enabled = !state.scheduleLoading, onClick = onRefresh) },
        )
        modeSelector?.invoke()

        DayTransition(
            date = day?.date,
            onStep = onDayStep,
            modifier = Modifier.weight(1f),
        ) { motion ->
            val slide = Modifier.graphicsLayer {
                translationX = motion.drag + motion.direction * motion.shift.value * DayShift.toPx()
                alpha = 1f - motion.shift.value * 0.25f
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = NavBarContentInset),

            ) {
                item(key = "source") {
                    GroupHomeHero(
                        name = group?.name, faculty = group?.facultyName,
                        onChoose = onChooseGroup, campusLabel = campusLabel,
                    )
                }
                item(key = "overview") {
                    Column(Modifier.padding(top = 10.dp, bottom = 10.dp)) {
                        val count = day?.lessons?.size
                        val dayDate = day?.date ?: now.toLocalDate()
                        GroupHomeStats(
                            date = ScheduleLogic.formatDayLabel(dayDate),
                            dayDetail = ScheduleLogic.formatRelativeDay(dayDate, now.toLocalDate()),
                            workload = count?.let { pluralLessons(it) } ?: "—",
                            workloadDetail = when {
                                group == null -> "Группа не выбрана"
                                count == null && state.scheduleLoading -> "Загрузка"
                                count == null -> "Нет данных"
                                isToday -> "На сегодня"
                                else -> "На выбранный день"
                            },
                        )
                    }
                }
                if (state.scheduleLoading) item(key = "progress") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                state.message?.let { message ->
                    item(key = "message") {
                        Text(
                            text = message,
                            modifier = Modifier.fillMaxWidth()
                                .background(colors.errorContainer, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onErrorContainer,
                        )
                    }
                }
                when {
                    group == null -> item(key = "empty-selection") {
                        AgendaEmptyCard(
                            "Ваш учебный день",
                            "После выбора группы здесь будут время, дисциплины и аудитории. Тот же выбор применится к виджету.",
                        )
                    }

                    data == null && state.scheduleLoading -> Unit

                    data == null -> item(key = "empty-cache") {
                        AgendaEmptyCard(
                            "Расписание ещё не загружено",
                            "Проверьте соединение и обновите экран кнопкой вверху.",
                        )
                    }

                    day == null -> item(key = "empty-schedule") {
                        AgendaEmptyCard("В расписании нет дней", "Для этой группы сервер вернул пустое расписание.")
                    }

                    else -> {
                        item(key = "week") {
                            DaySelector(
                                days = data.days, selected = day.date, today = now.toLocalDate(),
                                onSelect = onSelectDay,
                            )
                        }
                        item(key = "day-title") {
                            AgendaSectionLabel(
                                title = if (isToday) "Сегодня" else ScheduleLogic.formatDayLabel(day.date),
                                detail = day.lessons.takeIf { it.isNotEmpty() }?.let { pluralLessons(it.size) },
                                modifier = slide.padding(top = 14.dp, bottom = 8.dp),
                            )
                        }
                        if (day.lessons.isEmpty()) {
                            item(key = "empty-day") {
                                AgendaEmptyCard("Пар нет", "На этот день занятий не запланировано.", modifier = slide)
                            }
                        } else {
                            items(
                                count = day.lessons.size,
                                key = { index -> "${day.date}-${day.lessons[index].number}-$index" },
                            ) { index ->
                                val lesson = day.lessons[index]
                                GroupHomeLessonRow(
                                    lesson = lesson,
                                    first = index == 0,
                                    last = index == day.lessons.lastIndex,
                                    status = agendaLessonStatus(lesson, isToday, now.toLocalTime(), index == highlight),
                                    modifier = slide,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Название раздела и короткий контекст на общей сетке отступов. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    eyebrow: String = "УУНиТ",
    subtitle: String? = null,
    campusControl: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 21.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (campusControl != null) {
                campusControl()
            } else if (eyebrow.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(Modifier.size(width = 11.dp, height = 3.dp).background(colors.primary, RoundedCornerShape(2.dp)))
                    Text(
                        text = eyebrow.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        action?.invoke()
    }
}

@Composable
private fun JournalRefreshButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier.size(48.dp)
            .glassControlSurface(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "Обновить расписание"
                if (!enabled) stateDescription = "Загрузка"
            },
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) {
            AppIcon(icon = AppIcon.REFRESH, size = 20.dp, tint = colors.primary)
        } else {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        }
    }
}

/** Шесть календарных слотов, включая даты, которых нет в кэше. */
@Composable
private fun DaySelector(
    days: List<DaySchedule>,
    selected: LocalDate?,
    today: LocalDate,
    onSelect: (DaySchedule) -> Unit,
) {
    val byDate = remember(days) { days.associateBy { it.date } }
    val slots = remember(selected, today) {
        val monday = (selected ?: today).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        (0L..5L).map(monday::plusDays)
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .glassControlSurface(RoundedCornerShape(23.dp))
            .selectableGroup()
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        slots.forEach { date ->
            val day = byDate[date]
            DayChip(
                date = date,
                selected = date == selected,
                isToday = date == today,
                enabled = day != null,
                onClick = { day?.let(onSelect) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DayChip(
    date: LocalDate,
    selected: Boolean,
    isToday: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val glass = AppGlassTheme.current != null
    val chosenFill = if (glass) colors.surfaceContainerHighest else colors.primaryContainer
    val chosenInk = if (glass) colors.onSurface else colors.onPrimaryContainer
    val background = if (selected) chosenFill else Color.Transparent
    val foreground = if (selected) chosenInk else colors.onSurface
    val caption = if (selected) chosenInk else colors.onSurfaceVariant
    val ring = if (selected) Modifier.border(1.dp, colors.outline.copy(alpha = 0.20f), shape) else Modifier
    Column(
        modifier = modifier.heightIn(min = 56.dp)
            .clip(shape)
            .background(background)
            .then(ring)
            .selectable(selected = selected, enabled = enabled, role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) {
                val states = listOfNotNull("Сегодня".takeIf { isToday }, "Нет данных".takeIf { !enabled })
                if (states.isNotEmpty()) stateDescription = states.joinToString(", ")
            }
            .padding(vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(ScheduleLogic.formatShortWeekday(date), style = MaterialTheme.typography.labelSmall, color = caption)
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (enabled) foreground else caption,
        )
        Box(Modifier.size(4.dp).background(if (isToday) {
            if (glass) colors.primary else caption
        } else Color.Transparent, CircleShape))
    }
}

/**
 * Смена содержимого дня: кнопкой, свайпом или лентой дней.
 *
 * Задача перехода — не «показать анимацию», а не уронить кадр: на 120-герцовом
 * экране любая лишняя работа видна как рывок. Поэтому в композиции всегда
 * ровно один список: старое содержимое исчезает сразу, новое появляется с
 * пружинным сдвигом. Раньше здесь стоял `AnimatedContent`, который на время
 * перехода монтировал второй `LazyColumn` с десятком стеклянных карточек — они
 * дважды копировали размытый фон, и кадр не успевал.
 *
 * Ход анимации передаётся состоянием, а не числом: значение читается внутри
 * блока `graphicsLayer`, то есть в фазе отрисовки. Поэтому кадр перехода — это
 * только обновление слоя, без рекомпозиции списка и без пересчёта раскладки.
 *
 * Свайп влево-вправо по содержимому переключает день: день «прилипает» к
 * пальцу, а после отпускания либо доводится до соседнего, либо пружинно
 * возвращается назад. Вертикальная прокрутка списка при этом не страдает:
 * жест забирает только горизонтальное движение.
 *
 * @param date дата показанного дня; смена значения и есть сигнал перехода
 * @param onStep переход к соседнему дню: -1 назад, +1 вперёд
 * @param content содержимое дня: получает ход сдвига, смещение свайпа и
 *   направление
 */
@Composable
private fun DayTransition(
    date: LocalDate?,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (DayMotion) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val latestOnStep by rememberUpdatedState(onStep)
    val reduceMotion = LocalMotionPreference.current.reduceMotion

    val shift = remember { Animatable(0f) }
    var drag by remember { mutableFloatStateOf(0f) }
    var direction by remember { mutableFloatStateOf(1f) }
    var previous by remember { mutableStateOf(date) }
    var width by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(date, reduceMotion) {
        val from = previous
        previous = date
        if (reduceMotion) {
            drag = 0f
            shift.snapTo(0f)
            return@LaunchedEffect
        }
        // Первый показ и уход в пустое состояние анимировать не от чего.
        if (from == null || date == null || from == date) return@LaunchedEffect

        direction = if (date > from) 1f else -1f
        // Свайп уже увёл содержимое за край — новое должно появиться сразу на
        // месте, без повторного въезда с той же стороны.
        drag = 0f
        shift.snapTo(1f)
        // Пружина с низким затуханием: содержимое чуть проскакивает и
        // возвращается — это и есть «bouncy» часть перехода.
        shift.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        )
    }

    Box(
        modifier = modifier
            .onSizeChanged { width = it.width.toFloat() }
            .pointerInput(date, reduceMotion) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        // Порог — четверть ширины: короткие касания при
                        // прокрутке не должны перелистывать день.
                        val threshold = (width * 0.22f).coerceAtLeast(48f)
                        if (width > 0f && abs(total) > threshold) {
                            haptics.click()
                            drag = 0f
                            latestOnStep(if (total < 0f) 1 else -1)
                        } else if (!reduceMotion) {
                            val from = drag
                            scope.launch {
                                animate(
                                    initialValue = from,
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ) { value, _ -> drag = value }
                            }
                        }
                        total = 0f
                    },
                    onDragCancel = {
                        if (reduceMotion) {
                            drag = 0f
                        } else {
                            val from = drag
                            scope.launch {
                                animate(initialValue = from, targetValue = 0f) { value, _ ->
                                    drag = value
                                }
                            }
                        }
                        total = 0f
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        total += amount
                        // Сопротивление на пределе: дальше почти половины
                        // экрана день упирается, но всё ещё тянется — так
                        // видно, что список кончился.
                        val limit = if (width > 0f) width * 0.45f else 400f
                        val next = drag + amount
                        drag = when {
                            reduceMotion -> 0f
                            abs(next) <= limit -> next
                            else -> sign(next) * (limit + (abs(next) - limit) * 0.25f)
                        }
                    },
                )
            },
    ) {
        content(
            DayMotion(
                shift = shift.asState(),
                direction = direction,
                drag = drag,
            ),
        )
    }
}

/**
 * Ход перехода дня.
 *
 * Собрано в один объект, чтобы содержимое не принимало три параметра подряд.
 * Смещение свайпа — обычное значение: оно меняется только во время жеста,
 * когда содержимое и так перерисовывается.
 *
 * @param shift доля пружинного сдвига 1..0
 * @param direction сторона, с которой «въезжает» новый день
 * @param drag смещение под пальцем в пикселях
 */
@Immutable
private class DayMotion(
    val shift: State<Float>,
    val direction: Float,
    val drag: Float = 0f,
)

/** Насколько далеко содержимое дня «догоняет» своё место при смене. */
private val DayShift = 18.dp

/**
 * Короткое имя факультета: «Факультет математики и информационных технологий»
 * в баннере не помещается и обрезалось бы до «Факультет…».
 */
internal fun shortFaculty(name: String): String {
    if (name.isBlank()) return ""
    // Полное название вида «Факультет X и Y» сводится к «X»: этого достаточно,
    // чтобы отличить ФМИТ от филологического.
    val known = when {
        name.contains("математики", ignoreCase = true) -> "ФМИТ"
        name.contains("филолог", ignoreCase = true) -> "Филология"
        else -> null
    }
    return known ?: name
}

/** «1 пара», «3 пары», «5 пар» — подпись в сводке дня. */
internal fun pluralLessons(count: Int): String {
    val tail = count % 100
    val word = when {
        tail in 11..14 -> "пар"
        count % 10 == 1 -> "пара"
        count % 10 in 2..4 -> "пары"
        else -> "пар"
    }
    return "$count $word"
}
