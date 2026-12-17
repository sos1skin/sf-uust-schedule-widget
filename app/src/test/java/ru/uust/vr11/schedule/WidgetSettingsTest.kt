package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.model.WidgetFinish
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme

class WidgetSettingsTest {

    @Test
    fun `corner radius snaps to nearest allowed step`() {
        assertEquals(1, WidgetSettings.snapCorner(1))
        assertEquals(5, WidgetSettings.snapCorner(5))
        assertEquals(0, WidgetSettings.snapCorner(-10))
        // Выше верхней границы — прижимаем к 28, ниже нуля — к 0.
        assertEquals(28, WidgetSettings.snapCorner(99))
        assertEquals(28, WidgetSettings.snapCorner(28))
    }

    @Test
    fun `corner values cover 0 to 28 with step 1`() {
        assertEquals(29, WidgetSettings.CORNER_VALUES.size)
        assertEquals(listOf(0, 1, 2), WidgetSettings.CORNER_VALUES.take(3))
        assertEquals(listOf(26, 27, 28), WidgetSettings.CORNER_VALUES.takeLast(3))
        assertEquals((0..28).toList(), WidgetSettings.CORNER_VALUES)
        assertEquals(WidgetSettings.CORNER_STEP, 1)
    }

    @Test
    fun `corner values accept every integer in range`() {
        // Раньше шаг был 4 dp и значения 5, 7, 13 округлялись к соседним ступеням.
        // Теперь ручной ввод любого числа от 0 до 28 сохраняется как есть.
        (WidgetSettings.CORNER_MIN..WidgetSettings.CORNER_MAX).forEach { value ->
            assertEquals(value, WidgetSettings.snapCorner(value))
        }
    }

    @Test
    fun `opacity clamps into twenty to hundred`() {
        assertEquals(20, WidgetSettings.snapOpacity(0))
        assertEquals(20, WidgetSettings.snapOpacity(20))
        assertEquals(100, WidgetSettings.snapOpacity(1000))
        assertEquals(60, WidgetSettings.snapOpacity(58))
    }

    @Test
    fun `card radius is proportional without an upper cap`() {
        assertEquals(0, WidgetSettings(cornerRadius = 0).cardCornerRadius)
        assertEquals(9, WidgetSettings(cornerRadius = 12).cardCornerRadius)
        assertEquals(15, WidgetSettings(cornerRadius = 20).cardCornerRadius)
        // Раньше был потолок 12 dp и карточка переставала скругляться после 16.
        // Теперь 28 * 3 / 4 = 21 — контуры остаются концентричными.
        assertEquals(21, WidgetSettings(cornerRadius = 28).cardCornerRadius)
    }

    @Test
    fun `card radius stays below outer radius across the whole range`() {
        (WidgetSettings.CORNER_MIN..WidgetSettings.CORNER_MAX).forEach { outer ->
            val inner = WidgetSettings(cornerRadius = outer).cardCornerRadius
            assertTrue("inner $inner должно быть не больше outer $outer", inner <= outer)
            assertTrue("inner $inner должно быть больше нуля при outer $outer", inner >= 0)
        }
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
    fun `switching the smoked preset does not overwrite the old opacity`() {
        val old = WidgetSettings(backgroundOpacity = 80, theme = WidgetTheme.DARK)
        val smoke = old.copy(finish = WidgetFinish.FROSTED_SMOKE)
        assertEquals(40, smoke.visibleOpacity)
        val adjusted = smoke.withVisibleOpacity(47)
        assertEquals(50, adjusted.visibleOpacity)
        assertEquals(80, adjusted.backgroundOpacity)
        assertEquals(80, adjusted.copy(finish = WidgetFinish.APP_THEME).visibleOpacity)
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
