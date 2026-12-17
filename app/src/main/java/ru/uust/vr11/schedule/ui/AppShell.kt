package ru.uust.vr11.schedule.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.uust.vr11.schedule.ui.teacher.ScheduleModeHost
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.AppIcon
import ru.uust.vr11.schedule.ui.theme.AppearanceScreen
import ru.uust.vr11.schedule.ui.theme.NavBarContentInset
import ru.uust.vr11.schedule.ui.theme.NavBarHeight

enum class AppTab(val title: String, val icon: AppIcon) {
    SCHEDULE("Расписание", AppIcon.CALENDAR),
    WIDGET("Виджет", AppIcon.WIDGET),
    APPEARANCE("Оформление", AppIcon.PALETTE),
}

/** Стеклянный док плавает над содержимым; Material 3 оставляет отдельную полосу. */
@Composable
fun AppShell(
    viewModel: SetupViewModel,
    openTeacherScheduleRequest: Int = 0,
) {
    var tabIndex by rememberSaveable { mutableIntStateOf(AppTab.SCHEDULE.ordinal) }
    val tab = AppTab.entries[tabIndex.coerceIn(AppTab.entries.indices)]
    val haptics = rememberHaptics()
    var lastWidgetRequest by rememberSaveable { mutableIntStateOf(0) }
    var pendingTeacherRequest by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(openTeacherScheduleRequest) {
        if (openTeacherScheduleRequest != 0 && openTeacherScheduleRequest != lastWidgetRequest) {
            lastWidgetRequest = openTeacherScheduleRequest
            pendingTeacherRequest = openTeacherScheduleRequest
            tabIndex = AppTab.SCHEDULE.ordinal
        }
    }
    BackHandler(enabled = tab != AppTab.SCHEDULE) {
        tabIndex = AppTab.SCHEDULE.ordinal
    }

    val screenState = rememberSaveableStateHolder()
    val glass = AppGlassTheme.current != null
    val onTabSelect: (AppTab) -> Unit = { next ->
        if (next != tab) {
            tabIndex = next.ordinal
            haptics.click()
        }
    }
    // Рисуем только выбранную вкладку. Выходящий экран не задерживает
    // новый экран и не может принимать нажатия поверх него.
    var dockHeightPx by remember { mutableIntStateOf(0) }
    val dockHeight = with(LocalDensity.current) { dockHeightPx.toDp() }
    val clearance = when {
        !glass -> maxOf(dockHeight, NavBarHeight + 9.dp)
        tab == AppTab.SCHEDULE -> 0.dp
        // Интерактивные строки не должны попадать под док после автопрокрутки.
        else -> maxOf(dockHeight, NavBarContentInset - 10.dp)
    }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(bottom = clearance)) {
            screenState.SaveableStateProvider(tab.name) {
                when (tab) {
                    AppTab.SCHEDULE -> ScheduleModeHost(
                        groupViewModel = viewModel,
                        openTeacherScheduleRequest = pendingTeacherRequest,
                        onTeacherRequestConsumed = { pendingTeacherRequest = 0 },
                    )

                    AppTab.WIDGET -> WidgetScreen(viewModel = viewModel)

                    AppTab.APPEARANCE -> {
                        val state by viewModel.state.collectAsStateWithLifecycle()
                        AppearanceScreen(
                            theme = state.themeSettings,
                            widgetSettings = state.widgetSettings,
                            schedule = state.schedule,
                            onModeChange = viewModel::setThemeMode,
                            onGlassChange = viewModel::updateGlass,
                            onApplyMaterial = viewModel::applyMaterial,
                            onApplyQuickPreset = viewModel::applyQuickPreset,
                            onApplyProfile = viewModel::applyProfile,
                            onSaveProfile = viewModel::saveProfileAs,
                            onRenameProfile = viewModel::renameProfile,
                            onDuplicateProfile = viewModel::duplicateProfile,
                            onDeleteProfile = viewModel::deleteProfile,
                            onResetProfile = viewModel::resetProfile,
                            onSaveIntoProfile = viewModel::saveIntoProfile,
                            onResetAll = viewModel::resetThemeToDefaults,
                        )
                    }
                }
            }
        }
        if (glass) GlassDockScrollEdge(Modifier.align(Alignment.BottomCenter))
        JournalDock(
            selected = tab,
            onSelect = onTabSelect,
            modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { dockHeightPx = it.height },
        )
    }
}

@Composable
internal fun JournalDock(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (AppGlassTheme.current != null) {
        GlassDock(selected = selected, onSelect = onSelect, modifier = modifier)
        return
    }
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                JournalDockItem(
                    tab = tab,
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun JournalDockItem(tab: AppTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val labelColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
    val background = if (selected) colors.primaryContainer else Color.Transparent
    Column(
        modifier = modifier
            .heightIn(min = NavBarHeight)
            .clip(shape)
            .background(background)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 3.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            AppIcon(icon = tab.icon, size = 21.dp, tint = labelColor)
        }
        Text(
            text = tab.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            color = labelColor,
            maxLines = 2,
        )
    }
}
