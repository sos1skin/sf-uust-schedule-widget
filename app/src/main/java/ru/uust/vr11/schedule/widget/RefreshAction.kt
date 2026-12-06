package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import ru.uust.vr11.schedule.data.ScheduleRepository

/** Кнопка ↻ в шапке виджета: тянем свежие данные и перерисовываем. */
class RefreshAction : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val result = ScheduleRepository(context).refresh()
        if (result.data != null) {
            ScheduleWidget().update(context, glanceId)
        }
    }
}
