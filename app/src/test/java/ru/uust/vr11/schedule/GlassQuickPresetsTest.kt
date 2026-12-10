package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassSettings

/**
 * Быстрые пресеты экрана оформления.
 *
 * Пресет — это не «режим», а готовый набор чисел: после нажатия пользователь
 * правит любой ползунок, и пресет просто перестаёт совпадать с текущими
 * значениями. Тесты следят, чтобы наборы оставались осмысленными и
 * различимыми, иначе верхний ряд кнопок превратится в четыре одинаковые.
 */
class GlassQuickPresetsTest {

    @Test
    fun `four quick presets are offered`() {
        assertEquals(4, GlassPresets.quick.size)
        assertEquals(
            listOf("ice", "frosted", "dark-gloss", "minimal"),
            GlassPresets.quick.map { it.id },
        )
    }

    @Test
    fun `quick presets have the expected russian names`() {
        assertEquals(
            listOf("Лёд", "Матовое стекло", "Тёмный глянец", "Минимализм"),
            GlassPresets.quick.map { it.name },
        )
    }

    @Test
    fun `every quick preset has parameters already inside the allowed ranges`() {
        GlassPresets.quick.forEach { preset ->
            // Пресет не должен зависеть от клампинга: то, что лежит в коде,
            // и то, что попадёт в отрисовку, обязано совпадать.
            assertEquals(preset.name, preset.settings, preset.settings.clamped())
        }
    }

    @Test
    fun `quick presets differ from each other`() {
        val all = GlassPresets.quick.map { it.settings }
        all.forEachIndexed { index, settings ->
            all.drop(index + 1).forEach { other ->
                assertNotEquals(settings, other)
            }
        }
    }

    @Test
    fun `ice is the most transparent preset and frosted the most blurred`() {
        val ice = GlassPresets.quick.first { it.id == "ice" }.settings
        val frosted = GlassPresets.quick.first { it.id == "frosted" }.settings
        val minimal = GlassPresets.quick.first { it.id == "minimal" }.settings

        // Больше значение — прозрачнее (см. GlassSettings.transparencyFor).
        // «Лёд» прозрачнее матового стекла, «Минимализм» прозрачнее обоих.
        assertTrue(ice.transparency > frosted.transparency)
        assertTrue(minimal.transparency > frosted.transparency)
        // А размытие, наоборот, сильнее всего именно у матового.
        assertTrue(frosted.blur > ice.blur)
        assertTrue(frosted.blur > minimal.blur)
    }

    @Test
    fun `dark gloss is a dark material with a strong top highlight`() {
        val gloss = GlassPresets.DarkGloss

        // Оттенок тёмный: сумма каналов заметно ниже середины.
        val tint = gloss.tint
        val r = (tint shr 16) and 0xFF
        val g = (tint shr 8) and 0xFF
        val b = tint and 0xFF
        assertTrue("оттенок должен быть тёмным", r + g + b < 220)

        // Блик при этом сильный и сверху: именно это делает его глянцем.
        assertTrue(gloss.highlight > GlassPresets.Frosted.highlight)
        assertTrue(gloss.rimLight > GlassPresets.Lite.rimLight)
    }

    @Test
    fun `dark gloss keeps lighting and refraction on`() {
        val gloss = GlassPresets.DarkGloss

        assertTrue(gloss.lightingEnabled)
        assertTrue(gloss.refractionEnabled)
        assertTrue(gloss.animations)
    }

    @Test
    fun `applying a quick preset keeps the app in one consistent state`() {
        // Тот же путь, что и у кнопки: пресет целиком заменяет параметры.
        val applied: GlassSettings = GlassPresets.quick.first { it.id == "dark-gloss" }.settings

        assertEquals(GlassPresets.DarkGloss, applied)
        // Значения пресета уже в допустимых диапазонах: клампинг их не меняет.
        assertTrue(applied.cardCorner in GlassSettings.CORNER_MIN..GlassSettings.CORNER_MAX)
        assertTrue(applied.borderWidth in GlassSettings.BORDER_MIN..GlassSettings.BORDER_MAX)
    }
}