package ru.uust.vr11.schedule.ui.widget

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.R
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.ui.theme.CardCorner
import ru.uust.vr11.schedule.widget.DOT_INACTIVE_ALPHA
import ru.uust.vr11.schedule.widget.DOT_SIZE_DP
import ru.uust.vr11.schedule.widget.WIDE_GAP_DP
import ru.uust.vr11.schedule.widget.WIDE_REFRESH_ICON_DP
import ru.uust.vr11.schedule.widget.WIDGET_CELL_HEIGHT_DP
import ru.uust.vr11.schedule.widget.WIDGET_CELL_WIDTH_DP
import ru.uust.vr11.schedule.widget.WIDGET_LAYOUT_HEIGHT_DP
import ru.uust.vr11.schedule.widget.WIDGET_LAYOUT_WIDTH_DP
import ru.uust.vr11.schedule.widget.WideType
import ru.uust.vr11.schedule.widget.WidgetPalette
import ru.uust.vr11.schedule.widget.WidgetSkin
import ru.uust.vr11.schedule.widget.buildWidgetState
import ru.uust.vr11.schedule.widget.isDenseHeight
import ru.uust.vr11.schedule.widget.rememberWidgetFrame
import ru.uust.vr11.schedule.widget.teacher.buildTeacherWidgetState
import ru.uust.vr11.schedule.widget.teacher.teacherWidgetDetails
import ru.uust.vr11.schedule.widget.teacher.teacherWidgetEmptyLabel
import ru.uust.vr11.schedule.widget.teacher.teacherWidgetGroups
import ru.uust.vr11.schedule.widget.teacher.teacherWidgetNoLessonsLabel
import ru.uust.vr11.schedule.widget.teacher.teacherWidgetTime
import ru.uust.vr11.schedule.widget.teacher.teacherWidgetTitle
import ru.uust.vr11.schedule.widget.wideLayoutHeight
import ru.uust.vr11.schedule.widget.wideLayoutWidth
import ru.uust.vr11.schedule.widget.wideLeftWidth
import ru.uust.vr11.schedule.widget.widgetBadgeText
import ru.uust.vr11.schedule.widget.widgetFrameFallback
import ru.uust.vr11.schedule.widget.widgetSmokeLayout
import ru.uust.vr11.schedule.widget.widgetPaletteForPreview
import ru.uust.vr11.schedule.widget.widgetTeacherColor
import ru.uust.vr11.schedule.widget.widgetTimeRange
import java.time.LocalTime

/**
 * Предпросмотр виджета с общей для Glance палитрой, рамкой и состоянием.
 * Подложка здесь условная: фактический цвет прозрачных пикселей зависит от
 * обоев, а размер плитки на рабочем столе выбирает лаунчер.
 *
 * [dark] задаёт системную схему для превью; экран оформления может выбрать
 * другую для просмотра, не меняя установленную плитку.
 */
@Composable
fun WidgetSchedulePreview(
    settings: WidgetSettings,
    schedule: ScheduleData?,
    glassSettings: GlassSettings?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    dark: Boolean = isSystemInDarkTheme(),
) {
    val darkScheme = dark
    val context = LocalContext.current
    val colors = widgetPaletteForPreview(settings, context, dark, glassSettings)
    val skin = WidgetSkin.of(settings, colors)
    val outerRadius = skin.outerRadius
    val cardRadius = skin.cardRadius

    // Единая точка правды: то же состояние, что строит сам виджет.
    val teacherSnapshot = rememberTeacherWidgetPreview()
    val state = remember(schedule, settings, teacherSnapshot) {
        if (teacherSnapshot != null) buildTeacherWidgetState(teacherSnapshot, settings)
        else schedule?.let { buildWidgetState(groupName = it.groupName, data = it, settings = settings) }
    }
    val teacherState = state?.takeIf { it.teacherMode }
    val hasFocus = teacherState == null || teacherState.focusLesson != null
    val focus = state?.focusLesson ?: PREVIEW_LESSONS[0]
    val focusSubject = if (teacherState != null && !hasFocus) teacherWidgetNoLessonsLabel(teacherState) else focus.subject
    val upcoming = state?.nextLessons ?: PREVIEW_NEXT
    val capsHeader = state?.capsHeader ?: "СЛЕДУЮЩАЯ ПАРА"
    val groupName = state?.groupName?.takeIf { it.isNotBlank() } ?: "VR11"
    val dayLabel = state?.relativeDayLabel?.takeIf { it.isNotBlank() } ?: "Сегодня"
    val dotCount = state?.lessons?.size?.takeIf { it > 0 } ?: 4
    val brightDots = state?.brightDots ?: 2

    // Одна фраза вместо восьми: без этого сервис чтения с экрана обходил каждую
    // мелкую подпись виджета по отдельности («СЛЕДУЮЩАЯ ПАРА», «VR11», «↻»,
    // «Математика…», «10:10 – 11:40»…) и человек слышал набор обрывков, из
    // которых нельзя собрать, что за пара и во сколько. Превью — картинка
    // состояния, поэтому оно и читается как одно описание.
    val previewDescription = buildString {
        append("Предпросмотр виджета. ")
        if (teacherState != null && !teacherState.hasData) {
            append(teacherWidgetEmptyLabel(teacherState))
            return@buildString
        }
        if (teacherState != null) {
            append(teacherWidgetTitle(teacherState))
            append(". ")
        }
        append(capsHeader.lowercase().replaceFirstChar { it.uppercase() })
        append(": ")
        append(focusSubject)
        if (!hasFocus) return@buildString
        if (teacherState != null && focus.groups.isNotEmpty()) {
            append(", ")
            append(teacherWidgetGroups(focus))
        }
        if (focus.type.isNotBlank() || focus.cabinet.isNotBlank()) {
            append(", ")
            append(listOf(focus.type, focus.cabinet).filter { it.isNotBlank() }.joinToString(", "))
        }
        append(", ")
        append(previewTime(focus))
        append(". ")
        append(dayLabel)
        if (upcoming.isNotEmpty()) {
            append(". Далее: ")
            append(upcoming.joinToString("; ") { "${it.startLabel} ${it.subject}" })
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            // Подложка — мягкая полоса, без видимого края. Ровная заливка давала
            // вокруг виджета вторую рамку, и превью читалось как коробка в
            // коробке. На чёрном фоне полоса всё равно нужна: без неё не видно,
            // что именно виджет затемняет.
            //
            // Градиент вертикальный, а не радиальный. Радиальный здесь не
            // гаснет по короткой оси: его радиус считается до самого дальнего
            // угла, а по высоте превью низкое — к верхней и нижней грани
            // доходило всего 0,56 пути, и вместо мягкого пятна получался
            // прямоугольник с резкими краями (особенно заметно в тёмной схеме).
            // Вертикальный градиент гасит полосу на обеих границах по построению,
            // а по ширине он однороден, поэтому боковых швов тоже нет.
            //
            // Цвет полосы не берётся из палитры виджета: это «обои», то есть
            // чужая картинка, на которой виджет лежит. Раньше здесь стоял
            // `colors.background`, и после перевода палитры на системные цвета
            // полоса совпала с заливкой самого виджета — в светлой схеме превью
            // превращалось в белый лист без границ.
            .background(
                brush = Brush.verticalGradient(
                    colorStops = if (darkScheme) {
                        arrayOf(
                            0.00f to Color(0xFF393630).copy(alpha = 0f),
                            0.50f to Color(0xFF393630),
                            1.00f to Color(0xFF393630).copy(alpha = 0f),
                        )
                    } else {
                        arrayOf(
                            0.00f to Color(0xFFD7CFC0).copy(alpha = 0f),
                            0.50f to Color(0xFFD7CFC0),
                            1.00f to Color(0xFFD7CFC0).copy(alpha = 0f),
                        )
                    },
                ),
                shape = RoundedCornerShape(CardCorner),
            )
            // Семантика — на всю плитку целиком: внутри ни одного интерактивного
            // элемента нет, и обходить подписи по одной незачем.
            .semantics(mergeDescendants = true) {
                contentDescription = previewDescription
            }
            .padding(if (compact) 8.dp else 12.dp),
    ) {
        BoxWithConstraints {
            // Плитка рисуется в тех же dp, что и виджет на рабочем столе, а потом
            // масштабируется под ширину экрана. Это единственный способ получить
            // настоящее «1 в 1»: если подгонять отдельные размеры под экран,
            // любая строка может не влезть в колонку, и правки придётся подбирать
            // на глаз.
            //
            // Масштаб идёт через LocalDensity, а не через graphicsLayer.scale:
            // при масштабировании слоя текст сначала растеризуется в исходном
            // размере и потом растягивается — на превью это заметное мыло.
            //
            // 4×2 на этом устройстве — 309×146 dp. Раньше превью было 320×248 dp
            // (1,29:1 вместо 2,12:1): вдвое выше настоящего, колонки уже, и время
            // «13:50 – 15:20» обрезалось до «13:50 –», хотя на рабочем столе
            // печаталось целиком.
            val density = LocalDensity.current
            val scale = if (maxWidth > 0.dp) maxWidth / WIDGET_4X2_WIDTH else 1f

            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = density.density * scale,
                    // fontScale намеренно системный: размер шрифта в виджете тоже
                    // следует за настройкой доступности, и превью обязано это
                    // повторять, иначе при крупном шрифте картинки разойдутся.
                    fontScale = density.fontScale,
                ),
            ) {
                val smokeLayout = if (colors.smoke == null) null else widgetSmokeLayout(
                    WIDGET_LAYOUT_WIDTH, skin, wide = true,
                    hasData = teacherState?.hasData != false,
                    nextLessons = upcoming.size, teacherMode = teacherState != null,
                )
                val bitmap = rememberWidgetFrame(
                    DpSize(WIDGET_4X2_WIDTH, WIDGET_4X2_HEIGHT),
                    LocalDensity.current.density,
                    colors,
                    skin,
                    smokeLayout,
                )
                val frame = if (bitmap != null) {
                    val painter = remember(bitmap) { BitmapPainter(bitmap.asImageBitmap()) }
                    Modifier.paint(painter, sizeToIntrinsics = false, contentScale = ContentScale.FillBounds)
                } else {
                    val shape = RoundedCornerShape(outerRadius)
                    Modifier.background(widgetFrameFallback(colors), shape)
                        .border(skin.borderWidth, skin.borderColor, shape)
                }
                Row(
                    modifier = Modifier.size(WIDGET_4X2_WIDTH, WIDGET_4X2_HEIGHT)
                        .clip(RoundedCornerShape(outerRadius))
                        .then(frame)
                        .padding(skin.borderWidth + 12.dp),
                ) {
                    if (teacherState != null && !teacherState.hasData) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            WidgetText(
                                text = teacherWidgetEmptyLabel(teacherState),
                                fontSize = 11.sp,
                                color = colors.onSurface,
                                maxLines = 2,
                            )
                        }
                        return@Row
                    }
                    /* ---------- Левая колонка: главная пара ---------- */
                    // Ширина считается от `LocalSize`, а не от размера ячейки:
                    // ровно так же поступает `WideLayout` в самом виджете.
                    Column(
                        modifier = Modifier
                            .width(wideLeftWidth(WIDGET_WIDE_WIDTH))
                            .fillMaxHeight(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WidgetText(
                                text = teacherState?.let(::teacherWidgetTitle) ?: capsHeader,
                                modifier = Modifier.weight(1f),
                                fontSize = WideType.caps(WIDGET_DENSE).sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (teacherState == null) {
                                WidgetText(
                                    text = groupName,
                                    fontSize = 8.sp,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            // Та же векторная иконка и того же размера, что в
                            // виджете. Раньше здесь стоял текстовый «↻» в 10 sp:
                            // символ другого рисунка и другого кегля, из-за чего
                            // шапка превью не совпадала с рабочим столом.
                            Image(
                                painter = painterResource(R.drawable.ic_refresh),
                                contentDescription = null,
                                modifier = Modifier.size(WIDE_REFRESH_ICON_DP.dp),
                                colorFilter = ColorFilter.tint(colors.primary),
                            )
                        }

                        Spacer(modifier = Modifier.height(if (WIDGET_DENSE) 4.dp else 6.dp))

                        WidgetText(
                            text = focusSubject,
                            fontSize = WideType.subject(WIDGET_DENSE).sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (hasFocus) {
                            Spacer(modifier = Modifier.height(4.dp))
                            PreviewBadge(
                                text = previewBadge(focus),
                                palette = colors,
                                cardRadius = cardRadius,
                            )
                        }

                        if (teacherState != null && hasFocus && focus.groups.isNotEmpty()) {
                            WidgetText(
                                text = teacherWidgetGroups(focus),
                                fontSize = 9.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else if (teacherState == null && settings.showTeacher && focus.teacher.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            WidgetText(
                                text = focus.teacher,
                                fontSize = 9.sp,
                                // Тот же цвет, что на рабочем столе: функция общая с
                                // виджетом. Раньше здесь стоял `onSurfaceVariant`, а
                                // виджет рисовал ФИО белым — и на светлом стекле оно
                                // было не читаемо именно на обоях, хотя в превью
                                // выглядело нормально.
                                color = widgetTeacherColor(colors),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Время прижимается к низу колонки — как в виджете.
                        Spacer(modifier = Modifier.weight(1f))

                        if (hasFocus) {
                            WidgetText(
                                text = previewTime(focus),
                                fontSize = WideType.time(WIDGET_DENSE).sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WidgetText(
                                text = dayLabel,
                                modifier = Modifier.weight(1f),
                                fontSize = WideType.day(WIDGET_DENSE).sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                            PreviewDots(count = teacherState?.lessons?.size ?: dotCount, bright = brightDots, palette = colors)
                        }
                    }

                    Spacer(modifier = Modifier.width(WIDE_GAP_DP.dp))

                    // Правая карточка забирает всё оставшееся место — как
                    // `defaultWeight()` в Glance, поэтому доходит до правого края и
                    // до низа плитки. В стекле у неё нет своей рамки: снаружи уже есть
                    // кромка, и вторая линия рядом с ней читалась как ошибка вёрстки.
                    // Вместо рамки — лёгкая подложка из общей с виджетом константы.
                    val cardModifier = if (colors.smoke != null) {
                        Modifier
                    } else if (skin.cardBorderWidth == 0.dp) {
                        Modifier.background(skin.cardFill, RoundedCornerShape(cardRadius))
                    } else {
                        Modifier
                            .background(skin.cardBorderColor, RoundedCornerShape(cardRadius))
                            .padding(skin.cardBorderWidth)
                            .background(
                                skin.cardFill,
                                RoundedCornerShape((cardRadius - skin.cardBorderWidth).coerceAtLeast(0.dp)),
                            )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(cardModifier)
                            .padding(8.dp),
                    ) {
                        if (upcoming.isEmpty()) {
                            // Ровно тот же текст, что рисует настоящий виджет при
                            // пустом списке. Раньше здесь оставались демонстрационные
                            // заглушки, и превью показывало «Физику» с «Алгоритмами»,
                            // которых в этот день нет, — а на рабочем столе в тот же
                            // момент стояло «На сегодня больше пар нет».
                            WidgetText(
                                text = if (state?.isToday != false) {
                                    "На сегодня больше пар нет 🎉"
                                } else {
                                    "Больше пар нет"
                                },
                                fontSize = WideType.empty(WIDGET_DENSE).sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 3,
                            )
                        }
                        upcoming.forEach { lesson ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, bottom = 4.dp, end = 6.dp),
                            ) {
                                if (teacherState != null) {
                                    WidgetText(
                                        text = teacherWidgetTime(lesson),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.primary,
                                        maxLines = 1,
                                    )
                                } else {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        WidgetText(
                                            text = lesson.startLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.primary,
                                            maxLines = 1,
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        WidgetText(
                                            text = lesson.cabinet,
                                            fontSize = 10.sp,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                }
                                WidgetText(
                                    text = lesson.subject,
                                    modifier = Modifier.fillMaxWidth(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (teacherState != null && teacherWidgetDetails(lesson).isNotBlank()) {
                                    WidgetText(
                                        text = teacherWidgetDetails(lesson),
                                        fontSize = 9.sp,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Текст с метриками как у Glance.
 *
 * `Text` из Material 3 подмешивает в каждый вызов `lineHeight = 24.sp` и
 * `letterSpacing = 0.5.sp` из `bodyLarge` — даже когда задан свой `fontSize`.
 * Glance ничего подобного не делает: он считает строку по метрикам шрифта.
 * Из-за этой разницы каждая строка превью была выше, чем на рабочем столе:
 * подпись дня в 10 sp занимала 24 sp, суммарно набегало лишних 30 dp, и низ
 * левой колонки обрезался — «Завтра» уезжало за край плитки, хотя на обоях
 * печаталось целиком.
 *
 * Поэтому высота строки и трекинг задаются здесь явно, теми же числами, что
 * использует TextView в виджете: межстрочный множитель 1,2 и нулевой трекинг.
 */
@Composable
private fun WidgetText(
    text: String,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        style = TextStyle(
            fontSize = fontSize,
            lineHeight = fontSize * GLANCE_LINE_HEIGHT,
            fontWeight = fontWeight,
            letterSpacing = 0.sp,
        ),
    )
}

/**
 * Межстрочный множитель TextView по умолчанию — то, что видит Glance.
 *
 * Значение из метрик Roboto: ascent 0,927 + descent 0,244 ≈ 1,17. Именно на
 * столько строки в виджете выше кегля, и превью обязано совпадать.
 */
private const val GLANCE_LINE_HEIGHT = 1.17f

/** «Пр • 305-ФМИТ» — та же плашка, что и в виджете. */
@Composable
private fun PreviewBadge(
    text: String,
    palette: WidgetPalette,
    cardRadius: Dp,
) {
    if (text.isBlank()) return

    Box(
        modifier = Modifier
            .background(
                color = palette.primaryContainer,
                shape = RoundedCornerShape(
                    if (cardRadius > 6.dp) 6.dp else cardRadius.coerceAtLeast(0.dp),
                ),
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        WidgetText(
            text = text,
            fontSize = WideType.badge(WIDGET_DENSE).sp,
            fontWeight = FontWeight.Bold,
            color = palette.onPrimaryContainer,
            maxLines = 1,
        )
    }
}

/** Точки-индикаторы пар — как в виджете. */
@Composable
private fun PreviewDots(count: Int, bright: Int, palette: WidgetPalette) {
    if (count <= 0) return

    val dots = count.coerceAtMost(8)
    val brightCount = bright.coerceIn(0, dots)

    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(dots) { index ->
            Box(
                modifier = Modifier
                    .size(DOT_SIZE_DP.dp)
                    .background(
                        // Прозрачность — из общей константы: превью не должно
                        // показывать точки плотнее или бледнее, чем на обоях.
                        color = if (index < brightCount) {
                            palette.primary
                        } else {
                            palette.onSurfaceVariant.copy(alpha = DOT_INACTIVE_ALPHA)
                        },
                        shape = RoundedCornerShape(50),
                    ),
            )
            if (index != dots - 1) {
                Spacer(modifier = Modifier.width(3.dp))
            }
        }
    }
}

/** Время пары — тем же форматом, что и на рабочем столе. */
private fun previewTime(lesson: Lesson): String = widgetTimeRange(lesson)

/** «Пр • 305-ФМИТ» — как badgeText в виджете. */
private fun previewBadge(lesson: Lesson): String = widgetBadgeText(lesson)

/**
 * Размер плитки 4×2 и размер её раскладки — из общих с виджетом констант.
 *
 * Различать их обязательно. Плитка на обоях занимает [WIDGET_CELL_WIDTH_DP]×
 * [WIDGET_CELL_HEIGHT_DP] (309×146 dp — измерено по снимку экрана при плотности
 * 480), но Glance сообщает виджету `LocalSize` меньше ячейки:
 * [WIDGET_LAYOUT_WIDTH_DP]×[WIDGET_LAYOUT_HEIGHT_DP] (276×116 dp). Виджет
 * считает колонки и кегли от `LocalSize`, а место занимает по ячейке.
 *
 * Превью обязано повторять оба числа. Раньше оно строило себя от 300×140 dp и,
 * главное, печатало кегли литералами (9/15/20 sp), не спрашивая режим. Поэтому
 * на обоях текст был мельче, чем в приложении: время выходило 137 dp вместо
 * 117 dp, предмет — 34 dp вместо 28 dp, а левая колонка — 127 dp вместо 116 dp.
 */
private val WIDGET_4X2_WIDTH = WIDGET_CELL_WIDTH_DP.dp
private val WIDGET_4X2_HEIGHT = WIDGET_CELL_HEIGHT_DP.dp

/** `LocalSize`, по которому виджет раскладывает содержимое. */
private val WIDGET_LAYOUT_WIDTH = WIDGET_LAYOUT_WIDTH_DP.dp
private val WIDGET_LAYOUT_HEIGHT = WIDGET_LAYOUT_HEIGHT_DP.dp

/** Отступ широкой раскладки — тот же, что в самом виджете. */
private val WIDGET_WIDE_PADDING = 12.dp

/**
 * Ширина и высота, от которых `WideLayout` реально считает колонки и кегли.
 *
 * Виджет передаёт в раскладку `LocalSize` минус отступы с обеих сторон, поэтому
 * левая колонка считается от 252 dp, а не от 276 dp. Превью обязано повторять
 * эту арифметику — иначе оно делает колонку на 11 dp шире и сдвигает правую
 * карточку вправо относительно обоев.
 */
private val WIDGET_WIDE_WIDTH = wideLayoutWidth(WIDGET_LAYOUT_WIDTH, WIDGET_WIDE_PADDING)
private val WIDGET_WIDE_HEIGHT = wideLayoutHeight(WIDGET_LAYOUT_HEIGHT, WIDGET_WIDE_PADDING)

/**
 * Плотный режим — тот же предикат, что и в самом виджете.
 *
 * Режим плотный и от ячейки, и от `LocalSize`, поэтому одной этой проверки мало:
 * превью расходилось с обоями потому, что вообще не спрашивало режим и печатало
 * кегли литералами. Теперь кегли приходят из [WideType] по этому флагу.
 */
private val WIDGET_DENSE = isDenseHeight(WIDGET_WIDE_HEIGHT)

/**
 * Заглушки, пока расписание не загружено.
 *
 * Наполнение нарочно «обычное»: две пары, знакомая аудитории аудитория и
 * предмет. Пустое превью не показало бы ни строку с преподавателем, ни плашку
 * типа пары — то есть именно те настройки, которые на этом экране и меняют.
 */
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

/** Пары для правой колонки превью, когда расписание ещё не загружено. */
private val PREVIEW_NEXT = listOf(
    PREVIEW_LESSONS[1],
    Lesson(
        number = "4",
        type = "Лек",
        cabinet = "201-ФМИТ",
        time = "14:10 - 15:40",
        subject = "Алгоритмы и структуры данных",
        teacher = "Сидоров С. С.",
        start = LocalTime.of(14, 10),
        end = LocalTime.of(15, 40),
    ),
)
