package ru.uust.vr11.schedule.ui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Тактильный отклик приложения поверх «сырого» [View].
 *
 * Compose-овский `LocalHapticFeedback` на большинстве прошивок сводится к тем же
 * двум константам, но через него нельзя выбрать тип. Прямой вызов
 * [View.performHapticFeedback] даёт предсказуемый результат на современных
 * линейных вибромоторах: [HapticFeedbackConstants.CONTEXT_CLICK] — короткий
 * «клик» нажатия, [HapticFeedbackConstants.CLOCK_TICK] — ещё более лёгкий тик,
 * который приятно ощущается серией при ведении ползунка.
 */
class Haptics internal constructor(private val view: View) {

    /** Нажатие: кнопки, чипы, строки списков, переключатели. */
    fun click() {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    /** Смена ступени ползунка — лёгкий механический «щелчок». */
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

/** Хелпер для экранов: один экземпляр на композицию. */
@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
