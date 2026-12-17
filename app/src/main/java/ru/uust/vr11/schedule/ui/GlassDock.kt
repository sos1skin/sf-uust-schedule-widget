package ru.uust.vr11.schedule.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.AppIcon
import ru.uust.vr11.schedule.ui.theme.LocalGlassBackdrop
import ru.uust.vr11.schedule.ui.theme.NavBarContentInset
import ru.uust.vr11.schedule.ui.theme.dockGlass
import ru.uust.vr11.schedule.ui.theme.motionDuration
import ru.uust.vr11.schedule.ui.theme.rememberBackdropOffset

@Composable
internal fun GlassDockScrollEdge(modifier: Modifier = Modifier) {
    val background = AppGlassTheme.current?.backdrop?.bottom ?: MaterialTheme.colorScheme.background
    Box(
        // К моменту, когда строки доходят до кромки дока, заглушаем
        // именно текст. Подписи остаются читаемы даже без размытой подложки.
        modifier.fillMaxWidth().height(NavBarContentInset + 14.dp).background(
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.14f to background.copy(alpha = 0.44f),
                0.27f to background.copy(alpha = 0.92f),
                0.60f to background.copy(alpha = 0.97f),
                1f to background,
            ),
        ),
    )
}

@Composable
internal fun GlassDock(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = AppGlassTheme.current ?: return
    val backdrop = LocalGlassBackdrop.current
    val offset = rememberBackdropOffset()
    val shape = RoundedCornerShape(glass.cornerFor(GlassLevel.PANEL) * 1.2f)
    val dockWidth = (268f + (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f) * 176f).dp
    val colors = MaterialTheme.colorScheme
    val position by animateFloatAsState(
        targetValue = selected.ordinal.toFloat(),
        animationSpec = tween(durationMillis = motionDuration(95), easing = FastOutSlowInEasing),
        label = "glassDockSelection",
    )

    Box(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        BoxWithConstraints(
            Modifier.width(dockWidth)
                .shadow(7.dp, shape, clip = false)
                .dockGlass(glass.paintFor(GlassLevel.PANEL, backdrop), shape, offset, backdrop.rootInRoot)
                .padding(5.dp),
        ) {
            val slot = maxWidth / AppTab.entries.size
            Box(Modifier.matchParentSize()) {
                val lens = RoundedCornerShape(percent = 45)
                Box(
                    Modifier.width(slot).fillMaxHeight()
                        .graphicsLayer { translationX = slot.toPx() * position }
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                        .shadow(2.dp, lens, clip = false)
                        .clip(lens)
                        .background(
                            Brush.verticalGradient(
                                listOf(colors.surfaceContainerHighest, colors.surfaceContainerHigh),
                            ),
                        )
                        .border(1.dp, colors.outline.copy(alpha = 0.33f), lens),
                )
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 62.dp).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTab.entries.forEach { tab ->
                    val active = tab == selected
                    Column(
                        Modifier.weight(1f).heightIn(min = 62.dp)
                            .clip(RoundedCornerShape(percent = 42))
                            .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab) })
                            .semantics(mergeDescendants = true) {}
                            .padding(horizontal = 3.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AppIcon(icon = tab.icon, size = 21.dp, tint = if (active) colors.primary else colors.onSurfaceVariant)
                        Text(
                            text = tab.title,
                            color = if (active) colors.onSurface else colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
