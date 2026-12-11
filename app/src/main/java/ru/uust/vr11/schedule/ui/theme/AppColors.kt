package ru.uust.vr11.schedule.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/*
 * Палитра оформления.
 *
 * Интерфейс собран в духе системных приложений: чистый чёрный фон, крупные
 * заголовки, тёмно-графитовые карточки и один акцентный цвет из Material You.
 *
 * Здесь два вида значений, и разница между ними — не стилистическая:
 *
 * - **Литералы** (`GraphiteCard`, `LabelWhite`, …) — константы. Они нужны там,
 *   где схемы ещё нет и спросить некого: при сборке самой цветовой схемы.
 * - **Роли** (`TextPrimary`, `CardGraphite`, …) — `@Composable`-геттеры поверх
 *   `MaterialTheme.colorScheme`. Это то, что используют экраны.
 *
 * Раньше всё было литералами, и это держалось ровно до первой светлой схемы:
 * белый `TextPrimary` на светлой карточке даёт **1,07:1** — текст не читается
 * вообще, а не «читается хуже». Ошибка не в одном экране, а в том, что цвет
 * текста не спрашивал тему. Теперь спрашивает: роли выводятся из схемы, и
 * светлая схема получает тёмный текст сама, без правок в каждом экране.
 */

// ---- Литералы: только для сборки цветовых схем ----

/** Чистый чёрный фон. OLED-панели на нём гасят пиксели полностью. */
val OledBlack = Color(0xFF000000)

/** Тёмно-графитовая карточка: заметно светлее фона, но не серая плита. */
internal val GraphiteCard = Color(0xFF161618)

/** Фон плавающего навбара и круглых кнопок: на шаг светлее карточки. */
internal val GraphiteRaised = Color(0xFF1C1C1E)

/** Основной текст тёмной схемы. Чистый белый — на чёрном он читается лучше всего. */
internal val LabelWhite = Color(0xFFFFFFFF)

/** Второстепенный текст тёмной схемы: подписи, время, аудитория. */
internal val LabelGrey = Color(0xFF9E9E9E)

/** Разделитель в тёмной схеме — 8 % белого. */
internal val HairlineOnDark = Color(0x14FFFFFF)

/** Кромка поверхности в тёмной схеме — 15 % белого. */
internal val EdgeOnDark = Color(0x26FFFFFF)

// ---- Роли: цвет берётся из активной схемы ----

/**
 * Основной текст.
 *
 * В тёмной схеме — белый, в светлой — почти чёрный. Числа не задаются здесь
 * намеренно: их знает схема, и она же отвечает за контраст с поверхностью.
 */
val TextPrimary: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onSurface

/** Второстепенный текст: подписи, время, аудитория. */
val TextSecondary: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.onSurfaceVariant

/** Карточка: поверхность на шаг светлее фона (в светлой — на шаг темнее). */
val CardGraphite: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.surfaceVariant

/** Приподнятая поверхность: навбар, невыбранный день, строка списка. */
val NavBarGraphite: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.surfaceContainerHigh

/**
 * Разделитель внутри сгруппированной карточки.
 *
 * Раньше это была константа «8 % белого» — на светлой схеме она давала
 * невидимую линию, то есть строки слипались в одну. Схема знает свой
 * `outlineVariant`, и он виден в обеих темах.
 */
val DividerLight: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.outlineVariant

/** Тонкая обводка навбара и диалогов: кромка поверхности, а не рамка. */
val HairlineLight: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.outlineVariant

/** Белый блик в светлом углу стеклянной рамки. */
val SpecularStart = Color(0x66FFFFFF)

/** Почти растворившийся блик в противоположном углу. */
val SpecularEnd = Color(0x0DFFFFFF)

/** Скругление карточек интерфейса: 24 dp — общий ритм всех экранов. */
val CardCorner = 24.dp

/**
 * Отступ снизу под плавающий навбар.
 *
 * Не просто высота капсулы: над ней лежит ещё и затемнение [NavBarScrimHeight],
 * у которого нижняя половина плотная. Если оставить только 96 dp, последний
 * элемент списка оказывается ровно в зоне гашения и читается как выключенный.
 * Поэтому здесь с запасом — капсула плюс место, где список ещё виден.
 */
val NavBarContentInset = 136.dp

/** Высота плавающей капсулы навигации. */
val NavBarHeight = 64.dp
