package ru.uust.vr11.schedule.widget

import android.app.WallpaperManager
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.MainThread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.model.WidgetSettings

/**
 * Уже отправленные RemoteViews содержат готовые цвета и Bitmap. Когда Android
 * меняет тему или палитру, заново отправляем их в лаунчер. Отслеживаем только
 * сигнал о смене цвета, а не изображение обоев; запросов расписания здесь нет.
 */
internal object WidgetSystemColors {
    private var watcher: Watcher? = null

    @MainThread
    fun observe(context: Context, refreshOnStart: Boolean = false) {
        if (watcher != null) return
        val app = context.applicationContext
        val active = Watcher(app)
        watcher = active
        app.registerComponentCallbacks(active)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                WallpaperManager.getInstance(app).addOnColorsChangedListener(
                    { _, which -> if (which and WallpaperManager.FLAG_SYSTEM != 0) active.invalidate() },
                    Handler(Looper.getMainLooper()),
                )
            }
        }
        if (refreshOnStart) active.invalidate()
    }

    private class Watcher(private val context: Context) : ComponentCallbacks {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private var pending: Job? = null
        private var appearance = snapshot()

        private fun snapshot() =
            widgetPalette(WidgetSettings(), context) to context.resources.configuration.densityDpi

        override fun onConfigurationChanged(newConfig: Configuration) {
            val next = snapshot()
            if (appearance != next) {
                appearance = next
                invalidate()
            }
        }

        override fun onLowMemory() = Unit

        fun invalidate() {
            pending?.cancel()
            pending = scope.launch {
                // Обои и системные цвета могут быть двумя событиями подряд.
                delay(250L)
                WidgetUpdater.updateScheduleWidget(context)
            }
        }
    }
}
