package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import ru.uust.vr11.schedule.data.ScheduleRepository

/** Точка входа AppWidgetProvider. */
class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget = ScheduleWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        ScheduleUpdateWorker.enqueuePeriodic(context)
        // Кэш читается с диска мгновенно, поэтому будильник можно поставить
        // сразу: если расписание уже загружено, виджет начнёт переключаться
        // по звонкам, не дожидаясь первой отрисовки.
        LessonAlarmScheduler.scheduleNext(
            context,
            ScheduleRepository(context).loadCached(),
        )
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // Виджетов на рабочем столе больше нет — точные будильники не нужны.
        LessonAlarmScheduler.cancel(context)
    }
}
