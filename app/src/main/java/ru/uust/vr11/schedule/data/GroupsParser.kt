package ru.uust.vr11.schedule.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import ru.uust.vr11.schedule.model.Group

/**
 * Парсер ответа https://edu.str.uust.ru/php/getList.php?faculty=<id>.
 *
 * Сервер отдаёт несколько `<ul>`, внутри которых лежат `<li>`:
 * скрытый `<div style="display: none;">2549</div>` — id группы,
 * `<a>VR11</a>` — её название.
 */
object GroupsParser {

    fun parse(html: String): List<Group> {
        val document = Jsoup.parse(html)
        val result = LinkedHashMap<Int, Group>()

        document.select("li").forEach { li ->
            val id = extractId(li) ?: return@forEach
            val name = li.selectFirst("a")?.text()?.trim().orEmpty()
            if (name.isBlank()) return@forEach
            result.putIfAbsent(id, Group(id = id, name = name))
        }

        return result.values.toList()
    }

    private fun extractId(li: Element): Int? {
        li.selectFirst("div")?.text()?.trim()?.toIntOrNull()?.let { return it }
        // Страховка, если скрытый div оказался не первым.
        return li.select("div").firstNotNullOfOrNull { it.text().trim().toIntOrNull() }
    }
}
