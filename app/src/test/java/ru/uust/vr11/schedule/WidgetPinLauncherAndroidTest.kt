package ru.uust.vr11.schedule

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ru.uust.vr11.schedule.ui.WidgetPinResult
import ru.uust.vr11.schedule.ui.requestScheduleWidgetPin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetPinLauncherAndroidTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun androidEntryPointPassesRequestToSupportedLauncher() {
        shadowOf(AppWidgetManager.getInstance(context)).setRequestPinAppWidgetSupported(true)
        assertEquals(WidgetPinResult.REQUESTED, requestScheduleWidgetPin(context))
    }

    @Test
    fun androidEntryPointReportsLauncherWithoutSupport() {
        shadowOf(AppWidgetManager.getInstance(context)).setRequestPinAppWidgetSupported(false)
        assertEquals(WidgetPinResult.UNSUPPORTED, requestScheduleWidgetPin(context))
    }
}
