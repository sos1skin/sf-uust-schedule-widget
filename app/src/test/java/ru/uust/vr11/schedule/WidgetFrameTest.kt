package ru.uust.vr11.schedule

import android.content.Context
import android.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.LightDirection
import ru.uust.vr11.schedule.widget.WidgetSkin
import ru.uust.vr11.schedule.widget.drawWidgetFrame
import ru.uust.vr11.schedule.widget.widgetPalette
import ru.uust.vr11.schedule.widget.widgetPaletteForPreview

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetFrameTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val size = DpSize(300.dp, 140.dp)

    @Test
    fun `Material frame is a single translucent fill at the same color for widget and preview`() {
        val settings = WidgetSettings(backgroundOpacity = 50, theme = WidgetTheme.LIGHT)
        val palette = widgetPalette(settings, context)
        val previewPalette = widgetPaletteForPreview(settings, context, dark = true)
        val widget = drawWidgetFrame(size, 1f, palette, WidgetSkin.of(settings, palette))
        val preview = drawWidgetFrame(size, 1f, previewPalette, WidgetSkin.of(settings, previewPalette))

        assertTrue(widget.sameAs(preview))
        val center = widget.getPixel(widget.width / 2, widget.height / 2)
        assertTrue("alpha=${Color.alpha(center)}", Color.alpha(center) in 127..128)
        assertEquals(0, Color.alpha(widget.getPixel(0, 0)))
        assertTrue(Color.alpha(widget.getPixel(widget.width / 2, 0)) > Color.alpha(center))
        // Android bitmap хранит RGB с предумноженной альфой; допускаем 1 единицу округления.
        assertTrue(kotlin.math.abs(Color.red(center) - Color.red(palette.background.toArgb())) <= 1)
    }

    @Test
    fun `glass direction changes the actual frame and only one definition is used`() {
        val settings = WidgetSettings(theme = WidgetTheme.DARK)
        val base = GlassPresets.Crystal.copy(
            lightingEnabled = true, highlight = 100, rimLight = 0, borderWidth = 4, borderOpacity = 80,
        )
        val top = base.copy(lightDirection = LightDirection.TOP_LEFT)
        val bottom = base.copy(lightDirection = LightDirection.BOTTOM_RIGHT)
        fun frame(glass: ru.uust.vr11.schedule.model.glass.GlassSettings, preview: Boolean) =
            (if (preview) widgetPaletteForPreview(settings, context, dark = false, glass = glass)
            else widgetPalette(settings, context, glass)).let { palette ->
                drawWidgetFrame(size, 1f, palette, WidgetSkin.of(settings, palette))
            }
        val left = frame(top, false)
        val right = frame(bottom, false)
        assertTrue(left.sameAs(frame(top, true)))
        assertTrue(right.sameAs(frame(bottom, true)))
        assertTrue(!left.sameAs(right))
        assertTrue(Color.red(left.getPixel(24, 24)) > Color.red(right.getPixel(24, 24)))
        assertTrue(Color.red(right.getPixel(right.width - 24, right.height - 24)) >
            Color.red(left.getPixel(left.width - 24, left.height - 24)))
    }

    @Test
    fun `zero glass border opacity removes the stroke and dense frame is bounded`() {
        val settings = WidgetSettings(theme = WidgetTheme.DARK)
        val glass = GlassPresets.Crystal.copy(lightingEnabled = false, borderOpacity = 0, borderWidth = 6)
        val palette = widgetPalette(settings, context, glass)
        val frame = drawWidgetFrame(DpSize(700.dp, 300.dp), 4f, palette, WidgetSkin.of(settings, palette))
        val center = frame.getPixel(frame.width / 2, frame.height / 2)
        assertEquals(center, frame.getPixel(frame.width / 2, 1))
        assertTrue(frame.width <= 512)
    }
}
