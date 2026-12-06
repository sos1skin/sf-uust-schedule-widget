package ru.uust.vr11.schedule.data

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import ru.uust.vr11.schedule.model.Faculty

/**
 * Парсер главной страницы https://edu.str.uust.ru/.
 *
 * Пункты меню — это элементы с атрибутом `onClick`, внутри которого лежит
 * числовой id факультета, например `onClick="getList(7)"`. Служебные пункты
 * меню отбрасываются.
 */
object FacultiesParser {

    /** Пункты меню, которые не являются факультетами. */
    private val EXCLUDED_TITLES = listOf(
        "перейти на сайт сф уунит",
        "кабинеты",
        "преподаватели",
        "официальный бот вконтакте",
    )

    private val CALL_ARGUMENT = Regex("""\(\s*(\d{1,6})""")
    private val ANY_NUMBER = Regex("""(\d{1,6})""")

    fun parse(html: String): List<Faculty> {
        val document = Jsoup.parse(html)
        val result = LinkedHashMap<Int, Faculty>()

        document.select("[onclick]").forEach { element ->
            val name = element.text().trim()
            if (name.isBlank()) return@forEach
            if (isExcluded(name)) return@forEach

            val id = extractId(element.attr("onclick")) ?: return@forEach
            result.putIfAbsent(id, Faculty(id = id, name = name))
        }

        return result.values.toList()
    }

    private fun isExcluded(name: String): Boolean {
        val normalized = name.lowercase().replace('ё', 'е')
        return EXCLUDED_TITLES.any { normalized.contains(it) }
    }

    /** `getList(7)` → 7; если вызова нет, берём первое число из атрибута. */
    fun extractId(onClick: String): Int? {
        CALL_ARGUMENT.find(onClick)?.let { match ->
            return match.groupValues[1].toIntOrNull()
        }
        return ANY_NUMBER.find(onClick)?.value?.toIntOrNull()
    }
}
