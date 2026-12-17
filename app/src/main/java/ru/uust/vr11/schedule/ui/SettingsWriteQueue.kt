package ru.uust.vr11.schedule.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A touch gesture may replace its own pending save, but not a change to another setting category. */
internal class SettingsWriteQueue(
    private val scope: CoroutineScope,
    private val delayMs: Long = 120L,
    private val onSaved: suspend () -> Unit,
) {
    private var widgetWrite: Job? = null
    private var themeWrite: Job? = null

    val widgetPending: Boolean get() = widgetWrite?.isActive == true
    val themePending: Boolean get() = themeWrite?.isActive == true

    /** Called from the UI thread, as are reads of the pending flags. */
    fun saveWidget(persist: suspend () -> Unit): Job =
        replace(widgetWrite, false, persist).also { widgetWrite = it }

    fun saveTheme(flush: Boolean, persist: suspend () -> Unit): Job =
        replace(themeWrite, flush, persist).also { themeWrite = it }

    private fun replace(previous: Job?, flush: Boolean, persist: suspend () -> Unit): Job {
        previous?.cancel()
        return scope.launch {
            if (!flush) delay(delayMs)
            persist()
            onSaved()
        }
    }
}
