package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.data.FacultiesParser

class FacultiesParserTest {

    private val html = """
        <html><body>
        <div id="menu">
            <div class="item" onClick="getList(7)">Факультет математики и информационных технологий</div>
            <div class="item" onClick="getList(3)">Филологический факультет</div>
            <div class="item" onClick="getList(12)">Колледж</div>
            <div class="item" onClick="window.open('https://sf.uust.ru')">Перейти на сайт СФ УУНиТ</div>
            <div class="item" onClick="getCabinets()">Кабинеты</div>
            <div class="item" onClick="getPreps()">Преподаватели</div>
            <div class="item" onClick="window.open('https://vk.com/bot')">Официальный бот ВКонтакте</div>
        </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `parses faculties with ids`() {
        val faculties = FacultiesParser.parse(html)

        assertEquals(3, faculties.size)
        assertEquals(7, faculties[0].id)
        assertEquals("Факультет математики и информационных технологий", faculties[0].name)
        assertEquals(3, faculties[1].id)
        assertEquals(12, faculties[2].id)
    }

    @Test
    fun `excludes service menu items`() {
        val names = FacultiesParser.parse(html).map { it.name.lowercase() }

        assertTrue(names.none { it.contains("перейти на сайт") })
        assertTrue(names.none { it.contains("кабинеты") })
        assertTrue(names.none { it.contains("преподаватели") })
        assertTrue(names.none { it.contains("бот") })
    }

    @Test
    fun `extracts id from onClick`() {
        assertEquals(7, FacultiesParser.extractId("getList(7)"))
        assertEquals(7, FacultiesParser.extractId("getList( 7 )"))
        assertEquals(2549, FacultiesParser.extractId("getGroups(2549,'VR11')"))
        assertNull(FacultiesParser.extractId("openSite()"))
    }

    @Test
    fun `deduplicates repeated faculties`() {
        val duplicated = """
            <div onClick="getList(7)">ФМИТ</div>
            <div onClick="getList(7)">ФМИТ</div>
        """.trimIndent()

        assertEquals(1, FacultiesParser.parse(duplicated).size)
    }
}
