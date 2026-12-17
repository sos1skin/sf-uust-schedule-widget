package ru.uust.vr11.schedule.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.data.ActiveScheduleSource

/** Точка входа AppWidgetProvider. */
class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget = ScheduleWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        ScheduleUpdateWorker.enqueuePeriodic(context)
        // Кэш читается с диска мгновенно, поэтому будильник можно поставить
        // сразу: если расписание уже загружено, виджет начнёт переключаться
        // по звонкам, не дожидаясь первой отрисовки.
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val data = ActiveScheduleSource(appContext).loadCached().data
                LessonAlarmScheduler.scheduleNext(appContext, data)
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetSystemColors.observe(context)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // Виджетов на рабочем столе больше нет — точные будильники не нужны.
        LessonAlarmScheduler.cancel(context)
    }
}
