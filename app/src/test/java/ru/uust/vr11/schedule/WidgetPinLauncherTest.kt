package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.uust.vr11.schedule.ui.WidgetPinResult
import ru.uust.vr11.schedule.ui.requestScheduleWidgetPin

class WidgetPinLauncherTest {

    @Test
    fun acceptedRequestIsNotReportedAsInstalled() {
        assertEquals(WidgetPinResult.REQUESTED, requestScheduleWidgetPin({ true }, { true }))
    }

    @Test
    fun rejectedRequestCanShowManualInstructions() {
        assertEquals(WidgetPinResult.NOT_ACCEPTED, requestScheduleWidgetPin({ true }, { false }))
    }

    @Test
    fun unsupportedLauncherIsNotAskedToPin() {
        assertEquals(WidgetPinResult.UNSUPPORTED, requestScheduleWidgetPin({ false }) {
            throw AssertionError("Should not call requestPinAppWidget")
        })
    }

    @Test
    fun launcherExceptionsCanShowManualInstructions() {
        assertEquals(WidgetPinResult.ERROR, requestScheduleWidgetPin({ true }) {
            throw SecurityException("Test launcher rejected pin")
        })
        assertEquals(WidgetPinResult.ERROR, requestScheduleWidgetPin({ error("Launcher unavailable") }, { true }))
    }
}
