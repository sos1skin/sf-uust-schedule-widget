package ru.uust.vr11.schedule.ui.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.AppIcon
import ru.uust.vr11.schedule.ui.theme.glassControlSurface
import java.time.LocalTime

/** Общий вход в выбор группы и преподавателя. */
@Composable
internal fun AgendaSourceCard(
    label: String,
    title: String,
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    contextLabel: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(23.dp)
    val foreground = colors.onSurface
    val details = listOfNotNull(subtitle, contextLabel).filter { it.isNotBlank() }.joinToString(" · ")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassControlSurface(shape)
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                fontWeight = FontWeight.SemiBold,
                color = foreground,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = foreground,
            )
            if (details.isNotEmpty()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Box(
            modifier = Modifier.size(34.dp).background(foreground.copy(alpha = 0.07f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(icon = AppIcon.CHEVRON_RIGHT, tint = foreground, size = 18.dp)
        }
    }
}

internal enum class AgendaLessonStatus(val label: String?, val announced: String?) {
    STANDARD(null, null),
    PAST(null, "Занятие завершилось"),
    NEXT("Следующая", null),
    NOW("Сейчас", null),
}

internal fun agendaLessonStatus(
    lesson: Lesson,
    isToday: Boolean,
    time: LocalTime,
    highlighted: Boolean,
): AgendaLessonStatus = when {
    !isToday -> AgendaLessonStatus.STANDARD
    time.isAfter(lesson.end) -> AgendaLessonStatus.PAST
    highlighted && !time.isBefore(lesson.start) -> AgendaLessonStatus.NOW
    highlighted -> AgendaLessonStatus.NEXT
    else -> AgendaLessonStatus.STANDARD
}

/** Время отдельной колонкой; при крупном шрифте она становится верхней строкой. */
@Composable
internal fun AgendaLessonCard(
    lesson: Lesson,
    modifier: Modifier = Modifier,
    status: AgendaLessonStatus = AgendaLessonStatus.STANDARD,
    showGroups: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val glass = AppGlassTheme.current != null
    val highlighted = status == AgendaLessonStatus.NOW || status == AgendaLessonStatus.NEXT
    val foreground = if (status == AgendaLessonStatus.PAST) colors.onSurfaceVariant else colors.onSurface
    val secondary = colors.onSurfaceVariant
    val corner = 20.dp
    val border = if (glass) Modifier else Modifier.border(
        width = 1.dp,
        color = if (highlighted) colors.outline.copy(alpha = 0.58f) else colors.outlineVariant,
        shape = RoundedCornerShape(corner),
    )
    GlassCard(
        modifier = modifier.then(border).semantics(mergeDescendants = true) {
            status.announced?.let { stateDescription = it }
        },
        cornerOverride = if (glass) null else corner,
        contentPadding = 0.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            val stacked = maxWidth < 236.dp || LocalDensity.current.fontScale >= 1.35f
            val bar = if (highlighted) colors.primary else colors.outlineVariant
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AgendaTime(
                        lesson = lesson,
                        foreground = foreground,
                        secondary = secondary,
                        barColor = bar,
                        inline = true,
                    )
                    AgendaLessonDetails(lesson, status, showGroups, foreground, secondary)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.Top) {
                    AgendaTime(
                        lesson = lesson,
                        foreground = foreground,
                        secondary = secondary,
                        barColor = bar,
                        inline = false,
                    )
                    AgendaLessonDetails(
                        lesson, status, showGroups, foreground, secondary, modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun AgendaTime(
    lesson: Lesson,
    foreground: Color,
    secondary: Color,
    barColor: Color,
    inline: Boolean,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(if (inline) 22.dp else 37.dp).background(barColor, RoundedCornerShape(2.dp)))
        val timeStyle = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")
        if (inline) {
            Text("${lesson.startLabel}–${lesson.endLabel}", style = timeStyle, color = foreground)
        } else {
            Column {
                Text(lesson.startLabel, style = timeStyle, color = foreground)
                Text(
                    lesson.endLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = secondary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgendaLessonDetails(
    lesson: Lesson,
    status: AgendaLessonStatus,
    showGroups: Boolean,
    foreground: Color,
    secondary: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        status.label?.let { label ->
            Text(
                label.uppercase(),
                modifier = Modifier.background(colors.primaryContainer, RoundedCornerShape(7.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.55.sp),
                fontWeight = FontWeight.SemiBold,
                color = colors.onPrimaryContainer,
            )
        }
        Text(lesson.subject, style = MaterialTheme.typography.titleMedium, color = foreground)
        val people = if (showGroups) lesson.groups.joinToString(", ") else lesson.teacher
        if (people.isNotBlank()) {
            Text(people, style = MaterialTheme.typography.bodySmall, color = secondary)
        }
        if (lesson.type.isNotBlank() || lesson.cabinet.isNotBlank()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (lesson.type.isNotBlank()) {
                    Text(
                        lesson.type,
                        modifier = Modifier
                            .background(colors.surfaceContainer, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurface,
                    )
                }
                if (lesson.cabinet.isNotBlank()) {
                    Text(
                        lesson.cabinet,
                        modifier = Modifier.padding(vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = secondary,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AgendaSectionLabel(title: String, modifier: Modifier = Modifier, detail: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (!detail.isNullOrBlank()) {
            Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun AgendaEmptyCard(title: String, description: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    GlassCard(modifier = modifier, contentPadding = 0.dp) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier.size(38.dp).background(colors.surfaceContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(icon = AppIcon.CALENDAR, size = 20.dp, tint = colors.onSurfaceVariant)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
