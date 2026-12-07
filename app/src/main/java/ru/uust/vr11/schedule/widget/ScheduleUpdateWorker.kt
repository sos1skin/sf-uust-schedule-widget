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
import ru.uust.vr11.schedule.data.ScheduleRepository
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
        val repository = ScheduleRepository(applicationContext)
        val result = repository.refresh()

        return when {
            // Сеть недоступна — WorkManager повторит попытку позже.
            !result.fromNetwork -> Result.retry()
            // Данные обновились: перерисовываем все экземпляры виджета.
            result.data != null -> {
                WidgetUpdater.updateScheduleWidget(applicationContext)
                // Свежее расписание могло сдвинуть границы пар — переставляем
                // локальный будильник на ближайшую из них.
                LessonAlarmScheduler.scheduleNext(applicationContext, result.data)
                Result.success()
            }
            // Группа не выбрана — обновлять нечего.
            else -> Result.success()
        }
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
        fun enqueueOnce(context: Context) {
            val request = OneTimeWorkRequestBuilder<ScheduleUpdateWorker>()
                .setConstraints(networkConstraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
