package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager

/**
 * Принудительное обновление всех экземпляров виджета на рабочем столе.
 * Используется сразу после смены группы, чтобы не ждать WorkManager.
 */
object WidgetUpdater {

    suspend fun updateScheduleWidget(context: Context) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        val widget = ScheduleWidget()

        runCatching {
            manager.getGlanceIds(ScheduleWidget::class.java)
        }.getOrDefault(emptyList()).forEach { glanceId ->
            runCatching { widget.update(appContext, glanceId) }
        }
    }
}
