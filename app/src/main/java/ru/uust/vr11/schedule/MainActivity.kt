package ru.uust.vr11.schedule

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import ru.uust.vr11.schedule.ui.SetupScreen
import ru.uust.vr11.schedule.ui.SetupViewModel
import ru.uust.vr11.schedule.ui.theme.ScheduleTheme
import ru.uust.vr11.schedule.widget.ScheduleUpdateWorker
import ru.uust.vr11.schedule.widget.ScheduleWidgetReceiver

/**
 * Главный экран: выбор факультета и группы, предпросмотр расписания.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: SetupViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Периодическое обновление раз в 3 часа (идемпотентно)
        ScheduleUpdateWorker.enqueuePeriodic(this)

        setContent {
            ScheduleTheme {
                Surface {
                    SetupScreen(
                        viewModel = viewModel,
                        onAddWidget = ::requestPinWidget,
                    )
                }
            }
        }
    }

    private fun requestPinWidget() {
        val manager = getSystemService(AppWidgetManager::class.java) ?: return
        val provider = ComponentName(this, ScheduleWidgetReceiver::class.java)
        if (manager.isRequestPinAppWidgetSupported) {
            manager.requestPinAppWidget(provider, null, null)
        }
    }
}
