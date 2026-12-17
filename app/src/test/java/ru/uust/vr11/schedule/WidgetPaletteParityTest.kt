package ru.uust.vr11.schedule

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.widget.WidgetPalette
import ru.uust.vr11.schedule.widget.paletteWithAppearance
import ru.uust.vr11.schedule.widget.widgetPalette
import ru.uust.vr11.schedule.widget.widgetPaletteForPreview

/**
 * Предпросмотр виджета обязан совпадать с самим виджетом по цветам.
 *
 * Проверка появилась после конкретной ошибки: превью собирало системную
 * палитру из `MaterialTheme.colorScheme` — схемы приложения, — а виджет на
 * обоях берёт цвета из `GlanceTheme`, то есть из обоев. При теме виджета «как в
 * системе» это давало разный акцент и разную подложку: человек видел в
 * настройках одно, а на рабочем столе другое.
 *
 * Теперь обе стороны идут через один резолвер, и тест фиксирует это равенство,
 * а не конкретные значения: цвета обоев зависят от устройства, а совпадение
 * обязано выполняться на любом.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WidgetPaletteParityTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `preview palette matches the widget palette for the system theme`() {
        val settings = WidgetSettings(theme = WidgetTheme.SYSTEM)

        val widget = widgetPalette(settings = settings, context = context, glass = null)
        val previewLight = widgetPaletteForPreview(
            settings = settings,
            context = context,
            dark = false,
            glass = null,
        )

        // Светлое превью — это ровно то, что виджет нарисует при светлой системе.
        assertEquals(widget.background, previewLight.background)
        assertEquals(widget.onSurface, previewLight.onSurface)
        assertEquals(widget.onSurfaceVariant, previewLight.onSurfaceVariant)
        assertEquals(widget.primary, previewLight.primary)
        assertEquals(widget.primaryContainer, previewLight.primaryContainer)
        assertEquals(widget.onPrimaryContainer, previewLight.onPrimaryContainer)
        assertEquals(widget.surfaceVariant, previewLight.surfaceVariant)
        assertEquals(widget.outlineVariant, previewLight.outlineVariant)
    }

    @Test
    fun `preview palette matches the widget palette in glass mode`() {
        val settings = WidgetSettings(theme = WidgetTheme.SYSTEM)
        val glass = GlassPresets.Crystal

        val widget = widgetPalette(settings = settings, context = context, glass = glass)
        val preview = widgetPaletteForPreview(
            settings = settings,
            context = context,
            dark = false,
            glass = glass,
        )

        assertEquals(widget.background, preview.background)
        assertEquals(widget.cardFill, preview.cardFill)
        assertEquals(widget.onSurface, preview.onSurface)
        assertEquals(widget.onSurfaceVariant, preview.onSurfaceVariant)
        assertEquals(widget.outlineVariant, preview.outlineVariant)
        assertEquals(widget.highlight, preview.highlight)
        assertEquals(widget.glass, preview.glass)
    }

    @Test
    @Config(qualifiers = "night")
    fun `widget palette in a dark system equals the dark preview palette`() {
        // Виджет берёт день или ночь из конфигурации, превью — из своего
        // переключателя. При тёмной системе эти два пути обязаны сойтись:
        // иначе человек видит в настройках светлый виджет, а на обоях тёмный.
        val settings = WidgetSettings(theme = WidgetTheme.SYSTEM)

        val widget = widgetPalette(settings = settings, context = context, glass = null)
        val preview = widgetPaletteForPreview(
            settings = settings,
            context = context,
            dark = true,
            glass = null,
        )

        assertEquals(widget.background, preview.background)
        assertEquals(widget.onSurface, preview.onSurface)
        assertEquals(widget.onSurfaceVariant, preview.onSurfaceVariant)
        assertEquals(widget.primary, preview.primary)
        assertEquals(widget.surfaceVariant, preview.surfaceVariant)
    }

    @Test
    fun `system palette is read from the platform Material You resources`() {
        // Главная причина, по которой превью раньше расходилось с виджетом:
        // оно брало цвета из схемы приложения. Тест фиксирует, что источник —
        // ресурсы платформы, те же, что подставляет Glance. Иначе «как в
        // системе» перестало бы значить «как на обоях».
        val settings = WidgetSettings(theme = WidgetTheme.SYSTEM)
        val palette = widgetPaletteForPreview(settings, context, dark = false, glass = null)

        assertEquals(
            Color(ContextCompat.getColor(context, android.R.color.system_accent1_600)),
            palette.primary,
        )
        assertEquals(
            Color(ContextCompat.getColor(context, android.R.color.system_accent2_50)),
            palette.background,
        )
        assertEquals(
            Color(ContextCompat.getColor(context, android.R.color.system_neutral1_900)),
            palette.onSurface,
        )
    }

    @Test
    fun `dark preview differs from the light one`() {
        val settings = WidgetSettings(theme = WidgetTheme.SYSTEM)

        val light = widgetPaletteForPreview(settings, context, dark = false, glass = null)
        val dark = widgetPaletteForPreview(settings, context, dark = true, glass = null)

        // Переключатель схемы обязан что-то менять: иначе он выглядит сломанным.
        assertNotEquals(light.background, dark.background)
        assertNotEquals(light.onSurface, dark.onSurface)
    }

    @Test
    fun `pinned widget theme ignores the system palette`() {
        // При закреплённой теме переключатель схемы на цвета влиять не должен:
        // иначе подсказка «тема закреплена» противоречила бы картинке.
        val pinned = WidgetSettings(theme = WidgetTheme.LIGHT)

        val light = widgetPaletteForPreview(pinned, context, dark = false, glass = null)
        val dark = widgetPaletteForPreview(pinned, context, dark = true, glass = null)

        assertEquals(light.background, dark.background)
        assertEquals(light.onSurface, dark.onSurface)
    }

    @Test
    fun `preview palette stays readable`() {
        // Контраст проверяется по той же формуле WCAG, что и в остальном
        // приложении: текст на подложке виджета обязан читаться в обеих схемах.
        val settings = WidgetSettings(theme = WidgetTheme.SYSTEM)

        for (dark in listOf(false, true)) {
            val palette = widgetPaletteForPreview(settings, context, dark = dark, glass = null)
            assertReadable(palette.onSurface, palette.background, dark)
            assertReadable(palette.onSurfaceVariant, palette.background, dark)
        }
    }

    @Test
    fun factoryGlassDoesNotInheritBlueAndStaysReadable() {
        val settings = WidgetSettings(theme = WidgetTheme.SYSTEM, backgroundOpacity = 20)
        val materials = GlassPresets.builtIn.map { it.settings } + GlassPresets.DarkGloss + listOf(
            GlassPresets.Crystal.copy(tint = 0xFFFFFFFF, cardTint = 0xFFFFFFFF, panelTint = 0xFFFFFFFF,
                tintStrength = 100, tintSaturation = 100, panelTransparency = 100),
            GlassPresets.Crystal.copy(tint = 0xFF000000, cardTint = 0xFF000000, panelTint = 0xFF000000,
                tintStrength = 100, tintSaturation = 100, panelTransparency = 100),
        )
        for (dark in listOf(false, true)) {
            val base = widgetPaletteForPreview(settings, context, dark, glass = null)
            val blue = base.copy(
                primary = Color.Blue, primaryContainer = Color.Blue, onPrimary = Color.Blue,
                onPrimaryContainer = Color.Blue, secondaryContainer = Color.Blue,
                onSecondaryContainer = Color.Blue, surfaceVariant = Color.Blue,
            )
            for (glass in materials) {
                val palette = paletteWithAppearance(blue, settings, glass)
                assertEquals(paletteWithAppearance(base, settings, glass), palette)
                assertTrue(palette.background.red >= palette.background.blue)
                assertTrue(palette.primary.red >= palette.primary.blue)
                val wallpaper = if (dark) Color.White else Color.Black
                val panel = palette.background.compositeOver(wallpaper)
                val card = palette.cardFill.compositeOver(panel)
                for (surface in listOf(panel, card)) {
                    assertTrue(contrast(palette.onSurface, surface) >= 4.5f)
                    assertTrue("Secondary contrast: dark=$dark, material=${glass.material}, ratio=${contrast(palette.onSurfaceVariant, surface)}",
                        contrast(palette.onSurfaceVariant, surface) >= 4.5f)
                    assertTrue(contrast(palette.primary, surface) >= 4.5f)
                }
                assertTrue(contrast(palette.onPrimaryContainer, palette.primaryContainer) >= 4.5f)
            }
        }
    }

    @Test
    fun glassDensityControlChangesOpacityWithoutRemovingContrastProtection() {
        for (dark in listOf(false, true)) {
            val clear = WidgetSettings(theme = WidgetTheme.SYSTEM, backgroundOpacity = 20)
            val solid = clear.copy(backgroundOpacity = 100)
            val glass = GlassPresets.Crystal
            val transparent = widgetPaletteForPreview(clear, context, dark, glass)
            val opaque = widgetPaletteForPreview(solid, context, dark, glass)
            assertTrue(opaque.background.alpha - transparent.background.alpha > 0.08f)
            assertTrue(transparent.background.alpha >= 0.857f)
        }
    }

    private fun assertReadable(foreground: androidx.compose.ui.graphics.Color, background: androidx.compose.ui.graphics.Color, dark: Boolean) {
        val ratio = contrast(foreground, background)
        assert(ratio >= 4.5f) {
            "Контраст ${if (dark) "тёмной" else "светлой"} схемы = $ratio:1, нужно ≥ 4,5:1"
        }
    }

    private fun contrast(
        a: androidx.compose.ui.graphics.Color,
        b: androidx.compose.ui.graphics.Color,
    ): Float {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun luminance(color: androidx.compose.ui.graphics.Color): Float {
        fun channel(value: Float): Float =
            if (value <= 0.03928f) value / 12.92f
            else Math.pow(((value + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()

        return 0.2126f * channel(color.red) +
            0.7152f * channel(color.green) +
            0.0722f * channel(color.blue)
    }
}
