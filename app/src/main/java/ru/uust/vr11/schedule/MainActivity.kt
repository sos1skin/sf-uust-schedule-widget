package ru.uust.vr11.schedule

import android.content.Intent
import android.os.Build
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import ru.uust.vr11.schedule.ui.AppShell
import ru.uust.vr11.schedule.ui.SetupViewModel
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.AppTheme
import ru.uust.vr11.schedule.ui.update.UpdateDialog
import ru.uust.vr11.schedule.ui.update.UpdateUiState
import ru.uust.vr11.schedule.ui.update.UpdateViewModel
import ru.uust.vr11.schedule.widget.ScheduleUpdateWorker
import ru.uust.vr11.schedule.widget.WidgetSystemColors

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
    private val openTeacherScheduleRequest = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            handleWidgetIntent(intent)
        } else {
            openTeacherScheduleRequest.intValue = savedInstanceState.getInt(STATE_TEACHER_WIDGET_REQUEST)
        }

        // Периодическое обновление раз в 3 часа (идемпотентно)
        ScheduleUpdateWorker.enqueuePeriodic(this)
        WidgetSystemColors.observe(this, refreshOnStart = true)

        // Стабильный поток темы не пересобирает весь экран при обновлении расписания.
        val initialTheme = viewModel.state.value.themeSettings
        val themeUpdates = viewModel.state.map { it.themeSettings }.distinctUntilChanged()
        setContent {
            val theme by themeUpdates.collectAsStateWithLifecycle(initialValue = initialTheme)
            val dark = isSystemInDarkTheme()
            AppTheme(theme = theme, darkTheme = dark) {
                val scheme = MaterialTheme.colorScheme
                val backdrop = AppGlassTheme.current?.backdrop
                val statusColor = (backdrop?.top ?: scheme.background).toArgb()
                val navColor = when {
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1 && !dark -> 0xFF151516.toInt()
                    else -> (backdrop?.bottom ?: scheme.surface).toArgb()
                }
                LaunchedEffect(statusColor, navColor, dark) {
                    window.statusBarColor = statusColor
                    window.navigationBarColor = navColor
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                            isAppearanceLightNavigationBars = !dark
                        }
                    }
                }
                Surface(
                    color = if (backdrop != null) Color.Transparent else scheme.background,
                    contentColor = scheme.onSurface,
                ) {
                    AppShell(
                        viewModel = viewModel,
                        openTeacherScheduleRequest = openTeacherScheduleRequest.intValue,
                    )

                    UpdateHost(updateViewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWidgetIntent(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(STATE_TEACHER_WIDGET_REQUEST, openTeacherScheduleRequest.intValue)
        super.onSaveInstanceState(outState)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent?.action == ACTION_OPEN_TEACHER_SCHEDULE) {
            openTeacherScheduleRequest.intValue++
        }
    }

    companion object {
        internal const val ACTION_OPEN_TEACHER_SCHEDULE = "ru.uust.vr11.schedule.OPEN_TEACHER_SCHEDULE"
        private const val STATE_TEACHER_WIDGET_REQUEST = "open_teacher_schedule_request"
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
