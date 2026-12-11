package ru.uust.vr11.schedule.ui.theme

import android.animation.ValueAnimator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Признак «в системе выключены анимации».
 *
 * Это единственная настройка доступности, которая напрямую меняет вид
 * интерфейса и при этом есть в публичном API Android: `ANIMATOR_DURATION_SCALE`,
 * выставленный в 0 (переключатель «Убрать анимации» в настройках разработчика и
 * в специальных возможностях). Раньше приложение её игнорировало: собственные
 * пружины проигрывались в полную силу, и человек, который попросил систему
 * убрать движение, получал его в приложении.
 *
 * Отдельного «уменьшить прозрачность» в Android нет — такого системного
 * переключателя платформа не предоставляет. Поэтому прозрачность не ветвится по
 * настройке, а сразу устроена так, чтобы не зависеть от неё: подписи на стекле
 * считаются от фактического фона (см. `readableOn` и `readableMuted`), а не
 * берутся белыми «по умолчанию». Это надёжнее ветки: контраст держится при любой
 * прозрачности, а не только при включённой настройке.
 *
 * Значение читается один раз на композицию и перечитывается при возврате в
 * приложение: переключатель находится в системных настройках, и человек уходит
 * туда и возвращается.
 *
 * @param reduceMotion `true` — движение в приложении нужно отключить
 */
@Immutable
data class MotionPreference(val reduceMotion: Boolean = false)

/** Текущее предпочтение движения. Вне [rememberMotionPreference] — анимации включены. */
val LocalMotionPreference = staticCompositionLocalOf { MotionPreference() }

/**
 * Читает системную настройку анимаций.
 *
 * `ValueAnimator.areAnimatorsEnabled()` доступен с Android 8 — это ровно наш
 * `minSdk`, поэтому обходных путей не нужно.
 *
 * Значение перечитывается при каждом возврате в приложение: переключатель живёт
 * в системных настройках, и человек уходит туда и возвращается. Однократного
 * чтения при старте мало — тогда включение «убрать анимации» подействовало бы
 * только после перезапуска.
 */
@Composable
fun rememberMotionPreference(): MotionPreference {
    var preference by remember {
        mutableStateOf(MotionPreference(reduceMotion = !ValueAnimator.areAnimatorsEnabled()))
    }

    LifecycleResumeEffect(Unit) {
        preference = MotionPreference(reduceMotion = !ValueAnimator.areAnimatorsEnabled())
        onPauseOrDispose { }
    }

    return preference
}

/**
 * Длительность анимации с учётом системной настройки.
 *
 * Заменяет голые числа в местах, где движение было зашито константой: при
 * выключенных анимациях длительность становится нулевой, и переход не
 * проигрывается, а сразу показывает конечное состояние.
 *
 * @param millis задуманная длительность
 * @param enabled выключено ли движение ещё и настройкой приложения
 */
@Composable
fun motionDuration(millis: Int, enabled: Boolean = true): Int {
    val preference = LocalMotionPreference.current
    return if (enabled && !preference.reduceMotion) millis else 0
}
