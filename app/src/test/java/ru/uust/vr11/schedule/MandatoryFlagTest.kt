package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.data.update.GitHubReleaseParser

/**
 * Метка `!mandatory` и очистка описания для показа.
 *
 * Метка — обычная первая строка `body`, поэтому важно не принять за неё строку
 * с отступом, пустую строку в начале или текст в середине описания.
 */
class MandatoryFlagTest {

    @Test
    fun `flag on first line marks release as mandatory`() {
        val notes = GitHubReleaseParser.parseNotes(
            """
            !mandatory

            - Исправлена загрузка расписания
            - Добавлены новые настройки
            """.trimIndent(),
        )

        assertTrue(notes.mandatory)
        assertEquals(
            listOf("Исправлена загрузка расписания", "Добавлены новые настройки"),
            notes.items,
        )
    }

    @Test
    fun `flag is removed from displayed text`() {
        val notes = GitHubReleaseParser.parseNotes("!mandatory\n- Единственный пункт")

        assertTrue(notes.mandatory)
        // Метки в списке изменений быть не должно.
        assertFalse(notes.items.any { it.contains("!mandatory") })
        assertEquals(listOf("Единственный пункт"), notes.items)
    }

    @Test
    fun `flag after leading blank lines is still detected`() {
        // GitHub обрезает не всё: в теле могут остаться пустые строки сверху.
        val notes = GitHubReleaseParser.parseNotes("\n\n!mandatory\n\n- Пункт")

        assertTrue(notes.mandatory)
        assertEquals(listOf("Пункт"), notes.items)
    }

    @Test
    fun `flag is case insensitive`() {
        assertTrue(GitHubReleaseParser.parseNotes("!MANDATORY\n- Пункт").mandatory)
        assertTrue(GitHubReleaseParser.parseNotes("!Mandatory\n- Пункт").mandatory)
    }

    @Test
    fun `absent flag leaves release optional`() {
        val notes = GitHubReleaseParser.parseNotes("- Обычный пункт\n- Ещё один")

        assertFalse(notes.mandatory)
        assertEquals(listOf("Обычный пункт", "Ещё один"), notes.items)
    }

    @Test
    fun `flag in the middle of body is not mandatory`() {
        // Требование: метка работает только в первой непустой строке.
        val notes = GitHubReleaseParser.parseNotes("- Пункт\n!mandatory\n- Ещё пункт")

        assertFalse(notes.mandatory)
        assertTrue(notes.items.any { it.contains("!mandatory") })
    }

    @Test
    fun `empty body has no flag and no items`() {
        val notes = GitHubReleaseParser.parseNotes("")

        assertFalse(notes.mandatory)
        assertTrue(notes.items.isEmpty())
    }

    @Test
    fun `markdown list markers and headings are stripped`() {
        val notes = GitHubReleaseParser.parseNotes(
            """
            ### Что нового
            * Первый пункт
            - Второй пункт
            • Третий пункт
            """.trimIndent(),
        )

        assertEquals(listOf("Что нового", "Первый пункт", "Второй пункт", "Третий пункт"), notes.items)
    }

    @Test
    fun `mandatory with no other content gives empty notes`() {
        val notes = GitHubReleaseParser.parseNotes("!mandatory")

        assertTrue(notes.mandatory)
        assertTrue(notes.items.isEmpty())
    }
}
