package ru.uust.vr11.schedule.model.glass

/**
 * Тип стеклянного материала.
 *
 * Каждый вариант — не только «набор параметров по умолчанию», но и собственный
 * характер отрисовки (см. [GlassPresets]): Crystal почти не матирует фон, Frosted
 * наоборот сильно его размывает и подмешивает молочный слой, Lite оставляет
 * только тонкую вуаль, Prism добавляет перламутровые переливы.
 */
enum class GlassMaterial {
    CRYSTAL,
    FROSTED,
    LITE,
    PRISM,
}

/** Откуда «падает свет»: от этого зависит положение блика и rim-подсветки. */
enum class LightDirection {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    TOP,
    BOTTOM,
    ;

    /** Направление по X: -1 влево, +1 вправо, 0 — по центру. */
    val x: Float
        get() = when (this) {
            TOP_LEFT, BOTTOM_LEFT -> -1f
            TOP_RIGHT, BOTTOM_RIGHT -> 1f
            TOP, BOTTOM -> 0f
        }

    /** Направление по Y: -1 вверх, +1 вниз. */
    val y: Float
        get() = when (this) {
            TOP_LEFT, TOP_RIGHT, TOP -> -1f
            BOTTOM_LEFT, BOTTOM_RIGHT, BOTTOM -> 1f
        }
}

/**
 * Роль элемента в интерфейсе. У каждой роли свои прозрачность, размытие и
 * скругление — именно это позволяет менять вид всех карточек одной настройкой,
 * не трогая десятки экранов.
 *
 * Роли делятся на два слоя, и это деление не косметическое (см. [isFunctional]).
 */
enum class GlassLevel {
    /** Карточка занятия, строка списка, плитка. */
    CARD,

    /** Верхняя и нижняя панели, панель навигации. */
    PANEL,

    /** Кнопки и чипы. */
    BUTTON,

    /** Мелкие элементы: бейджи, переключатели, индикаторы. */
    ELEMENT,

    /** Диалог и всплывающее окно. */
    DIALOG;

    /**
     * Лежит ли элемент в функциональном слое.
     *
     * Материал Liquid Glass существует ровно для одного: отделить управление и
     * навигацию от содержимого. Панели, диалоги и кнопки плавают **над**
     * контентом, и им можно размывать фон под собой. Карточка занятия, строка
     * списка и плитка — это и есть контент: стекло в нём создаёт вторую
     * иерархию поверх первой, и человек перестаёт понимать, что нажимается, а
     * что просто читается. Поэтому контентные роли рисуются обычным, не
     * размывающим материалом: тонированная подложка, градиент и кромка — без
     * копии фона и без преломления.
     *
     * Это правило Apple формулирует прямо: «Don't use Liquid Glass in the
     * content layer».
     */
    val isFunctional: Boolean
        get() = when (this) {
            PANEL, DIALOG, BUTTON -> true
            CARD, ELEMENT -> false
        }
}

/**
 * Все настраиваемые параметры оформления Liquid Glass.
 *
 * Модель намеренно не зависит ни от Compose, ни от Android: её читает и
 * Compose-интерфейс, и Jetpack Glance (через `WidgetPalette`), и unit-тесты.
 * Цвета хранятся как `Long` в формате `0xAARRGGBB` — так они без потерь
 * переживают запись в DataStore и разбор JSON.
 *
 * Процентные значения — целые 0..100, геометрия — в dp.
 */
data class GlassSettings(
    /** Тип материала, выбранный пользователем последним. */
    val material: GlassMaterial = GlassMaterial.CRYSTAL,

    // ---- Прозрачность (0..100, больше — прозрачнее) ----

    /**
     * Общий уровень прозрачности.
     *
     * Это мастер-значение: ползунок «Общая» записывает его сразу во все
     * уровни ниже, поэтому не приходится двигать четыре ползунка подряд.
     * Сама отрисовка берёт значения уровней — иначе общий и частный
     * параметры складывались бы и предсказуемость терялась.
     */
    val transparency: Int = 55,
    val cardTransparency: Int = 45,
    val panelTransparency: Int = 60,
    val buttonTransparency: Int = 40,
    val elementTransparency: Int = 30,

    // ---- Размытие ----
    /** Полное отключение размытия — один переключатель на все элементы. */
    val blurEnabled: Boolean = true,

    /** Общая сила размытия: мастер-значение для трёх уровней ниже. */
    val blur: Int = 55,
    val cardBlur: Int = 45,
    val panelBlur: Int = 65,
    val dialogBlur: Int = 75,

    // ---- Преломление ----
    val refractionEnabled: Boolean = true,
    val refraction: Int = 40,
    /** Выраженность краёв стекла — толщина оптической кромки. */
    val edgeThickness: Int = 50,
    /** Искажение картинки под стеклом. */
    val distortion: Int = 25,
    /** Интенсивность световых переливов. */
    val shimmer: Int = 35,

    // ---- Подсветка ----
    val lightingEnabled: Boolean = true,
    val highlight: Int = 45,
    val rimLight: Int = 55,
    val lightDirection: LightDirection = LightDirection.TOP_LEFT,
    val lightColor: Long = 0xFFFFFFFF,
    val reflection: Int = 35,
    val highlightSoftness: Int = 50,

    // ---- Цвет ----
    val tint: Long = 0xFFE8E6E1,
    val cardTint: Long = 0xFFF5F3EE,
    val panelTint: Long = 0xFFEEECE7,
    val tintSaturation: Int = 6,
    val tintStrength: Int = 14,

    // ---- Геометрия ----
    val cardCorner: Int = 20,
    val buttonCorner: Int = 16,
    val panelCorner: Int = 26,
    val borderWidth: Int = 1,
    val borderOpacity: Int = 30,
    val outerGlow: Int = 25,

    // ---- Анимации ----
    val animations: Boolean = true,
) {

    /**
     * Приводит все значения в допустимые диапазоны.
     *
     * Вызывается при разборе JSON и при вводе с ползунков: в DataStore и в
     * отрисовку не должно попасть значение вне диапазона, иначе градиенты
     * получают отрицательные радиусы и приложение падает.
     */
    fun clamped(): GlassSettings = copy(
        transparency = transparency.pct(),
        cardTransparency = cardTransparency.pct(),
        panelTransparency = panelTransparency.pct(),
        buttonTransparency = buttonTransparency.pct(),
        elementTransparency = elementTransparency.pct(),
        blur = blur.pct(),
        cardBlur = cardBlur.pct(),
        panelBlur = panelBlur.pct(),
        dialogBlur = dialogBlur.pct(),
        refraction = refraction.pct(),
        edgeThickness = edgeThickness.pct(),
        distortion = distortion.pct(),
        shimmer = shimmer.pct(),
        highlight = highlight.pct(),
        rimLight = rimLight.pct(),
        reflection = reflection.pct(),
        highlightSoftness = highlightSoftness.pct(),
        tintSaturation = tintSaturation.pct(),
        tintStrength = tintStrength.pct(),
        cardCorner = cardCorner.coerceIn(CORNER_MIN, CORNER_MAX),
        buttonCorner = buttonCorner.coerceIn(CORNER_MIN, CORNER_MAX),
        panelCorner = panelCorner.coerceIn(CORNER_MIN, CORNER_MAX),
        borderWidth = borderWidth.coerceIn(BORDER_MIN, BORDER_MAX),
        borderOpacity = borderOpacity.pct(),
        outerGlow = outerGlow.pct(),
    )

    /**
     * Записывает общую прозрачность во все уровни сразу.
     *
     * Так ведёт себя мастер-ползунок: пользователь один раз задаёт «насколько
     * прозрачно всё», а потом при желании правит отдельные уровни.
     */
    fun withMasterTransparency(value: Int): GlassSettings {
        val level = value.pct()
        return copy(
            transparency = level,
            cardTransparency = level,
            panelTransparency = level,
            buttonTransparency = level,
            elementTransparency = level,
        )
    }

    /** Записывает общую силу размытия во все уровни сразу. */
    fun withMasterBlur(value: Int): GlassSettings {
        val level = value.pct()
        return copy(
            blur = level,
            cardBlur = level,
            panelBlur = level,
            dialogBlur = level,
        )
    }

    // ---- Производные значения: одинаковы для Compose и Glance ----

    /** Прозрачность фона элемента 0f..1f: 1f — полностью прозрачный. */
    fun transparencyFor(level: GlassLevel): Float = when (level) {
        GlassLevel.CARD -> cardTransparency
        GlassLevel.PANEL -> panelTransparency
        GlassLevel.BUTTON -> buttonTransparency
        GlassLevel.ELEMENT -> elementTransparency
        GlassLevel.DIALOG -> panelTransparency
    }.alpha()

    /** Радиус размытия фона под элементом в dp. 0 — размытие выключено. */
    fun blurRadiusFor(level: GlassLevel): Int {
        if (!blurEnabled) return 0
        val percent = when (level) {
            GlassLevel.CARD -> cardBlur
            GlassLevel.PANEL -> panelBlur
            GlassLevel.BUTTON -> cardBlur
            GlassLevel.ELEMENT -> cardBlur
            GlassLevel.DIALOG -> dialogBlur
        }
        val max = if (level == GlassLevel.DIALOG) DIALOG_BLUR_MAX_DP else CARD_BLUR_MAX_DP
        return percent * max / 100
    }

    /** Скругление элемента роли в dp. */
    fun cornerFor(level: GlassLevel): Int = when (level) {
        GlassLevel.CARD -> cardCorner
        GlassLevel.PANEL -> panelCorner
        GlassLevel.BUTTON -> buttonCorner
        GlassLevel.ELEMENT -> buttonCorner
        GlassLevel.DIALOG -> panelCorner
    }

    /** Оттенок конкретного элемента: у карточек и панелей он свой. */
    fun tintFor(level: GlassLevel): Long = when (level) {
        GlassLevel.CARD -> cardTint
        GlassLevel.PANEL -> panelTint
        GlassLevel.DIALOG -> panelTint
        GlassLevel.BUTTON -> tint
        GlassLevel.ELEMENT -> tint
    }

    /** Насколько сильно подмешивать оттенок: 0f..1f. */
    val tintAmount: Float get() = tintStrength / 100f

    /** Доля оптической кромки у края стекла 0f..1f. */
    val edgeFactor: Float get() = if (refractionEnabled) edgeThickness / 100f else 0f

    /** Общая интенсивность преломления 0f..1f. */
    val refractionFactor: Float get() = if (refractionEnabled) refraction / 100f else 0f

    /** Насколько сильно сдвигать и масштабировать преломлённый слой 0f..1f. */
    val distortionFactor: Float get() = if (refractionEnabled) distortion / 100f else 0f

    companion object {
        const val PCT_MIN = 0
        const val PCT_MAX = 100

        const val CORNER_MIN = 0
        const val CORNER_MAX = 40

        const val BORDER_MIN = 0
        const val BORDER_MAX = 6

        /** Потолок размытия фона под диалогом. */
        const val DIALOG_BLUR_MAX_DP = 24

        /** Потолок размытия фона под карточкой: выше начинаются просадки FPS. */
        const val CARD_BLUR_MAX_DP = 14

        private fun Int.pct(): Int = coerceIn(PCT_MIN, PCT_MAX)

        private fun Int.alpha(): Float = (this / 100f).coerceIn(0f, 1f)
    }
}