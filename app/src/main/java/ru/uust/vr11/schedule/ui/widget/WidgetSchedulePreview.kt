package ru.uust.vr11.schedule.ui.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.glass.LightDirection
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.CardCorner
import ru.uust.vr11.schedule.widget.CARD_GLASS_FILL
import ru.uust.vr11.schedule.widget.DOT_INACTIVE_ALPHA
import ru.uust.vr11.schedule.widget.DOT_SIZE_DP
import ru.uust.vr11.schedule.widget.WidgetPalette
import ru.uust.vr11.schedule.widget.buildWidgetState
import ru.uust.vr11.schedule.widget.widgetBadgeText
import ru.uust.vr11.schedule.widget.widgetPaletteForPreview
import ru.uust.vr11.schedule.widget.widgetTeacherColor
import ru.uust.vr11.schedule.widget.widgetTimeRange
import java.time.LocalTime

/**
 * Превью виджета расписания — ровно в том виде, в каком он ляжет на рабочий стол.
 *
 * Это не «образец материала» и не нарисованная миниатюра: внутри вызывается
 * [buildWidgetState] и [widgetPaletteForPreview] — те же функции, что строят
 * настоящий виджет на Glance. Поэтому превью не может разойтись с рабочим
 * столом ни по цветам, ни по тому, какая пара считается текущей.
 *
 * Компонент общий для двух экранов: на вкладке «Виджет» он показывает настройки
 * виджета, на вкладке «Оформление» — то же самое, но при выбранном материале и
 * схеме. Раньше на экране оформления стояла плитка из карточек расписания, и
 * человек настраивал стекло, не видя главного результата — виджета.
 *
 * @param settings настройки виджета: тема, прозрачность, скругления
 * @param schedule расписание; `null` — показываются заглушки
 * @param compact уменьшенные отступы: для экрана оформления, где превью не
 *   должно занимать всю высоту
 * @param dark какая схема считается системной. По умолчанию — системная, как у
 *   самого виджета; экран оформления передаёт свой переключатель, потому что
 *   там светлый вариант можно смотреть в тёмной системе.
 */
@Composable
fun WidgetSchedulePreview(
    settings: WidgetSettings,
    schedule: ScheduleData?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    dark: Boolean = isSystemInDarkTheme(),
) {
    val glass = AppGlassTheme.current != null

    // Тёмная ли схема — нужно для подложки-«обоев» под превью: на тёмной это
    // пятно света, на светлой его быть не должно.
    val darkScheme = dark

    // Цвета берутся из той же функции, что и у настоящего виджета: превью не
    // может разойтись с рабочим столом.
    //
    // Схема сюда приходит не из `MaterialTheme`: виджет на обоях живёт по
    // цветам системы (`GlanceTheme` → `system_accent*`/`system_neutral*`), а
    // схема приложения — своя, со своим акцентом. Раньше превью брало вторую,
    // и при теме виджета «как в системе» показывало не то, что окажется на
    // рабочем столе.
    val context = LocalContext.current
    val colors = widgetPaletteForPreview(
        settings = settings,
        context = context,
        dark = dark,
        glass = AppGlassTheme.current?.settings,
    )
    val outerRadius = settings.cornerRadius.dp
    val cardRadius = settings.cardCornerRadius.dp.coerceAtLeast(0.dp)

    // Единая точка правды: то же состояние, что строит сам виджет.
    val state = remember(schedule, settings) {
        schedule?.let { buildWidgetState(groupName = it.groupName, data = it, settings = settings) }
    }
    val focus = state?.focusLesson ?: PREVIEW_LESSONS[0]
    val upcoming = state?.nextLessons?.takeIf { it.isNotEmpty() } ?: PREVIEW_NEXT
    val capsHeader = state?.capsHeader ?: "СЛЕДУЮЩАЯ ПАРА"
    val groupName = state?.groupName?.takeIf { it.isNotBlank() } ?: "VR11"
    val dayLabel = state?.relativeDayLabel?.takeIf { it.isNotBlank() } ?: "Сегодня"
    val dotCount = state?.lessons?.size?.takeIf { it > 0 } ?: 4
    val brightDots = state?.brightDots ?: 2

    val pad = if (compact) 8.dp else 10.dp

    // Параметры света и кромки — из настроек, а не из констант.
    //
    // Раньше рамка превью была зашита тремя белыми ступенями. Из-за этого
    // человек двигал ползунок «Блик» или «Кромка», и на превью не менялось
    // ничего: настройка выглядела сломанной, хотя виджет на рабочем столе уже
    // перерисовался. Теперь здесь те же поля и те же формулы, что читает
    // настоящий виджет в `buildGlassBackground`: блик сверху гаснет к 75 %
    // высоты, кромка светится снизу.
    val light = AppGlassTheme.current?.settings
    val lighting = light?.lightingEnabled ?: false
    val highlightAlpha = if (lighting) (light?.highlight ?: 0) / 100f else 0f
    val rimAlpha = if (lighting) (light?.rimLight ?: 0) / 100f else 0f
    val lightColor = Color(light?.lightColor ?: 0xFFFFFFFF)
    val edgeWidth = if (glass) (light?.borderWidth ?: 1).dp else 1.dp
    val edgeAlpha = if (glass) (light?.borderOpacity ?: 30) / 100f else 1f
    val lightDirection = light?.lightDirection ?: LightDirection.TOP_LEFT
    val sheen = sheenBrush(color = lightColor, alpha = highlightAlpha, direction = lightDirection)
    val rim = rimBrush(color = lightColor, alpha = rimAlpha, direction = lightDirection)

    // Одна фраза вместо восьми: без этого сервис чтения с экрана обходил каждую
    // мелкую подпись виджета по отдельности («СЛЕДУЮЩАЯ ПАРА», «VR11», «↻»,
    // «Математика…», «10:10 – 11:40»…) и человек слышал набор обрывков, из
    // которых нельзя собрать, что за пара и во сколько. Превью — картинка
    // состояния, поэтому оно и читается как одно описание.
    val previewDescription = buildString {
        append("Предпросмотр виджета. ")
        append(capsHeader.lowercase().replaceFirstChar { it.uppercase() })
        append(": ")
        append(focus.subject)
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
                            0.00f to Color(0xFF2E3542).copy(alpha = 0f),
                            0.50f to Color(0xFF2E3542),
                            1.00f to Color(0xFF2E3542).copy(alpha = 0f),
                        )
                    } else {
                        arrayOf(
                            0.00f to Color(0xFFC9D4E4).copy(alpha = 0f),
                            0.50f to Color(0xFFC9D4E4),
                            1.00f to Color(0xFFC9D4E4).copy(alpha = 0f),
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(outerRadius))
                // Порядок слоёв повторяет настоящий виджет: подложка, поверх неё
                // блик и нижняя кромка, и только потом содержимое. Если блик
                // положить сверху текста, он поднимет яркость подложки под
                // буквами и уронит контраст ровно там, где его и так мало.
                .background(colors.background, RoundedCornerShape(outerRadius))
                .drawBehind {
                    if (highlightAlpha > 0.01f) {
                        drawRect(brush = sheen)
                    }
                    if (rimAlpha > 0.01f) {
                        drawRect(brush = rim)
                    }
                }
                // В стекле кромка рисуется последней: она лежит на самом краю и
                // её плотность задаёт ползунок «Кромка». В Material 3 — ровная
                // рамка прежней толщины.
                .then(
                    if (glass && edgeWidth > 0.dp && edgeAlpha > 0.01f) {
                        Modifier.border(
                            width = edgeWidth,
                            brush = edgeBrush(color = lightColor, alpha = edgeAlpha, direction = lightDirection),
                            shape = RoundedCornerShape(outerRadius),
                        )
                    } else if (!glass) {
                        Modifier
                            .background(colors.cardBorder, RoundedCornerShape(outerRadius))
                            .padding(1.dp)
                            .background(colors.background, RoundedCornerShape(outerRadius))
                    } else {
                        Modifier
                    },
                )
                .padding(pad),
        ) {
            // Левая колонка ~46 % — как в виджете 4×2.
            Column(modifier = Modifier.weight(0.46f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = capsHeader,
                        modifier = Modifier.weight(1f),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = groupName,
                        fontSize = 7.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(text = "↻", fontSize = 10.sp, color = colors.primary)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = focus.subject,
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(4.dp))

                PreviewBadge(
                    text = previewBadge(focus),
                    palette = colors,
                    cardRadius = cardRadius,
                )

                if (settings.showTeacher && focus.teacher.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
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

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = previewTime(focus),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = dayLabel,
                        modifier = Modifier.weight(1f),
                        fontSize = 10.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                    PreviewDots(count = dotCount, bright = brightDots, palette = colors)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Правая карточка ~54 % — как в виджете. В стекле у неё нет своей
            // рамки: снаружи уже есть кромка, и вторая линия рядом с ней
            // читалась как ошибка вёрстки. Вместо рамки — лёгкая подложка.
            //
            // Плотность подложки берётся из [CARD_GLASS_FILL] — той же
            // константы, что и в самом виджете: иначе правая колонка на превью
            // и на рабочем столе отличалась бы силой.
            val cardModifier = if (glass) {
                Modifier.background(
                    color = CARD_GLASS_FILL,
                    shape = RoundedCornerShape(cardRadius),
                )
            } else {
                Modifier
                    .background(colors.cardBorder, RoundedCornerShape(cardRadius))
                    .padding(1.dp)
                    .background(
                        colors.cardFill,
                        RoundedCornerShape((cardRadius - 1.dp).coerceAtLeast(0.dp)),
                    )
            }

            Column(
                modifier = Modifier
                    .weight(0.54f)
                    .then(cardModifier)
                    .padding(7.dp),
            ) {
                upcoming.forEach { lesson ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 4.dp, end = 6.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = lesson.startLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = lesson.cabinet,
                                fontSize = 10.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = lesson.subject,
                            modifier = Modifier.fillMaxWidth(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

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
        Text(
            text = text,
            fontSize = 8.sp,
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
 * Блик по стеклу — сверху вниз, как в настоящем виджете.
 *
 * Направление берётся из [LightDirection]: при свете снизу блик приходит с
 * нижней грани. Ступени повторяют `buildGlassBackground`, поэтому превью и
 * рабочий стол показывают одну и ту же силу света.
 */
private fun sheenBrush(color: Color, alpha: Float, direction: LightDirection): Brush {
    val a = alpha.coerceIn(0f, 1f)
    val stops = arrayOf(
        0.00f to color.copy(alpha = a * 0.30f),
        0.35f to color.copy(alpha = a * 0.08f),
        1.00f to color.copy(alpha = 0f),
    )
    val fromTop = direction.y <= 0f
    return Brush.verticalGradient(
        colorStops = if (fromTop) stops else stops.reversedArray(),
    )
}

/**
 * Нижняя кромка: слабый отражённый свет, он «отрывает» стекло от обоев.
 *
 * Плотность — из ползунка «Кромка», поэтому её видно на превью сразу.
 */
private fun rimBrush(color: Color, alpha: Float, direction: LightDirection): Brush {
    val a = alpha.coerceIn(0f, 1f)
    val stops = arrayOf(
        0.00f to color.copy(alpha = a * 0.10f),
        1.00f to color.copy(alpha = 0f),
    )
    // Свет снизу — значит и отражение у нижней грани сильнее.
    val fromBottom = direction.y > 0f
    return Brush.verticalGradient(
        colorStops = if (fromBottom) stops else stops.reversedArray(),
    )
}

/**
 * Кромка по периметру: ярче со стороны источника света.
 *
 * Не путать с [rimBrush]: там отражённый свет на подложке, здесь — сама
 * граница стекла, и её толщину задаёт `borderWidth`.
 */
private fun edgeBrush(color: Color, alpha: Float, direction: LightDirection): Brush {
    val a = alpha.coerceIn(0f, 1f)
    val colors = listOf(
        color.copy(alpha = a),
        color.copy(alpha = a * 0.45f),
        color.copy(alpha = a * 0.12f),
    )
    val fromTopLeft = direction.x <= 0f && direction.y <= 0f
    return Brush.linearGradient(
        colors = if (fromTopLeft) colors else colors.reversed(),
        start = Offset.Zero,
        end = Offset.Infinite,
    )
}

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
