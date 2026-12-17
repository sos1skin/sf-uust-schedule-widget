package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import ru.uust.vr11.schedule.data.ActiveScheduleSource

/** Кнопка ↻ в шапке виджета: тянем свежие данные и перерисовываем. */
class RefreshAction : ActionCallback {

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val result = ActiveScheduleSource(context).refresh(force = true)
        if (result.hasData) {
            WidgetUpdater.updateScheduleWidget(context)
        }
    }
}
