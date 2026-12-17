package ru.uust.vr11.schedule.ui.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.uust.vr11.schedule.data.ScheduleMode
import ru.uust.vr11.schedule.domain.ScheduleLogic

import ru.uust.vr11.schedule.model.Campus
import ru.uust.vr11.schedule.model.teacher.TeacherRef
import ru.uust.vr11.schedule.ui.CampusSelector
import ru.uust.vr11.schedule.ui.ScheduleScreen
import ru.uust.vr11.schedule.ui.ScreenHeader
import ru.uust.vr11.schedule.ui.SetupViewModel
import ru.uust.vr11.schedule.ui.agenda.AgendaEmptyCard
import ru.uust.vr11.schedule.ui.agenda.AgendaLessonCard
import ru.uust.vr11.schedule.ui.agenda.AgendaLessonStatus
import ru.uust.vr11.schedule.ui.agenda.AgendaSectionLabel
import ru.uust.vr11.schedule.ui.agenda.AgendaSourceCard
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.agenda.rememberAgendaClock
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.NavBarContentInset
import ru.uust.vr11.schedule.ui.theme.glassControlSurface

@Composable
internal fun ScheduleModeHost(
    groupViewModel: SetupViewModel,
    openTeacherScheduleRequest: Int,
    onTeacherRequestConsumed: () -> Unit,
) {
    val teacherViewModel: TeacherScheduleViewModel = viewModel()
    val mode by teacherViewModel.mode.collectAsStateWithLifecycle()
    val selected by teacherViewModel.selectedTeacher.collectAsStateWithLifecycle()
    val groupState by groupViewModel.state.collectAsStateWithLifecycle()
    val campus = groupState.campus
    val uriHandler = LocalUriHandler.current
    var linkError by remember { mutableStateOf(false) }
    var showPicker by rememberSaveable(campus.name) { mutableStateOf(false) }
    val teacherMode = campus.supportsTeachers && mode == ScheduleMode.TEACHER
    val selector: (@Composable () -> Unit)? = if (campus.supportsTeachers) {
        { ScheduleModePanel(mode = mode, onSelect = teacherViewModel::changeMode) }
    } else null
    val campusControl: @Composable () -> Unit = {
        CampusSelector(
            campus = campus,
            campuses = Campus.entries,
            labelFor = { it.title },
            isNative = { it.supportsNativeSchedule },
            onSelect = { option ->
                if (option.supportsNativeSchedule) {
                    showPicker = false
                    groupViewModel.selectCampus(option)
                } else {
                    try {
                        require(option.scheduleUrl.startsWith("https://", ignoreCase = true))
                        uriHandler.openUri(option.scheduleUrl)
                    } catch (_: IllegalArgumentException) {
                        linkError = true
                    } catch (_: android.content.ActivityNotFoundException) {
                        linkError = true
                    } catch (_: SecurityException) {
                        linkError = true
                    }
                }
            },
        )
    }
    if (linkError) {
        AlertDialog(
            onDismissRequest = { linkError = false },
            title = { Text("Не удалось открыть сайт") },
            text = { Text("Проверьте, что на устройстве установлен браузер.") },
            confirmButton = { TextButton(onClick = { linkError = false }) { Text("Понятно") } },
        )
    }
    LaunchedEffect(openTeacherScheduleRequest) {
        if (openTeacherScheduleRequest != 0) {
            showPicker = campus.supportsTeachers && teacherViewModel.shouldOpenPickerFromWidget()
            onTeacherRequestConsumed()
        }
    }
    if (!teacherMode) {
        key(campus) {
            ScheduleScreen(
                groupViewModel, modeSelector = selector, campusControl = campusControl, campusLabel = campus.title,
            )
        }
        return
    }
    LaunchedEffect(campus, selected?.key) { teacherViewModel.open(selected) }
    val state by teacherViewModel.state.collectAsStateWithLifecycle()
    val displayedState = if (selected?.key == state.teacherKey) state else TeacherUiState(loading = selected != null)
    TeacherScheduleScreen(
        displayedState, selected, selector, { showPicker = true },
        { step -> selected?.let { teacherViewModel.moveWeek(it, step) } },
        { selected?.let(teacherViewModel::refresh) },
        campusControl = campusControl,
    )
    if (showPicker) {
        LaunchedEffect(Unit) { teacherViewModel.openCatalog() }
        val catalog by teacherViewModel.catalog.collectAsStateWithLifecycle()
        TeacherPickerSheet(
            state = catalog,
            selected = selected,
            onDismiss = { showPicker = false },
            onRetry = { teacherViewModel.openCatalog(force = true) },
            onSelect = {
                teacherViewModel.selectTeacher(it)
                showPicker = false
            },
        )
    }
}

@Composable
internal fun ScheduleModePanel(mode: ScheduleMode, onSelect: (ScheduleMode) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val colors = MaterialTheme.colorScheme
    val glass = AppGlassTheme.current != null
    val selectedFill = if (glass) colors.surfaceContainerHighest else colors.primaryContainer
    val selectedInk = if (glass) colors.onSurface else colors.onPrimaryContainer
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
            .glassControlSurface(RoundedCornerShape(23.dp)).padding(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(ScheduleMode.GROUP to "Группы", ScheduleMode.TEACHER to "Преподаватели").forEach { (value, label) ->
                val active = mode == value
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(shape)
                        .background(if (active) selectedFill else androidx.compose.ui.graphics.Color.Transparent)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(value) })
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) selectedInk else colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun TeacherScheduleScreen(
    state: TeacherUiState,
    selected: TeacherRef?,
    selector: (@Composable () -> Unit)?,
    onPick: () -> Unit,
    onMoveWeek: (Long) -> Unit,
    onRefresh: () -> Unit,
    campusControl: (@Composable () -> Unit)? = null,
) {
    val days = remember(state.week, selected) {
        selected?.let { state.week?.daysFor(it) }.orEmpty().filter { it.lessons.isNotEmpty() }
    }
    val now by rememberAgendaClock()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Расписание",
            subtitle = "Занятия преподавателя",
            campusControl = campusControl,
        )
        selector?.invoke()
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = NavBarContentInset),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "source") {
                AgendaSourceCard(
                    label = "Преподаватель",
                    title = selected?.name ?: "Выбрать преподавателя",
                    subtitle = if (selected == null) "Найдите преподавателя по фамилии или ФИО" else null,
                    onClickLabel = "Выбрать преподавателя",
                    onClick = onPick,
                )
            }
            if (selected != null) item(key = "week") {
                GlassCard(contentPadding = 4.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { onMoveWeek(-1) },
                            enabled = !state.loading,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        ) { Text("← Назад", textAlign = TextAlign.Center) }
                        Column(
                            modifier = Modifier.weight(1.1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("Неделя с", style = MaterialTheme.typography.labelSmall)
                            Text(ScheduleLogic.formatDayLabel(state.monday),
                                style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                        }
                        TextButton(
                            onClick = { onMoveWeek(1) },
                            enabled = !state.loading,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        ) { Text("Вперёд →", textAlign = TextAlign.Center) }
                    }
                }
            }
            if (state.loading) item(key = "loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (state.refreshFailed || state.week?.partial == true) {
                item(key = "error") {
                    AgendaEmptyCard(
                        title = if (state.refreshFailed) "Не удалось обновить" else "Неполное расписание",
                        description = when {
                            state.refreshFailed && state.week != null -> "Показаны сохранённые данные."
                            state.refreshFailed -> "Проверьте подключение и попробуйте ещё раз."
                            else -> "Часть занятий может отсутствовать."
                        },
                    )
                }
            }
            if (selected != null && state.week != null && days.isEmpty() && !state.loading) {
                item(key = "empty") {
                    AgendaEmptyCard(
                        title = "Занятий нет",
                        description = if (state.week.partial || state.refreshFailed) "В доступных данных занятий нет."
                            else "На этой неделе у преподавателя нет занятий.",
                    )
                }
            }
            days.forEach { day ->
                val today = day.date == now.toLocalDate()
                val next = ScheduleLogic.highlightIndex(day.lessons, now, today)
                item(key = "date-${day.date}") {
                    AgendaSectionLabel(ScheduleLogic.formatDayLabel(day.date), detail = if (today) "Сегодня" else null)
                }
                itemsIndexed(day.lessons, key = { index, lesson ->
                    "lesson-${day.date}-${lesson.start}-${lesson.subject}-$index"
                }) { index, lesson ->
                    val status = when {
                        !today -> AgendaLessonStatus.STANDARD
                        ScheduleLogic.isPast(lesson, now, today) -> AgendaLessonStatus.PAST
                        index != next -> AgendaLessonStatus.STANDARD
                        now.toLocalTime().isBefore(lesson.start) -> AgendaLessonStatus.NEXT
                        else -> AgendaLessonStatus.NOW
                    }
                    AgendaLessonCard(lesson = lesson, status = status, showGroups = true)
                }
            }
            if (selected != null) item(key = "refresh") {
                OutlinedButton(onClick = onRefresh, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) {
                    Text("Обновить расписание")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeacherPickerSheet(
    state: TeacherCatalogState,
    selected: TeacherRef?,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onSelect: (TeacherRef) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(state.teachers, query) {
        state.teachers.filter { query.isBlank() || it.matches(query) }
    }
    val listHeight = (LocalConfiguration.current.screenHeightDp * 0.38f).dp
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().imePadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AgendaSectionLabel(title = "Справочник")
            Text("Выбор преподавателя", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Фамилия или ФИО") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (state.failed) {
                AgendaEmptyCard(title = "Список недоступен", description = "Не удалось загрузить преподавателей.")
                TextButton(onClick = onRetry, enabled = !state.loading) { Text("Повторить") }
            }
            if (matches.isEmpty() && !state.loading && state.loaded) {
                AgendaEmptyCard(
                    title = if (query.isBlank()) "Список преподавателей пуст" else "Ничего не найдено",
                    description = if (query.isBlank()) "Попробуйте обновить список позже." else "Проверьте написание или введите только фамилию.",
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = listHeight).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(matches, key = { it.key }) { teacher ->
                    val active = teacher.key == selected?.key
                    val shape = RoundedCornerShape(12.dp)
                    Text(
                        text = teacher.name,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
                            .background(if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant)
                            .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(teacher) })
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
