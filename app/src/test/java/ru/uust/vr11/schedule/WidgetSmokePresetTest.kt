package ru.uust.vr11.schedule

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.model.WidgetFinish
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.widget.WidgetSkin
import ru.uust.vr11.schedule.widget.drawWidgetFrame
import ru.uust.vr11.schedule.widget.widgetPalette
import ru.uust.vr11.schedule.widget.widgetPaletteForPreview
import ru.uust.vr11.schedule.widget.widgetSmokeLayout

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetSmokePresetTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `smoke keeps both light and dark primary and secondary text readable`() {
        val size = DpSize(360.dp, 160.dp)
        for (theme in listOf(WidgetTheme.LIGHT, WidgetTheme.DARK)) {
            val settings = WidgetSettings(finish = WidgetFinish.FROSTED_SMOKE, smokeOpacity = 20, theme = theme)
            val palette = widgetPalette(settings, context)
            val skin = WidgetSkin.of(settings, palette)
            val layout = widgetSmokeLayout(size.width, skin, wide = true, hasData = true, nextLessons = 1, teacherMode = false)
            val frame = drawWidgetFrame(size, 1f, palette, skin, layout)
            for ((x, y) in listOf(28 to 27, 210 to 35, 33 to 115)) {
                val pixel = frame.getPixel(x, y)
                for (edge in listOf(AndroidColor.BLACK, AndroidColor.WHITE)) {
                    val background = ColorUtils.compositeColors(pixel, edge)
                    for (ink in listOf(palette.onSurface, palette.onSurfaceVariant)) {
                        val contrast = ColorUtils.calculateContrast(ink.toArgb(), background)
                        assertTrue("theme=$theme x=$x y=$y contrast=$contrast", contrast >= 4.5)
                    }
                }
            }
        }
    }

    @Test
    fun `preset shares preview colors but removes the heavy right foreground card`() {
        val settings = WidgetSettings(finish = WidgetFinish.FROSTED_SMOKE, theme = WidgetTheme.DARK)
        val preview = widgetPaletteForPreview(settings, context, dark = false, glass = GlassPresets.Crystal)
        val actual = widgetPalette(settings, context, glass = null)
        assertEquals(actual, preview)
        val skin = WidgetSkin.of(settings, actual)
        assertEquals(Color.Transparent, skin.cardFill)
        assertEquals(0.dp, skin.cardBorderWidth)
        val old = widgetPalette(settings.copy(finish = WidgetFinish.APP_THEME), context, GlassPresets.Crystal)
        assertTrue(old.background.alpha - actual.background.alpha >= 0.45f)
    }

    @Test
    fun `stored finish and both opacity values stay independent of app theme`() = runBlocking {
        val store = SettingsStore(context)
        val previousWidget = store.widgetSettingsOnce()
        val previousTheme = store.themeSettingsOnce()
        try {
            val chosen = WidgetSettings(backgroundOpacity = 80, finish = WidgetFinish.FROSTED_SMOKE, smokeOpacity = 40)
            store.saveWidgetSettings(chosen)
            store.setBackgroundOpacity(50)
            val loaded = SettingsStore(context).widgetSettingsOnce()
            assertEquals(WidgetFinish.FROSTED_SMOKE, loaded.finish)
            assertEquals(50, loaded.smokeOpacity)
            assertEquals(80, loaded.backgroundOpacity)
            assertEquals(previousTheme, store.themeSettingsOnce())
            store.saveWidgetSettings(loaded.copy(finish = WidgetFinish.APP_THEME))
            assertEquals(80, store.widgetSettingsOnce().visibleOpacity)
        } finally {
            store.saveWidgetSettings(previousWidget)
        }
    }
}
