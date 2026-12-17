package ru.uust.vr11.schedule.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ru.uust.vr11.schedule.data.ActiveScheduleSource
import java.util.concurrent.TimeUnit

/**
 * Фоновое обновление кэша расписания: периодически раз в 3 часа
 * и разово — по кнопке ↻ или когда кэш устарел.
 */
class ScheduleUpdateWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val source = ActiveScheduleSource(applicationContext)
        val result = source.refresh()
        if (result.hasData && (!result.retry || result.showPartial)) {
            WidgetUpdater.updateScheduleWidget(applicationContext)
            // Пока шла загрузка, источник мог смениться. Не ставим звонок от
            // старой группы или другого преподавателя поверх нового расписания.
            LessonAlarmScheduler.scheduleNext(applicationContext, source.loadCached().data)
        }
        return if (result.retry) Result.retry() else Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "schedule_periodic_update"
        private const val ONE_TIME_WORK_NAME = "schedule_one_time_update"

        private val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        /** Периодическое обновление каждые 3 часа. Повторный вызов не создаёт дубликат. */
        fun enqueuePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<ScheduleUpdateWorker>(3, TimeUnit.HOURS)
                .setConstraints(networkConstraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        /** Немедленное обновление: ручная кнопка или устаревший кэш. */
        fun enqueueOnce(context: Context, keepExisting: Boolean = false) {
            val request = OneTimeWorkRequestBuilder<ScheduleUpdateWorker>()
                .setConstraints(networkConstraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                if (keepExisting) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
