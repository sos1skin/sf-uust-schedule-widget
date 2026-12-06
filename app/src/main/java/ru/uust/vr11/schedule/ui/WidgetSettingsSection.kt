package ru.uust.vr11.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Блок «Настройки внешнего вида виджета»: живое превью и элементы управления.
 *
 * Никакого отдельного «Применить» нет — каждое изменение сразу уходит
 * в ViewModel, сохраняется в DataStore и обновляет виджет.
 */
@Composable
fun WidgetSettingsSection(
    settings: WidgetSettings,
    onCornerRadius: (Int) -> Unit,
    onOpacity: (Int) -> Unit,
    onTheme: (WidgetTheme) -> Unit,
    onShowTeacher: (Boolean) -> Unit,
    onShowNumbers: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Настройки внешнего вида виджета",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Изменения применяются к виджету сразу",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(12.dp))

        WidgetPreview(settings = settings)

        Spacer(modifier = Modifier.height(16.dp))

        CornerRadiusSetting(settings = settings, onChange = onCornerRadius)

        Spacer(modifier = Modifier.height(12.dp))

        OpacitySetting(settings = settings, onChange = onOpacity)

        Spacer(modifier = Modifier.height(16.dp))

        ThemeSetting(settings = settings, onChange = onTheme)

        Spacer(modifier = Modifier.height(12.dp))

        ToggleSetting(
            title = "Показывать ФИО преподавателя",
            checked = settings.showTeacher,
            onChange = onShowTeacher,
        )

        ToggleSetting(
            title = "Показывать номера пар",
            subtitle = "Например, «2. 10:10–11:40»",
            checked = settings.showLessonNumbers,
            onChange = onShowNumbers,
        )
    }
}

/** Миниатюра виджета: те же цвета, радиусы и правила, что и на рабочем столе. */
@Composable
private fun WidgetPreview(settings: WidgetSettings) {
    // Цвета превью повторяют палитру виджета.
    val previewColors = previewPalette(settings)
    val outerRadius = settings.cornerRadius.dp
    val cardRadius = settings.cardCornerRadius.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            // Имитация обоев, чтобы была видна прозрачность фона.
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(outerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .background(
                    color = previewColors.background.copy(alpha = settings.opacityFactor),
                    shape = RoundedCornerShape(outerRadius),
                )
                .padding(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "VR11",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = previewColors.primary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Пн, 30 ноя",
                    style = MaterialTheme.typography.labelSmall,
                    color = previewColors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text("↻", style = MaterialTheme.typography.labelMedium, color = previewColors.primary)
            }

            Spacer(modifier = Modifier.height(8.dp))

            PreviewCard(
                settings = settings,
                cardRadius = cardRadius,
                highlighted = true,
                lesson = PREVIEW_LESSONS[0],
                palette = previewColors,
            )
            Spacer(modifier = Modifier.height(6.dp))
            PreviewCard(
                settings = settings,
                cardRadius = cardRadius,
                highlighted = false,
                lesson = PREVIEW_LESSONS[1],
                palette = previewColors,
            )
        }
    }
}

@Composable
private fun PreviewCard(
    settings: WidgetSettings,
    cardRadius: androidx.compose.ui.unit.Dp,
    highlighted: Boolean,
    lesson: Lesson,
    palette: PreviewPalette,
) {
    val container = if (highlighted) palette.primaryContainer else palette.surfaceVariant
    val primaryText = if (highlighted) palette.onPrimaryContainer else palette.onSurface
    val secondaryText = if (highlighted) palette.onPrimaryContainer else palette.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(container, RoundedCornerShape(cardRadius))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.width(40.dp)) {
            Text(
                text = lesson.startLabel,
                style = TextStyleSmall,
                fontWeight = FontWeight.Bold,
                color = primaryText,
                maxLines = 1,
            )
            Text(
                text = lesson.endLabel,
                fontSize = 8.sp,
                color = secondaryText,
                maxLines = 1,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            val prefix = if (settings.showLessonNumbers) "${lesson.number}. " else ""
            Text(
                text = prefix + lesson.subject,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (settings.showTeacher && lesson.teacher.isNotBlank()) {
                Text(
                    text = lesson.teacher,
                    fontSize = 8.sp,
                    color = secondaryText,
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Column(horizontalAlignment = Alignment.End) {
            if (lesson.type.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .background(
                            color = if (highlighted) palette.primary else palette.secondaryContainer,
                            shape = RoundedCornerShape(4.dp),
                        )
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = lesson.type,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (highlighted) palette.onPrimary else palette.onSecondaryContainer,
                    )
                }
            }
            if (lesson.cabinet.isNotBlank()) {
                Text(
                    text = lesson.cabinet,
                    fontSize = 8.sp,
                    color = secondaryText,
                    maxLines = 1,
                )
            }
        }
    }
}

private val TextStyleSmall = androidx.compose.ui.text.TextStyle(fontSize = 10.sp)

private val PREVIEW_LESSONS = listOf(
    Lesson(
        number = "2",
        type = "Пр",
        cabinet = "305-ФМИТ",
        time = "10:10 - 11:40",
        subject = "Математика для разработчиков игр",
        teacher = "Иванов И. И.",
        start = LocalTime.of(10, 10),
        end = LocalTime.of(11, 40),
    ),
    Lesson(
        number = "3",
        type = "Лаб",
        cabinet = "412-ФМИТ",
        time = "12:00 - 13:30",
        subject = "Физика",
        teacher = "Петров П. П.",
        start = LocalTime.of(12, 0),
        end = LocalTime.of(13, 30),
    ),
)

/** Цвета превью — зеркало `WidgetPalette` без зависимости от Glance. */
private data class PreviewPalette(
    val background: androidx.compose.ui.graphics.Color,
    val surface: androidx.compose.ui.graphics.Color,
    val onSurface: androidx.compose.ui.graphics.Color,
    val surfaceVariant: androidx.compose.ui.graphics.Color,
    val onSurfaceVariant: androidx.compose.ui.graphics.Color,
    val primary: androidx.compose.ui.graphics.Color,
    val onPrimary: androidx.compose.ui.graphics.Color,
    val primaryContainer: androidx.compose.ui.graphics.Color,
    val onPrimaryContainer: androidx.compose.ui.graphics.Color,
    val secondaryContainer: androidx.compose.ui.graphics.Color,
    val onSecondaryContainer: androidx.compose.ui.graphics.Color,
)

@Composable
private fun previewPalette(settings: WidgetSettings): PreviewPalette =
    when (settings.theme) {
        WidgetTheme.LIGHT -> LightPreview
        WidgetTheme.DARK -> DarkPreview
        WidgetTheme.SYSTEM -> {
            // Системная тема: берём цвета приложения — они уже Material You.
            val scheme = MaterialTheme.colorScheme
            PreviewPalette(
                background = scheme.surface,
                surface = scheme.surface,
                onSurface = scheme.onSurface,
                surfaceVariant = scheme.surfaceVariant,
                onSurfaceVariant = scheme.onSurfaceVariant,
                primary = scheme.primary,
                onPrimary = scheme.onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer,
                secondaryContainer = scheme.secondaryContainer,
                onSecondaryContainer = scheme.onSecondaryContainer,
            )
        }
    }

private val LightPreview = PreviewPalette(
    background = androidx.compose.ui.graphics.Color(0xFFFDFCFF),
    surface = androidx.compose.ui.graphics.Color(0xFFFDFCFF),
    onSurface = androidx.compose.ui.graphics.Color(0xFF1A1C1E),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE7E8EC),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF44474E),
    primary = androidx.compose.ui.graphics.Color(0xFF1F6FEB),
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = androidx.compose.ui.graphics.Color(0xFFD7E4FF),
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF001B3D),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFFDCE3F0),
    onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF1A1C1E),
)

private val DarkPreview = PreviewPalette(
    background = androidx.compose.ui.graphics.Color(0xFF16181C),
    surface = androidx.compose.ui.graphics.Color(0xFF16181C),
    onSurface = androidx.compose.ui.graphics.Color(0xFFE3E2E6),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF2A2D33),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFB6BAC4),
    primary = androidx.compose.ui.graphics.Color(0xFFA9C7FF),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF003063),
    primaryContainer = androidx.compose.ui.graphics.Color(0xFF00468C),
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD7E4FF),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFF3A3F47),
    onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFE3E2E6),
)

@Composable
private fun CornerRadiusSetting(settings: WidgetSettings, onChange: (Int) -> Unit) {
    val values = WidgetSettings.CORNER_VALUES
    val index = values.indexOf(settings.cornerRadius).coerceAtLeast(0)

    SettingHeader(
        title = "Скругление углов",
        value = "${settings.cornerRadius} dp",
    )
    Slider(
        value = index.toFloat(),
        onValueChange = { raw -> onChange(values[raw.roundToInt().coerceIn(values.indices)]) },
        valueRange = 0f..(values.size - 1).toFloat(),
        steps = values.size - 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun OpacitySetting(settings: WidgetSettings, onChange: (Int) -> Unit) {
    val values = WidgetSettings.OPACITY_VALUES
    val index = values.indexOf(settings.backgroundOpacity).coerceAtLeast(0)

    SettingHeader(
        title = "Прозрачность фона",
        value = "${settings.backgroundOpacity}%",
    )
    Slider(
        value = index.toFloat(),
        onValueChange = { raw -> onChange(values[raw.roundToInt().coerceIn(values.indices)]) },
        valueRange = 0f..(values.size - 1).toFloat(),
        steps = values.size - 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSetting(settings: WidgetSettings, onChange: (WidgetTheme) -> Unit) {
    SettingHeader(title = "Цветовая тема виджета", value = null)

    val themes = listOf(
        WidgetTheme.SYSTEM to "Системная",
        WidgetTheme.DARK to "Тёмная",
        WidgetTheme.LIGHT to "Светлая",
    )
    val selectedIndex = themes.indexOfFirst { it.first == settings.theme }.coerceAtLeast(0)

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        themes.forEachIndexed { index, (theme, label) ->
            SegmentedButton(
                selected = index == selectedIndex,
                onClick = { onChange(theme) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = themes.size,
                ),
                icon = {},
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ToggleSetting(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingHeader(title: String, value: String?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
