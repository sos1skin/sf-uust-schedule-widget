package ru.uust.vr11.schedule

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.ui.theme.BlurredBackdrop
import ru.uust.vr11.schedule.ui.theme.GlassBackdropFrame
import ru.uust.vr11.schedule.ui.theme.GlassBlurRadii
import ru.uust.vr11.schedule.ui.theme.refractionEdgeWidth
import ru.uust.vr11.schedule.ui.theme.shimmerStrength

@RunWith(RobolectricTestRunner::class)
class GlassOpticsTest {
    @Test
    fun eachBlurControlChangesOnlyItsRole() {
        val settings = GlassPresets.Crystal.withMasterBlur(0)
        assertEquals(GlassBlurRadii(0, 0, 0), GlassBlurRadii.from(settings, 3f))
        val button = GlassBlurRadii.from(settings.copy(cardBlur = 100), 3f)
        val panel = GlassBlurRadii.from(settings.copy(panelBlur = 100), 3f)
        val dialog = GlassBlurRadii.from(settings.copy(dialogBlur = 100), 3f)
        assertEquals(GlassBlurRadii(7, 0, 0), button)
        assertEquals(GlassBlurRadii(0, 7, 0), panel)
        assertEquals(GlassBlurRadii(0, 0, 12), dialog)
        assertEquals(
            GlassBlurRadii(0, 0, 0),
            GlassBlurRadii.from(settings.withMasterBlur(100).copy(blurEnabled = false), 3f),
        )
    }

    @Test
    fun frameRoutesControlsAndExcludesContent() {
        fun sample() = BlurredBackdrop(Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888), 6f)
        val button = sample()
        val panel = sample()
        val dialog = sample()
        val frame = GlassBackdropFrame(button, panel, dialog, Offset.Zero, Size(12f, 12f))
        assertSame(button, frame.forLevel(GlassLevel.BUTTON))
        assertSame(panel, frame.forLevel(GlassLevel.PANEL))
        assertSame(dialog, frame.forLevel(GlassLevel.DIALOG))
        assertNull(frame.forLevel(GlassLevel.CARD))
        assertNull(frame.forLevel(GlassLevel.ELEMENT))
    }

    @Test
    fun edgeAndShimmerUseTheirEntireRanges() {
        val settings = GlassPresets.Crystal
        assertEquals(0f, refractionEdgeWidth(100f, settings.copy(edgeThickness = 0)), 0f)
        assertEquals(18f, refractionEdgeWidth(100f, settings.copy(edgeThickness = 100)), 0.001f)
        val off = settings.copy(refractionEnabled = false, edgeThickness = 100, shimmer = 100)
        assertEquals(0f, refractionEdgeWidth(100f, off), 0f)
        assertEquals(0f, shimmerStrength(off), 0f)
        assertEquals(0.25f, shimmerStrength(settings.copy(shimmer = 25)), 0.001f)
        assertEquals(1f, shimmerStrength(settings.copy(shimmer = 100)), 0.001f)
    }
}
