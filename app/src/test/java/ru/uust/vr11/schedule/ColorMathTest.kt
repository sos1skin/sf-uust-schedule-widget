package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.ui.theme.argbToHex
import ru.uust.vr11.schedule.ui.theme.argbToHsv
import ru.uust.vr11.schedule.ui.theme.hsvToArgb
import ru.uust.vr11.schedule.ui.theme.parseHex

/**
 * Преобразования цвета в настройках оформления.
 *
 * Диалог выбора цвета хранит цвет как HSV, а в настройках — как ARGB, поэтому
 * ошибка в преобразовании проявилась бы как «выбрал один цвет, применился
 * другой». Здесь проверяется, что круг замыкается.
 */
class ColorMathTest {

    @Test
    fun `hex round trip keeps the colour`() {
        val argb = parseHex("#7FB4FF")!!

        assertEquals("#7FB4FF", argbToHex(argb))
    }

    @Test
    fun `hex parses without the leading hash`() {
        assertEquals(parseHex("#7FB4FF"), parseHex("7FB4FF"))
    }

    @Test
    fun `hex parsing is case insensitive`() {
        assertEquals(parseHex("#7fb4ff"), parseHex("#7FB4FF"))
    }

    @Test
    fun `hex ignores surrounding spaces`() {
        assertEquals(parseHex("#7FB4FF"), parseHex("  #7FB4FF  "))
    }

    @Test
    fun `short and long hex are rejected`() {
        assertNull(parseHex("#FFF"))
        assertNull(parseHex("#7FB4FFF"))
        assertNull(parseHex(""))
    }

    @Test
    fun `non hex characters are rejected`() {
        assertNull(parseHex("#GGGGGG"))
        assertNull(parseHex("#-12ABF"))
    }

    @Test
    fun `hsv round trip keeps saturated colours`() {
        val colours = listOf("#FF0000", "#00FF00", "#0000FF", "#7FB4FF", "#15181F", "#FFFFFF")

        colours.forEach { hex ->
            val argb = parseHex(hex)!!
            val hsv = argbToHsv(argb)
            val back = hsvToArgb(hsv[0], hsv[1], hsv[2])

            assertEquals("$hex разошёлся после HSV", argb, back)
        }
    }

    @Test
    fun `pure black and white have no hue`() {
        assertEquals(0f, argbToHsv(parseHex("#000000")!!)[0], 0.001f)
        assertEquals(0f, argbToHsv(parseHex("#FFFFFF")!!)[1], 0.001f)
    }

    @Test
    fun `hsv returns hue inside the wheel`() {
        listOf("#FF0000", "#00FF00", "#7FB4FF", "#3A4356").forEach { hex ->
            val hue = argbToHsv(parseHex(hex)!!)[0]

            assertTrue("$hex: куда $hue", hue >= 0f && hue < 360f)
        }
    }

    @Test
    fun `hue outside the wheel is wrapped`() {
        // 360 и 0 — один и тот же оттенок: ползунок может отдать любое из них.
        assertEquals(
            hsvToArgb(0f, 1f, 1f),
            hsvToArgb(360f, 1f, 1f),
        )
        assertEquals(
            hsvToArgb(0f, 1f, 1f),
            hsvToArgb(-360f, 1f, 1f),
        )
    }

    @Test
    fun `saturation and value are clamped`() {
        // Из поля насыщенности могут прийти значения чуть за границей.
        assertEquals(hsvToArgb(200f, 0f, 0f), hsvToArgb(200f, -1f, -1f))
        assertEquals(hsvToArgb(200f, 1f, 1f), hsvToArgb(200f, 2f, 2f))
    }

    @Test
    fun `result is always opaque`() {
        listOf("#000000", "#FFFFFF", "#7FB4FF").forEach { hex ->
            val alpha = (hsvToArgb(120f, 0.5f, 0.5f) shr 24) and 0xFF

            assertEquals("$hex: альфа", 0xFF, alpha)
        }
    }
}