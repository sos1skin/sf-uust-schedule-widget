package ru.uust.vr11.schedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.GlanceId
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.WidgetFinish
import ru.uust.vr11.schedule.model.WidgetSettings
import ru.uust.vr11.schedule.model.WidgetTheme
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.glass.LightDirection
import ru.uust.vr11.schedule.widget.ScheduleWidgetContent
import ru.uust.vr11.schedule.widget.WidgetUiState
import ru.uust.vr11.schedule.widget.widgetPalette
import java.time.LocalTime
import kotlin.math.abs

/** Проверяем не дерево Glance, а Android View после применения отправляемых RemoteViews. */
@OptIn(ExperimentalGlanceApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w360dp-h160dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetRemoteViewsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `host applies the requested text color and single 50 percent material fill`() = runBlocking {
        for (mode in listOf(WidgetTheme.LIGHT, WidgetTheme.DARK)) {
            val settings = WidgetSettings(theme = mode, backgroundOpacity = 50)
            val palette = widgetPalette(settings, context)
            val result = render(settings)
            assertEquals(palette.onSurface.toArgb(), result.color)
            val pixel = result.image.getPixel(88, 100)
            val expected = ColorUtils.compositeColors(palette.background.toArgb(), WALL)
            for (shift in listOf(0, 8, 16)) {
                assertTrue(abs((pixel ushr shift and 255) - (expected ushr shift and 255)) <= 3)
            }
        }
    }

    @Test
    fun `changing the light direction reaches the actual RemoteViews host`() = runBlocking {
        val settings = WidgetSettings(theme = WidgetTheme.DARK)
        val glass = GlassPresets.Crystal.copy(lightingEnabled = true, highlight = 80)
        val fromTop = render(settings, glass.copy(lightDirection = LightDirection.TOP_LEFT))
        val fromBottom = render(settings, glass.copy(lightDirection = LightDirection.BOTTOM_RIGHT))
        assertEquals(fromTop.color, fromBottom.color)
        assertFalse(fromTop.image.sameAs(fromBottom.image))
    }

    @Test
    fun `smoke lets the actual host background show without filling the right card`() = runBlocking {
        val smoke = WidgetSettings(theme = WidgetTheme.DARK, finish = WidgetFinish.FROSTED_SMOKE)
        fun reveal(black: Bitmap, white: Bitmap, x: Int, y: Int): Int =
            (white.getPixel(x, y) and 0xff) - (black.getPixel(x, y) and 0xff)
        val ink = widgetPalette(smoke, context).onSurface.toArgb()
        val black = render(smoke, wallpaper = android.graphics.Color.BLACK)
        val white = render(smoke, wallpaper = android.graphics.Color.WHITE)

        assertEquals(ink, black.color)
        assertEquals(ink, white.color)
        assertTrue(ColorUtils.calculateContrast(ink, white.image.getPixel(84, 85)) >= 4.5)
        val openRight = reveal(black.image, white.image, 300, 125)
        val underText = reveal(black.image, white.image, 84, 85)
        assertTrue("wallpaper transmission at right=$openRight, at text=$underText", openRight > underText + 25)
        assertTrue(openRight in 140..170)

        val dense = smoke.withVisibleOpacity(80)
        val denseBlack = render(dense, wallpaper = android.graphics.Color.BLACK)
        val denseWhite = render(dense, wallpaper = android.graphics.Color.WHITE)
        assertTrue(reveal(denseBlack.image, denseWhite.image, 300, 125) < openRight - 70)
    }

    private suspend fun render(
        settings: WidgetSettings,
        glass: GlassSettings? = null,
        wallpaper: Int = WALL,
    ): Rendered {
        val remoteViews = object : GlanceAppWidget() {
            override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
                val open = actionStartActivity<MainActivity>()
                ScheduleWidgetContent(state(settings), open, open, context, glass)
            }
        }.compose(context, size = DpSize(360.dp, 160.dp))
        val host = FrameLayout(context)
        host.addView(remoteViews.apply(context, host), FrameLayout.LayoutParams(-1, -1))
        val exact = View.MeasureSpec.EXACTLY
        host.measure(View.MeasureSpec.makeMeasureSpec(360, exact), View.MeasureSpec.makeMeasureSpec(160, exact))
        host.layout(0, 0, 360, 160)
        val image = Bitmap.createBitmap(360, 160, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        canvas.drawColor(wallpaper)
        host.draw(canvas)
        val subject = host.tree().filterIsInstance<TextView>().first { it.text.toString() == "Физика" }
        return Rendered(image, subject.currentTextColor)
    }

    private fun View.tree(): Sequence<View> = sequence {
        yield(this@tree)
        if (this@tree is ViewGroup) {
            for (index in 0 until childCount) yieldAll(getChildAt(index).tree())
        }
    }

    private fun state(settings: WidgetSettings) = WidgetUiState(
        groupName = "Тест-01", shortDayLabel = "Пн", dayLabel = "Понедельник",
        statusLabel = "Сегодня", isToday = true, relativeDayLabel = "Сегодня",
        ongoing = true, hasData = true, highlightIndex = 0, pastIndexes = emptySet(), settings = settings,
        lessons = listOf(Lesson(
            "1", "Лек", "101", "10:00 – 11:35", "Физика", "",
            LocalTime.of(10, 0), LocalTime.of(11, 35),
        )),
    )

    private data class Rendered(val image: Bitmap, val color: Int)

    private companion object {
        const val WALL = 0xFF364D62.toInt()
    }
}
