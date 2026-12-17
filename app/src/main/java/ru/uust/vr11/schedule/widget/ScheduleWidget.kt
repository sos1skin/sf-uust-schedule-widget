package ru.uust.vr11.schedule.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity as actionStartActivityWithIntent
import androidx.glance.appwidget.provideContent
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ru.uust.vr11.schedule.MainActivity
import ru.uust.vr11.schedule.data.ActiveScheduleSource
import ru.uust.vr11.schedule.data.ScheduleMode
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.widget.teacher.buildTeacherWidgetState

/** Первый кадр виджета использует настройки и кэш выбранного источника, а не сеть. */
class ScheduleWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            // Самые маленькие ячейки: OxygenOS / ColorOS считают ячейку как ~56–60 dp,
            // поэтому 2 столбца там могут дать всего 110–120 dp по ширине.
            DpSize(56.dp, 56.dp),
            DpSize(80.dp, 80.dp),
            // 2×2 — одна колонка
            DpSize(90.dp, 90.dp),
            DpSize(110.dp, 110.dp),
            DpSize(140.dp, 140.dp),
            DpSize(180.dp, 110.dp),
            // Широкий формат: с этих размеров включается двухколоночная вёрстка
            DpSize(220.dp, 90.dp),
            DpSize(260.dp, 110.dp),
            DpSize(300.dp, 140.dp),
            // Широкая ячейка на экранах OnePlus / OxygenOS (4 столбца)
            DpSize(360.dp, 160.dp),
            // 4×3 и крупнее
            DpSize(250.dp, 180.dp),
            DpSize(250.dp, 260.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId): Unit = coroutineScope {
        val source = ActiveScheduleSource(context)
        val store = SettingsStore(context)
        val revision = WidgetUpdater.revision
        val initialRevision = revision.value
        val initial = loadPresentation(context, source, store)
        // update() не перезапускает уже активную сессию Glance. Подписка
        // перечитывает кэш и режим там же, в том числе на границе пары.
        val presentations = revision.dropWhile { it == initialRevision }
            .map { loadPresentation(context, source, store) }
            .stateIn(this, SharingStarted.WhileSubscribed(), initial)

        provideContent {
            val presentation by presentations.collectAsState()
            val openApp = if (presentation.state.teacherMode) openTeacherAction(context) else chooseGroupAction()
            ScheduleWidgetContent(
                state = presentation.state,
                refreshAction = refreshAction(),
                chooseGroupAction = openApp,
                context = context,
                glass = presentation.appearance.glass,
                openAppAction = openApp,
            )
        }
    }

    private suspend fun loadPresentation(
        context: Context,
        source: ActiveScheduleSource,
        store: SettingsStore,
    ): WidgetPresentation {
        val settings = store.widgetSettingsOnce()
        // Оформление читается из того же DataStore, что и тема приложения:
        // виджет и приложение не могут разойтись.
        val appearance = resolveWidgetAppearance(store.themeSettingsOnce())
        val snapshot = source.loadCached()
        val teacherMode = snapshot.mode == ScheduleMode.TEACHER

        if (snapshot.stale) {
            ScheduleUpdateWorker.enqueueOnce(context, keepExisting = teacherMode)
        }
        val state = when {
            teacherMode -> buildTeacherWidgetState(snapshot, settings)
            !snapshot.hasSelection -> WidgetUiState.noGroup(settings)
            else -> buildWidgetState(snapshot.name, snapshot.data, settings)
        }

        // Один будильник на активное расписание, без изменения логики звонков.
        LessonAlarmScheduler.scheduleNext(context, snapshot.data)

        return WidgetPresentation(state, appearance)
    }

    private data class WidgetPresentation(val state: WidgetUiState, val appearance: WidgetAppearance)

    @Composable
    private fun refreshAction(): Action = actionRunCallback<RefreshAction>()

    @Composable
    private fun chooseGroupAction(): Action = actionStartActivity<MainActivity>()

    @Composable
    private fun openTeacherAction(context: Context): Action = actionStartActivityWithIntent(
        Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_TEACHER_SCHEDULE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
}
