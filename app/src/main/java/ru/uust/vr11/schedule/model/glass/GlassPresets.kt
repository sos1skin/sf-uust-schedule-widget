package ru.uust.vr11.schedule.model.glass

/**
 * Пользовательский профиль оформления: имя + полный набор параметров стекла.
 *
 * @param id стабильный идентификатор; у встроенных профилей совпадает с именем
 *   материала (`crystal`, `frosted`, `lite`, `prism`), у пользовательских —
 *   произвольная строка, которая никогда не переиспользуется
 * @param name отображаемое название, его пользователь может изменить
 * @param builtIn встроенный профиль: его параметры можно править локально,
 *   но удалить сам профиль нельзя
 * @param settings сами параметры
 */
data class GlassProfile(
    val id: String,
    val name: String,
    val builtIn: Boolean = false,
    val settings: GlassSettings,
)

/**
 * Готовые профили Liquid Glass.
 *
 * Каждый профиль — законченный характер материала, а не просто набор чисел:
 * Crystal почти не матирует фон и живёт за счёт кромки и бликов; Frosted
 * сильно размывает и подмешивает молочный слой; Lite оставляет лёгкую вуаль;
 * Prism добавляет перламутровые переливы и заметное преломление.
 *
 * Общая настройка — прозрачность 0..100, где больше значит прозрачнее. Плёнка
 * стекла в интерфейсе рисуется как почти бесцветная (см. `GlassModifier`), а
 * оттенок материала задаёт лишь характер, поэтому в заводских профилях
 * насыщенность держится низкой: цветное «молочное» стекло читается как
 * пластик, а не как стекло.
 */
object GlassPresets {

    /** Прозрачное стекло с выраженными бликами и тонкой оптической кромкой. */
    val Crystal = GlassSettings(
        material = GlassMaterial.CRYSTAL,
        transparency = 78,
        cardTransparency = 73,
        panelTransparency = 82,
        buttonTransparency = 66,
        elementTransparency = 60,

        blurEnabled = true,
        blur = 40,
        cardBlur = 32,
        panelBlur = 55,
        dialogBlur = 60,

        refractionEnabled = true,
        refraction = 55,
        edgeThickness = 30,
        distortion = 30,
        shimmer = 45,

        lightingEnabled = true,
        highlight = 62,
        rimLight = 70,
        lightDirection = LightDirection.TOP_LEFT,
        lightColor = 0xFFFFFFFF,
        reflection = 50,
        highlightSoftness = 40,

        // Оттенок едва заметный: стекло должно оставаться стеклом.
        tint = 0xFFE8E6E1,
        cardTint = 0xFFF5F3EE,
        panelTint = 0xFFEEECE7,
        tintSaturation = 6,
        tintStrength = 14,

        cardCorner = 22,
        buttonCorner = 18,
        panelCorner = 28,
        borderWidth = 1,
        borderOpacity = 42,
        outerGlow = 16,
    )

    /** Матовое стекло с сильным размытием и молочной подложкой. */
    val Frosted = GlassSettings(
        material = GlassMaterial.FROSTED,
        transparency = 56,
        cardTransparency = 52,
        panelTransparency = 62,
        buttonTransparency = 48,
        elementTransparency = 42,

        blurEnabled = true,
        blur = 85,
        cardBlur = 78,
        panelBlur = 92,
        dialogBlur = 100,

        refractionEnabled = true,
        refraction = 25,
        edgeThickness = 30,
        distortion = 12,
        shimmer = 12,

        lightingEnabled = true,
        highlight = 44,
        rimLight = 40,
        lightDirection = LightDirection.TOP,
        lightColor = 0xFFFFFFFF,
        reflection = 28,
        highlightSoftness = 80,

        tint = 0xFFEBE9E5,
        cardTint = 0xFFF6F4EF,
        panelTint = 0xFFE8E5DF,
        tintSaturation = 8,
        tintStrength = 30,

        cardCorner = 18,
        buttonCorner = 14,
        panelCorner = 24,
        borderWidth = 1,
        borderOpacity = 30,
        outerGlow = 14,
    )

    /** Минималистичное стекло: лёгкая прозрачность, почти без эффектов. */
    val Lite = GlassSettings(
        material = GlassMaterial.LITE,
        transparency = 84,
        cardTransparency = 82,
        panelTransparency = 86,
        buttonTransparency = 80,
        elementTransparency = 76,

        blurEnabled = true,
        blur = 22,
        cardBlur = 18,
        panelBlur = 30,
        dialogBlur = 35,

        refractionEnabled = false,
        refraction = 10,
        edgeThickness = 18,
        distortion = 5,
        shimmer = 8,

        lightingEnabled = true,
        highlight = 30,
        rimLight = 30,
        lightDirection = LightDirection.TOP_LEFT,
        lightColor = 0xFFFFFFFF,
        reflection = 16,
        highlightSoftness = 65,

        tint = 0xFFE9E8E5,
        cardTint = 0xFFF2F1EE,
        panelTint = 0xFFE6E4E0,
        tintSaturation = 6,
        tintStrength = 10,

        cardCorner = 16,
        buttonCorner = 12,
        panelCorner = 20,
        borderWidth = 1,
        borderOpacity = 24,
        outerGlow = 8,
    )

    /** Перламутровые переливы и заметное преломление у краёв. */
    val Prism = GlassSettings(
        material = GlassMaterial.PRISM,
        transparency = 68,
        cardTransparency = 64,
        panelTransparency = 72,
        buttonTransparency = 60,
        elementTransparency = 52,

        blurEnabled = true,
        blur = 62,
        cardBlur = 55,
        panelBlur = 72,
        dialogBlur = 80,

        refractionEnabled = true,
        refraction = 85,
        edgeThickness = 70,
        distortion = 60,
        shimmer = 100,

        lightingEnabled = true,
        highlight = 70,
        rimLight = 78,
        lightDirection = LightDirection.TOP_RIGHT,
        lightColor = 0xFFFFFFFF,
        reflection = 60,
        highlightSoftness = 45,

        tint = 0xFFE9E5DE,
        cardTint = 0xFFF0ECE4,
        panelTint = 0xFFEBE7E1,
        tintSaturation = 10,
        tintStrength = 19,

        cardCorner = 24,
        buttonCorner = 20,
        panelCorner = 30,
        borderWidth = 1,
        borderOpacity = 60,
        outerGlow = 36,
    )

    /**
     * Тёмный глянец.
     *
     * Не совпадает ни с одним материалом: у него собственный характер — плотное
     * тёмное стекло с сильным верхним бликом. В светлой схеме он читается как
     * графитовая панель, в тёмной — как закалённое стекло.
     */
    val DarkGloss = GlassSettings(
        material = GlassMaterial.CRYSTAL,
        transparency = 62,
        cardTransparency = 58,
        panelTransparency = 66,
        buttonTransparency = 54,
        elementTransparency = 48,

        blurEnabled = true,
        blur = 52,
        cardBlur = 46,
        panelBlur = 62,
        dialogBlur = 70,

        refractionEnabled = true,
        refraction = 45,
        edgeThickness = 50,
        distortion = 22,
        shimmer = 25,

        lightingEnabled = true,
        highlight = 85,
        rimLight = 80,
        lightDirection = LightDirection.TOP,
        lightColor = 0xFFFFFFFF,
        reflection = 62,
        highlightSoftness = 30,

        // Тёмный оттенок — именно он делает глянец глянцем.
        tint = 0xFF302E2A,
        cardTint = 0xFF393732,
        panelTint = 0xFF282622,
        tintSaturation = 6,
        tintStrength = 40,

        cardCorner = 20,
        buttonCorner = 16,
        panelCorner = 26,
        borderWidth = 1,
        borderOpacity = 60,
        outerGlow = 32,
    )

    private data class TintTuple(
        val tint: Long, val card: Long, val panel: Long, val saturation: Int, val strength: Int,
    )

    private fun GlassSettings.tintTuple() =
        TintTuple(tint, cardTint, panelTint, tintSaturation, tintStrength)

    internal fun migrateLegacyTint(settings: GlassSettings): GlassSettings {
        val replacement = when (settings.tintTuple()) {
            TintTuple(0xFFCFE3FF, 0xFFDBE9FF, 0xFFC4DCFF, 18, 14) ->
                Crystal.takeIf { settings.material == GlassMaterial.CRYSTAL }
            TintTuple(0xFFF0F4FA, 0xFFF6F9FD, 0xFFEBF0F7, 8, 30) ->
                Frosted.takeIf { settings.material == GlassMaterial.FROSTED }
            TintTuple(0xFFE9F1FF, 0xFFF1F6FF, 0xFFE4EDFB, 6, 10) ->
                Lite.takeIf { settings.material == GlassMaterial.LITE }
            TintTuple(0xFFC6B6FF, 0xFFB9D2FF, 0xFFD2B6FF, 30, 26) ->
                Prism.takeIf { settings.material == GlassMaterial.PRISM }
            TintTuple(0xFF2A3444, 0xFF324056, 0xFF232C3A, 14, 40) ->
                DarkGloss.takeIf { settings.material == GlassMaterial.CRYSTAL }
            else -> null
        } ?: return settings
        return settings.copy(
            tint = replacement.tint,
            cardTint = replacement.cardTint,
            panelTint = replacement.panelTint,
            tintSaturation = replacement.tintSaturation,
            tintStrength = replacement.tintStrength,
        )
    }

    /** Заводские параметры материала — для кнопки «Вернуть исходные». */
    fun defaultsFor(material: GlassMaterial): GlassSettings = when (material) {
        GlassMaterial.CRYSTAL -> Crystal
        GlassMaterial.FROSTED -> Frosted
        GlassMaterial.LITE -> Lite
        GlassMaterial.PRISM -> Prism
    }

    /** Человеческое название материала. */
    fun titleFor(material: GlassMaterial): String = when (material) {
        GlassMaterial.CRYSTAL -> "Crystal"
        GlassMaterial.FROSTED -> "Frosted"
        GlassMaterial.LITE -> "Lite"
        GlassMaterial.PRISM -> "Prism"
    }

    /** Короткое описание материала для экрана выбора. */
    fun descriptionFor(material: GlassMaterial): String = when (material) {
        GlassMaterial.CRYSTAL -> "Прозрачное стекло с выраженными бликами"
        GlassMaterial.FROSTED -> "Матовое стекло с сильным размытием"
        GlassMaterial.LITE -> "Минималистичное стекло с лёгкой прозрачностью"
        GlassMaterial.PRISM -> "Перламутровые переливы и преломление"
    }

    /** Стабильный идентификатор встроенного профиля. */
    fun idFor(material: GlassMaterial): String = material.name.lowercase()

    /** Четыре встроенных профиля в порядке показа. */
    val builtIn: List<GlassProfile>
        get() = GlassMaterial.entries.map { material ->
            GlassProfile(
                id = idFor(material),
                name = titleFor(material),
                builtIn = true,
                settings = defaultsFor(material),
            )
        }

    /** Профиль по умолчанию — Crystal. */
    val defaultProfile: GlassProfile get() = builtIn.first()

    /**
     * Быстрые пресеты для верхней строки экрана оформления.
     *
     * Пресет — это сбалансированный набор значений, который выставляется одним
     * нажатием: пользователю не нужно сначала крутить четыре ползунка, чтобы
     * увидеть хоть сколько-нибудь осмысленный вид. Дальше любую настройку можно
     * поправить вручную — пресет остаётся набором чисел, а не режимом.
     *
     * Три из четырёх совпадают с материалами: пресет и материал — разные вещи,
     * но там, где материал уже и есть готовый характер, дублировать значения
     * незачем.
     *
     * @param id стабильный идентификатор
     * @param name подпись на кнопке
     * @param settings параметры, которые выставляются
     */
    data class QuickPreset(
        val id: String,
        val name: String,
        val settings: GlassSettings,
    )

    /**
     * Четыре быстрых пресета в порядке показа.
     *
     * Обычное поле, а не геттер: список читается на каждой перерисовке экрана
     * оформления, и создавать его заново там незачем.
     */
    val quick: List<QuickPreset> = listOf(
        QuickPreset(id = "ice", name = "Лёд", settings = Crystal),
        QuickPreset(id = "frosted", name = "Матовое стекло", settings = Frosted),
        QuickPreset(id = "dark-gloss", name = "Тёмный глянец", settings = DarkGloss),
        QuickPreset(id = "minimal", name = "Минимализм", settings = Lite),
    )
}