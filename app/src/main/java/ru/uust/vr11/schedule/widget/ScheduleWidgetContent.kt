package ru.uust.vr11.schedule.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.BitmapImageProvider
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
import ru.uust.vr11.schedule.model.glass.GlassSettings

/** Толщина обводки в оформлении Material 3. */
private val BORDER_WIDTH = 1.dp

/** Прозрачность обводки: заметна на тёмных обоях, но не спорит с контентом. */
private const val BORDER_ALPHA = 0.25f

/**
 * Подложка вложенной карточки в Liquid Glass.
 *
 * Восемь процентов белого: этого хватает, чтобы правый блок читался как
 * отдельная поверхность поверх стекла, и мало, чтобы он выглядел плотной
 * непрозрачной плашкой.
 *
 * Константа публичная намеренно: предпросмотр виджета рисует ту же карточку
 * обычным Compose и обязан брать ровно это значение, иначе правая колонка на
 * превью и на рабочем столе будет отличаться плотностью.
 */
val CARD_GLASS_FILL = Color.White.copy(alpha = 0.08f)

/**
 * Прозрачность точек для непросмотренных пар.
 *
 * Тоже общая с предпросмотром: точки — не текст, порог 4,5:1 к ним не
 * применяется, но исчезать они не должны. 30 % на светлых обоях давали
 * разницу с подложкой около 1,3:1, и точки пропадали; 55 % держит их
 * различимыми и оставляет заметно тише закрашенных.
 */
const val DOT_INACTIVE_ALPHA = 0.55f

/** Прозрачность точек-индикаторов: общая для виджета и предпросмотра. */
const val DOT_SIZE_DP = 5

/**
 * Доля ширины, которую занимает левая колонка в раскладке 4×2.
 *
 * Публичная, потому что по ней же считается превью. Раньше превью брало 46 %
 * от *внутренней* ширины плитки, а виджет — от полной, и колонки расходились на
 * 15…20 dp: время «13:50 – 15:20» на превью не влезало и обрезалось до
 * «13:50 –», хотя на рабочем столе печаталось целиком.
 */
const val WIDE_LEFT_FRACTION = 0.46f

/** Минимальная и максимальная ширина левой колонки 4×2, dp. */
const val WIDE_LEFT_MIN_DP = 48
const val WIDE_LEFT_MAX_DP = 220

/** Зазор между колонками 4×2, dp. */
const val WIDE_GAP_DP = 8

/**
 * Размер кнопки обновления в шапке, dp.
 *
 * Общая константа: предпросмотр рисует ту же иконку тем же размером, что и
 * виджет. Раньше в превью стоял текстовый «↻» в 10 sp — другой рисунок и
 * другой кегль, и шапка на обоях выглядела иначе, чем в приложении.
 */
const val WIDE_REFRESH_ICON_DP = 14

/**
 * Ячейка 4×2 на рабочем столе, dp — то, что человек видит на обоях.
 *
 * Измерено на устройстве: 928×437 px при плотности 480, то есть 309×146 dp.
 * В этих dp рисуется предпросмотр: он обязан занимать столько же места, сколько
 * настоящая плитка, иначе он не покажет, как виджет ляжет на экран.
 */
const val WIDGET_CELL_WIDTH_DP = 309
const val WIDGET_CELL_HEIGHT_DP = 146

/**
 * `LocalSize`, который лончер сообщает для ячейки [WIDGET_CELL_WIDTH_DP]×[WIDGET_CELL_HEIGHT_DP].
 *
 * Это не то же самое, что размер ячейки: система отдаёт виджету область меньше
 * ячейки, и Glance раскладывает содержимое по ней. На проверенном устройстве
 * для плитки 309×146 dp приходит 276×116 dp — и именно от этих чисел виджет
 * считает ширину левой колонки и кегли. Пока предпросмотр брал 300×140 dp, его
 * левая колонка выходила на 11 dp шире, а кегли вообще не зависели от режима:
 * он печатал их литералами, и на обоях текст был мельче, чем в приложении.
 */
const val WIDGET_LAYOUT_WIDTH_DP = 276
const val WIDGET_LAYOUT_HEIGHT_DP = 116

/**
 * Ширина левой колонки раскладки 4×2 для плитки шириной [width].
 *
 * Считается от полной ширины виджета, а не от внутренней: так это делает сам
 * виджет, и превью обязано повторять ту же арифметику, иначе колонки разъедутся.
 */
fun wideLeftWidth(width: Dp): Dp =
    (width * WIDE_LEFT_FRACTION).coerceIn(WIDE_LEFT_MIN_DP.dp, WIDE_LEFT_MAX_DP.dp)

/**
 * Ширина, от которой `WideLayout` считает левую колонку.
 *
 * Не путать с [wideLeftWidth]: виджет передаёт в раскладку `LocalSize` минус
 * отступы с обеих сторон, а сам `Row` при этом растягивается на всю внутреннюю
 * ширину плитки. Из-за этого левая колонка выходит уже, а правая карточка шире,
 * чем при расчёте «в лоб».
 *
 * Предпросмотр обязан повторять именно это поведение, иначе колонки разъезжаются.
 * Раньше он брал полную ширину `LocalSize` — левая колонка получалась 127 dp
 * вместо 116 dp, и правая карточка начиналась на 11 dp правее, чем на обоях.
 */
fun wideLayoutWidth(localWidth: Dp, padding: Dp): Dp =
    (localWidth - padding * 2).coerceAtLeast(120.dp)

/** Высота, от которой `WideLayout` определяет плотный режим. */
fun wideLayoutHeight(localHeight: Dp, padding: Dp): Dp =
    (localHeight - padding * 2).coerceAtLeast(60.dp)

/**
 * Кегли широкой раскладки 4×2 — общие для виджета и предпросмотра.
 *
 * Раньше эти числа были продублированы в превью, причём в превью стояли только
 * «крупные» значения, без ветки плотного режима. Виджет же на обоях всегда
 * работает в плотном режиме, поэтому превью печатало время 20 sp там, где на
 * рабочем столе было 17 sp. Теперь оба берут значения отсюда.
 */
object WideType {
    /** «СЛЕДУЮЩАЯ ПАРА». */
    fun caps(dense: Boolean): Int = if (dense) 8 else 9

    /** Название предмета в левой колонке. */
    fun subject(dense: Boolean): Int = if (dense) 13 else 15

    /** Плашка «Пр • 305-ФМИТ». */
    fun badge(dense: Boolean): Int = if (dense) 8 else 9

    /** Время пары — самое крупное в плитке. */
    fun time(dense: Boolean): Int = if (dense) 17 else 20

    /** Подпись дня под временем. */
    fun day(dense: Boolean): Int = if (dense) 9 else 10

    /** Подсказка в правой карточке при пустом списке. */
    fun empty(dense: Boolean): Int = if (dense) 9 else 10
}

/**
 * Плотный режим широкой раскладки.
 *
 * Glance сообщает живому экземпляру `LocalSize` меньше самой ячейки лончера:
 * на проверенном устройстве плитка 4×2 занимает 309×146 dp, а `LocalSize`
 * приходит 276×116 dp. Виджет считает кегли и колонки именно от `LocalSize`.
 *
 * Плотный режим включается и от ячейки, и от `LocalSize`, поэтому сам по себе
 * этот предикат расхождение превью с обоями не объясняет: беда была в том, что
 * превью вообще не спрашивало режим и печатало кегли литералами. Предикат
 * вынесен сюда, чтобы обе стороны отвечали на вопрос одинаково.
 */
fun isDenseHeight(height: Dp): Boolean = height < 140.dp


/**
 * Цвет ФИО преподавателя.
 *
 * Берётся из палитры, а не задаётся белым. Раньше в стекле здесь стоял
 * `Color.White.copy(alpha = 0.85f)` — и на светлом стекле это давало белое по
 * белому: на рабочем столе ФИО было не прочитать, хотя в предпросмотре оно
 * читалось (превью всегда брало `onSurfaceVariant`). Именно расхождение
 * превью с виджетом и вскрыло ошибку.
 *
 * Сейчас палитра стекла сама считает второстепенный цвет контрастным к своей
 * подложке (`#4A5464` на светлом стекле, `#CED3DB` на тёмном), поэтому
 * отдельная ветка для стекла больше не нужна.
 *
 * Публичная: предпросмотр обязан показывать тот же цвет.
 */
fun widgetTeacherColor(palette: WidgetPalette): Color = palette.onSurfaceVariant
/**
 * Геометрия и цвета рамки виджета, посчитанные один раз.
 *
 * В Material 3 значения совпадают с прежними: рамка 1 dp и карточки со
 * скруглением 3/4 от внешнего. В Liquid Glass толщина и цвет кромки берутся
 * из настроек стекла — тех же, что и в приложении.
 */
private data class WidgetSkin(
    val outerRadius: Dp,
    val cardRadius: Dp,
    val borderWidth: Dp,
    val borderColor: Color,
    val cardBorderColor: Color,
    val cardFill: Color,
    /**
     * Толщина рамки у вложенной карточки.
     *
     * В Material 3 она равна общей: карточка «дальше» обведена так же, как
     * весь виджет. В Liquid Glass рамки нет совсем — снаружи уже есть кромка,
     * и вторая линия в паре сантиметров от неё выглядела как ошибка вёрстки,
     * а не как стекло.
     */
    val cardBorderWidth: Dp = borderWidth,
) {
    companion object {
        fun of(settings: WidgetSettings, palette: WidgetPalette): WidgetSkin {
            val glass = palette.glass
            return if (glass == null) {
                WidgetSkin(
                    outerRadius = settings.cornerRadius.dp,
                    cardRadius = settings.cardCornerRadius.dp,
                    borderWidth = BORDER_WIDTH,
                    borderColor = palette.outlineVariant.copy(alpha = BORDER_ALPHA),
                    cardBorderColor = palette.cardBorder,
                    cardFill = palette.cardFill,
                )
            } else {
                WidgetSkin(
                    outerRadius = settings.cornerRadius.dp,
                    cardRadius = settings.cardCornerRadius.dp,
                    borderWidth = glass.borderWidth.coerceIn(0, 6).dp,
                    borderColor = palette.outlineVariant,
                    cardBorderColor = Color.Transparent,
                    // Только светлая полупрозрачная подложка: она отделяет
                    // правый блок от левого, но не рисует вторую рамку.
                    cardFill = CARD_GLASS_FILL,
                    cardBorderWidth = 0.dp,
                )
            }
        }
    }
}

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

/**
 * Содержимое виджета.
 *
 * @param glass параметры Liquid Glass; `null` — оформление Material 3.
 *   Значение приходит из того же DataStore, что и тема приложения, поэтому
 *   виджет и приложение не могут разойтись по оформлению.
 */
@Composable
fun ScheduleWidgetContent(
    state: WidgetUiState,
    refreshAction: Action,
    chooseGroupAction: Action,
    context: Context,
    glass: GlassSettings? = null,
    /**
     * Действие по нажатию в любом пустом месте виджета.
     *
     * По умолчанию совпадает с [chooseGroupAction]: это открытие приложения,
     * и без отдельного аргумента виджет ведёт себя как раньше. Кнопки внутри
     * переопределяют нажатие своим действием.
     */
    openAppAction: Action = chooseGroupAction,
) {
    val settings = state.settings
    val palette = widgetPalette(settings, context, glass)
    val skin = WidgetSkin.of(settings, palette)

    val size = LocalSize.current
    val mode = modeFor(size.width, size.height)
    val padding = when (mode) {
        WidgetMode.Tiny -> 6.dp
        WidgetMode.Square -> 10.dp
        WidgetMode.Wide -> 12.dp
    }

    // Стеклянный фон рисуется в Bitmap один раз на размер и палитру: Glance
    // не умеет ни размывать, ни градиенты, а готовый Bitmap система рисует
    // штатно и без вычислений при каждом обновлении.
    val glassBackground = rememberGlassBackground(palette, skin, size, context)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .widgetFrame(glassBackground, palette, skin)
            // Нажатие в любом месте открывает приложение: виджет — это ярлык на
            // расписание, и ожидание «нажму на заголовок» здесь лишнее. Кнопки
            // внутри перекрывают этот обработчик своими действиями.
            .clickable(openAppAction)
            .padding(skin.borderWidth + padding),
    ) {
        WidgetBody(
            state = state,
            refreshAction = refreshAction,
            chooseGroupAction = chooseGroupAction,
            palette = palette,
            skin = skin,
            mode = mode,
            width = size.width,
            height = size.height,
            padding = padding,
        )
    }
}

/**
 * Рамка виджета: готовый стеклянный Bitmap или бутерброд из двух цветов.
 *
 * В Material 3 рамка — внешний слой цвета контура и внутренний слой фона:
 * разница в [WidgetSkin.borderWidth] даёт ровный контур без отдельных drawable.
 * В Liquid Glass тот же контур уже нарисован внутри Bitmap вместе с бликом,
 * поэтому здесь остаётся только фон.
 */
private fun GlanceModifier.widgetFrame(
    background: ImageProvider?,
    palette: WidgetPalette,
    skin: WidgetSkin,
): GlanceModifier {
    val outer = cornerRadius(skin.outerRadius)

    if (background != null) {
        return this
            .background(background)
            .then(outer)
    }

    // Без Bitmap (или в Material 3) — контур отдельным слоем.
    val withBorder = if (skin.borderWidth > 0.dp) {
        this.background(skin.borderColor)
            .then(outer)
            .padding(skin.borderWidth)
    } else {
        this.then(outer)
    }

    return withBorder.background(palette.background)
}

/** Содержимое виджета без внешней рамки — по режиму вёрстки. */
@Composable
private fun WidgetBody(
    state: WidgetUiState,
    refreshAction: Action,
    chooseGroupAction: Action,
    palette: WidgetPalette,
    skin: WidgetSkin,
    mode: WidgetMode,
    width: Dp,
    height: Dp,
    padding: Dp,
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
            width = wideLayoutWidth(width, padding),
            height = wideLayoutHeight(height, padding),
            skin = skin,
            palette = palette,
        )

        else -> SquareLayout(
            state = state,
            refreshAction = refreshAction,
            skin = skin,
            palette = palette,
            showGroup = width >= 140.dp,
        )
    }
}

/**
 * Готовит стеклянный фон виджета или `null`, если он не нужен.
 *
 * Bitmap строится один раз на сочетание размера, палитры и параметров стекла:
 * при каждом обновлении виджета он только переиспользуется. Любая ошибка
 * отрисовки не должна ломать виджет, поэтому результат обёрнут в [runCatching].
 */
@Composable
private fun rememberGlassBackground(
    palette: WidgetPalette,
    skin: WidgetSkin,
    size: DpSize,
    context: Context,
): ImageProvider? {
    val glass = palette.glass ?: return null
    if (!glass.lightingEnabled && glass.borderWidth <= 0) return null

    val density = context.resources.displayMetrics.density

    return remember(palette, skin, size, density) {
        runCatching {
            buildGlassBackground(
                widthPx = (size.width.value * density).toInt().coerceIn(1, MAX_BACKGROUND_PX),
                heightPx = (size.height.value * density).toInt().coerceIn(1, MAX_BACKGROUND_PX),
                radiusPx = skin.outerRadius.value * density,
                fill = palette.background,
                highlight = palette.highlight,
                highlightAlpha = (glass.highlight / 100f).coerceIn(0f, 1f) *
                    (if (glass.lightingEnabled) 1f else 0f),
                rimAlpha = (glass.rimLight / 100f).coerceIn(0f, 1f) *
                    (if (glass.lightingEnabled) 1f else 0f),
                borderColor = skin.borderColor,
                borderWidthPx = skin.borderWidth.value * density,
            )
        }.getOrNull()
    }
}

/** Предел стороны Bitmap: больше виджета на рабочем столе не бывает. */
private const val MAX_BACKGROUND_PX = 1024

/**
 * Рисует стеклянную подложку виджета: заливка, блик сверху и кромка.
 *
 * @param fill цвет подложки с уже посчитанной прозрачностью
 * @param highlight цвет блика
 * @param highlightAlpha сила блика 0..1
 * @param rimAlpha сила нижней подсветки 0..1
 * @param borderColor цвет кромки
 * @param borderWidthPx толщина кромки в пикселях
 */
private fun buildGlassBackground(
    widthPx: Int,
    heightPx: Int,
    radiusPx: Float,
    fill: Color,
    highlight: Color,
    highlightAlpha: Float,
    rimAlpha: Float,
    borderColor: Color,
    borderWidthPx: Float,
): ImageProvider? {
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val rect = RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat())
    val radius = radiusPx.coerceIn(0f, minOf(widthPx, heightPx) / 2f)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = fill.toArgb()
    canvas.drawRoundRect(rect, radius, radius, paint)

    // Блик сверху: свет падает на верхнюю грань стекла и растворяется к низу.
    if (highlightAlpha > 0.01f) {
        val h = highlight.toArgb()
        paint.shader = LinearGradient(
            0f,
            0f,
            0f,
            heightPx * 0.75f,
            intArrayOf(
                withAlpha(h, highlightAlpha * 0.30f),
                withAlpha(h, highlightAlpha * 0.08f),
                withAlpha(h, 0f),
            ),
            floatArrayOf(0f, 0.35f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.shader = null
    }

    // Нижняя кромка: слабый отражённый свет, он «отрывает» стекло от обоев.
    if (rimAlpha > 0.01f) {
        val h = highlight.toArgb()
        paint.shader = LinearGradient(
            0f,
            heightPx.toFloat(),
            0f,
            heightPx * 0.6f,
            intArrayOf(
                withAlpha(h, rimAlpha * 0.10f),
                withAlpha(h, 0f),
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.shader = null
    }

    // Кромка: по периметру, но не однотонной линией, а градиентом от светлого
    // угла к тёмному — так грань ловит свет, как настоящее стекло. Тот же
    // приём, что и у стеклянных карточек в приложении, иначе виджет и
    // приложение выглядели бы из разных наборов.
    if (borderWidthPx > 0.2f) {
        val b = borderColor.toArgb()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = borderWidthPx
        paint.shader = LinearGradient(
            0f,
            0f,
            widthPx.toFloat(),
            heightPx.toFloat(),
            intArrayOf(
                withAlpha(b, alphaOf(b) * 1.6f),
                withAlpha(b, alphaOf(b)),
                withAlpha(b, alphaOf(b) * 0.30f),
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
        val inset = borderWidthPx / 2f
        canvas.drawRoundRect(
            RectF(inset, inset, widthPx - inset, heightPx - inset),
            (radius - inset).coerceAtLeast(0f),
            (radius - inset).coerceAtLeast(0f),
            paint,
        )
        paint.shader = null
    }

    return BitmapImageProvider(bitmap)
}

/** Тот же цвет с другой альфой. */
/** Текущая прозрачность цвета как доля 0..1. */
private fun alphaOf(color: Int): Float = ((color ushr 24) and 0xFF) / 255f

/** Цвет с другой прозрачностью. */
private fun withAlpha(color: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    return (a shl 24) or (color and 0x00FFFFFF)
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
    skin: WidgetSkin,
    palette: WidgetPalette,
) {
    // Низкая ячейка (4×2 на плотной сетке) — мельче шрифты левой колонки.
    val dense = isDenseHeight(height)
    val gap = WIDE_GAP_DP.dp
    // Левая колонка ~46 %, правая карточка забирает всё оставшееся место (~54 %).
    // В Glance нет weight(0.54f), поэтому слева ширина фиксированная, а справа
    // defaultWeight() — так карточка гарантированно доходит до правого края.
    //
    // Формула вынесена в [wideLeftWidth]: по ней же считает превью. Раньше здесь
    // стояли те же числа, но превью подставляло внутреннюю ширину, и колонки
    // расходились — время в превью обрезалось.
    val leftWidth = wideLeftWidth(width)

    Row(modifier = GlanceModifier.fillMaxSize()) {
        /* ---------- Левая колонка: главная пара ---------- */
        Column(modifier = GlanceModifier.width(leftWidth).fillMaxHeight()) {
            HeaderRow(
                state = state,
                refreshAction = refreshAction,
                palette = palette,
                capsSize = WideType.caps(dense),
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
                        fontSize = WideType.subject(dense).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 2,
                )
            } else {
                Text(
                    text = focus.subject,
                    style = TextStyle(
                        ColorProvider(palette.onSurface),
                        fontSize = WideType.subject(dense).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 2,
                )

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Тип занятия и аудитория — на мягкой акцентной подложке.
                LessonBadge(
                    text = widgetBadgeText(focus),
                    radius = skin.cardRadius,
                    container = palette.primaryContainer,
                    content = palette.onPrimaryContainer,
                    fontSize = WideType.badge(dense),
                )

                if (state.settings.showTeacher && focus.teacher.isNotBlank()) {
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = focus.teacher,
                        style = TextStyle(
                            ColorProvider(widgetTeacherColor(palette)),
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
                    text = widgetTimeRange(focus),
                    style = TextStyle(
                        ColorProvider(palette.onSurface),
                        fontSize = WideType.time(dense).sp,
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
                            fontSize = WideType.day(dense).sp,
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
            // defaultWeight() в Row забирает всю оставшуюся ширину: пустого
            // отступа справа не остаётся, высота — до низа виджета.
            modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
            skin = skin,
            innerPadding = 8.dp,
        ) {
            val next = state.nextLessons

            if (next.isEmpty()) {
                // Заголовка «ДАЛЬШЕ» нет — при пустом списке нужна подсказка.
                Text(
                    text = if (state.isToday) {
                        "На сегодня больше пар нет 🎉"
                    } else {
                        "Больше пар нет"
                    },
                    style = TextStyle(
                        ColorProvider(palette.onSurfaceVariant),
                        fontSize = WideType.empty(dense).sp,
                    ),
                    maxLines = 3,
                )
            } else {
                // Список прокручивается: все оставшиеся пары дня доступны
                // свайпом, без обрезки и без подписи «+ ещё N».
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    itemsIndexed(next) { _, lesson ->
                        // Один item — ровно один корневой Column: несколько
                        // соседних узлов в item ломают расчёт высоты в Glance.
                        NextLessonItem(lesson = lesson, palette = palette)
                    }
                }
            }
        }
    }
}

/**
 * Одна следующая пара: время начала акцентом, кабинет справа и предмет
 * в две строки — длинные названия не обрезаются.
 *
 * Корневой узел — ровно один [Column]: в `LazyColumn` элемент должен быть
 * единственным ребёнком, иначе Glance неверно считает высоту и текст наезжает
 * на строку со временем.
 */
@Composable
private fun NextLessonItem(lesson: Lesson, palette: WidgetPalette) {
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            // 4 dp сверху и снизу — между парами получается 8 dp без линии.
            // 6 dp справа — чтобы системный скроллбар списка не наезжал на кабинет.
            .padding(top = 4.dp, bottom = 4.dp, end = 6.dp),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = lesson.startLabel,
                style = TextStyle(
                    ColorProvider(palette.primary),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (lesson.cabinet.isNotBlank()) {
                Text(
                    text = lesson.cabinet,
                    style = TextStyle(
                        ColorProvider(palette.onSurfaceVariant),
                        fontSize = 10.sp,
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(2.dp))

        // Длинные вузовские названия переносим, а не обрезаем.
        Text(
            text = lesson.subject,
            modifier = GlanceModifier.fillMaxWidth(),
            style = TextStyle(
                ColorProvider(palette.onSurface),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 2,
        )
    }
}

/* ------------------------------------------------------------------ */
/* 2×2: одна колонка                                                  */
/* ------------------------------------------------------------------ */

@Composable
private fun SquareLayout(
    state: WidgetUiState,
    refreshAction: Action,
    skin: WidgetSkin,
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
                        text = widgetTimeRange(lesson, numberOrNull(state)),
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
            val badge = if (lesson == null) "" else widgetBadgeText(lesson)
            if (badge.isNotBlank()) {
                LessonBadge(
                    text = badge,
                    radius = skin.cardRadius,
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
        RefreshIcon(action = refreshAction, palette = palette, size = WIDE_REFRESH_ICON_DP.dp)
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
 * цвета обводки с внутренним слоем заливки: разница в толщине кромки и даёт
 * контур. Толщина и цвета берутся из [WidgetSkin]: в Liquid Glass это значения
 * из настроек стекла, в Material 3 — прежние 1 dp и 25 % прозрачности.
 */
@Composable
private fun BorderedCard(
    modifier: GlanceModifier,
    skin: WidgetSkin,
    innerPadding: Dp,
    content: @Composable () -> Unit,
) {
    val border = skin.cardBorderWidth
    val inner = (skin.cardRadius - border).coerceAtLeast(0.dp)

    if (border <= 0.dp) {
        Box(
            modifier = modifier
                .background(skin.cardFill)
                .cornerRadius(skin.cardRadius)
                .padding(innerPadding),
        ) {
            content()
        }
        return
    }

    Box(
        modifier = modifier
            .background(skin.cardBorderColor)
            .cornerRadius(skin.cardRadius)
            .padding(border),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(skin.cardFill)
                .cornerRadius(inner)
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

/** Точки-индикаторы пар: прошедшие и текущая яркие, будущие полупрозрачные. */
@Composable
private fun ProgressDots(count: Int, bright: Int, palette: WidgetPalette) {
    if (count <= 0) return

    val dots = count.coerceAtMost(8)
    val brightCount = bright.coerceIn(0, dots)
    val dotSize = DOT_SIZE_DP.dp

    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(dots) { index ->
            Spacer(
                modifier = GlanceModifier
                    .size(dotSize)
                    .background(
                        if (index < brightCount) {
                            palette.primary
                        } else {
                            palette.onSurfaceVariant.copy(alpha = DOT_INACTIVE_ALPHA)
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
fun widgetBadgeText(lesson: Lesson): String =
    listOf(lesson.type, lesson.cabinet)
        .filter { it.isNotBlank() }
        .joinToString(" • ")

/** «10:10 – 11:40» либо «2. 10:10 – 11:40», если передан номер пары. */
fun widgetTimeRange(lesson: Lesson, number: String? = null): String {
    val range = "${lesson.startLabel} – ${lesson.endLabel}"
    return if (number.isNullOrBlank()) range else "$number. $range"
}

/** Номер пары для подписи времени, если он включён в настройках. */
private fun numberOrNull(state: WidgetUiState): String? =
    if (state.settings.showLessonNumbers) state.focusNumber else null
