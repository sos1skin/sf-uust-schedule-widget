package ru.uust.vr11.schedule.ui.theme

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.glass.LightDirection
import androidx.compose.ui.unit.dp

/**
 * Всё, что нужно для отрисовки одного стеклянного элемента.
 *
 * @param settings общие настройки стекла
 * @param level роль элемента: от неё зависят прозрачность, размытие и скругление
 * @param dark тёмная схема — влияет на контраст кромки и подложки
 * @param backdrop кадр фона с уже размытой копией; `null` — размытие отключено
 *
 * Смещения элемента здесь нет намеренно: оно меняется на каждом кадре
 * прокрутки, и хранить его в этом объекте значило бы пересобирать его и
 * рекомпозировать элемент. Смещение передаётся прямо в фазу отрисовки.
 *
 * Отдельного «упрощённого режима» здесь тоже нет: каждый слой проверяет свою
 * настройку. Иначе выключение, скажем, подсветки гасило бы заодно размытие и
 * кромку, хотя у них есть собственные переключатели.
 */
data class GlassPaint(
    val settings: GlassSettings,
    val level: GlassLevel,
    val dark: Boolean,
    val backdrop: BlurredBackdrop?,
)

/**
 * Основной модификатор Liquid Glass.
 *
 * Порядок слоёв повторяет физику настоящего стекла:
 *
 * 1. **Backdrop blur** — размытый фрагмент фона ровно под элементом.
 * 2. **Refraction** — тот же фрагмент ещё раз, сжатый к центру: разница
 *    масштабов даёт оптическое искажение под стеклом.
 * 3. **Body** — почти бесцветное тело пластины. Тонировка слабая: сильный
 *    цвет превращает стекло в молочный пластик.
 * 4. **Sheen** — мягкий свет сверху и слабое отражение снизу.
 * 5. **Depth** — затемнение в нижней части: оно и создаёт объём.
 * 6. **Border** — единственная тонкая кромка 0.8 dp с зеркальным градиентом.
 *
 * Кромка рисуется ровно одна. Раньше их было три (широкое свечение, «яркий
 * край» и собственно рамка), и на экране это читалось как двойное пузырчатое
 * кольцо вокруг каждой карточки.
 *
 * Контур кэшируется на размер элемента через `drawWithCache`: прокрутка
 * списка вызывает только перерисовку и не пересобирает геометрию.
 */
fun Modifier.glass(
    paint: GlassPaint,
    shape: Shape,
    /**
     * Смещение элемента относительно корня фона.
     *
     * Передаётся состоянием, а не готовым значением: оно читается внутри
     * области отрисовки, поэтому прокрутка вызывает только перерисовку, без
     * рекомпозиции карточки. Состояние стабильно, поэтому и цепочка
     * модификаторов не пересобирается зря.
     */
    offset: State<Offset>,
    /** Цвет блика для акцентных поверхностей: кнопка, выделенная карточка. */
    highlightTint: Color? = null,
    /**
     * Цвет тела пластины. `null` — обычное, почти бесцветное стекло.
     *
     * Отдельно от [highlightTint] намеренно: у кнопки блик всегда светлый (он
     * усиливается при нажатии), но тело окрашивается только у акцентной. Иначе
     * обычная кнопка при нажатии превращалась бы в белую плашку.
     */
    bodyTint: Color? = null,
): Modifier = this
    .clip(shape)
    .drawWithCache {
        // Контур зависит только от размера и формы: строим его один раз.
        val path = shape.createOutline(size, layoutDirection, this).toPath()
        onDrawBehind {
            drawGlassLayers(paint, path, offset.value, highlightTint, bodyTint)
        }
    }

/** Капсула навигации берёт размытый материал именно под своими границами. */
internal fun Modifier.dockGlass(
    paint: GlassPaint,
    shape: Shape,
    offset: MutableState<Offset>,
    rootInRoot: Offset,
): Modifier = trackBackdrop(offset, rootInRoot).glass(paint, shape, offset)

/**
 * Рисует все слои стекла. Элемент к этому моменту уже обрезан по контуру.
 *
 * Слоёв два набора, и выбор между ними — не настройка, а правило платформы.
 * Функциональный слой (панель, диалог, кнопка) получает полный материал: копию
 * размытого фона, преломление, блик и глубину. Контентный слой (карточка,
 * мелкий элемент) получает только тонированную подложку, верхний градиент и
 * кромку. Причина не в осторожности: стекло под карточкой списка ничего не
 * отделяет, зато добавляет вторую иерархию, а платит за это каждый кадр
 * прокрутки — на каждую карточку приходится копия фона.
 *
 * @param path контур элемента: по нему рисуется кромка
 */
fun DrawScope.drawGlassLayers(
    paint: GlassPaint,
    path: Path,
    offset: Offset,
    highlightTint: Color?,
    bodyTint: Color? = highlightTint,
) {
    val settings = paint.settings
    val density = (1f - settings.transparencyFor(paint.level)).coerceIn(0f, 1f)

    // Фон под элементом копируется только в функциональном слое. Для карточек
    // это не «упрощение на всякий случай», а требование к иерархии: материал
    // существует, чтобы отделить управление от содержимого.
    val functional = paint.level.isFunctional
    val backdrop = if (functional) paint.backdrop else null

    // Размытие и преломление можно выключать независимо.
    if (settings.blurRadiusFor(paint.level) > 0) {
        backdrop?.drawSlice(drawScope = this, origin = offset, size = size, zoom = 0f, alpha = 1f)
    }

    if (backdrop != null && settings.refractionFactor > 0f) {
        drawRefraction(paint, offset, backdrop)
    }

    // 3. Тело пластины.
    //
    // Не ровная заливка: у настоящего стекла верхняя часть светится сильнее,
    // и этот перепад читается как толщина. Один градиент, один проход.
    //
    // Белый блик нажатия — не цвет материала: он не должен окрашивать пластину,
    // иначе обычная кнопка превращается в плотную белую плашку. Тело красится
    // только явным цветом (акцент), а кромка — всегда.
    val accentBody = tintable(bodyTint)
    val alpha = bodyAlpha(paint, density, accentBody)
    if (alpha > 0.01f) {
        val body = bodyColor(paint, accentBody)
        // Перепад от верхней грани к нижней — главное, что отличает стекло от
        // ровной плашки: свет ложится сверху, а низ уходит в тень. Без него
        // карточка на чёрном фоне выглядит просто серым прямоугольником.
        val top = mix(body, Color.White, if (functional) {
            if (paint.dark) 0.08f else 0.27f
        } else if (paint.dark) 0.025f else 0.13f)
        val middle = body
        val bottom = mix(body, Color.Black, if (functional) {
            if (paint.dark) 0.37f else 0.06f
        } else if (paint.dark) 0.12f else 0.03f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    top.copy(alpha = alpha),
                    middle.copy(alpha = alpha),
                    bottom.copy(alpha = alpha),
                ),
            ),
        )
    }

    // 4. Свет сверху и отражение снизу.
    //
    // Только в функциональном слое. Блик — это и есть «стеклянность»: яркая
    // полоса у верхней грани и отполированная кромка. На карточке пары он
    // создаёт вторую поверхность поверх контента, и человек читает её как
    // элемент управления, хотя нажимать там нечего. Правило Apple — «не
    // используй Liquid Glass в контентном слое» — про именно это: материал не
    // украшение, а разделитель слоёв.
    if (settings.lightingEnabled && functional) {
        drawSheen(paint, density)
    }

    if (functional) drawPearl(paint)

    // 5. Глубина: затемнение в нижней части пластины.
    val depth = if (settings.lightingEnabled && functional) settings.outerGlow / 100f else 0f
    if (depth > 0.01f) {
        drawDepth(depth)
    }

    // 6. Кромка.
    //
    // Контентный слой тоже получает кромку, но не зеркальную: у карточки нужен
    // тонкий разделитель от фона, а не отполированный край. Разница в одном
    // множителе — и карточка перестаёт выглядеть стеклянной плиткой, оставаясь
    // при этом отдельной поверхностью.
    if (settings.borderWidth > 0 && settings.borderOpacity > 0) {
        drawGlassBorder(paint, path, highlightTint, polished = functional)
    }
}

/**
 * Слой преломления.
 *
 * Повторная выборка фона только в полосе по краю формы. Ширина полосы
 * регулируется отдельно от силы и смещения линзы.
 */
internal fun refractionEdgeWidth(minDimension: Float, settings: GlassSettings): Float =
    minDimension.coerceAtLeast(0f) * 0.18f * settings.edgeFactor

internal fun shimmerStrength(settings: GlassSettings): Float =
    if (settings.refractionEnabled) settings.shimmer.coerceIn(0, 100) / 100f else 0f

private fun DrawScope.drawRefraction(
    paint: GlassPaint,
    offset: Offset,
    backdrop: BlurredBackdrop,
) {
    val settings = paint.settings
    val strength = settings.refractionFactor
    val edge = refractionEdgeWidth(size.minDimension, settings)
    if (edge <= 0f) return

    clipRect(edge, edge, size.width - edge, size.height - edge, clipOp = ClipOp.Difference) {
        backdrop.drawSlice(
            drawScope = this,
            origin = offset + Offset(edge * strength * 0.25f, edge * strength * 0.15f),
            size = size,
            zoom = (0.04f + settings.distortionFactor * 0.22f) * strength,
            alpha = 0.63f * strength,
        )
    }
}

/**
 * Свет на стекле: мягкий блик сверху и слабое отражение у нижней грани.
 *
 * Блик рисуется одним градиентом от верхней кромки вниз — это дешевле
 * наложенных кругов и ближе к тому, как свет ложится на настоящую пластину.
 * Резкого «стеклянного» глянца здесь нет: на тёмной схеме он выглядит как
 * белая полоса поверх карточки, а не как отражение.
 */
private fun DrawScope.drawSheen(paint: GlassPaint, density: Float) {
    val settings = paint.settings
    val light = Color(settings.lightColor)
    val intensity = (settings.highlight / 100f).coerceIn(0f, 1f)
    val softness = (settings.highlightSoftness / 100f).coerceIn(0f, 1f)
    val reflection = (settings.reflection / 100f).coerceIn(0f, 1f)
    val edge = settings.edgeFactor

    // Чем плотнее стекло, тем заметнее блик: прозрачная пластина почти не ловит свет.
    val strength = intensity * (0.45f + 0.55f * density) * (0.55f + 0.45f * edge)

    // Блик — узкая полоса у верхней грани, а не заливка полкарточки. Широкий
    // градиент читался как серая плашка сверху: свет на стекле живёт в тонком
    // слое у кромки, ниже он уже рассеян.
    val band = minOf(size.height * 0.42f, (18f + 22f * softness).dp.toPx())
    val topAlpha = (0.055f + 0.19f * strength).coerceIn(0f, 0.24f)

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                light.copy(alpha = topAlpha),
                light.copy(alpha = topAlpha * 0.22f),
                Color.Transparent,
            ),
            startY = 0f,
            endY = band.coerceAtLeast(1f),
        ),
    )

    // Тонкая линия у самой грани: она и создаёт ощущение отполированного края.
    val lineHeight = 0.65f.dp.toPx()
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                light.copy(alpha = (0.42f * strength).coerceIn(0f, 0.42f)),
                light.copy(alpha = (0.16f * strength).coerceIn(0f, 0.16f)),
                light.copy(alpha = (0.30f * strength).coerceIn(0f, 0.30f)),
            ),
        ),
        size = Size(size.width, lineHeight),
    )

    // Отражение снизу: слабый свет, поднимающийся от нижней грани.
    val bounce = (0.05f * strength * reflection).coerceIn(0f, 0.06f)
    if (bounce > 0.004f) {
        val bounceBand = size.height * 0.30f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, light.copy(alpha = bounce)),
                startY = size.height - bounceBand,
                endY = size.height,
            ),
            topLeft = Offset(0f, size.height - bounceBand),
            size = Size(size.width, bounceBand),
        )
    }


}

private fun DrawScope.drawPearl(paint: GlassPaint) {
    val settings = paint.settings
    // Переливы: у Prism слабый перламутр без цветного канта.
    //
    // Только в функциональном слое. У материала нет собственного цвета: он
    // берёт цвет содержимого под собой. Радужная плёнка поверх карточки пары
    // — это ровно «свой цвет», причём придуманный, и на светлой схеме она
    // окрашивала текст в посторонние оттенки. Панель и кнопка плавают над
    // контентом, там перелив читается как преломление; карточка — сам контент.
    //
    val shimmer = shimmerStrength(settings)
    if (shimmer > 0f && paint.level.isFunctional) {
        val alpha = shimmer * if (paint.dark) 0.022f else 0.035f
        drawRect(
            brush = Brush.linearGradient(
                colors = PEARL.map { it.copy(alpha = alpha) },
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )
    }
}

/** Затемнение в нижней части пластины: даёт объём и «толщину». */
private fun DrawScope.drawDepth(strength: Float) {
    val height = size.height * 0.5f
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color.Black.copy(alpha = (0.16f * strength).coerceIn(0f, 0.16f)),
            ),
            startY = size.height - height,
            endY = size.height,
        ),
        topLeft = Offset(0f, size.height - height),
        size = Size(size.width, height),
    )
}

/**
 * Граница стекла: зеркальный блик на кромке.
 *
 * У настоящего стекла грань ловит свет неравномерно: в углу, обращённом к
 * источнику, она почти белая, а с противоположной стороны почти растворяется.
 * Поверх этого перепада лежит ровная базовая яркость — без неё на чёрном фоне
 * кромка просто исчезает на тёмной стороне, и карточка выглядит обрезанной
 * заливкой. Ширина — 0.8 dp: тоньше линия пропадает на плотных экранах, толще
 * начинает читаться рамкой, а не краем стекла.
 *
 * @param polished `true` — зеркальная кромка функционального слоя; `false` —
 *   ровный разделитель контентного. Второе — не «ослабленный блик», а другой
 *   приём: у карточки нет отполированного края, потому что ей нечего отражать
 *   и нечем привлекать палец.
 */
private fun DrawScope.drawGlassBorder(
    paint: GlassPaint,
    path: Path,
    accent: Color?,
    polished: Boolean,
) {
    val settings = paint.settings
    val light = accent ?: Color(settings.lightColor)

    // «Прозрачность рамки» работает и в тёмной схеме: раньше там она
    // игнорировалась, и ползунок не давал никакого эффекта.
    val opacity = (settings.borderOpacity / 100f).coerceIn(0f, 1f)
    val rim = (settings.rimLight / 100f).coerceIn(0f, 1f)

    if (!polished) {
        // Контент: одна ровная линия по всему контуру. Разброс яркости по
        // направлению света здесь был бы ложью — карточка не ловит свет,
        // потому что не является поверхностью управления.
        val hairline = if (paint.dark) 0.07f + 0.05f * opacity else 0.10f + 0.08f * opacity
        drawPath(
            path = path,
            color = light.copy(alpha = hairline.coerceIn(0f, 0.16f)),
            style = Stroke(width = borderWidthPx(settings)),
        )
        return
    }

    val strength = (0.55f + 0.45f * rim) * (0.30f + 0.70f * opacity)

    val from = lightCorner(paint, size)
    val to = Offset(size.width - from.x, size.height - from.y)

    // Базовая яркость: на чёрном фоне без неё кромка пропадает на тёмной стороне.
    val base = if (paint.dark) 0.14f else 0.10f
    val start = (base + 0.62f * strength).coerceIn(0f, 0.80f)
    val mid = (base + 0.22f * strength).coerceIn(0f, 0.36f)
    val end = base.coerceAtMost(start)

    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(
                light.copy(alpha = start),
                light.copy(alpha = mid),
                light.copy(alpha = end * 0.55f),
            ),
            start = from,
            end = to,
        ),
        style = Stroke(width = borderWidthPx(settings)),
    )
}

/** Толщина кромки: 0.8 dp при заводском значении, толще — если пользователь просил. */
private fun DrawScope.borderWidthPx(settings: GlassSettings): Float {
    val extra = (settings.borderWidth - 1).coerceAtLeast(0)
    return (GLASS_BORDER_WIDTH_DP + extra * 0.35f).dp.toPx()
}

/** Точка у кромки, обращённой к источнику света. */
private fun lightCorner(paint: GlassPaint, size: Size): Offset {
    val dir: LightDirection = paint.settings.lightDirection
    return Offset(
        x = size.width * (0.5f - dir.x * 0.5f),
        y = size.height * (0.5f - dir.y * 0.5f),
    )
}

/**
 * Цвет тела пластины.
 *
 * Не цветная заливка: почти нейтральная основа с небольшой примесью оттенка
 * материала. Именно поэтому стекло читается стеклом, а не серой плитой.
 * Акцентная поверхность (кнопка, выделенная карточка) — тоже стекло, только
 * тонированное: акцент смешивается с тёмной основой, а не с белым, иначе на
 * тёмной схеме любая подсветка превращалась в светло-серое пятно.
 */
private fun bodyColor(paint: GlassPaint, accent: Color?): Color {
    val base = if (paint.dark) DARK_GLASS else Color.White
    if (accent != null) {
        // Кнопка — плотная акцентная пластина: текст на ней тёмный, и полупрозрачный
        // акцент на чёрном фоне его бы не удержал.
        if (paint.level == GlassLevel.BUTTON) {
            return if (paint.dark) mix(accent, Color.Black, 0.12f) else mix(accent, Color.White, 0.08f)
        }
        // Остальные акцентные поверхности — стекло с подмешанным цветом.
        return if (paint.dark) mix(accent, DARK_GLASS, 0.55f) else mix(accent, Color.White, 0.55f)
    }

    val tint = Color(paint.settings.tintFor(paint.level))
    val saturation = (paint.settings.tintSaturation / 100f).coerceIn(0f, 1f)
    val strength = (0.04f + saturation * 0.16f) * (0.5f + paint.settings.tintAmount * 0.5f)
    return mix(base, tint, strength.coerceIn(0f, 0.22f))
}

/**
 * Отсекает цвета, которыми нельзя красить тело пластины.
 *
 * Блик нажатия и «светлая» основа кнопки — не цвет материала: если пустить их
 * в заливку, обычная кнопка становится плотной белой плашкой поверх стекла.
 * Красим тело только заведомо цветным оттенком, остальное оставляем стеклу.
 */
private fun tintable(color: Color?): Color? {
    if (color == null) return null
    val max = maxOf(color.red, color.green, color.blue)
    val min = minOf(color.red, color.green, color.blue)
    return if (max - min < 0.06f || color.alpha < 0.5f) null else color
}

/**
 * Плотность тела пластины 0..1.
 *
 * На тёмной схеме стекло почти прозрачное: на OLED оно читается кромкой и
 * бликом, а не серой заливкой. Панели плотнее карточек — под навбаром
 * прокручивается список, и просвечивающий текст спорит с подписями вкладок.
 * Акцентные поверхности плотные всегда: на них лежит текст.
 */
private fun bodyAlpha(paint: GlassPaint, density: Float, accent: Color?): Float {
    if (accent != null) {
        return when {
            paint.level == GlassLevel.BUTTON -> 0.94f
            paint.dark -> 0.78f
            else -> 0.86f
        }
    }

    // У навигации есть собственная тонкая оптическая пластина. Диалоги
    // плотнее для читаемости, а маленькие элементы остаются почти прозрачными.
    val floor = when (paint.level) {
        GlassLevel.PANEL -> if (paint.dark) 0.38f else 0.29f
        GlassLevel.DIALOG -> if (paint.dark) 0.62f else 0.53f
        GlassLevel.BUTTON -> if (paint.dark) 0.21f else 0.20f
        GlassLevel.CARD -> if (paint.dark) 0.52f else 0.40f
        GlassLevel.ELEMENT -> if (paint.dark) 0.18f else 0.26f
    }
    return (floor + density * (0.95f - floor)).coerceIn(0f, 0.95f)
}

/** Приводит [Outline] к [Path]. */
private fun Outline.toPath(): Path = when (this) {
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Generic -> path
}

/** Основа тела стекла в тёмной схеме: бесцветный дымчатый тон. */
private val DARK_GLASS = Color(0xFF242426)

/** Ахроматическая плёнка для эффекта Prism, без синего цвета. */
private val PEARL = listOf(
    Color(0xFFF7F7F8),
    Color(0xFFE8E8EB),
    Color(0xFFFDFDFE),
)

/** Толщина стеклянной кромки: тонкая линия по контуру карточки. */
private const val GLASS_BORDER_WIDTH_DP = 0.8f