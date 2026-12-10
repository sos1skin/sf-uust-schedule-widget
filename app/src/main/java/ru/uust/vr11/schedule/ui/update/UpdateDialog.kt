package ru.uust.vr11.schedule.ui.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ru.uust.vr11.schedule.model.DownloadProgress
import ru.uust.vr11.schedule.model.ReleaseInfo
import ru.uust.vr11.schedule.ui.glass.GlassButton
import ru.uust.vr11.schedule.ui.glass.GlassDialog
import ru.uust.vr11.schedule.ui.glass.GlassSubText
import ru.uust.vr11.schedule.ui.glass.GlassText
import ru.uust.vr11.schedule.ui.rememberHaptics
import ru.uust.vr11.schedule.ui.theme.AppIcon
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
 *
 * Оформление общее для двух тем: шапка с квадратным значком, версия отдельной
 * пилюлей и полоса прогресса того же скругления, что и остальные элементы.
 * В Liquid Glass диалог лежит на стекле, в Material 3 — на обычной поверхности
 * `AlertDialog`, но структура одна, поэтому экран не выглядит чужим ни там,
 * ни там.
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

    GlassDialog(
        onDismissRequest = {
            // Обязательное обновление нельзя закрыть тапом мимо окна.
            if (!release.mandatory) onPostpone()
        },
        title = {
            UpdateHeader(
                icon = AppIcon.SPARKLE,
                title = release.title,
                subtitle = buildString {
                    append("Версия ${release.version}")
                    release.publishedAt?.let { published ->
                        val date = published.atZone(ZoneId.systemDefault()).toLocalDate()
                        append(" · ")
                        append(date.format(DATE_FORMAT))
                    }
                },
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        buttons = {
            // «Позже» нет у обязательного обновления — иначе его можно было бы
            // просто отложить и никогда не поставить.
            if (!release.mandatory) {
                GlassButton(
                    onClick = {
                        haptics.click()
                        onPostpone()
                    },
                ) { Text("Позже") }
                Spacer(modifier = Modifier.width(8.dp))
            }
            GlassButton(
                onClick = {
                    haptics.click()
                    onDownload()
                },
                primary = true,
            ) {
                Text(if (release.mandatory) "Обновить" else "Скачать")
            }
        },
    ) {
        if (release.mandatory) {
            // Явное предупреждение: кнопки «Позже» не будет.
            MandatoryNote()
            Spacer(modifier = Modifier.height(12.dp))
        }

        SectionLabel("Что нового")
        Spacer(modifier = Modifier.height(8.dp))
        ReleaseNotes(notes = release.notes)

        if (release.htmlUrl.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            GlassText(
                text = "Подробнее о релизе",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.quietClickable {
                    haptics.click()
                    onOpenReleasePage(release.htmlUrl)
                },
            )
        }
    }
}

/**
 * Шапка окна: квадратный значок, заголовок и подпись в цвет значка.
 *
 * Значок не украшение: он один и тот же у всех этапов обновления, поэтому при
 * переходе от описания к прогрессу окно «узнаётся» с первого взгляда.
 *
 * @param icon значок слева
 * @param title основной заголовок
 * @param subtitle версия и дата
 * @param tint цвет значка и подписи
 */
@Composable
private fun UpdateHeader(
    icon: AppIcon,
    title: String,
    subtitle: String?,
    tint: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(icon = icon, size = 20.dp, tint = tint)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            GlassText(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.Unspecified,
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                GlassText(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = tint,
                )
            }
        }
    }
}

/** Мелкий заголовок раздела внутри окна: «Что нового», «Ход загрузки». */
@Composable
private fun SectionLabel(text: String) {
    GlassSubText(text = text, style = MaterialTheme.typography.labelMedium)
}

/**
 * Плашка «обновление обязательно».
 *
 * Не просто красный текст: полупрозрачная подложка отделяет предупреждение от
 * changelog и не даёт ему потеряться среди пунктов списка.
 */
@Composable
private fun MandatoryNote() {
    val error = MaterialTheme.colorScheme.error
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(error.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        GlassText(
            text = "Это обновление обязательно к установке",
            style = MaterialTheme.typography.labelMedium,
            color = error,
        )
    }
}

/**
 * Список изменений: пункты, при переполнении — прокрутка внутри диалога.
 *
 * Пункты проявляются по очереди. Список читают один раз, и короткая очередь
 * появления помогает глазу не потерять начало, а не задерживает чтение:
 * последний пункт появляется через 0,3 с.
 */
@Composable
private fun ReleaseNotes(notes: List<String>) {
    if (notes.isEmpty()) {
        GlassSubText(
            text = "Список изменений не указан",
            style = MaterialTheme.typography.bodySmall,
        )
        return
    }

    // Ограничение высоты вместо полноэкранного диалога: длинный changelog
    // прокручивается, но окно остаётся компактным.
    LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
        itemsIndexed(notes) { index, note ->
            NoteRow(text = note, index = index)
        }
    }
}

/**
 * Один пункт списка изменений.
 *
 * @param text сам пункт
 * @param index порядковый номер: от него зависит задержка появления
 */
@Composable
private fun NoteRow(text: String, index: Int) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(text) {
        // Задержка растёт с номером, но обрезана: длинный список не должен
        // растягивать появление на секунды.
        delay((index.coerceAtMost(8) * 38).toLong())
        appear.animateTo(1f, animationSpec = tween(durationMillis = 240))
    }

    Row(
        modifier = Modifier
            .padding(bottom = 6.dp)
            .graphicsLayer {
                alpha = appear.value
                // Пункт не «всплывает» издалека: 6 dp хватает, чтобы движение
                // читалось, и мало, чтобы список дёргался.
                translationY = (1f - appear.value) * 6.dp.toPx()
            },
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(modifier = Modifier.width(9.dp))
        GlassText(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Unspecified,
        )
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
    GlassDialog(
        onDismissRequest = { /* закрывается только кнопкой */ },
        title = {
            UpdateHeader(
                icon = AppIcon.REFRESH,
                title = title,
                subtitle = subtitle,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        buttons = {
            if (onCancel != null) {
                GlassButton(onClick = onCancel) { Text("Отмена") }
            }
        },
    ) {
        val percent = progress?.percent
        // Проценты меняются рывками: сеть отдаёт данные пакетами. Плавное
        // движение полосы между пакетами читается лучше, чем дёрганое.
        val animated by animateFloatAsState(
            targetValue = (percent ?: 0) / 100f,
            animationSpec = tween(durationMillis = 320),
            label = "updateProgress",
        )

        Spacer(modifier = Modifier.height(4.dp))
        ProgressMeter(progress = if (percent != null) animated else null)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassText(
                text = if (percent != null) "$percent %" else "Загрузка…",
                style = MaterialTheme.typography.titleMedium,
                color = Color.Unspecified,
            )
            if (progress != null) {
                GlassSubText(
                    text = formatBytes(progress),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

/**
 * Полоса прогресса в стиле приложения.
 *
 * Системный `LinearProgressIndicator` здесь не подходит: у него своя толщина и
 * свои отступы, и в стеклянном окне он читается вставкой из другой программы.
 *
 * @param progress ход 0..1; `null` — размер неизвестен, полоса бежит
 */
@Composable
private fun ProgressMeter(progress: Float?) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(4.dp)

    // Бегущий сегмент: то же движение, что у системного индикатора, но своей
    // формы и своего цвета.
    val transition = rememberInfiniteTransition(label = "updateMeter")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "updateMeterSweep",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(shape)
            .background(track)
            .drawBehind {
                if (progress != null) return@drawBehind
                // Сегмент входит слева и уходит вправо: -0,34 ширины достаточно,
                // чтобы не появлялся рывком на краю.
                val width = size.width * 0.34f
                val x = (size.width + width) * sweep - width
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(x, 0f),
                    size = Size(width, size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                )
            },
    ) {
        if (progress != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(shape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(primary.copy(alpha = 0.72f), primary),
                        ),
                    ),
            )
        }
    }
}

/** Объяснение, зачем нужно разрешение, и переход в настройки. */
@Composable
private fun PermissionDialog(
    onOpenSettings: () -> Unit,
    onPostpone: () -> Unit,
) {
    val haptics = rememberHaptics()

    GlassDialog(
        onDismissRequest = onPostpone,
        title = {
            UpdateHeader(
                icon = AppIcon.SLIDERS,
                title = "Разрешите установку",
                subtitle = "Файл уже скачан",
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        buttons = {
            GlassButton(
                onClick = {
                    haptics.click()
                    onPostpone()
                },
            ) { Text("Позже") }
            Spacer(modifier = Modifier.width(8.dp))
            GlassButton(
                onClick = {
                    haptics.click()
                    onOpenSettings()
                },
                primary = true,
            ) { Text("Настройки") }
        },
    ) {
        GlassText(
            text = "Android требует отдельное разрешение на установку приложений " +
                "из этого источника. После выдачи разрешения установка продолжится " +
                "без повторной загрузки.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.Unspecified,
        )
    }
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

    GlassDialog(
        onDismissRequest = onDismiss,
        title = {
            UpdateHeader(
                icon = AppIcon.CLOSE,
                title = "Не удалось обновить",
                subtitle = if (canRetry) "Можно попробовать ещё раз" else null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        buttons = {
            // «Позже» есть только когда загрузку можно повторить: иначе это
            // второй способ сделать то же самое, что и «Закрыть».
            if (canRetry) {
                GlassButton(
                    onClick = {
                        haptics.click()
                        onDismiss()
                    },
                ) { Text("Позже") }
                Spacer(modifier = Modifier.width(8.dp))
            }
            GlassButton(
                onClick = {
                    haptics.click()
                    if (canRetry) onRetry() else onDismiss()
                },
                primary = true,
            ) { Text(if (canRetry) "Повторить" else "Закрыть") }
        },
    ) {
        GlassText(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Unspecified,
        )
    }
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