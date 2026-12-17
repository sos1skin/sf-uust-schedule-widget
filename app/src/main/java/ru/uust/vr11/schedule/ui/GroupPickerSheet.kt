package ru.uust.vr11.schedule.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.model.Campus
import ru.uust.vr11.schedule.model.Faculty
import ru.uust.vr11.schedule.model.Group
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.glass.GlassSubText
import ru.uust.vr11.schedule.ui.theme.AppIcon
import ru.uust.vr11.schedule.ui.theme.CardCorner
import ru.uust.vr11.schedule.ui.theme.TextPrimary
import ru.uust.vr11.schedule.ui.theme.TextSecondary

/**
 * Шторка выбора факультета и группы.
 *
 * Раньше факультет и группа были двумя выпадающими списками в середине
 * главного экрана, и на них уходила половина первого экрана. Теперь это
 * отдельная шторка: расписание видно всегда, а выбор открывается по нажатию на
 * баннер.
 *
 * Логика не менялась: факультет грузит группы через [SetupViewModel],
 * фильтр по тексту считает `SetupUiState.filteredGroups`.
 *
 * @param state текущее состояние экрана
 * @param onDismiss закрыть шторку
 * @param onFacultySelected выбор факультета
 * @param onQueryChange ввод поисковой строки
 * @param onGroupSelected выбор группы
 * @param onRetry повторить загрузку факультетов
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupPickerSheet(
    state: SetupUiState,
    onDismiss: () -> Unit,
    onFacultySelected: (Faculty) -> Unit,
    onQueryChange: (String) -> Unit,
    onGroupSelected: (Group) -> Unit,
    onRetry: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()
    var facultyExpanded by remember { mutableStateOf(false) }

    // Предел высоты списков считается от экрана, а не задаётся числом: на
    // компактном телефоне 300 dp списка плюс поле поиска и заголовок уже не
    // помещались в шторку, и последняя строка уходила под навигационную полосу.
    // Доля 0,38 оставляет место заголовку, полю поиска и отступу под жестовую
    // зону.
    val listCap = (LocalConfiguration.current.screenHeightDp * 0.38f).dp

    // Закрываем через animate: шторка должна уехать, а не исчезнуть.
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(topStart = CardCorner, topEnd = CardCorner),
    ) {
        // `imePadding` — не для красоты: при открытой клавиатуре шторка не
        // сдвигалась, и поле поиска с первыми строками списка оказывались под
        // ней. Отступ считается от высоты клавиатуры, а не от догадки о ней.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            SheetHeader(
                title = "Выбор группы",
                hint = if (state.campus == Campus.NEFTEKAMSK) {
                    "В списке группы с опубликованным временем пар"
                } else "Сначала выберите факультет, затем найдите группу",
                onClose = close,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ---- факультет ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(
                        enabled = state.faculties.isNotEmpty(),
                        role = Role.Button,
                        onClickLabel = if (facultyExpanded) "Свернуть список" else "Развернуть список",
                    ) {
                        facultyExpanded = !facultyExpanded
                    }
                    .semantics {
                        stateDescription = if (facultyExpanded) "Список раскрыт" else "Список свёрнут"
                    }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.campus == Campus.NEFTEKAMSK) "01 · ИСТОЧНИК" else "01 · ФАКУЛЬТЕТ",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary,
                    )
                    Text(
                        text = state.selectedFaculty?.name ?: if (state.campus == Campus.NEFTEKAMSK) {
                            "Показать опубликованные группы"
                        } else "Выберите факультет",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Шеврон поворачивается, когда список раскрыт: направление
                // подсказывает, что произойдёт по нажатию. Без поворота значок
                // «вправо» на раскрытом списке означал бы переход, а не
                // разворачивание.
                val chevron by animateFloatAsState(
                    targetValue = if (facultyExpanded) 90f else 0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
                    label = "chevron",
                )
                AppIcon(
                    icon = AppIcon.CHEVRON_RIGHT,
                    size = 18.dp,
                    tint = TextSecondary,
                    modifier = Modifier
                        .padding(end = 2.dp)
                        .graphicsLayer { rotationZ = chevron },
                )
            }

            when {
                state.facultiesLoading -> Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    GlassSubText(text = "Загрузка факультетов…")
                }

                state.facultiesError != null -> Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.facultiesError,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = "Повторить",
                        modifier = Modifier
                            // Площадь нажатия — 48 dp по высоте. Подпись с
                            // отступом 6 dp выходила около 30 dp, и попасть в
                            // неё после ошибки загрузки было трудно именно
                            // тогда, когда человек уже раздражён.
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                role = Role.Button,
                                onClick = onRetry,
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (facultyExpanded) {
                // Высота списка — не константа. 220 dp хватало на телефоне с
                // высоким экраном и обрезало список на низком; при открытой
                // клавиатуре шторка уезжала под неё. Теперь список занимает
                // столько, сколько нужно содержимому, но не больше половины
                // экрана — и прокручивается внутри этого предела.
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = listCap)
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(state.faculties, key = { it.id }) { faculty ->
                        val selected = faculty.id == state.selectedFaculty?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                )
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        facultyExpanded = false
                                        onFacultySelected(faculty)
                                    },
                                )
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = faculty.name,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (selected) {
                                AppIcon(
                                    icon = AppIcon.CHECK, size = 16.dp,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            if (state.selectedFaculty != null && !facultyExpanded) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "02 · ГРУППА",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(3.dp))

                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Поиск группы") },
                    placeholder = { if (state.campus == Campus.STERLITAMAK) Text("Например, VR") },
                )

                if (state.groupsLoading) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                state.groupsError?.let { error ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = listCap),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(state.filteredGroups, key = { it.sourceKey }) { group ->
                        GroupRow(
                            group = group,
                            selected = state.selectedGroup?.sourceKey == group.sourceKey,
                            onClick = { onGroupSelected(group) },
                        )
                    }

                    if (state.filteredGroups.isEmpty() && state.groups.isNotEmpty()) {
                        item {
                            GlassSubText(
                                text = "Ничего не найдено",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/** Строка группы: имя и галочка у выбранной. */
@Composable
private fun GroupRow(group: Group, selected: Boolean, onClick: () -> Unit) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            // Список групп — выбор одного из многих, поэтому роль радиокнопки, а
            // не кнопки: сервис чтения с экрана сообщает, какая группа выбрана,
            // вместо «кнопка» на каждой строке.
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {},
        selected = selected,
        contentPadding = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = group.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    TextPrimary
                },
            )
            if (selected) {
                AppIcon(
                    icon = AppIcon.CHECK,
                    size = 16.dp,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}