package ru.uust.vr11.schedule.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.model.Faculty
import ru.uust.vr11.schedule.model.Group
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.glass.GlassSubText
import ru.uust.vr11.schedule.ui.theme.AppIcon
import ru.uust.vr11.schedule.ui.theme.CardGraphite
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

    // Закрываем через animate: шторка должна уехать, а не исчезнуть.
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardGraphite,
        scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(topStart = CardCorner, topEnd = CardCorner),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            SheetHeader(
                title = "Выбор группы",
                hint = "Факультет, затем группа",
                onClose = close,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ---- факультет ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = state.faculties.isNotEmpty()) {
                        facultyExpanded = !facultyExpanded
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Факультет",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Text(
                        text = state.selectedFaculty?.name ?: "Выберите факультет",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AppIcon(
                    icon = AppIcon.CHEVRON_RIGHT,
                    size = 18.dp,
                    tint = TextSecondary,
                    modifier = Modifier.padding(end = 2.dp),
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
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (facultyExpanded) {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(220.dp)) {
                    items(state.faculties, key = { it.id }) { faculty ->
                        val selected = faculty.id == state.selectedFaculty?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    facultyExpanded = false
                                    onFacultySelected(faculty)
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = faculty.name,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (selected) {
                                AppIcon(icon = AppIcon.CHECK, size = 16.dp, tint = TextPrimary)
                            }
                        }
                    }
                }
            }

            if (state.selectedFaculty != null && !facultyExpanded) {
                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Поиск группы") },
                    placeholder = { Text("Например, VR") },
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
                    modifier = Modifier.fillMaxWidth().height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(state.filteredGroups, key = { it.id }) { group ->
                        GroupRow(
                            group = group,
                            selected = state.selectedGroup?.id == group.id,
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
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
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