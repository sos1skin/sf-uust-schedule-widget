package ru.uust.vr11.schedule

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.ui.SettingsWriteQueue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsWriteQueueTest {

    @Test
    fun rapidSlidersAndThemeChangeCommitLatestValuesInBothCategories() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings = SettingsStore(context)
        val originalWidget = settings.widgetSettingsOnce()
        val originalTheme = settings.themeSettingsOnce()
        var redraws = 0
        val queue = SettingsWriteQueue(this, delayMs = 30L) { redraws++ }

        val obsoleteWidget = queue.saveWidget { settings.saveWidgetSettings(originalWidget.copy(cornerRadius = 2)) }
        val obsoleteTheme = queue.saveTheme(flush = false) {
            settings.saveThemeSettings(originalTheme.copy(mode = AppThemeMode.MATERIAL3))
        }
        val widget = originalWidget.copy(cornerRadius = 23, showTeacher = false)
        val lastWidget = queue.saveWidget { settings.saveWidgetSettings(widget) }
        val theme = originalTheme.copy(mode = AppThemeMode.LIQUID_GLASS).normalized()
        val lastTheme = queue.saveTheme(flush = true) { settings.saveThemeSettings(theme) }
        joinAll(obsoleteWidget, obsoleteTheme, lastWidget, lastTheme)

        assertEquals(widget, settings.widgetSettings.first())
        assertEquals(theme, settings.themeSettings.first())
        assertEquals(2, redraws)
        assertFalse(queue.widgetPending)
        assertFalse(queue.themePending)
    }
}
