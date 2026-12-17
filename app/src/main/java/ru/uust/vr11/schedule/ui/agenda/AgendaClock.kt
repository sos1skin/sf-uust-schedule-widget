package ru.uust.vr11.schedule.ui.agenda

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/**
 * Расписание на экране пересчитывает «Сейчас» на минутных границах и
 * при возвращении в приложение. Фоновый таймер или запрос к вузу не нужны.
 */
@Composable
internal fun rememberAgendaClock(): State<LocalDateTime> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(LocalDateTime.now(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = LocalDateTime.now()
                delay(delayToNextAgendaMinute(System.currentTimeMillis()))
            }
        }
    }
}

internal fun delayToNextAgendaMinute(epochMillis: Long): Long = 60_000L - Math.floorMod(epochMillis, 60_000L)
