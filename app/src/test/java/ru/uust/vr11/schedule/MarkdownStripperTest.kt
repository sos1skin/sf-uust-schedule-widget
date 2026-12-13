package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.data.update.GitHubReleaseParser
import ru.uust.vr11.schedule.data.update.MarkdownStripper

/**
 * Очистка markdown в описании релиза.
 *
 * Тест появился после реальной ошибки: в диалоге обновления релиз 2.0.0
 * показывался вместе с разметкой —
 *
 * ```
 * 1. Добавлен новый стиль оформления **Liquid Glass** _(есть возможность
 *    менять его с MD3)_.
 * ```
 *
 * Диалог рисует пункты обычным `Text`, разметку не разбирает, поэтому
 * звёздочки и подчёркивания доезжали до пользователя. Здесь закреплено, что
 * именно должно остаться после очистки.
 */
class MarkdownStripperTest {

    // --- инлайн-разметка -----------------------------------------------------

    @Test
    fun `bold asterisks are removed`() {
        assertEquals("Liquid Glass", MarkdownStripper.stripInline("**Liquid Glass**"))
    }

    @Test
    fun `bold underscores are removed`() {
        assertEquals("Liquid Glass", MarkdownStripper.stripInline("__Liquid Glass__"))
    }

    @Test
    fun `italic asterisk is removed`() {
        assertEquals("есть возможность", MarkdownStripper.stripInline("*есть возможность*"))
    }

    @Test
    fun `italic underscore is removed`() {
        assertEquals("есть возможность", MarkdownStripper.stripInline("_есть возможность_"))
    }

    @Test
    fun `inline code backticks are removed`() {
        assertEquals("versionCode", MarkdownStripper.stripInline("`versionCode`"))
    }

    @Test
    fun `strikethrough is removed`() {
        assertEquals("устарело", MarkdownStripper.stripInline("~~устарело~~"))
    }

    @Test
    fun `link keeps its text and drops the url`() {
        assertEquals(
            "Подробнее",
            MarkdownStripper.stripInline("[Подробнее](https://example.com/release)"),
        )
    }

    @Test
    fun `image is dropped entirely`() {
        assertEquals("Скриншот:", MarkdownStripper.stripInline("Скриншот: ![alt](https://e.com/a.png)"))
    }

    // --- граничные случаи ----------------------------------------------------

    @Test
    fun `bold inside italic is cleaned`() {
        // Вложенность встречается: _(есть возможность менять его с **MD3**)_.
        assertEquals(
            "есть возможность менять его с MD3",
            MarkdownStripper.stripInline("_есть возможность менять его с **MD3**_"),
        )
    }

    @Test
    fun `escaped asterisk stays as a literal`() {
        // \* — это именно звёздочка в тексте, а не начало выделения.
        assertEquals("2 * 3 = 6", MarkdownStripper.stripInline("2 \\* 3 = 6"))
    }

    @Test
    fun `plain text is untouched`() {
        assertEquals(
            "Исправлена загрузка расписания",
            MarkdownStripper.stripInline("Исправлена загрузка расписания"),
        )
    }

    @Test
    fun `double spaces collapse`() {
        assertEquals("a b", MarkdownStripper.stripInline("a    b"))
    }

    @Test
    fun `lone asterisk is not treated as markup`() {
        // Одиночная звёздочка без пары не должна исчезнуть.
        assertEquals("*", MarkdownStripper.stripInline("*"))
    }

    // --- строки целиком ------------------------------------------------------

    @Test
    fun `numbered item loses its number`() {
        // Диалог сам рисует точку-маркер, поэтому «1.» дал бы «• 1. …».
        assertEquals(
            "Добавлен новый стиль оформления Liquid Glass",
            MarkdownStripper.stripLine("1. Добавлен новый стиль оформления **Liquid Glass**"),
        )
    }

    @Test
    fun `numbered item with closing parenthesis loses its number`() {
        assertEquals("Пункт", MarkdownStripper.stripLine("1) Пункт"))
    }

    @Test
    fun `dash bullet loses its marker`() {
        assertEquals("Улучшен UI", MarkdownStripper.stripLine("- Улучшен **UI**"))
    }

    @Test
    fun `asterisk bullet loses its marker`() {
        assertEquals("Улучшен UI", MarkdownStripper.stripLine("* Улучшен **UI**"))
    }

    @Test
    fun `heading loses its hashes`() {
        assertEquals("Что нового", MarkdownStripper.stripLine("### Что нового"))
    }

    @Test
    fun `quote loses its marker`() {
        assertEquals("Важно", MarkdownStripper.stripLine("> Важно"))
    }

    @Test
    fun `horizontal rule becomes empty`() {
        // Иначе в списке появился бы пустой пункт с точкой.
        assertEquals("", MarkdownStripper.stripLine("---"))
        assertEquals("", MarkdownStripper.stripLine("***"))
    }

    @Test
    fun `negative number keeps its minus sign`() {
        // Дефис снимается только вместе с пробелом: «-5» это число, не список.
        assertEquals("-5 градусов", MarkdownStripper.stripLine("-5 градусов"))
    }

    // --- реальное описание релиза 2.0.0 --------------------------------------

    @Test
    fun `real 2_0_0 release body is shown without markup`() {
        val body = """
            1.  Добавлен новый стиль оформления **Liquid Glass** _(есть возможность менять его с MD3)_.
            2. Улучшен **UI**.
            3. Интеграция **полного расписания** в само приложение и возможность **свайпать** его до бесконечности.
        """.trimIndent()

        val notes = GitHubReleaseParser.parseNotes(body)

        assertEquals(
            listOf(
                "Добавлен новый стиль оформления Liquid Glass (есть возможность менять его с MD3).",
                "Улучшен UI.",
                "Интеграция полного расписания в само приложение и возможность свайпать его до бесконечности.",
            ),
            notes.items,
        )

        // Главное: ни одной звёздочки или подчёркивания не осталось.
        notes.items.forEach { item ->
            assertTrue("в пункте осталась разметка: $item", !item.contains("**"))
            assertTrue("в пункте остался курсив: $item", !item.contains("_"))
        }
    }

    @Test
    fun `real 2_0_1 release body joins wrapped paragraphs`() {
        // Описание 2.0.1 написано заголовками и абзацами с ручным переносом.
        // Каждый абзац должен стать одним пунктом целиком, а не обрывками:
        // раньше «…и установленное приложение, и» и «опубликованный APK
        // подписаны…» оказывались двумя разными пунктами.
        val body = """
            ## 2.0.1 — исправление обновления

            ### Что было не так

            Это была ошибка. Подписи совпадали побайтно: и установленное
            приложение, и опубликованный APK подписаны одним сертификатом.

            ---

            **Контрольная сумма** (GitHub считает её сам):

            `sha256:a22128671947b960b0996767859698dd0f903cde0068cbcb88db2321fbd230ea`
        """.trimIndent()

        val notes = GitHubReleaseParser.parseNotes(body)

        assertEquals(
            listOf(
                "2.0.1 — исправление обновления",
                "Что было не так",
                "Это была ошибка. Подписи совпадали побайтно: и установленное " +
                    "приложение, и опубликованный APK подписаны одним сертификатом.",
                "Контрольная сумма (GitHub считает её сам):",
                "sha256:a22128671947b960b0996767859698dd0f903cde0068cbcb88db2321fbd230ea",
            ),
            notes.items,
        )
    }

    @Test
    fun `list items are not merged into one paragraph`() {
        // Соседние пункты списка обязаны остаться разными пунктами, даже если
        // между ними нет пустой строки.
        val notes = GitHubReleaseParser.parseNotes(
            "- Первый пункт\n- Второй пункт\n- Третий пункт",
        )

        assertEquals(listOf("Первый пункт", "Второй пункт", "Третий пункт"), notes.items)
    }

    @Test
    fun `heading does not stick to the paragraph below it`() {
        val notes = GitHubReleaseParser.parseNotes("### Заголовок\nТекст под ним")

        assertEquals(listOf("Заголовок", "Текст под ним"), notes.items)
    }

    @Test
    fun `numbered items stay separate`() {
        val notes = GitHubReleaseParser.parseNotes(
            "1. Первый\n2. Второй",
        )

        assertEquals(listOf("Первый", "Второй"), notes.items)
    }

    @Test
    fun `wrapped line inside a paragraph is joined with a space`() {
        val notes = GitHubReleaseParser.parseNotes("Начало фразы\nи её продолжение")

        assertEquals(listOf("Начало фразы и её продолжение"), notes.items)
    }

    // --- таблицы и блоки кода ------------------------------------------------

    @Test
    fun `table row becomes a readable line`() {
        assertEquals(
            "Сборка — Результат",
            MarkdownStripper.stripLine("| Сборка | Результат |"),
        )
    }

    @Test
    fun `table separator becomes empty`() {
        // Иначе в списке появился бы пункт из одних черт.
        assertEquals("", MarkdownStripper.stripLine("| --- | --- |"))
        assertEquals("", MarkdownStripper.stripLine("|:---|---:|"))
    }

    @Test
    fun `table header is dropped and rows stay separate`() {
        // Шапка без данных бесполезна, а строки таблицы разделены разметкой,
        // не пустой строкой — склеивать их в абзац нельзя.
        val body = """
            | Сборка | Результат |
            | --- | --- |
            | Исходный код, v1.3.0 | ошибка воспроизводится |
            | С исправлением | обновление установилось |
        """.trimIndent()

        val notes = GitHubReleaseParser.parseNotes(body)

        assertEquals(
            listOf(
                "Исходный код, v1.3.0 — ошибка воспроизводится",
                "С исправлением — обновление установилось",
            ),
            notes.items,
        )
    }

    @Test
    fun `code fence markers are dropped`() {
        assertEquals("", MarkdownStripper.stripLine("```"))
        assertEquals("", MarkdownStripper.stripLine("```kotlin"))
    }

    @Test
    fun `content inside a code fence is kept as is`() {
        // Контрольная сумма лежит в блоке кода. Очищать её нельзя: из
        // `sha256:…` исчезли бы подчёркивания, и хеш стал бы неверным.
        val body = """
            **Контрольная сумма:**

            ```
            sha256:a22128671947b960b0996767859698dd0f903cde0068cbcb88db2321fbd230ea
            ```
        """.trimIndent()

        val notes = GitHubReleaseParser.parseNotes(body)

        assertEquals(
            listOf(
                "Контрольная сумма:",
                "sha256:a22128671947b960b0996767859698dd0f903cde0068cbcb88db2321fbd230ea",
            ),
            notes.items,
        )
    }

    @Test
    fun `quote becomes its own item`() {
        // Цитата — дословный текст ошибки, её нельзя приклеить к вводной фразе.
        val notes = GitHubReleaseParser.parseNotes(
            "Приложение писало:\n> Обновление подписано другим ключом",
        )

        assertEquals(
            listOf("Приложение писало:", "Обновление подписано другим ключом"),
            notes.items,
        )
    }

    @Test
    fun `mandatory flag is still detected after markdown cleanup`() {
        // Метка стоит до очистки — регрессия здесь сломала бы обязательные
        // обновления.
        val notes = GitHubReleaseParser.parseNotes(
            "!mandatory\n## Важно\n- **Обновитесь**",
        )

        assertTrue(notes.mandatory)
        assertEquals(listOf("Важно", "Обновитесь"), notes.items)
    }
}
