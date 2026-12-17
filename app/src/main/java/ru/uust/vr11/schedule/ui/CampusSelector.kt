package ru.uust.vr11.schedule.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.ui.theme.AppIcon

/** Источник виден в обоих режимах, а название города остаётся читаемым при крупном шрифте. */
@Composable
internal fun <T> CampusSelector(
    campus: T,
    campuses: List<T>,
    labelFor: (T) -> String,
    isNative: (T) -> Boolean,
    onSelect: (T) -> Unit,
) {
    var expanded by remember(campus) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box {
        TextButton(
            onClick = { expanded = true },
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 6.dp),
            modifier = Modifier.semantics { onClick(label = "Выбрать источник расписания", action = null) },
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    labelFor(campus),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f, fill = false),
                )
                AppIcon(
                    icon = AppIcon.CHEVRON_RIGHT,
                    size = 14.dp,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.rotate(if (expanded) -90f else 90f),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 180.dp, max = 300.dp),
        ) {
            campuses.forEach { option ->
                val active = campus == option
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                labelFor(option),
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            )
                            Text(
                                if (isNative(option)) "В приложении" else "В браузере",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    },
                    modifier = Modifier.semantics { selected = active },
                    onClick = {
                        expanded = false
                        if (!active) onSelect(option)
                    },
                )
            }
        }
    }
}
