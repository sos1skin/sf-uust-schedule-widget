package ru.uust.vr11.schedule.ui.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.DownloadProgress
import ru.uust.vr11.schedule.model.ReleaseInfo
import ru.uust.vr11.schedule.ui.rememberHaptics
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru"))

/**
 * Диалог обновления во всех состояниях.
 *
 * Один диалог на все этапы, а не несколько окон: так при переходе от описания
 * к прогрессу окно не «прыгает». Высота списка ограничена, поэтому длинный
 * changelog прокручивается внутри, а не растягивает диалог на весь экран.
 */
@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDownload: () -> Unit,
    onPostpone: () -> Unit,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current

    when (state) {
        UpdateUiState.Idle -> Unit

        is UpdateUiState.Prompt -> PromptDialog(
            release = state.release,
            onDownload = onDownload,
            onPostpone = onPostpone,
            onOpenReleasePage = { url -> openReleasePage(context, url) },
        )

        is UpdateUiState.Downloading -> ProgressDialog(
            title = "Скачивание обновления",
            subtitle = "Версия ${state.release.version}",
            progress = state.progress,
            onCancel = onPostpone,
        )

        is UpdateUiState.Verifying -> ProgressDialog(
            title = "Проверка файла",
            subtitle = "Сверяем контрольную сумму…",
            progress = null,
            onCancel = null,
        )

        is UpdateUiState.NeedsPermission -> PermissionDialog(
            onOpenSettings = onOpenSettings,
            onPostpone = onPostpone,
        )

        is UpdateUiState.Error -> ErrorDialog(
            message = state.message,
            canRetry = state.release != null,
            onRetry = onRetry,
            onDismiss = onPostpone,
        )
    }
}

/** Карточка обновления: название, версия, дата, список изменений. */
@Composable
private fun PromptDialog(
    release: ReleaseInfo,
    onDownload: () -> Unit,
    onPostpone: () -> Unit,
    onOpenReleasePage: (String) -> Unit,
) {
    val haptics = rememberHaptics()

    AlertDialog(
        onDismissRequest = {
            // Обязательное обновление нельзя закрыть тапом мимо окна.
            if (!release.mandatory) onPostpone()
        },
        title = {
            Column {
                Text(
                    text = release.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("Версия ${release.version}")
                        release.publishedAt?.let { published ->
                            val date = published.atZone(ZoneId.systemDefault()).toLocalDate()
                            append(" · ")
                            append(date.format(DATE_FORMAT))
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        text = {
            Column {
                if (release.mandatory) {
                    // Явное предупреждение: кнопки «Позже» не будет.
                    Text(
                        text = "Это обновление обязательно к установке",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                ReleaseNotes(notes = release.notes)

                if (release.htmlUrl.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Подробнее о релизе",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.quietClickable {
                            haptics.click()
                            onOpenReleasePage(release.htmlUrl)
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    onDownload()
                },
            ) {
                Text(if (release.mandatory) "Обновить" else "Скачать")
            }
        },
        dismissButton = if (release.mandatory) {
            null
        } else {
            {
                TextButton(
                    onClick = {
                        haptics.click()
                        onPostpone()
                    },
                ) { Text("Позже") }
            }
        },
    )
}

/** Список изменений: пункты, при переполнении — прокрутка внутри диалога. */
@Composable
private fun ReleaseNotes(notes: List<String>) {
    if (notes.isEmpty()) {
        Text(
            text = "Список изменений не указан",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    // Ограничение высоты вместо полноэкранного диалога: длинный changelog
    // прокручивается, но окно остаётся компактным.
    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
        items(notes) { note ->
            Row(modifier = Modifier.padding(bottom = 6.dp)) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = note, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Прогресс загрузки и проверки. */
@Composable
private fun ProgressDialog(
    title: String,
    subtitle: String,
    progress: DownloadProgress?,
    onCancel: (() -> Unit)?,
) {
    AlertDialog(
        onDismissRequest = { /* закрывается только кнопкой */ },
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))

                val percent = progress?.percent
                if (percent != null) {
                    LinearProgressIndicator(
                        progress = { percent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    // Размер неизвестен — показываем бегущую полосу.
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (percent != null) "$percent %" else "Загрузка…",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    if (progress != null) {
                        Text(
                            text = formatBytes(progress),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (onCancel != null) {
                TextButton(onClick = onCancel) { Text("Отмена") }
            }
        },
    )
}

/** Объяснение, зачем нужно разрешение, и переход в настройки. */
@Composable
private fun PermissionDialog(
    onOpenSettings: () -> Unit,
    onPostpone: () -> Unit,
) {
    val haptics = rememberHaptics()

    AlertDialog(
        onDismissRequest = onPostpone,
        title = { Text("Разрешите установку", style = MaterialTheme.typography.titleMedium) },
        text = {
            Text(
                text = "Android требует отдельное разрешение на установку приложений " +
                    "из этого источника. Файл уже скачан и проверен — после выдачи " +
                    "разрешения установка продолжится без повторной загрузки.",
                style = MaterialTheme.typography.bodySmall,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    onOpenSettings()
                },
            ) { Text("Настройки") }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    haptics.click()
                    onPostpone()
                },
            ) { Text("Позже") }
        },
    )
}

/** Ошибка с возможностью повторить загрузку. */
@Composable
private fun ErrorDialog(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Не удалось обновить", style = MaterialTheme.typography.titleMedium) },
        text = { Text(text = message, style = MaterialTheme.typography.bodySmall) },
        confirmButton = {
            if (canRetry) {
                TextButton(
                    onClick = {
                        haptics.click()
                        onRetry()
                    },
                ) { Text("Повторить") }
            } else {
                TextButton(
                    onClick = {
                        haptics.click()
                        onDismiss()
                    },
                ) { Text("Закрыть") }
            }
        },
        dismissButton = if (canRetry) {
            {
                TextButton(
                    onClick = {
                        haptics.click()
                        onDismiss()
                    },
                ) { Text("Позже") }
            }
        } else {
            null
        },
    )
}

/** Открывает страницу релиза в браузере. */
fun openReleasePage(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** «12,4 из 12,5 МБ» — объём уже скачанного. */
private fun formatBytes(progress: DownloadProgress): String {
    val downloaded = megabytes(progress.downloaded)
    val total = progress.total?.let { megabytes(it) }
    return if (total != null) "$downloaded из $total МБ" else "$downloaded МБ"
}

private fun megabytes(bytes: Long): String =
    String.format(Locale("ru"), "%.1f", bytes / (1024.0 * 1024.0))

/** Клик без волны — для текстовой ссылки внутри диалога. */
@Composable
private fun Modifier.quietClickable(onClick: () -> Unit): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
    )
}
