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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.R
import ru.uust.vr11.schedule.model.glass.LightDirection
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.CardCorner
import ru.uust.vr11.schedule.widget.CARD_GLASS_FILL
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
import ru.uust.vr11.schedule.widget.buildWidgetState
import ru.uust.vr11.schedule.widget.isDenseHeight
import ru.uust.vr11.schedule.widget.wideLayoutHeight
import ru.uust.vr11.schedule.widget.wideLayoutWidth
import ru.uust.vr11.schedule.widget.wideLeftWidth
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
    val upcoming = state?.nextLessons ?: PREVIEW_NEXT
    val capsHeader = state?.capsHeader ?: "СЛЕДУЮЩАЯ ПАРА"
    val groupName = state?.groupName?.takeIf { it.isNotBlank() } ?: "VR11"
    val dayLabel = state?.relativeDayLabel?.takeIf { it.isNotBlank() } ?: "Сегодня"
    val dotCount = state?.lessons?.size?.takeIf { it > 0 } ?: 4
    val brightDots = state?.brightDots ?: 2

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
                Row(
                    modifier = Modifier
                        .size(
                            width = WIDGET_4X2_WIDTH,
                            height = WIDGET_4X2_HEIGHT,
                        )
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
                        // Отступ ровно как у виджета в широком режиме: 12 dp плюс
                        // толщина кромки. Раньше здесь стояли 8/10 dp — ещё одно
                        // расхождение с рабочим столом.
                        .padding(edgeWidth + 12.dp),
                ) {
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
                                text = capsHeader,
                                modifier = Modifier.weight(1f),
                                fontSize = WideType.caps(WIDGET_DENSE).sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            WidgetText(
                                text = groupName,
                                fontSize = 8.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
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
                            text = focus.subject,
                            fontSize = WideType.subject(WIDGET_DENSE).sp,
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

                        WidgetText(
                            text = previewTime(focus),
                            fontSize = WideType.time(WIDGET_DENSE).sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1,
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WidgetText(
                                text = dayLabel,
                                modifier = Modifier.weight(1f),
                                fontSize = WideType.day(WIDGET_DENSE).sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                            )
                            PreviewDots(count = dotCount, bright = brightDots, palette = colors)
                        }
                    }

                    Spacer(modifier = Modifier.width(WIDE_GAP_DP.dp))

                    // Правая карточка забирает всё оставшееся место — как
                    // `defaultWeight()` в Glance, поэтому доходит до правого края и
                    // до низа плитки. В стекле у неё нет своей рамки: снаружи уже есть
                    // кромка, и вторая линия рядом с ней читалась как ошибка вёрстки.
                    // Вместо рамки — лёгкая подложка из общей с виджетом константы.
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
                                WidgetText(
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
