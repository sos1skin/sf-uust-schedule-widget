package ru.uust.vr11.schedule.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.ui.glass.GlassButton
import ru.uust.vr11.schedule.ui.glass.GlassCard
import ru.uust.vr11.schedule.ui.glass.GlassPanel
import ru.uust.vr11.schedule.ui.glass.GlassSubText
import ru.uust.vr11.schedule.ui.glass.GlassText

/**
 * Минимальная высота окна предпросмотра.
 *
 * Само окно растягивается по содержимому: фиксированная высота обрезала бы
 * нижнюю кнопку при крупном системном шрифте. Минимум нужен лишь для того,
 * чтобы на очень мелком шрифте окно не выглядело приплюснутым.
 */
private val PreviewMinHeight: Dp = 168.dp

/**
 * Живой предпросмотр оформления.
 *
 * Это не картинка и не имитация: внутри вызываются те же [GlassPanel],
 * [GlassCard] и [GlassButton], что и на настоящих экранах, в том же
 * [AppTheme] с тем же фоном. Поэтому предпросмотр не может разойтись с
 * приложением — любая настройка видна сразу и именно так, как будет в списке
 * расписания.
 *
 * Содержимое не масштабируется и не обрезается: уменьшенные кегли перестали бы
 * показывать реальную типографику, а фиксированная высота срезала бы нижнюю
 * кнопку при крупном системном шрифте. Поэтому окно растягивается по
 * содержимому — ровно настолько, насколько нужно.
 *
 * @param settings текущие параметры стекла
 * @param dark какая схема показывается в предпросмотре
 * @param mode показывать стекло или Material 3
 * @param modifier внешний модификатор
 */
@Composable
fun GlassPreview(
    settings: GlassSettings,
    dark: Boolean,
    mode: AppThemeMode,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = PreviewMinHeight)
            .clip(RoundedCornerShape(20.dp)),
    ) {
        PreviewTheme(
            settings = settings,
            dark = dark,
            forceGlass = mode == AppThemeMode.LIQUID_GLASS,
        ) {
            PreviewContent()
        }
    }
}

/**
 * Содержимое предпросмотра: панель с заголовком, две карточки пар и кнопки.
 *
 * Ровно те же элементы, что на главном экране, поэтому предпросмотр честно
 * показывает и прозрачность карточек, и толщину кромки, и блики. Отступы
 * здесь меньше, чем на настоящем экране: иначе предпросмотр занял бы весь
 * экран настроек.
 */
@Composable
private fun PreviewContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Та же панель, что на главном экране, только с компактными отступами.
        GlassPanel(contentPadding = 8.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    GlassText(
                        text = "Расписание",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.Unspecified,
                    )
                    GlassSubText(
                        text = "VR11 · сегодня",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                // Круглая кнопка обновления — та же, что в шапке экрана: без
                // неё предпросмотр не показывает Material 3-кнопки вообще.
                GlassButton(
                    onClick = {},
                    verticalPadding = 2.dp,
                    horizontalPadding = 8.dp,
                ) {
                    GlassText(
                        text = "↻",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        LessonPreview(
            starts = "10:10",
            ends = "11:40",
            subject = "Математика для разработчиков игр",
            room = "Пр • 305-ФМИТ",
            selected = true,
        )

        LessonPreview(
            starts = "12:00",
            ends = "13:30",
            subject = "Физика",
            room = "412-ФМИТ",
            selected = false,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Плашка с типом пары — как Badge в списке расписания.
            GlassButton(
                onClick = {},
                primary = true,
                verticalPadding = 4.dp,
                horizontalPadding = 10.dp,
            ) {
                GlassText(
                    text = "Пр",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.Unspecified,
                )
            }
            GlassButton(
                onClick = {},
                verticalPadding = 4.dp,
                modifier = Modifier.weight(1f),
            ) {
                GlassText(
                    text = "Обновить",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.Unspecified,
                )
            }
        }
    }
}

/**
 * Карточка пары в предпросмотре.
 *
 * @param selected выделенная карточка: у неё другой фон и обводка
 */
@Composable
private fun LessonPreview(
    starts: String,
    ends: String,
    subject: String,
    room: String,
    selected: Boolean,
) {
    GlassCard(selected = selected, contentPadding = 0.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.width(46.dp)) {
                GlassText(
                    text = starts,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Unspecified,
                )
                GlassSubText(text = ends, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                GlassText(
                    text = subject,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Unspecified,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                GlassSubText(text = room, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}