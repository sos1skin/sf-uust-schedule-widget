package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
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

/** Толщина «стеклянной» обводки вокруг виджета и внутренних карточек. */
private val BORDER_WIDTH = 1.dp

/** Прозрачность обводки: заметна на тёмных обоях, но не спорит с контентом. */
private const val BORDER_ALPHA = 0.25f

/** Всё, что нужно виджету для отрисовки — уже посчитано заранее. */
data class WidgetUiState(
    val groupName: String,
    /** Короткий день недели: "Пн". */
    val shortDayLabel: String,
    /** Полная дата: "Пн, 30 ноя". */
    val dayLabel: String,
    val statusLabel: String,
    val lessons: List<Lesson>,
    val highlightIndex: Int?,
    val pastIndexes: Set<Int>,
    val hasData: Boolean,
    val groupSelected: Boolean = true,
    val settings: WidgetSettings = WidgetSettings(),
    /** Показывается сегодняшний день, а не следующий учебный. */
    val isToday: Boolean = true,
    /** Выделенная пара идёт прямо сейчас, а не просто следующая. */
    val ongoing: Boolean = false,
    /** Подпись дня под временем: «Сегодня», «Завтра», «В понедельник». */
    val relativeDayLabel: String = "",
) {
    /**
     * Индекс главной пары — той, что показывается слева крупным блоком:
     * идущая сейчас, ближайшая следующая или первая в будущем дне.
     * `null` — сегодня пары уже закончились, показывать нечего.
     */
    val focusIndex: Int?
        get() = when {
            highlightIndex != null -> highlightIndex
            // Сегодня и подсветки нет — все пары позади.
            isToday -> null
            // Будущий день: главная пара — первая в списке.
            lessons.isNotEmpty() -> 0
            else -> null
        }

    /** Главная пара, она же «левая колонка» широкого виджета. */
    val focusLesson: Lesson?
        get() = focusIndex?.let { lessons.getOrNull(it) }

    /** Номер главной пары: "2". */
    val focusNumber: String?
        get() = focusLesson?.number?.takeIf { it.isNotBlank() }

    /**
     * Пары, идущие строго ПОСЛЕ главной, — именно они попадают в блок «ДАЛЬШЕ».
     * Отсчёт идёт от [focusIndex], поэтому главная пара там не дублируется.
     */
    val nextLessons: List<Lesson>
        get() {
            val anchor = focusIndex ?: return emptyList()
            return lessons.drop(anchor + 1)
        }

    /** Мелкий заголовок капсом над главной парой. */
    val capsHeader: String
        get() = when {
            // Пара идёт прямо сейчас.
            ongoing -> HEADER_NOW
            // Есть что показать: следующая пара сегодня или первая в будущем дне.
            focusLesson != null -> HEADER_NEXT
            // Сегодня всё закончилось.
            else -> HEADER_DONE
        }

    /** Сколько точек рисовать яркими: прошедшие пары и текущая. */
    val brightDots: Int
        get() = if (!isToday) 0 else pastIndexes.size + if (ongoing) 1 else 0

    companion object {
        const val HEADER_NOW = "СЕЙЧАС ИДЁТ"
        const val HEADER_NEXT = "СЛЕДУЮЩАЯ ПАРА"
        const val HEADER_DONE = "НА СЕГОДНЯ ВСЁ"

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
 * Режим вёрстки по фактическому размеру ячейки.
 *
 * - [Tiny] — меньше 90 dp по любой стороне: только время и предмет.
 * - [Square] — 2×2 и рядом: одна колонка, крупный предмет и время.
 * - [Wide] — от 210 dp по ширине: две колонки с блоком «ДАЛЬШЕ».
 */
private enum class WidgetMode { Tiny, Square, Wide }

private fun modeFor(width: Dp, height: Dp): WidgetMode = when {
    width < 90.dp || height < 90.dp -> WidgetMode.Tiny
    width >= 210.dp -> WidgetMode.Wide
    else -> WidgetMode.Square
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
    val mode = modeFor(size.width, size.height)
    val padding = when (mode) {
        WidgetMode.Tiny -> 6.dp
        WidgetMode.Square -> 10.dp
        WidgetMode.Wide -> 12.dp
    }

    // Обводка «в один пиксель»: внешний слой — цвет контура, внутренний — фон
    // виджета. Такой бутерброд даёт ровную рамку без отдельных drawable и
    // выглядит одинаково на светлых и тёмных обоях.
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(palette.outlineVariant.copy(alpha = BORDER_ALPHA))
            .cornerRadius(outerRadius)
            .padding(BORDER_WIDTH),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(palette.background)
                .cornerRadius((outerRadius - BORDER_WIDTH).coerceAtLeast(0.dp))
                .padding(padding),
        ) {
            WidgetBody(
                state = state,
                refreshAction = refreshAction,
                chooseGroupAction = chooseGroupAction,
                palette = palette,
                mode = mode,
                width = size.width,
                height = size.height,
                padding = padding,
                cardRadius = cardRadius,
            )
        }
    }
}

/** Содержимое виджета без внешней рамки — по режиму вёрстки. */
@Composable
private fun WidgetBody(
    state: WidgetUiState,
    refreshAction: Action,
    chooseGroupAction: Action,
    palette: WidgetPalette,
    mode: WidgetMode,
    width: Dp,
    height: Dp,
    padding: Dp,
    cardRadius: Dp,
) {
    when {
        !state.groupSelected -> ChooseGroupPrompt(action = chooseGroupAction, palette = palette)

        !state.hasData -> CenteredMessage(
            message = "Нет данных. Нажмите ↻",
            fontSize = 12,
            palette = palette,
        )

        mode == WidgetMode.Tiny -> TinyLayout(state = state, palette = palette)

        mode == WidgetMode.Wide -> WideLayout(
            state = state,
            refreshAction = refreshAction,
            width = (width - padding * 2).coerceAtLeast(120.dp),
            height = (height - padding * 2).coerceAtLeast(60.dp),
            radius = cardRadius,
            palette = palette,
        )

        else -> SquareLayout(
            state = state,
            refreshAction = refreshAction,
            radius = cardRadius,
            palette = palette,
            showGroup = width >= 140.dp,
        )
    }
}

/* ------------------------------------------------------------------ */
/* 4×2 и шире: две колонки                                            */
/* ------------------------------------------------------------------ */

@Composable
private fun WideLayout(
    state: WidgetUiState,
    refreshAction: Action,
    width: Dp,
    height: Dp,
    radius: Dp,
    palette: WidgetPalette,
) {
    // Низкая ячейка (4×2 на плотной сетке) — мельче шрифты и короче список справа.
    val dense = height < 140.dp
    val gap = 8.dp
    // Правая колонка ~45 %, левая забирает остаток (~55 %).
    val rightWidth = (width * 0.45f).coerceIn(60.dp, 200.dp)
    val maxNext = if (dense) 2 else 3

    Row(modifier = GlanceModifier.fillMaxSize()) {
        /* ---------- Левая колонка: главная пара ---------- */
        Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
            HeaderRow(
                state = state,
                refreshAction = refreshAction,
                palette = palette,
                capsSize = if (dense) 8 else 9,
                showGroup = true,
            )

            Spacer(modifier = GlanceModifier.height(if (dense) 4.dp else 6.dp))

            val focus = state.focusLesson
            if (focus == null) {
                // Пары на сегодня закончились — заголовок уже говорит «НА СЕГОДНЯ ВСЁ».
                Text(
                    text = "Пар нет",
                    style = TextStyle(
                        ColorProvider(palette.onSurface),
                        fontSize = (if (dense) 13 else 15).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 2,
                )
            } else {
                Text(
                    text = focus.subject,
                    style = TextStyle(
                        ColorProvider(palette.onSurface),
                        fontSize = (if (dense) 13 else 15).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 2,
                )

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Тип занятия и аудитория — на мягкой акцентной подложке.
                LessonBadge(
                    text = badgeText(focus),
                    radius = radius,
                    container = palette.primaryContainer,
                    content = palette.onPrimaryContainer,
                    fontSize = if (dense) 8 else 9,
                )

                if (state.settings.showTeacher && focus.teacher.isNotBlank()) {
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = focus.teacher,
                        style = TextStyle(
                            ColorProvider(palette.onSurfaceVariant),
                            fontSize = 9.sp,
                        ),
                        maxLines = 1,
                    )
                }
            }

            // Время прижимается к низу колонки.
            Spacer(modifier = GlanceModifier.defaultWeight())

            if (focus != null) {
                // Номер пары здесь намеренно не выводится: время должно читаться сразу.
                Text(
                    text = timeRange(focus),
                    style = TextStyle(
                        ColorProvider(palette.onSurface),
                        fontSize = (if (dense) 17 else 20).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
            }

            // Подпись дня и точки прогресса — в самом низу левой колонки.
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.relativeDayLabel.isNotBlank()) {
                    Text(
                        text = state.relativeDayLabel,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(
                            ColorProvider(palette.onSurfaceVariant),
                            fontSize = if (dense) 9.sp else 10.sp,
                        ),
                        maxLines = 1,
                    )
                } else {
                    Spacer(modifier = GlanceModifier.defaultWeight())
                }
                ProgressDots(
                    count = state.lessons.size,
                    bright = state.brightDots,
                    palette = palette,
                )
            }
        }

        Spacer(modifier = GlanceModifier.width(gap))

        /* ---------- Правая колонка: что дальше ---------- */
        BorderedCard(
            modifier = GlanceModifier.width(rightWidth).fillMaxHeight(),
            radius = radius,
            fill = palette.surfaceVariant.copy(alpha = 0.6f),
            border = palette.outlineVariant.copy(alpha = BORDER_ALPHA),
            innerPadding = if (dense) 8.dp else 10.dp,
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Text(
                    text = "ДАЛЬШЕ",
                    style = TextStyle(
                        ColorProvider(palette.onSurfaceVariant),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )

                Spacer(modifier = GlanceModifier.height(if (dense) 4.dp else 6.dp))

                val next = state.nextLessons
                val shown = next.take(maxNext)

                if (shown.isEmpty()) {
                    Text(
                        text = if (state.isToday) {
                            "На сегодня больше пар нет 🎉"
                        } else {
                            "Больше пар нет"
                        },
                        style = TextStyle(
                            ColorProvider(palette.onSurfaceVariant),
                            fontSize = if (dense) 9.sp else 10.sp,
                        ),
                        maxLines = 3,
                    )
                } else {
                    shown.forEachIndexed { index, lesson ->
                        NextLessonItem(
                            lesson = lesson,
                            palette = palette,
                            dense = dense,
                        )
                        if (index != shown.lastIndex) {
                            Spacer(modifier = GlanceModifier.height(if (dense) 4.dp else 5.dp))
                            ThinDivider(color = palette.outlineVariant.copy(alpha = 0.18f))
                            Spacer(modifier = GlanceModifier.height(if (dense) 4.dp else 5.dp))
                        }
                    }

                    val rest = next.size - shown.size
                    if (rest > 0) {
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        Text(
                            text = "+ ещё $rest",
                            style = TextStyle(
                                ColorProvider(palette.onSurfaceVariant),
                                fontSize = 8.sp,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Одна следующая пара в блоке «ДАЛЬШЕ»: время начала акцентом, компактный
 * бейдж кабинета и предмет в две строки — длинные названия не обрезаются.
 */
@Composable
private fun NextLessonItem(lesson: Lesson, palette: WidgetPalette, dense: Boolean) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = lesson.startLabel,
            style = TextStyle(
                ColorProvider(palette.primary),
                fontSize = if (dense) 10.sp else 11.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        if (lesson.cabinet.isNotBlank()) {
            Spacer(modifier = GlanceModifier.width(5.dp))
            CabinetChip(text = lesson.cabinet, palette = palette)
        }
    }

    Spacer(modifier = GlanceModifier.height(2.dp))

    Text(
        text = lesson.subject,
        style = TextStyle(
            ColorProvider(palette.onSurface),
            fontSize = if (dense) 11.sp else 12.sp,
            fontWeight = FontWeight.Medium,
        ),
        maxLines = 2,
    )
}

/* ------------------------------------------------------------------ */
/* 2×2: одна колонка                                                  */
/* ------------------------------------------------------------------ */

@Composable
private fun SquareLayout(
    state: WidgetUiState,
    refreshAction: Action,
    radius: Dp,
    palette: WidgetPalette,
    showGroup: Boolean,
) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        HeaderRow(
            state = state,
            refreshAction = refreshAction,
            palette = palette,
            capsSize = 9,
            showGroup = showGroup,
        )

        // Центр: крупно предмет и время
        Box(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                val lesson = state.focusLesson
                if (lesson == null) {
                    // Пара не выбрана: либо сегодня всё прошло, либо день пустой.
                    Text(
                        text = "Пар нет",
                        style = TextStyle(
                            ColorProvider(palette.onSurface),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 2,
                    )
                } else {
                    Text(
                        text = lesson.subject,
                        style = TextStyle(
                            ColorProvider(palette.onSurface),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 2,
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Text(
                        text = timeRange(lesson, numberOrNull(state)),
                        style = TextStyle(
                            ColorProvider(palette.onSurface),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    if (state.relativeDayLabel.isNotBlank()) {
                        Text(
                            text = state.relativeDayLabel,
                            style = TextStyle(
                                ColorProvider(palette.onSurfaceVariant),
                                fontSize = 9.sp,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Подвал: бейдж аудитории слева, точки прогресса справа
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val lesson = state.focusLesson
            val badge = if (lesson == null) "" else badgeText(lesson)
            if (badge.isNotBlank()) {
                LessonBadge(
                    text = badge,
                    radius = radius,
                    container = palette.primaryContainer,
                    content = palette.onPrimaryContainer,
                    fontSize = 8,
                )
            }
            Spacer(modifier = GlanceModifier.defaultWeight())
            ProgressDots(
                count = state.lessons.size,
                bright = state.brightDots,
                palette = palette,
            )
        }
    }
}

/* ------------------------------------------------------------------ */
/* 56–80 dp: только суть                                              */
/* ------------------------------------------------------------------ */

@Composable
private fun TinyLayout(state: WidgetUiState, palette: WidgetPalette) {
    val lesson = state.focusLesson
    Column(modifier = GlanceModifier.fillMaxSize()) {
        if (lesson == null) {
            Text(
                text = "Пар нет",
                style = TextStyle(ColorProvider(palette.onSurfaceVariant), fontSize = 9.sp),
                maxLines = 2,
            )
            return@Column
        }
        Text(
            text = lesson.startLabel,
            style = TextStyle(
                ColorProvider(palette.primary),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = lesson.subject,
            style = TextStyle(ColorProvider(palette.onSurface), fontSize = 9.sp),
            maxLines = 2,
        )
    }
}

/* ------------------------------------------------------------------ */
/* Общие элементы                                                     */
/* ------------------------------------------------------------------ */

/** Шапка: капс-заголовок, название группы и кнопка обновления. */
@Composable
private fun HeaderRow(
    state: WidgetUiState,
    refreshAction: Action,
    palette: WidgetPalette,
    capsSize: Int,
    showGroup: Boolean,
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = state.capsHeader,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(
                ColorProvider(palette.primary),
                fontSize = capsSize.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        if (showGroup && state.groupName.isNotBlank()) {
            Text(
                text = state.groupName,
                style = TextStyle(
                    ColorProvider(palette.onSurfaceVariant),
                    fontSize = 8.sp,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
        }
        RefreshIcon(action = refreshAction, palette = palette, size = 14.dp)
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
                style = TextStyle(ColorProvider(palette.onSurfaceVariant), fontSize = 10.sp),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(6.dp))
            Box(
                modifier = GlanceModifier
                    .background(palette.primary)
                    .cornerRadius(12.dp)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .clickable(action),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Выбрать группу",
                    style = TextStyle(
                        ColorProvider(palette.onPrimary),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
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

@Composable
private fun RefreshIcon(action: Action, palette: WidgetPalette, size: Dp) {
    Image(
        provider = ImageProvider(R.drawable.ic_refresh),
        contentDescription = "Обновить расписание",
        modifier = GlanceModifier
            .size(size)
            .clickable(action),
        colorFilter = ColorFilter.tint(ColorProvider(palette.primary)),
    )
}

/**
 * Контейнер с тонкой обводкой.
 *
 * Glance не умеет рисовать border напрямую, поэтому рамка — это внешний слой
 * цвета [border] с внутренним слоем цвета [fill]: разница в [BORDER_WIDTH]
 * и даёт контур.
 */
@Composable
private fun BorderedCard(
    modifier: GlanceModifier,
    radius: Dp,
    fill: Color,
    border: Color,
    innerPadding: Dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .background(border)
            .cornerRadius(radius)
            .padding(BORDER_WIDTH),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(fill)
                .cornerRadius((radius - BORDER_WIDTH).coerceAtLeast(0.dp))
                .padding(innerPadding),
        ) {
            content()
        }
    }
}

/** Плашка «Пр • 305-ФМИТ»: тип занятия и аудитория. */
@Composable
private fun LessonBadge(
    text: String,
    radius: Dp,
    container: Color,
    content: Color,
    fontSize: Int,
) {
    if (text.isBlank()) return

    Box(
        modifier = GlanceModifier
            .background(container)
            .cornerRadius(if (radius > 6.dp) 6.dp else radius)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(
                ColorProvider(content),
                fontSize = fontSize.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

/** Компактный бейдж кабинета в «ДАЛЬШЕ» — приглушённый, чтобы не спорить со временем. */
@Composable
private fun CabinetChip(text: String, palette: WidgetPalette) {
    if (text.isBlank()) return

    Box(
        modifier = GlanceModifier
            .background(palette.onSurfaceVariant.copy(alpha = 0.12f))
            .cornerRadius(4.dp)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(
                ColorProvider(palette.onSurfaceVariant),
                fontSize = 8.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

/** Тонкая линия-разделитель между парами в «ДАЛЬШЕ». */
@Composable
private fun ThinDivider(color: Color) {
    Spacer(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color),
    )
}

/** Точки-индикаторы пар: прошедшие и текущая яркие, будущие полупрозрачные. */
@Composable
private fun ProgressDots(count: Int, bright: Int, palette: WidgetPalette) {
    if (count <= 0) return

    val dots = count.coerceAtMost(8)
    val brightCount = bright.coerceIn(0, dots)
    val dotSize = 5.dp

    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(dots) { index ->
            Spacer(
                modifier = GlanceModifier
                    .size(dotSize)
                    .background(
                        if (index < brightCount) {
                            palette.primary
                        } else {
                            palette.onSurfaceVariant.copy(alpha = 0.3f)
                        },
                    )
                    .cornerRadius(dotSize / 2),
            )
            if (index != dots - 1) {
                Spacer(modifier = GlanceModifier.width(3.dp))
            }
        }
    }
}

/** «Пр • 305-ФМИТ»; пустая строка, если тип и аудитория неизвестны. */
private fun badgeText(lesson: Lesson): String =
    listOf(lesson.type, lesson.cabinet)
        .filter { it.isNotBlank() }
        .joinToString(" • ")

/** «10:10 – 11:40» либо «2. 10:10 – 11:40», если передан номер пары. */
private fun timeRange(lesson: Lesson, number: String? = null): String {
    val range = "${lesson.startLabel} – ${lesson.endLabel}"
    return if (number.isNullOrBlank()) range else "$number. $range"
}

/** Номер пары для подписи времени, если он включён в настройках. */
private fun numberOrNull(state: WidgetUiState): String? =
    if (state.settings.showLessonNumbers) state.focusNumber else null
