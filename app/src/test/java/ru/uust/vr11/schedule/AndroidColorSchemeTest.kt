package ru.uust.vr11.schedule

import android.content.Context
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.uust.vr11.schedule.ui.theme.androidColorScheme
import ru.uust.vr11.schedule.ui.theme.contrastRatio
import ru.uust.vr11.schedule.ui.theme.glassColorScheme
import ru.uust.vr11.schedule.ui.theme.journalColorScheme

@RunWith(RobolectricTestRunner::class)
class AndroidColorSchemeTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    @Config(sdk = [33])
    fun `Material reads system colors and glass uses the matching action roles without dyeing its surfaces`() {
        for (dark in listOf(false, true)) {
            val expected = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            val material = androidColorScheme(context, dark)
            val glass = glassColorScheme(dark, material)
            val neutral = journalColorScheme(dark)

            assertEquals(expected.primary, material.primary)
            assertEquals(expected.surfaceContainer, material.surfaceContainer)
            assertEquals(expected.primary, glass.primary)
            assertEquals(expected.primaryContainer, glass.primaryContainer)
            assertEquals(expected.secondaryContainer, glass.secondaryContainer)
            assertEquals(neutral.background, glass.background)
            assertEquals(neutral.surface, glass.surface)
            assertNotEquals(neutral.primary, glass.primary)
            assertTrue(contrastRatio(glass.onPrimary, glass.primary) >= 4.5f) // Add widget
            assertTrue(contrastRatio(glass.onSecondaryContainer, glass.secondaryContainer) >= 4.5f) // Reset appearance
            assertTrue(contrastRatio(glass.onSurfaceVariant, glass.surfaceContainerHighest) >= 4.5f)
        }
    }

    @Test
    @Config(sdk = [28])
    fun `earlier Android falls back to neutral light and dark palettes`() {
        val light = androidColorScheme(context, false)
        val dark = androidColorScheme(context, true)
        assertEquals(journalColorScheme(false).primary, light.primary)
        assertEquals(journalColorScheme(true).primary, dark.primary)
        assertNotEquals(dark.background, light.background)
        assertFalse(light.primary.blue > light.primary.red + 0.02f)
    }
}
