package ru.uust.vr11.schedule.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Лёгкий тактильный отклик на нажатие.
 *
 * Возвращает функцию без аргументов: оборачиваем ею `onClick`/`onValueChange`
 * интерактивных элементов, чтобы вибрация была одинаковой по всему приложению.
 * [HapticFeedbackType.TextHandleMove] — самый деликатный из доступных типов,
 * он не раздражает при частых нажатиях вроде перетаскивания ползунка.
 */
@Composable
fun rememberHapticTap(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(haptics)
    return {
        current.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}
