package ru.uust.vr11.schedule.model

/** Цветовая тема виджета. */
enum class WidgetTheme {
    /** Material You: цвета подстраиваются под обои и системную тему. */
    SYSTEM,
    DARK,
    LIGHT,
}

/** Отделка рабочего стола не меняет тему экранов приложения. */
enum class WidgetFinish { APP_THEME, FROSTED_SMOKE }

/**
 * Настройки внешнего вида виджета, которые пользователь меняет на главном экране.
 * Хранятся в DataStore, читаются виджетом при каждой отрисовке.
 */
data class WidgetSettings(
    /** Скругление углов: 0 dp — острые, 28 dp — сильно скруглённые. */
    val cornerRadius: Int = 16,
    /** Прозрачность фона в процентах: 20 — «стекло», 100 — непрозрачный. */
    val backgroundOpacity: Int = 100,
    val theme: WidgetTheme = WidgetTheme.SYSTEM,
    /** Показывать ФИО преподавателя. */
    val showTeacher: Boolean = true,
    /** Показывать номера пар («1.», «2.»). */
    val showLessonNumbers: Boolean = false,
    val finish: WidgetFinish = WidgetFinish.APP_THEME,
    val smokeOpacity: Int = SMOKE_DEFAULT_OPACITY,
) {
    /** Слайдер относится только к выбранному профилю. */
    val visibleOpacity: Int
        get() = if (finish == WidgetFinish.FROSTED_SMOKE) smokeOpacity else backgroundOpacity

    fun withVisibleOpacity(value: Int): WidgetSettings =
        if (finish == WidgetFinish.FROSTED_SMOKE) copy(smokeOpacity = snapOpacity(value))
        else copy(backgroundOpacity = snapOpacity(value))

    /**
     * Скругление внутренних карточек — 3/4 от внешнего радиуса, без верхнего предела:
     * так внутренний и внешний контуры остаются концентричными при любом значении
     * вплоть до [CORNER_MAX].
     */
    val cardCornerRadius: Int
        get() = cornerRadius * 3 / 4

    /** Коэффициент непрозрачности 0.2…1.0. */
    val opacityFactor: Float
        get() = backgroundOpacity.coerceIn(20, 100) / 100f

    companion object {
        const val CORNER_MIN = 0
        const val CORNER_MAX = 28
        const val CORNER_STEP = 1

        const val OPACITY_MIN = 20
        const val OPACITY_MAX = 100
        const val OPACITY_STEP = 10
        const val SMOKE_DEFAULT_OPACITY = 40

        /** Допустимые значения ползунка скругления: 0, 1, 2 … 28. */
        val CORNER_VALUES: List<Int> =
            (CORNER_MIN..CORNER_MAX step CORNER_STEP).toList()

        /** Допустимые значения ползунка прозрачности: 20, 30 … 100. */
        val OPACITY_VALUES: List<Int> =
            (OPACITY_MIN..OPACITY_MAX step OPACITY_STEP).toList()

        /** Приводит произвольное значение к ближайшей допустимой ступени. */
        fun snapCorner(value: Int): Int = snap(value, CORNER_VALUES)
        fun snapOpacity(value: Int): Int = snap(value, OPACITY_VALUES)

        private fun snap(value: Int, allowed: List<Int>): Int =
            allowed.minByOrNull { kotlin.math.abs(it - value) } ?: allowed.first()
    }
}
