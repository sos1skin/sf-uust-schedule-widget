package ru.uust.vr11.schedule

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.widget.WIDE_GAP_DP
import ru.uust.vr11.schedule.widget.WIDE_LEFT_FRACTION
import ru.uust.vr11.schedule.widget.WIDE_LEFT_MAX_DP
import ru.uust.vr11.schedule.widget.WIDE_LEFT_MIN_DP
import ru.uust.vr11.schedule.widget.WIDE_REFRESH_ICON_DP
import ru.uust.vr11.schedule.widget.WIDGET_CELL_HEIGHT_DP
import ru.uust.vr11.schedule.widget.WIDGET_CELL_WIDTH_DP
import ru.uust.vr11.schedule.widget.WIDGET_LAYOUT_HEIGHT_DP
import ru.uust.vr11.schedule.widget.WIDGET_LAYOUT_WIDTH_DP
import ru.uust.vr11.schedule.widget.WideType
import ru.uust.vr11.schedule.widget.isDenseHeight
import ru.uust.vr11.schedule.widget.wideLayoutHeight
import ru.uust.vr11.schedule.widget.wideLayoutWidth
import ru.uust.vr11.schedule.widget.wideLeftWidth

/**
 * Геометрия предпросмотра обязана повторять геометрию виджета.
 *
 * Проверка появилась после конкретной ошибки, которую было видно только на
 * устройстве. Превью строило себя от размера ячейки лончера (309×146 dp), а
 * виджет раскладывается по `LocalSize`, который система сообщает меньше ячейки:
 * на проверенном телефоне приходило 276×116 dp. Из-за разницы высоты 146 dp
 * плотный режим (`height < 140 dp`) в превью не включался, и оно печатало текст
 * крупнее, чем на обоях: время выходило 137 dp вместо 117 dp, предмет — 34 dp
 * вместо 28 dp, левая колонка — 127 dp вместо 116 dp.
 *
 * Тест фиксирует три вещи, каждая из которых уже ломалась:
 * 1. ячейка и `LocalSize` — разные числа, и они не должны схлопнуться;
 * 2. плотный режим определяется по `LocalSize` за вычетом отступов;
 * 3. левая колонка считается от той же ширины, что и в самом виджете.
 */
class WidgetPreviewGeometryTest {

    /** Отступ широкой раскладки в виджете. */
    private val widePadding = 12.dp

    @Test
    fun `cell and layout size stay different numbers`() {
        // Если кто-то «упростит» константы до одного значения, превью снова
        // начнёт рисовать крупнее, чем рабочий стол.
        assertTrue(
            "ячейка лончера шире области раскладки",
            WIDGET_CELL_WIDTH_DP > WIDGET_LAYOUT_WIDTH_DP,
        )
        assertTrue(
            "ячейка лончера выше области раскладки",
            WIDGET_CELL_HEIGHT_DP > WIDGET_LAYOUT_HEIGHT_DP,
        )
    }

    @Test
    fun `cell size matches the measured launcher cell`() {
        // 928×437 px при плотности 480 — снимок рабочего стола.
        assertEquals(309, WIDGET_CELL_WIDTH_DP)
        assertEquals(146, WIDGET_CELL_HEIGHT_DP)
    }

    @Test
    fun `live widget lays out in dense mode`() {
        // Именно это и разошлось: 116 dp минус отступы — 92 dp, меньше 140 dp.
        val layoutHeight = wideLayoutHeight(WIDGET_LAYOUT_HEIGHT_DP.dp, widePadding)
        assertTrue(
            "виджет на обоях работает в плотном режиме",
            isDenseHeight(layoutHeight),
        )
    }

    @Test
    fun `cell height minus padding is also dense so fonts must not be hardcoded`() {
        // Важная тонкость: от высоты ячейки (146 dp − 24 dp = 122 dp) режим тоже
        // плотный. Значит расхождение превью с обоями давали не только размеры,
        // а захардкоженные кегли: превью печатало 9/15/20 sp независимо от режима.
        // Поэтому кегли обязаны приходить из WideType, а не быть литералами.
        val cellHeight = wideLayoutHeight(WIDGET_CELL_HEIGHT_DP.dp, widePadding)
        assertTrue(isDenseHeight(cellHeight))
        assertEquals(122f, cellHeight.value, 0.01f)
    }

    @Test
    fun `left column is narrower than a naive calculation from layout size`() {
        val layoutWidth = wideLayoutWidth(WIDGET_LAYOUT_WIDTH_DP.dp, widePadding)
        val left = wideLeftWidth(layoutWidth)
        val naive = wideLeftWidth(WIDGET_LAYOUT_WIDTH_DP.dp)

        // 252 dp × 0,46 ≈ 115,9 dp против 276 dp × 0,46 ≈ 127,0 dp.
        assertEquals(115.92f, left.value, 0.01f)
        assertEquals(126.96f, naive.value, 0.01f)
        assertEquals(11.04f, (naive - left).value, 0.01f)
    }

    @Test
    fun `left column never exceeds the gap bounds`() {
        // Крайние случаи: слишком узкая и слишком широкая плитка.
        assertEquals(WIDE_LEFT_MIN_DP.dp, wideLeftWidth(10.dp))
        assertEquals(WIDE_LEFT_MAX_DP.dp, wideLeftWidth(10_000.dp))
    }

    @Test
    fun `dense fonts are smaller than regular ones in every role`() {
        // Если роль забудут перевести на WideType, числа разойдутся.
        assertTrue(WideType.caps(dense = true) < WideType.caps(dense = false))
        assertTrue(WideType.subject(dense = true) < WideType.subject(dense = false))
        assertTrue(WideType.badge(dense = true) < WideType.badge(dense = false))
        assertTrue(WideType.time(dense = true) < WideType.time(dense = false))
        assertTrue(WideType.day(dense = true) < WideType.day(dense = false))
        assertTrue(WideType.empty(dense = true) < WideType.empty(dense = false))
    }

    @Test
    fun `dense fonts match the values the widget prints on the wallpaper`() {
        // Сверено с рабочим столом: время 17 sp даёт 116,6 dp ширины — ровно
        // столько, сколько занимает «08:30 – 10:00» на обоях.
        assertEquals(8, WideType.caps(dense = true))
        assertEquals(13, WideType.subject(dense = true))
        assertEquals(8, WideType.badge(dense = true))
        assertEquals(17, WideType.time(dense = true))
        assertEquals(9, WideType.day(dense = true))
        assertEquals(9, WideType.empty(dense = true))
    }

    @Test
    fun `regular fonts stay at the pre-dense values`() {
        assertEquals(9, WideType.caps(dense = false))
        assertEquals(15, WideType.subject(dense = false))
        assertEquals(9, WideType.badge(dense = false))
        assertEquals(20, WideType.time(dense = false))
        assertEquals(10, WideType.day(dense = false))
        assertEquals(10, WideType.empty(dense = false))
    }

    @Test
    fun `wide fraction and gap are the shared constants`() {
        // Превью и виджет обязаны брать именно их, а не свои литералы.
        assertEquals(0.46f, WIDE_LEFT_FRACTION)
        assertEquals(8, WIDE_GAP_DP)
        assertEquals(14, WIDE_REFRESH_ICON_DP)
    }
}
