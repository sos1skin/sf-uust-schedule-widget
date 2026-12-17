package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Принудительное обновление всех экземпляров виджета на рабочем столе.
 *
 * Используется сразу после смены группы, настроек и оформления, чтобы не ждать
 * WorkManager: пользователь меняет ползунок и ждёт, что рабочий стол отзовётся
 * на это же движение.
 */
object WidgetUpdater {
    private val redraws = MutableStateFlow(0L)
    internal val revision = redraws.asStateFlow()

    /**
     * Перерисовывает все экземпляры [ScheduleWidget].
     *
     * Ошибки гасятся намеренно: виджет на рабочем столе не должен ронять
     * приложение, если конкретная прошивка не отдала список экземпляров.
     */
    suspend fun updateScheduleWidget(context: Context) {
        redraws.update { it + 1L }
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        val widget = ScheduleWidget()

        val ids = runCatching {
            manager.getGlanceIds(ScheduleWidget::class.java)
        }.getOrDefault(emptyList())

        ids.forEach { glanceId ->
            runCatching { widget.update(appContext, glanceId) }
        }
    }
}