package ru.uust.vr11.schedule

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.uust.vr11.schedule.ui.theme.BlurredBackdrop

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlassBackdropCoordinatesTest {
    @Test
    fun `slice selects in root coordinates but draws at the local origin`() {
        val source = twoToneBackdrop()
        val destination = draw { scope ->
            source.drawSlice(scope, origin = Offset(13f, 9f), size = Size(4f, 4f), zoom = 0f, alpha = 1f)
        }

        assertEquals(Color.WHITE, destination.getPixel(1, 1))
        assertEquals(Color.TRANSPARENT, destination.getPixel(5, 1))
    }

    @Test
    fun `lens inset shifts only the local destination`() {
        val source = twoToneBackdrop()
        val destination = draw { scope ->
            source.drawSlice(
                scope, origin = Offset(1f, 5f), size = Size(4f, 4f), zoom = 0f, alpha = 1f,
                destination = Offset(2f, 3f),
            )
        }

        assertEquals(Color.TRANSPARENT, destination.getPixel(1, 2))
        assertEquals(Color.BLACK, destination.getPixel(3, 4))
    }

    private fun twoToneBackdrop(): BlurredBackdrop {
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        for (y in 0 until 20) {
            for (x in 0 until 20) bitmap.setPixel(x, y, if (x < 10) Color.BLACK else Color.WHITE)
        }
        return BlurredBackdrop(bitmap, scale = 1f)
    }

    private fun draw(content: (androidx.compose.ui.graphics.drawscope.DrawScope) -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap.asImageBitmap()), Size(8f, 8f)) {
            content(this)
        }
        return bitmap
    }
}
