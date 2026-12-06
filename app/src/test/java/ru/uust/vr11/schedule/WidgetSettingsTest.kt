package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme

class WidgetSettingsTest {

    @Test
    fun `corner radius snaps to nearest allowed step`() {
        assertEquals(0, WidgetSettings.snapCorner(1))
        assertEquals(4, WidgetSettings.snapCorner(5))
        assertEquals(28, WidgetSettings.snapCorner(99))
        // Отрицательные и слишком большие значения прижимаются к краям диапазона.
        assertEquals(0, WidgetSettings.snapCorner(-10))
    }

    @Test
    fun `corner values cover 0 to 28 with step 4`() {
        assertEquals(
            listOf(0, 4, 8, 12, 16, 20, 24, 28),
            WidgetSettings.CORNER_VALUES,
        )
    }

    @Test
    fun `opacity clamps into twenty to hundred`() {
        assertEquals(20, WidgetSettings.snapOpacity(0))
        assertEquals(20, WidgetSettings.snapOpacity(20))
        assertEquals(100, WidgetSettings.snapOpacity(1000))
        assertEquals(60, WidgetSettings.snapOpacity(58))
    }

    @Test
    fun `card radius is proportional and capped at twelve`() {
        assertEquals(0, WidgetSettings(cornerRadius = 0).cardCornerRadius)
        assertEquals(9, WidgetSettings(cornerRadius = 12).cardCornerRadius)
        // 28 * 3 / 4 = 21, но карточки не скругляем сильнее 12 dp.
        assertEquals(12, WidgetSettings(cornerRadius = 28).cardCornerRadius)
    }

    @Test
    fun `opacity factor maps percentages to alpha`() {
        assertEquals(1f, WidgetSettings(backgroundOpacity = 100).opacityFactor, 0.001f)
        assertEquals(0.2f, WidgetSettings(backgroundOpacity = 20).opacityFactor, 0.001f)
        assertEquals(0.6f, WidgetSettings(backgroundOpacity = 60).opacityFactor, 0.001f)
    }

    @Test
    fun `defaults are opaque system theme with teacher`() {
        val defaults = WidgetSettings()

        assertEquals(WidgetTheme.SYSTEM, defaults.theme)
        assertEquals(100, defaults.backgroundOpacity)
        assertTrue(defaults.showTeacher)
        assertTrue(!defaults.showLessonNumbers)
    }

    @Test
    fun `theme enum contains all three options`() {
        assertEquals(3, WidgetTheme.entries.size)
        assertEquals(
            listOf(WidgetTheme.SYSTEM, WidgetTheme.DARK, WidgetTheme.LIGHT),
            WidgetTheme.entries.toList(),
        )
    }
}
