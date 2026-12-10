package ru.uust.vr11.schedule

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.uust.vr11.schedule.ui.AppShell
import ru.uust.vr11.schedule.ui.SetupViewModel
import ru.uust.vr11.schedule.ui.theme.AppTheme
import ru.uust.vr11.schedule.ui.update.UpdateDialog
import ru.uust.vr11.schedule.ui.update.UpdateUiState
import ru.uust.vr11.schedule.ui.update.UpdateViewModel
import ru.uust.vr11.schedule.widget.ScheduleUpdateWorker
import ru.uust.vr11.schedule.widget.ScheduleWidgetReceiver

/**
 * Главный экран: выбор факультета и группы, предпросмотр расписания.
 *
 * Здесь же подключается проверка обновлений. Она живёт в отдельной
 * [UpdateViewModel] и запускается один раз в `init`, поэтому главный экран
 * рисуется сразу и ничего не ждёт.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: SetupViewModel by viewModels()
    private val updateViewModel: UpdateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Периодическое обновление раз в 3 часа (идемпотентно)
        ScheduleUpdateWorker.enqueuePeriodic(this)

        setContent {
            // Оформление читается из DataStore: смена темы не требует перезапуска,
            // а до первой эмиссии показывается Material 3 — как у существующих
            // пользователей, чтобы обновление не меняло интерфейс неожиданно.
            val themeState by viewModel.state.collectAsStateWithLifecycle()

            AppTheme(
                theme = themeState.themeSettings,
                darkTheme = isSystemInDarkTheme(),
            ) {
                Surface(
                    color = if (themeState.themeSettings.isGlass) {
                        Color.Transparent
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ) {
                    AppShell(
                        viewModel = viewModel,
                        onAddWidget = ::requestPinWidget,
                    )

                    UpdateHost(updateViewModel)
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

/**
 * Диалог обновления и одноразовые сообщения.
 *
 * Возврат из системных настроек разрешений отслеживается по `ON_RESUME`:
 * если пользователь выдал разрешение, установка продолжится с уже скачанного
 * файла, без повторной загрузки.
 */
@Composable
private fun UpdateHost(updateViewModel: UpdateViewModel) {
    val context = LocalContext.current
    val state by updateViewModel.state.collectAsStateWithLifecycle()
    val message by updateViewModel.messages.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateViewModel.onReturnedFromSettings()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Ошибки проверки показываем тостом один раз, а не в диалоге:
    // пользователь пришёл смотреть расписание, а не логи обновления.
    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            updateViewModel.consumeMessage()
        }
    }

    if (state !is UpdateUiState.Idle) {
        UpdateDialog(
            state = state,
            onDownload = updateViewModel::download,
            onPostpone = updateViewModel::postpone,
            onRetry = updateViewModel::retry,
            onOpenSettings = updateViewModel::openInstallPermissionSettings,
        )
    }
}
