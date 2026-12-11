package ru.uust.vr11.schedule.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.sign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.uust.vr11.schedule.domain.ScheduleLogic
import ru.uust.vr11.schedule.domain.SelectedDay
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.WeekOffset
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.glass.GlassSubText
import ru.uust.vr11.schedule.ui.glass.GlassText
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.AppIcon
import ru.uust.vr11.schedule.ui.theme.CardCorner
import ru.uust.vr11.schedule.ui.theme.LocalGlassBackdrop
import ru.uust.vr11.schedule.ui.theme.NavBarContentInset
import ru.uust.vr11.schedule.ui.theme.NavBarGraphite
import ru.uust.vr11.schedule.ui.theme.TextPrimary
import ru.uust.vr11.schedule.ui.theme.TextSecondary
import ru.uust.vr11.schedule.ui.theme.glass
import ru.uust.vr11.schedule.ui.theme.rememberBackdropOffset
import ru.uust.vr11.schedule.ui.theme.trackBackdrop
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Экран «Расписание».
 *
 * Сверху крупный заголовок и кнопка обновления, под ним акцентный баннер с
 * вузом, группой и датой — баннер же открывает выбор группы, поэтому отдельного
 * блока с факультетами на экране нет. Ниже лента дней и карточки пар.
 *
 * Логика выбора дня, подсветки текущей пары и загрузки осталась в
 * [ScheduleLogic] и [SetupViewModel] без изменений: экран только показывает.
 *
 * @param viewModel состояние и действия
 */
@Composable
fun ScheduleScreen(viewModel: SetupViewModel) {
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
    // День считается один раз на кадр: ScheduleLogic.selectDay зависит от
    // текущего времени, и вызывать его внутри каждого Text незачем.
    val now = remember(data) { LocalDateTime.now() }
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
    val reference = remember { WeekOffset.current() }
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
    LaunchedEffect(data, pendingStep) {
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
    LaunchedEffect(data?.weeks?.keys, displayed?.day?.date) {
        val day = displayed?.day?.date ?: return@LaunchedEffect
        val loaded = data?.weeks?.keys.orEmpty()
        if (loaded.isEmpty()) return@LaunchedEffect

        val current = WeekOffset.of(day, reference)
        if (current <= loaded.min()) viewModel.loadWeek(current - 1)
        if (current >= loaded.max()) viewModel.loadWeek(current + 1)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Расписание",
            action = {
                RefreshButton(
                    enabled = !state.scheduleLoading,
                    onClick = {
                        haptics.click()
                        viewModel.refresh()
                    },
                )
            },
        )

        Spacer(modifier = Modifier.height(8.dp))

        AccentBanner(
            facultyName = state.selectedGroup?.facultyName.orEmpty(),
            groupName = state.selectedGroup?.name.orEmpty(),
            date = displayed?.day?.date,
            isToday = displayed?.isToday == true,
            onClick = {
                haptics.click()
                showPicker = true
            },
        )

        if (state.scheduleLoading) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            )
        }

        state.message?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        when {
            state.selectedGroup == null -> EmptyState(
                title = "Группа не выбрана",
                text = "Нажмите на баннер сверху, чтобы выбрать факультет и группу.",
            )

            data == null && !state.scheduleLoading -> EmptyState(
                title = "Расписание ещё не загружено",
                text = "Проверьте соединение и обновите экран кнопкой справа сверху.",
            )

            data == null || data.days.isEmpty() -> EmptyState(
                title = "В расписании нет дней",
                text = "Сервер вернул пустое расписание для этой группы.",
            )

            else -> {
                Spacer(modifier = Modifier.height(14.dp))

                DaySelector(
                    days = data.days,
                    selected = displayed?.day?.date,
                    today = now.toLocalDate(),
                    onSelect = { day ->
                        haptics.click()
                        manualDay = day.date.toEpochDay()
                    },
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Смена дня: содержимое подменяется сразу, а пружинный сдвиг
                // «догоняет» его за ~260 мс. Раньше здесь стоял
                // `AnimatedContent`, который держал в композиции два списка
                // одновременно — со всеми стеклянными карточками и копиями
                // размытого фона. На 120 Гц это и было тем самым дёрганьем.
                DayTransition(
                    date = displayed?.day?.date,
                    onStep = stepDay,
                    modifier = Modifier.weight(1f),
                ) { motion ->
                    val content = Modifier.graphicsLayer {
                        // Свайп двигает содержимое следом за пальцем, переход
                        // дня добавляет к нему пружинный сдвиг.
                        translationX = motion.drag +
                            motion.direction * motion.shift.value * DayShift.toPx()
                        alpha = 1f - motion.shift.value * 0.30f
                        // Лёгкое «раздувание»: переход читается как пузырь,
                        // который надувается на новом дне и садится на место.
                        val scale = 1f - motion.shift.value * 0.05f
                        scaleX = scale
                        scaleY = scale
                    }
                    if (displayed == null) {
                        Box(modifier = content) {
                            EmptyState(
                                title = "В расписании нет дней",
                                text = "Сервер вернул пустое расписание для этой группы.",
                            )
                        }
                    } else {
                        DayContent(
                            selected = displayed,
                            now = now,
                            modifier = content,
                        )
                    }
                }
            }
        }
    }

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

/**
 * Крупный заголовок экрана.
 *
 * Размер задан в sp жёстко (32 sp), а не стилем темы: заголовок — главный
 * ориентир экрана, и при крупном системном шрифте он не должен вырастать до
 * половины экрана. `maxLines = 1` с многоточием страхует от обрезки.
 *
 * @param title текст заголовка
 * @param action необязательная кнопка справа
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (action != null) {
            Spacer(modifier = Modifier.width(12.dp))
            action()
        }
    }
}

/**
 * Круглая кнопка обновления справа в шапке.
 *
 * У кнопки нет подписи — только значок, поэтому она обязана представиться
 * словами. Раньше `uiautomator` видел здесь элемент с текстом «» и без
 * описания: человек с TalkBack слышал «кнопка» и не знал, что она делает. Пока
 * идёт загрузка, кнопка ещё и сообщает состояние — иначе непонятно, почему
 * нажатие ничего не меняет.
 *
 * @param enabled `false` во время загрузки: повторное нажатие ничего не даст
 */
@Composable
private fun RefreshButton(enabled: Boolean, onClick: () -> Unit) {
    val glass = AppGlassTheme.current
    val shape = CircleShape

    // В Material 3 — графитовый круг, в стекле — стеклянный: ручных цветов у
    // каждого экрана быть не должно.
    val surface = if (glass == null) {
        Modifier
            .size(44.dp)
            .clip(shape)
            .background(NavBarGraphite)
    } else {
        val backdrop = LocalGlassBackdrop.current
        val offset = rememberBackdropOffset()
        val paint = glass.paintFor(GlassLevel.BUTTON, backdrop.backdrop)
        Modifier
            .size(44.dp)
            .trackBackdrop(offset, backdrop.rootInRoot)
            .glass(paint, shape, offset = offset)
    }

    Box(
        modifier = surface
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (enabled) "Обновить расписание" else "Обновление"
                if (!enabled) stateDescription = "Загрузка"
            },
        contentAlignment = Alignment.Center,
    ) {
        if (!enabled) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
            )
        } else {
            AppIcon(icon = AppIcon.REFRESH, size = 20.dp, tint = TextPrimary)
        }
    }
}

/**
 * Акцентный баннер: вуз, группа и дата.
 *
 * Цвета — `primaryContainer` / `onPrimaryContainer` из Material You, поэтому
 * баннер подстраивается под обои телефона. В Liquid Glass он остаётся цветным:
 * это единственный элемент, который должен читаться как системный акцент, а не
 * как стекло.
 *
 * @param onClick открыть выбор группы
 */
@Composable
private fun AccentBanner(
    facultyName: String,
    groupName: String,
    date: LocalDate?,
    isToday: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(CardCorner)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            // Баннер — одна кнопка, а не три подписи. Раньше здесь стоял
            // кликабельный контейнер без роли и без объединения: в `uiautomator`
            // он выглядел как узел с `NAF="true"`, а сервис чтения с экрана
            // останавливался отдельно на контейнере и на каждой из трёх строк,
            // ни на одной не сказав, что это вход в выбор группы.
            //
            // Подписи «СФ УУНиТ», «VR11 • ФМИТ» и дата читаются из самого
            // текста, поэтому `contentDescription` не задаётся — иначе они
            // звучали бы дважды. Действие объявляет `onClickLabel`.
            .clickable(
                role = Role.Button,
                onClickLabel = "Выбрать группу",
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Text(
            text = "СФ УУНиТ",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            // Группа и факультет в одной строке через точку — та же подпись,
            // что пользователь привык видеть в виджете.
            text = listOf(groupName, shortFaculty(facultyName))
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { "Группа не выбрана" },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (date != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isToday) {
                    "${ScheduleLogic.formatDayLabel(date)} · сегодня"
                } else {
                    ScheduleLogic.formatDayLabel(date)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                maxLines = 1,
            )
        }
    }
}

/**
 * Лента дней недели: понедельник — суббота.
 *
 * Все шесть дней видны сразу и распределены по ширине экрана: переключение —
 * один тап, без горизонтальной прокрутки ленты. Раньше здесь был `LazyRow`, и
 * суббота с края уезжала за экран — чтобы дойти до конца недели, приходилось
 * сначала её прокрутить.
 *
 * Слоты строятся по календарю, а не по загруженным дням: если сервер не вернул
 * какой-то день, слот остаётся на месте и просто неактивен. Иначе лента
 * «дёргалась» бы по ширине от загрузки к загрузке.
 *
 * @param days дни из расписания
 * @param selected выбранный день
 * @param today сегодняшняя дата — для точки-отметки
 * @param onSelect выбор дня
 */
@Composable
private fun DaySelector(
    days: List<DaySchedule>,
    selected: LocalDate?,
    today: LocalDate,
    onSelect: (DaySchedule) -> Unit,
) {
    val byDate = remember(days) { days.associateBy { it.date } }
    val slots = remember(selected, today) { weekSlots(selected ?: today) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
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

/** Понедельник — суббота недели, в которую попадает [anchor]. */
private fun weekSlots(anchor: LocalDate): List<LocalDate> {
    val monday = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (0L..5L).map { monday.plusDays(it) }
}

/**
 * Один день в ленте: подпись дня недели и число.
 *
 * @param enabled есть ли этот день в расписании: пустой слот гасится, но
 *   остаётся на месте — так лента не меняет ширину
 */
@Composable
private fun DayChip(
    date: LocalDate,
    selected: Boolean,
    isToday: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = AppGlassTheme.current
    val shape = RoundedCornerShape(18.dp)

    // Выбранный день приподнимается и слегка раздувается: это самое заметное
    // движение в ленте, и оно должно читаться как «пузырь» под пальцем.
    //
    // Затухание 0,45 было почти «желейным»: число перелетало выше на пару
    // пикселей и возвращалось с отскоком. 0,72 — ещё живая пружина, но уже без
    // качелей: для выбора дня они ничего не сообщают.
    val lift by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "dayLift",
    )

    // В стекле невыбранный день — маленькая стеклянная плитка; выбранный всё
    // равно остаётся акцентным: это состояние, а не материал.
    val surface = if (glass == null || selected) {
        Modifier
            .clip(shape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else NavBarGraphite,
                shape,
            )
    } else {
        val backdrop = LocalGlassBackdrop.current
        val offset = rememberBackdropOffset()
        val paint = glass.paintFor(GlassLevel.ELEMENT, backdrop.backdrop)
        Modifier
            .trackBackdrop(offset, backdrop.rootInRoot)
            .glass(paint, shape, offset = offset)
    }

    // Неактивный день гасится не прозрачностью текста, а отсутствием акцента.
    // Раньше здесь стояло 45 % и 35 % альфы: подписи давали 2,4:1 и 1,9:1 — то
    // есть день выглядел отключённым, хотя нажать его было можно. Приглушение
    // теперь живёт в весе и цвете, а порог читаемости держится.
    val titleColor = when {
        !enabled -> disabledDayText()
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val subColor = when {
        !enabled -> disabledDayText().copy(alpha = DisabledDayMutedAlpha)
        selected -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    // Подпись для accessibility здесь не собирается: видимый текст чипа —
    // «Пт» и «11» — уже читается сервисом и объединяется в один узел. Описание
    // добавляет только состояние, которого в тексте нет (см. `semantics` ниже).

    Column(
        modifier = modifier
            .graphicsLayer {
                // Небольшой подъём вместо пересчёта отступов: раскладка ленты
                // не меняется, и соседние дни не сдвигаются.
                translationY = -lift * 2.dp.toPx()
                val scale = 1f + lift * 0.06f
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .then(surface)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick,
            )
            // Подписи не дублируются: видимый текст «Пт» и «11» объединяется в
            // один узел и читается как «Пт, 11, выбрано». В `contentDescription`
            // те же слова давали «Пт, 11, Пт, 11» — сервис читал описание и
            // текст подряд.
            //
            // Состояние добавляется отдельно, потому что его в тексте нет:
            // «сегодня» на экране показано точкой, а «нет занятий» — только
            // цветом. Без этого оба случая были невидимы для незрячего.
            .semantics(mergeDescendants = true) {
                val states = buildList {
                    if (isToday) add("Сегодня")
                    if (!enabled) add("Нет занятий")
                }
                if (states.isNotEmpty()) stateDescription = states.joinToString(", ")
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = ScheduleLogic.formatShortWeekday(date),
            style = MaterialTheme.typography.labelSmall,
            color = subColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = titleColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(3.dp))
        // Точка отмечает сегодняшний день: без неё лента не привязана к дате.
        Box(
            modifier = Modifier
                .size(3.dp)
                .clip(CircleShape)
                .background(
                    if (isToday && enabled) titleColor else Color.Transparent,
                ),
        )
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

    val shift = remember { Animatable(0f) }
    var drag by remember { mutableFloatStateOf(0f) }
    var direction by remember { mutableFloatStateOf(1f) }
    var previous by remember { mutableStateOf(date) }
    var width by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(date) {
        val from = previous
        previous = date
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
            .pointerInput(date) {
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
                            onStep(if (total < 0f) 1 else -1)
                        } else {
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
                        val from = drag
                        scope.launch {
                            animate(initialValue = from, targetValue = 0f) { value, _ ->
                                drag = value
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
                        drag = if (abs(next) <= limit) {
                            next
                        } else {
                            sign(next) * (limit + (abs(next) - limit) * 0.25f)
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
 * Содержимое выбранного дня: сводка и карточки пар.
 *
 * @param selected день вместе с признаком «сегодня»
 * @param now текущее время — для подсветки и приглушения прошедших пар
 */
@Composable
private fun DayContent(
    selected: SelectedDay,
    now: LocalDateTime,
    modifier: Modifier = Modifier,
) {
    val day = selected.day
    val highlight = ScheduleLogic.highlightIndex(day.lessons, now, selected.isToday)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DaySummary(day = day, isToday = selected.isToday)
        }

        if (day.lessons.isEmpty()) {
            item {
                EmptyHint(
                    title = "Пар нет",
                    text = if (selected.isToday) {
                        "На сегодня занятий не осталось — можно отдыхать."
                    } else {
                        "В этот день занятий нет."
                    },
                )
            }
        } else {
            items(count = day.lessons.size, key = { index ->
                // Ключ по дате и номеру пары: при смене дня карточки
                // пересобираются, а не переиспользуются со старым содержимым.
                "${day.date}-${day.lessons[index].number}-$index"
            }) { index ->
                val lesson = day.lessons[index]
                // Карточки въезжают по очереди — короткой волной сверху вниз.
                // Смена дня и так двигает весь список, а очередь добавляет
                // «порядок»: видно, что день собрался из пар, а не появился
                // готовым кадром.
                LessonEntrance(index = index) {
                    LessonCard(
                        lesson = lesson,
                        highlighted = index == highlight,
                        past = ScheduleLogic.isPast(lesson, now, selected.isToday),
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(NavBarContentInset)) }
    }
}

/**
 * Появление карточки пары с задержкой по номеру.
 *
 * Задержка обрезана восемью пунктами: у длинного дня последняя карточка не
 * должна ждать полсекунды, иначе список кажется медленным. Движение идёт в
 * фазе отрисовки, поэтому прокрутка не перезапускает анимацию.
 *
 * @param index порядковый номер пары в дне
 */
@Composable
private fun LessonEntrance(index: Int, content: @Composable () -> Unit) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 260,
                delayMillis = index.coerceAtMost(8) * 34,
            ),
        )
    }

    Box(
        modifier = Modifier.graphicsLayer {
            alpha = appear.value
            // 10 dp вверх: движение читается, но не выглядит «падением».
            translationY = (1f - appear.value) * 10.dp.toPx()
        },
    ) {
        content()
    }
}

/**
 * Сводка дня: «Сегодня · 4 пары».
 *
 * Появляется заново при смене дня: подпись перестраивается первой и задаёт
 * ритм, за которым следом въезжают карточки. Без этого сводка просто меняла
 * текст на месте, пока список ещё ехал.
 *
 * @param isToday подпись «Сегодня» вместо названия дня недели
 */
@Composable
private fun DaySummary(day: DaySchedule, isToday: Boolean) {
    val parts = buildList {
        add(if (isToday) "Сегодня" else ScheduleLogic.formatDayLabel(day.date))
        if (day.lessons.isNotEmpty()) add(pluralLessons(day.lessons.size))
    }

    val appear = remember { Animatable(0f) }
    LaunchedEffect(day.date) {
        appear.snapTo(0f)
        appear.animateTo(1f, animationSpec = tween(durationMillis = 200))
    }

    Text(
        text = parts.joinToString(" · "),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 2.dp)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 6.dp.toPx()
            },
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Карточка пары: время слева, предмет и подписи по центру, тип и аудитория
 * справа.
 *
 * @param highlighted пара идёт сейчас или начнётся следующей
 * @param past пара уже закончилась — она приглушается
 */
@Composable
private fun LessonCard(lesson: Lesson, highlighted: Boolean, past: Boolean) {
    // Идущая пара выделяется системным акцентом: на чёрном фоне это
    // единственное цветное пятно в списке, и глаз находит его сразу.
    val accent = if (highlighted) MaterialTheme.colorScheme.primaryContainer else null

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .then(if (past) Modifier.alpha(PastAlpha) else Modifier),
        accentColor = accent,
        contentPadding = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.width(56.dp)) {
                Text(
                    text = lesson.startLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        TextPrimary
                    },
                )
                Text(
                    text = lesson.endLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    } else {
                        TextSecondary
                    },
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lesson.subject,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        TextPrimary
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (lesson.teacher.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = lesson.teacher,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (highlighted) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        } else {
                            TextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                if (lesson.type.isNotBlank()) {
                    Badge(text = lesson.type, highlighted = highlighted)
                }
                if (lesson.cabinet.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = lesson.cabinet,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (highlighted) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        } else {
                            TextSecondary
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Плашка типа занятия: «Пр», «Лек», «Лаб». */
@Composable
private fun Badge(text: String, highlighted: Boolean) {
    val background = if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    }
    val color = if (highlighted) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
        )
    }
}

/** Плашка с пояснением вместо списка: пустой день, нет группы, нет сети. */
@Composable
private fun EmptyHint(title: String, text: String) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        contentPadding = 0.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            GlassText(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            GlassSubText(text = text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Пустое состояние на весь экран.
 *
 * Список, а не просто `Column`: на маленьком экране с крупным шрифтом текст
 * должен прокручиваться, а не упираться в навбар.
 */
@Composable
private fun EmptyState(title: String, text: String, modifier: Modifier = Modifier) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        item {
            Spacer(modifier = Modifier.height(16.dp))
            EmptyHint(title = title, text = text)
        }
        item { Spacer(modifier = Modifier.height(NavBarContentInset)) }
    }
}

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

/**
 * Прошедшая пара приглушается, но не исчезает: к ней ещё возвращаются.
 *
 * 45 % было мало: на графитовой карточке строка с преподавателем уходила в
 * 2,4:1 — прошедшая пара читалась как выключенная, хотя её всё ещё читают.
 * 80 % держит 4,8:1 для второстепенного текста и 11,7:1 для основного, и при
 * этом пара по-прежнему явно тише текущей.
 */
private const val PastAlpha = 0.80f

/**
 * Подпись недоступного дня.
 *
 * Не прозрачность: 45 % на графите давали 2,4:1. Это `onSurfaceVariant` из
 * схемы — тот же цвет, что у второстепенного текста, и он выведен под свою
 * поверхность. Константа `#9E9EA4` была посчитана под тёмный графит и в
 * светлой схеме давала **2,48:1**: день читался как «выключенный» и вместе с
 * тем не читался вообще.
 */
@Composable
@ReadOnlyComposable
private fun disabledDayText(): Color = MaterialTheme.colorScheme.onSurfaceVariant

/** Насколько ещё тише подпись дня недели над числом. */
private const val DisabledDayMutedAlpha = 0.92f
