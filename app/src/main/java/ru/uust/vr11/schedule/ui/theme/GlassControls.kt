package ru.uust.vr11.schedule.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.glass.GlassLevel

/** Настоящее стекло только у элементов управления, не у текста и не у строк расписания. */
@Composable
internal fun Modifier.glassControlSurface(shape: Shape, level: GlassLevel = GlassLevel.BUTTON): Modifier {
    val glass = AppGlassTheme.current
    val colors = MaterialTheme.colorScheme
    if (glass == null) {
        return clip(shape).background(colors.surface).border(1.dp, colors.outlineVariant, shape)
    }

    val frame = LocalGlassBackdrop.current
    val offset = rememberBackdropOffset()
    return shadow(2.dp, shape, clip = false)
        .trackBackdrop(offset, frame.rootInRoot)
        .glass(glass.paintFor(level, frame), shape, offset)
}
