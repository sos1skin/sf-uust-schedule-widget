package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** Точка входа AppWidgetProvider. */
class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget = ScheduleWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        ScheduleUpdateWorker.enqueuePeriodic(context)
    }
}
