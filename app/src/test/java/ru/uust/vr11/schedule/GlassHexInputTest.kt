package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.uust.vr11.schedule.ui.theme.argbToHex
import ru.uust.vr11.schedule.ui.theme.parseHex

class GlassHexInputTest {
    @Test
    fun pastedAndTypedRgbProduceTheSameOpaqueColor() {
        assertEquals(0xFF00AA33L, parseHex("00AA33"))
        assertEquals(0xFF00AA33L, parseHex("  #00aa33  "))
    }

    @Test
    fun incompleteSignedAndInvalidHexCannotBeApplied() {
        for (invalid in listOf("", "00AA3", "#ZZ00EE", "-12ABF", "##000000", "FF00AA33")) {
            assertNull(invalid, parseHex(invalid))
        }
    }

    @Test
    fun savedColorReappearsWithLeadingZerosAndCanonicalFormat() {
        val color = 0xFF000FA1L
        assertEquals("#000FA1", argbToHex(color))
        assertEquals(color, parseHex(argbToHex(color)))
    }
}
