package ru.uust.vr11.schedule.ui.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.ui.theme.AppIcon

@Composable
internal fun GroupHomeHero(name: String?, faculty: String?, onChoose: () -> Unit, campusLabel: String? = null) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape).background(colors.primary)
            .clickable(role = Role.Button, onClickLabel = "Выбрать группу", onClick = onChoose)
            .semantics(mergeDescendants = true) {}
            .heightIn(min = 118.dp).padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Учебная группа", color = colors.onPrimary, style = MaterialTheme.typography.labelLarge)
            Text(
                name ?: "Выберите группу",
                color = colors.onPrimary,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                faculty?.takeIf { it.isNotBlank() } ?: campusLabel ?: "Стерлитамакский филиал УУНиТ",
                color = colors.onPrimary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Box(
            modifier = Modifier.size(34.dp)
                .background(colors.onPrimary.copy(alpha = 0.10f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(icon = AppIcon.CHEVRON_RIGHT, size = 19.dp, tint = colors.onPrimary)
        }
    }
}

@Composable
internal fun GroupHomeStats(date: String, dayDetail: String, workload: String, workloadDetail: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 278.dp || LocalDensity.current.fontScale >= 1.40f) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GroupHomeStat("Учебный день", date, dayDetail, Modifier.fillMaxWidth())
                GroupHomeStat("Нагрузка", workload, workloadDetail, Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GroupHomeStat("Учебный день", date, dayDetail, Modifier.weight(1f))
                GroupHomeStat("Нагрузка", workload, workloadDetail, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun GroupHomeStat(label: String, value: String, detail: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.heightIn(min = 103.dp).background(colors.surfaceContainer, RoundedCornerShape(22.dp))
            .semantics(mergeDescendants = true) {}.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = colors.onSurface, style = MaterialTheme.typography.labelLarge)
        Text(value, color = colors.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (detail.isNotBlank()) Text(detail, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

/** Adjacent lazy items join into one surface, with no nested scrolling or eager rendering. */
@Composable
internal fun GroupHomeLessonRow(
    lesson: Lesson,
    status: AgendaLessonStatus,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val top = if (first) 22.dp else 0.dp
    val bottom = if (last) 22.dp else 0.dp
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    Column(
        modifier.fillMaxWidth().background(colors.surfaceContainer, shape).semantics(mergeDescendants = true) {
            status.announced?.let { stateDescription = it }
        }.padding(horizontal = 16.dp),
    ) {
        if (!first) HorizontalDivider(color = colors.outlineVariant)
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val time = "${lesson.startLabel}–${lesson.endLabel}"
            val context = listOfNotNull(
                lesson.number.takeIf { it.isNotBlank() }?.let { "Пара $it" },
                time,
                status.label,
            ).joinToString(" · ")
            Text(
                context,
                style = MaterialTheme.typography.labelLarge,
                color = if (status.label == null) colors.onSurfaceVariant else colors.primary,
            )
            Text(lesson.subject, color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
            val place = listOf(lesson.type, lesson.cabinet).filter { it.isNotBlank() }.joinToString(" · ")
            if (place.isNotBlank()) Text(place, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            if (lesson.teacher.isNotBlank()) {
                Text(lesson.teacher, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
