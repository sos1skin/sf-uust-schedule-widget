package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ru.uust.vr11.schedule.R
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.WidgetSettings

/** Всё, что нужно виджету для отрисовки — уже посчитано заранее. */
data class WidgetUiState(
    val groupName: String,
    /** Короткий день недели для компактной шапки: "Пн". */
    val shortDayLabel: String,
    /** Полная дата для расширенной шапки: "Пн, 30 ноя". */
    val dayLabel: String,
    val statusLabel: String,
    val lessons: List<Lesson>,
    val highlightIndex: Int?,
    val pastIndexes: Set<Int>,
    val hasData: Boolean,
    val groupSelected: Boolean = true,
    val settings: WidgetSettings = WidgetSettings(),
) {
    /** Пара для компактного режима 2×2: текущая/ближайшая, иначе первая в дне. */
    val compactLesson: Lesson?
        get() = lessons.getOrNull(highlightIndex ?: 0)

    /** Номер пары для компактной карточки: "2". */
    val compactNumber: String?
        get() = lessons.getOrNull(highlightIndex ?: 0)?.number?.takeIf { it.isNotBlank() }

    companion object {
        /** Группа ещё не выбрана — показываем кнопку перехода к выбору. */
        fun noGroup(settings: WidgetSettings = WidgetSettings()): WidgetUiState = WidgetUiState(
            groupName = "СФ УУНиТ",
            shortDayLabel = "",
            dayLabel = "",
            statusLabel = "",
            lessons = emptyList(),
            highlightIndex = null,
            pastIndexes = emptySet(),
            hasData = false,
            groupSelected = false,
            settings = settings,
        )

        fun empty(
            groupName: String,
            settings: WidgetSettings = WidgetSettings(),
        ): WidgetUiState = WidgetUiState(
            groupName = groupName,
            shortDayLabel = "",
            dayLabel = "—",
            statusLabel = "Нет данных",
            lessons = emptyList(),
            highlightIndex = null,
            pastIndexes = emptySet(),
            hasData = false,
            settings = settings,
        )
    }
}

/**
 * Уровни плотности вёрстки.
 *
 * - [Tiny] — ячейка ~56–80 dp (OxygenOS / ColorOS при 2 столбцах):
 *   только время и предмет, без шапки с днём и без бейджа.
 * - [Compact] — обычный 2×2 (~90–190 dp): шапка «VR11 • Пн» и одна пара.
 * - [Wide] — 4×2 и больше: полный список карточек.
 */
private enum class WidgetDensity { Tiny, Compact, Wide }

private fun densityFor(width: Dp, height: Dp): WidgetDensity = when {
    width < 90.dp || height < 90.dp -> WidgetDensity.Tiny
    width < 200.dp || height < 180.dp -> WidgetDensity.Compact
    else -> WidgetDensity.Wide
}

@Composable
fun ScheduleWidgetContent(
    state: WidgetUiState,
    refreshAction: Action,
    chooseGroupAction: Action,
    context: Context,
) {
    val settings = state.settings
    val palette = widgetPalette(settings, context)
    val outerRadius = settings.cornerRadius.dp
    val cardRadius = settings.cardCornerRadius.dp

    val size = LocalSize.current
    val density = densityFor(size.width, size.height)
    val compact = density != WidgetDensity.Wide
    val padding = when (density) {
        WidgetDensity.Tiny -> 6.dp
        WidgetDensity.Compact -> 8.dp
        WidgetDensity.Wide -> 12.dp
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(palette.background)
            .cornerRadius(outerRadius)
            .padding(padding),
    ) {
        if (!state.groupSelected) {
            ChooseGroupPrompt(action = chooseGroupAction, palette = palette)
            return@Box
        }

        Column(modifier = GlanceModifier.fillMaxSize()) {
            if (density == WidgetDensity.Tiny) {
                // Совсем маленькая ячейка: показываем только суть — время и предмет.
                when {
                    !state.hasData -> CenteredMessage("—", fontSize = 10, palette = palette)
                    state.lessons.isEmpty() -> CenteredMessage("Пар нет", fontSize = 10, palette = palette)
                    else -> state.compactLesson?.let { lesson ->
                        TinyLessonCard(
                            lesson = lesson,
                            radius = cardRadius,
                            palette = palette,
                        )
                    }
                }
            } else if (compact) {
                CompactHeader(
                    state = state,
                    refreshAction = refreshAction,
                    palette = palette,
                )
                Spacer(modifier = GlanceModifier.height(6.dp))

                when {
                    !state.hasData -> CenteredMessage("Нет данных", fontSize = 11, palette = palette)
                    state.lessons.isEmpty() -> CenteredMessage("Пар нет", fontSize = 11, palette = palette)
                    else -> state.compactLesson?.let { lesson ->
                        CompactLessonCard(
                            lesson = lesson,
                            radius = cardRadius,
                            number = if (settings.showLessonNumbers) state.compactNumber else null,
                            showTeacher = settings.showTeacher,
                            palette = palette,
                        )
                    }
                }
            } else {
                WidgetHeader(state = state, refreshAction = refreshAction, palette = palette)
                Spacer(modifier = GlanceModifier.height(8.dp))

                when {
                    !state.hasData -> CenteredMessage("Нет данных. Нажмите ↻", fontSize = 13, palette = palette)
                    state.lessons.isEmpty() -> CenteredMessage("Пар нет", fontSize = 13, palette = palette)
                    else -> LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                        itemsIndexed(state.lessons) { index, lesson ->
                            LessonCard(
                                lesson = lesson,
                                highlighted = index == state.highlightIndex,
                                past = index in state.pastIndexes,
                                radius = cardRadius,
                                showTeacher = settings.showTeacher,
                                palette = palette,
                            )
                            // Раздельные карточки: отступ между парами
                            Spacer(modifier = GlanceModifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Заглушка виджета, пока группа не выбрана. */
@Composable
private fun ChooseGroupPrompt(action: Action, palette: WidgetPalette) {
    Box(
        modifier = GlanceModifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Text(
                text = "Группа не выбрана",
                style = TextStyle(ColorProvider(palette.onSurfaceVariant), fontSize = 11.sp),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(8.dp))
            Box(
                modifier = GlanceModifier
                    .background(palette.primary)
                    .cornerRadius(12.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clickable(action),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Выбрать группу",
                    style = TextStyle(
                        ColorProvider(palette.onPrimary),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Компактная шапка 2×2: «VR11 • Пн» и маленькая кнопка обновления. */
@Composable
private fun CompactHeader(
    state: WidgetUiState,
    refreshAction: Action,
    palette: WidgetPalette,
) {
    val title = if (state.shortDayLabel.isBlank()) {
        state.groupName
    } else {
        "${state.groupName} • ${state.shortDayLabel}"
    }

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                ColorProvider(palette.primary),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Image(
            provider = ImageProvider(R.drawable.ic_refresh),
            contentDescription = "Обновить расписание",
            modifier = GlanceModifier
                .size(18.dp)
                .clickable(refreshAction),
            colorFilter = ColorFilter.tint(ColorProvider(palette.primary)),
        )
    }
}

/** Расширенная шапка: группа, статус обновления, дата и кнопка обновления. */
@Composable
private fun WidgetHeader(
    state: WidgetUiState,
    refreshAction: Action,
    palette: WidgetPalette,
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = state.groupName,
                    style = TextStyle(
                        ColorProvider(palette.primary),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = state.statusLabel,
                    style = TextStyle(
                        ColorProvider(palette.onSurfaceVariant),
                        fontSize = 11.sp,
                    ),
                    maxLines = 1,
                )
            }
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = state.dayLabel,
                style = TextStyle(
                    ColorProvider(palette.onSurface),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }

        Image(
            provider = ImageProvider(R.drawable.ic_refresh),
            contentDescription = "Обновить расписание",
            modifier = GlanceModifier
                .size(28.dp)
                .clickable(refreshAction),
            colorFilter = ColorFilter.tint(ColorProvider(palette.primary)),
        )
    }
}

@Composable
private fun CenteredMessage(message: String, fontSize: Int, palette: WidgetPalette) {
    Box(
        modifier = GlanceModifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = TextStyle(ColorProvider(palette.onSurfaceVariant), fontSize = fontSize.sp),
            maxLines = 2,
        )
    }
}

/** Карточка для сверхмалой ячейки 56–80 dp: время и предмет, без декора. */
@Composable
private fun TinyLessonCard(
    lesson: Lesson,
    radius: Dp,
    palette: WidgetPalette,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(palette.primaryContainer)
            .cornerRadius(if (radius > 6.dp) 6.dp else radius)
            .padding(6.dp),
    ) {
        Text(
            text = lesson.startLabel,
            style = TextStyle(
                ColorProvider(palette.onPrimaryContainer),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = lesson.subject,
            style = TextStyle(
                ColorProvider(palette.onPrimaryContainer),
                fontSize = 10.sp,
            ),
            maxLines = 2,
        )
    }
}

/** Компактная карточка: время, бейдж аудитории, предмет и (опционально) преподаватель. */
@Composable
private fun CompactLessonCard(
    lesson: Lesson,
    radius: Dp,
    number: String?,
    showTeacher: Boolean,
    palette: WidgetPalette,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(palette.primaryContainer)
            .cornerRadius(radius)
            .padding(8.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = buildTimeLabel(lesson, number),
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(
                    ColorProvider(palette.onPrimaryContainer),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (lesson.cabinet.isNotBlank()) {
                CabinetBadge(cabinet = lesson.cabinet, radius = radius, palette = palette)
            }
        }

        Spacer(modifier = GlanceModifier.height(4.dp))

        Text(
            text = lesson.subject,
            style = TextStyle(
                ColorProvider(palette.onPrimaryContainer),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 2,
        )

        if (showTeacher && lesson.teacher.isNotBlank()) {
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = lesson.teacher,
                style = TextStyle(
                    ColorProvider(palette.onPrimaryContainer),
                    fontSize = 9.sp,
                ),
                maxLines = 1,
            )
        }
    }
}

/** «2. 10:10–11:40» либо «10:10–11:40», если номера выключены. */
private fun buildTimeLabel(lesson: Lesson, number: String?): String {
    val time = "${lesson.startLabel}–${lesson.endLabel}"
    return if (number.isNullOrBlank()) time else "$number. $time"
}

/** Полная карточка пары для расширенного режима. */
@Composable
private fun LessonCard(
    lesson: Lesson,
    highlighted: Boolean,
    past: Boolean,
    radius: Dp,
    showTeacher: Boolean,
    palette: WidgetPalette,
) {
    val container = if (highlighted) palette.primaryContainer else palette.surfaceVariant
    val primaryText = when {
        highlighted -> palette.onPrimaryContainer
        past -> palette.onSurfaceVariant
        else -> palette.onSurface
    }
    val secondaryText = if (highlighted) palette.onPrimaryContainer else palette.onSurfaceVariant

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(container)
            .cornerRadius(radius)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Слева: время столбиком
        Column(
            modifier = GlanceModifier.width(44.dp),
            horizontalAlignment = Alignment.Horizontal.Start,
        ) {
            Text(
                text = lesson.startLabel,
                style = TextStyle(
                    ColorProvider(primaryText),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = lesson.endLabel,
                style = TextStyle(ColorProvider(secondaryText), fontSize = 10.sp),
                maxLines = 1,
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        // По центру: предмет, преподаватель и номер пары
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = lesson.subject,
                style = TextStyle(
                    ColorProvider(primaryText),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
            )
            if (showTeacher && lesson.teacher.isNotBlank()) {
                Text(
                    text = lesson.teacher,
                    style = TextStyle(ColorProvider(secondaryText), fontSize = 10.sp),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        // Справа: тип занятия и аудитория
        Column(horizontalAlignment = Alignment.Horizontal.End) {
            if (lesson.type.isNotBlank()) {
                TypeBadge(type = lesson.type, highlighted = highlighted, palette = palette)
            }
            if (lesson.cabinet.isNotBlank()) {
                Spacer(modifier = GlanceModifier.height(3.dp))
                Text(
                    text = lesson.cabinet,
                    style = TextStyle(ColorProvider(secondaryText), fontSize = 10.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Бейдж аудитории для компактного режима. */
@Composable
private fun CabinetBadge(cabinet: String, radius: Dp, palette: WidgetPalette) {
    Box(
        modifier = GlanceModifier
            .background(palette.primary)
            .cornerRadius(if (radius > 6.dp) 6.dp else radius)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = cabinet,
            style = TextStyle(
                ColorProvider(palette.onPrimary),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun TypeBadge(type: String, highlighted: Boolean, palette: WidgetPalette) {
    val background = if (highlighted) palette.primary else palette.secondaryContainer
    val foreground = if (highlighted) palette.onPrimary else palette.onSecondaryContainer

    Box(
        modifier = GlanceModifier
            .background(background)
            .cornerRadius(6.dp)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = type,
            style = TextStyle(
                ColorProvider(foreground),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}
