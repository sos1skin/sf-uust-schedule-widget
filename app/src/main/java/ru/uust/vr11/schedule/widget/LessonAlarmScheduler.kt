package ru.uust.vr11.schedule.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import ru.uust.vr11.schedule.domain.ScheduleTransitions
import ru.uust.vr11.schedule.model.ScheduleData
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Локальный будильник на ближайшую границу пары.
 *
 * WorkManager будит приложение раз в 3 часа — для смены пары это слишком редко:
 * в 11:41 виджет ещё полчаса показывал бы уже закончившееся занятие. Поэтому
 * после каждой отрисовки мы ставим точный будильник на ближайший момент, когда
 * картинка обязана измениться (начало пары, конец пары, полночь), и в этот момент
 * перерисовываем виджет **без сети** — данные уже лежат в кэше.
 *
 * Точные будильники с Android 12 требуют разрешения `SCHEDULE_EXACT_ALARM`
 * и проверки [AlarmManager.canScheduleExactAlarms]. Если разрешение не выдано,
 * молча откатываемся на неточный `setAndAllowWhileIdle`: он может сработать
 * на несколько минут позже, но приложение не падает и не теряет обновления.
 */
object LessonAlarmScheduler {

    /** Действие для [LessonBoundaryReceiver]. */
    const val ACTION_LESSON_BOUNDARY = "ru.uust.vr11.schedule.action.LESSON_BOUNDARY"

    /** Один и тот же запрос переиспользуется, поэтому новый будильник заменяет старый. */
    private const val REQUEST_CODE = 4711

    /**
     * Ставит будильник на ближайшую границу пары по данным [data].
     *
     * Вызывается при каждой отрисовке виджета: после обновления из сети, после
     * срабатывания самого будильника и после смены настроек. Если впереди ничего
     * нет или расписания ещё нет — будильник снимается.
     */
    fun scheduleNext(
        context: Context,
        data: ScheduleData?,
        now: LocalDateTime = LocalDateTime.now(),
    ) {
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = pendingIntent(appContext)

        val moment = data?.let { ScheduleTransitions.nextMoment(it, now) }
        if (moment == null) {
            manager.cancel(pendingIntent)
            return
        }

        val triggerAt = moment.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        runCatching {
            if (canScheduleExact(manager)) {
                // Точный будильник, который пробивается сквозь Doze.
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            } else {
                // Разрешение отозвано — система сама выберет удобный момент рядом.
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            }
        }
    }

    /** Снимает запланированное обновление (например, группа сброшена). */
    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(AlarmManager::class.java) ?: return
        manager.cancel(pendingIntent(appContext))
    }

    /**
     * Разрешены ли точные будильники.
     *
     * До Android 12 ограничения не было, поэтому там всегда `true`. Начиная с 14
     * разрешение по умолчанию не выдаётся, так что проверка обязательна —
     * без неё `setExactAndAllowWhileIdle` бросает `SecurityException`.
     */
    fun canScheduleExact(context: Context): Boolean {
        val manager = context.applicationContext
            .getSystemService(AlarmManager::class.java)
            ?: return false
        return canScheduleExact(manager)
    }

    private fun canScheduleExact(manager: AlarmManager): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { manager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, LessonBoundaryReceiver::class.java).apply {
            action = ACTION_LESSON_BOUNDARY
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
