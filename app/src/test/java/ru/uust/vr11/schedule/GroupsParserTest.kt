package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.uust.vr11.schedule.data.GroupsParser

class GroupsParserTest {

    private val html = """
        <html><body>
        <ul>
            <li><div style="display: none;">2549</div><a href="#">VR11</a></li>
            <li><div style="display: none;">2550</div><a href="#">VR21</a></li>
        </ul>
        <ul>
            <li><div style="display: none;">2551</div><a href="#">VR31</a></li>
            <li><div style="display: none;">2552</div><a href="#">VR41</a></li>
            <li><div style="display: none;">2553</div><a href="#">ПИ-101</a></li>
        </ul>
        <ul>
            <li><div style="display: none;">2553</div><a href="#">ПИ-101</a></li>
            <li><a href="#">Без идентификатора</a></li>
        </ul>
        </body></html>
    """.trimIndent()

    @Test
    fun `merges all lists into single group list`() {
        val groups = GroupsParser.parse(html)

        assertEquals(5, groups.size)
        assertEquals(listOf("VR11", "VR21", "VR31", "VR41", "ПИ-101"), groups.map { it.name })
        assertEquals(listOf(2549, 2550, 2551, 2552, 2553), groups.map { it.id })
    }

    @Test
    fun `skips items without id`() {
        val groups = GroupsParser.parse(html)

        assertEquals(0, groups.count { it.name == "Без идентификатора" })
    }

    @Test
    fun `first group has expected id and name`() {
        val first = GroupsParser.parse(html).first()

        assertEquals(2549, first.id)
        assertEquals("VR11", first.name)
    }
}
