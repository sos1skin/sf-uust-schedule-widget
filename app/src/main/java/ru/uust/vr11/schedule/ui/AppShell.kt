package ru.uust.vr11.schedule.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.ui.theme.AppGlassTheme
import ru.uust.vr11.schedule.ui.theme.AppIcon
import ru.uust.vr11.schedule.ui.theme.HairlineLight
import ru.uust.vr11.schedule.ui.theme.LocalGlassBackdrop
import ru.uust.vr11.schedule.ui.theme.NavBarGraphite
import ru.uust.vr11.schedule.ui.theme.NavBarHeight
import ru.uust.vr11.schedule.ui.theme.TextPrimary
import ru.uust.vr11.schedule.ui.theme.TextSecondary
import ru.uust.vr11.schedule.ui.theme.glass
import ru.uust.vr11.schedule.ui.theme.rememberBackdropOffset
import ru.uust.vr11.schedule.ui.theme.trackBackdrop

/**
 * Вкладки приложения.
 *
 * Три экрана живут в одной оболочке: раньше «Виджет» и «Оформление» были
 * кнопками в шапке главного экрана и открывались поверх него. Теперь это
 * равноправные вкладки — переключение в один тап и без возврата назад.
 *
 * @param title подпись под иконкой
 * @param icon значок вкладки
 */
enum class AppTab(val title: String, val icon: AppIcon) {
    SCHEDULE("Расписание", AppIcon.CALENDAR),
    WIDGET("Виджет", AppIcon.WIDGET),
    APPEARANCE("Оформление", AppIcon.PALETTE),
}

/**
 * Оболочка приложения: контент вкладки и плавающая капсула навигации.
 *
 * Навбар лежит поверх контента в [Box], а не в `bottomBar` у `Scaffold`:
 * `bottomBar` отрезает у списка высоту и навбар перестаёт «плавать» над ним.
 * Компенсирует это отступ [ru.uust.vr11.schedule.ui.theme.NavBarContentInset]
 * в конце каждого списка.
 *
 * @param viewModel состояние и действия: расписание, виджет, оформление
 * @param onAddWidget запрос на добавление виджета на рабочий стол
 */
@Composable
fun AppShell(
    viewModel: SetupViewModel,
    onAddWidget: () -> Unit,
) {
    var tabIndex by rememberSaveable { mutableIntStateOf(AppTab.SCHEDULE.ordinal) }
    val tab = AppTab.entries[tabIndex.coerceIn(AppTab.entries.indices)]
    val haptics = rememberHaptics()

    // Назад с любой вкладки возвращает к расписанию, а не закрывает приложение:
    // выйти из приложения случайно, листая оформление, слишком легко.
    BackHandler(enabled = tab != AppTab.SCHEDULE) {
        tabIndex = AppTab.SCHEDULE.ordinal
    }

    // В Material 3 подложка — цвет схемы (чистый чёрный в тёмной теме). В
    // Liquid Glass она прозрачная: иначе закрасила бы размытый фон, который
    // рисует GlassBackdropHost, и стекло показывало бы чёрный прямоугольник.
    val glassActive = AppGlassTheme.current != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (glassActive) Color.Transparent else MaterialTheme.colorScheme.background,
            ),
    ) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                // Мягкий вход: появление с лёгким увеличением. Смена вкладки
                // не должна выглядеть как рывок на новую страницу.
                (fadeIn(tween(durationMillis = 220)) +
                    scaleIn(initialScale = 0.96f, animationSpec = tween(durationMillis = 220)))
                    .togetherWith(fadeOut(tween(durationMillis = 150)))
            },
            label = "tab",
        ) { current ->
            when (current) {
                AppTab.SCHEDULE -> ScheduleScreen(
                    viewModel = viewModel,
                )

                AppTab.WIDGET -> WidgetScreen(
                    viewModel = viewModel,
                    onAddWidget = onAddWidget,
                )

                AppTab.APPEARANCE -> {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    ru.uust.vr11.schedule.ui.theme.AppearanceScreen(
                        theme = state.themeSettings,
                        onModeChange = viewModel::setThemeMode,
                        onGlassChange = viewModel::updateGlass,
                        onApplyMaterial = viewModel::applyMaterial,
                        onApplyProfile = viewModel::applyProfile,
                        onSaveProfile = viewModel::saveProfileAs,
                        onRenameProfile = viewModel::renameProfile,
                        onDuplicateProfile = viewModel::duplicateProfile,
                        onDeleteProfile = viewModel::deleteProfile,
                        onResetProfile = viewModel::resetProfile,
                        onSaveIntoProfile = viewModel::saveIntoProfile,
                        onResetAll = viewModel::resetThemeToDefaults,
                    )
                }
            }
        }

        // Список уходит под капсулу плавно, а не просвечивает сквозь неё.
        NavBarScrim(modifier = Modifier.align(Alignment.BottomCenter))

        FloatingNavBar(
            selected = tab,
            onSelect = { next ->
                if (next != tab) {
                    haptics.click()
                    tabIndex = next.ordinal
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * Затемнение под плавающей капсулой.
 *
 * Капсула полупрозрачная и лежит поверх списка. Само стекло показывает не
 * содержимое под ним, а размытый фон экрана, поэтому строки не «плывут», а
 * просто просвечивают сквозь подложку — и текст налезал на подписи вкладок.
 * Этот слой гасит список к низу экрана: содержимое уходит в фон плавно, как в
 * системных приложениях, и капсула читается на любом месте прокрутки.
 *
 * Градиент, а не плотная плашка: у самого низа он почти непрозрачный, выше
 * растворяется — иначе на экране появилась бы вторая панель.
 */
@Composable
private fun NavBarScrim(modifier: Modifier = Modifier) {
    val fade = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(NavBarScrimHeight)
            .background(
                // Несколько плавных ступеней вместо двух: с двумя видна резкая
                // граница там, где гашение начинается, и список выглядит
                // обрезанным по линейке.
                //
                // Плато затемнения укорочено: раньше оно начиналось почти от
                // середины полосы, и последний элемент списка — кнопка сброса в
                // «Оформлении» — читался как выключенный. Теперь плотная часть
                // приходится ровно на капсулу, а выше контент лишь мягко гаснет.
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.28f to fade.copy(alpha = 0.26f),
                        0.50f to fade.copy(alpha = 0.74f),
                        0.62f to fade,
                        1.00f to fade,
                    ),
                ),
            ),
    )
}

/** Высота затемнения: капсула вместе с отступом и запасом на плавный переход. */
private val NavBarScrimHeight = 196.dp

/**
 * Плавающая капсула навигации.
 *
 * В Material 3 — графитовая плашка с тонкой светлой обводкой, в Liquid Glass —
 * настоящая стеклянная поверхность: размытый фон под ней и градиентная кромка.
 * Тень не рисуется отдельным слоем: на чёрном фоне её всё равно не видно, а
 * кромка отделяет капсулу лучше.
 *
 * @param selected активная вкладка
 * @param onSelect выбор вкладки
 */
@Composable
private fun FloatingNavBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = AppGlassTheme.current
    val shape = RoundedCornerShape(32.dp)

    val base = modifier
        .fillMaxWidth()
        .padding(start = 48.dp, end = 48.dp, bottom = 16.dp)
        .height(NavBarHeight)

    val surface = if (glass == null) {
        base
            .clip(shape)
            .background(NavBarGraphite)
            .border(width = 0.8.dp, color = HairlineLight, shape = shape)
    } else {
        // Стеклянная капсула: те же слои, что у карточек, но уровень PANEL.
        val backdrop = LocalGlassBackdrop.current
        val offset = rememberBackdropOffset()
        val paint = glass.paintFor(GlassLevel.PANEL, backdrop.backdrop)
        base
            .trackBackdrop(offset, backdrop.rootInRoot)
            .glass(paint, shape, offset = offset)
    }

    Row(
        modifier = surface.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        AppTab.entries.forEach { tab ->
            NavBarItem(
                tab = tab,
                selected = tab == selected,
                onClick = { onSelect(tab) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Один пункт навбара: иконка, подпись и подсветка активного.
 *
 * @param selected выбран ли этот пункт
 */
@Composable
private fun NavBarItem(
    tab: AppTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Пружина с перелётом: значок чуть «подпрыгивает», когда становится
    // активным, и мягко сжимается под пальцем.
    val animation by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "navItem",
    )

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "navPress",
    )

    // Пружина с перелётом уходит в минус на обратном ходе: у неактивной
    // вкладки значение проскакивает ниже нуля. Цвет с отрицательной альфой —
    // это IllegalArgumentException и падение, поэтому производные значения
    // зажимаются: подсветка не может быть «отрицательной», а масштаб — 0.
    val bump = animation.coerceIn(0f, 1f)
    val scaleBy = (1f + 0.08f * bump - 0.06f * press.coerceIn(0f, 1f))
        .coerceIn(MinIconScale, MaxIconScale)

    val color = if (selected) {
        TextPrimary
    } else {
        TextSecondary.copy(alpha = 0.85f)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Подсветка активного — мягкое пятно акцента под иконкой. Мигающий
        // фон здесь был бы лишним: цвет и так меняет значок.
        Box(
            modifier = Modifier
                .height(26.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .background(
                    color = MaterialTheme.colorScheme.primary.copy(
                        alpha = HighlightAlpha * bump,
                    ),
                    shape = RoundedCornerShape(13.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                icon = tab.icon,
                size = 21.dp,
                tint = color,
                modifier = Modifier.scale(scaleBy),
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = tab.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = color,
            maxLines = 1,
        )
    }
}

/** Плотность подсветки активной вкладки: мягкое пятно акцента под значком. */
private const val HighlightAlpha = 0.18f

/** Пределы масштаба значка: перелёт пружины не должен схлопывать иконку. */
private const val MinIconScale = 0.85f
private const val MaxIconScale = 1.15f