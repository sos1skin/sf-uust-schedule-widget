package ru.uust.vr11.schedule.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import ru.uust.vr11.schedule.widget.ScheduleWidgetReceiver

internal enum class WidgetPinResult {
    REQUESTED,
    UNSUPPORTED,
    NOT_ACCEPTED,
    ERROR,
}

internal fun requestScheduleWidgetPin(context: Context): WidgetPinResult {
    val manager by lazy { context.getSystemService(AppWidgetManager::class.java) }
    return requestScheduleWidgetPin(
        isSupported = { manager?.isRequestPinAppWidgetSupported == true },
        request = {
            val provider = ComponentName(context, ScheduleWidgetReceiver::class.java)
            manager?.requestPinAppWidget(provider, null, null) == true
        },
    )
}

internal fun requestScheduleWidgetPin(
    isSupported: () -> Boolean,
    request: () -> Boolean,
): WidgetPinResult = try {
    when {
        !isSupported() -> WidgetPinResult.UNSUPPORTED
        request() -> WidgetPinResult.REQUESTED
        else -> WidgetPinResult.NOT_ACCEPTED
    }
} catch (_: RuntimeException) {
    // Некоторые лаунчеры отклоняют запрос исключением, даже если сообщают о поддержке.
    WidgetPinResult.ERROR
}
