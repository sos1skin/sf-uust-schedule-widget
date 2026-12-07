package ru.uust.vr11.schedule.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.data.ScheduleRepository

/**
 * Локальное обновление виджета **без сети**.
 *
 * Срабатывает на будильник, который [LessonAlarmScheduler] ставит на ближайшую
 * границу пары: к этому моменту расписание уже лежит в кэше, поэтому достаточно
 * взять его, пересчитать актуальную пару под текущее время и попросить Glance
 * перерисовать все экземпляры. Сетевого запроса здесь нет — иначе смысл терялся
 * бы: в 11:41 интернет может быть недоступен, а виджет обязан переключиться.
 *
 * Тот же приёмник восстанавливает цепочку после перезагрузки телефона
 * и обновления приложения: и там, и там будильники системы сбрасываются.
 */
class LessonBoundaryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in HANDLED_ACTIONS) return

        val appContext = context.applicationContext

        // goAsync продлевает жизнь процесса: onReceive должен вернуться быстро,
        // а перерисовка и чтение кэша — асинхронные.
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // Только кэш: никаких сетевых запросов.
                val data = ScheduleRepository(appContext).loadCached()

                WidgetUpdater.updateScheduleWidget(appContext)

                // Перерисовка выставит будильник сама, но после перезагрузки
                // экземпляров виджета может ещё не быть — ставим явно.
                LessonAlarmScheduler.scheduleNext(appContext, data)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            LessonAlarmScheduler.ACTION_LESSON_BOUNDARY,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
