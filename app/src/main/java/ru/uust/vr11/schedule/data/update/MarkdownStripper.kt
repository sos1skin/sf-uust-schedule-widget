package ru.uust.vr11.schedule.data.update

/**
 * Очистка markdown-разметки в описании релиза.
 *
 * Диалог обновления показывает текст как есть: это обычный `Text`, без разбора
 * разметки. Поэтому `**Liquid Glass**` доезжало до пользователя вместе со
 * звёздочками — в релизе 2.0.0 так и было видно:
 *
 * ```
 * 1. Добавлен новый стиль оформления **Liquid Glass** _(есть возможность
 *    менять его с MD3)_.
 * ```
 *
 * Полноценный Markdown здесь не нужен и вреден: тащить парсер ради пяти
 * символов — лишняя зависимость и лишний вес. Нужно ровно то, что люди реально
 * пишут в описаниях релизов.
 *
 * Функция чистая и без зависимостей от Android: её поведение закреплено тестом
 * [MarkdownStripperTest].
 */
object MarkdownStripper {

    /**
     * Убирает разметку из одной строки.
     *
     * Порядок важен: сначала картинки и ссылки, потом код, потому что внутри
     * них могут стоять символы, которые иначе были бы приняты за выделение.
     */
    fun stripInline(raw: String): String {
        var text = raw

        // Изображения: ![alt](url) -> пусто. В описании релиза картинка всё
        // равно не отрисуется, а alt-текст в списке изменений только мешает.
        //
        // Обязательно до ссылок: шаблон ссылки совпадает и с `[alt](url)`
        // внутри картинки, и после него остался бы одинокий «!».
        text = IMAGE.replace(text, "")

        // Ссылки: [текст](url) -> текст. После ссылок, иначе скобки и звёздочки
        // внутри URL попадут под очистку и останется мусор.
        text = LINK.replace(text) { it.groupValues[1] }

        // Инлайн-код: `code` -> code.
        text = INLINE_CODE.replace(text) { it.groupValues[1] }

        // Жирный и курсив: **text**, __text__, *text*, _text_ -> text.
        // Двойные маркеры снимаются первыми, иначе одиночный шаблон съест
        // только половину пары и оставит одну звёздочку.
        text = BOLD_STAR.replace(text) { it.groupValues[1] }
        text = BOLD_UNDERSCORE.replace(text) { it.groupValues[1] }
        text = ITALIC_STAR.replace(text) { it.groupValues[1] }
        text = ITALIC_UNDERSCORE.replace(text) { it.groupValues[1] }

        // Зачёркивание: ~~text~~ -> text.
        text = STRIKE.replace(text) { it.groupValues[1] }

        // Экранированные символы: \* -> *. Должно идти последним, чтобы
        // экранированная звёздочка не была принята за начало выделения.
        text = ESCAPED.replace(text) { it.groupValues[1] }

        return text.replace(MULTIPLE_SPACES, " ").trim()
    }

    /**
     * Начинается ли строка с заголовка (`#`, `##`, …).
     *
     * Заголовок в описании релиза — отдельная мысль, поэтому он не должен
     * склеиваться с соседним абзацем.
     */
    fun isHeading(raw: String): Boolean = HEADING.containsMatchIn(raw.trim())

    /** Горизонтальный разделитель (`---`, `***`, `___`). */
    fun isSeparator(raw: String): Boolean = HORIZONTAL_RULE.matches(raw.trim())

    /**
     * Цитата (`> текст`).
     *
     * Отдельный пункт: цитата в описании — это, как правило, приведённая
     * дословно ошибка или ответ, и склеивать её с вводной фразой нельзя.
     */
    fun isQuote(raw: String): Boolean = QUOTE.containsMatchIn(raw.trim())

    /**
     * Начинается ли строка с маркера списка или нумерации.
     *
     * Такой строкой начинается новый пункт: склеивать её с предыдущей нельзя,
     * иначе «- Пункт A» и «- Пункт B» превратятся в один пункт.
     */
    fun startsListItem(raw: String): Boolean {
        val text = raw.trim()
        return BULLET.containsMatchIn(text) || ORDERED.containsMatchIn(text)
    }

    /**
     * Строка таблицы: `| Сборка | Результат |`.
     *
     * Каждая строка таблицы — отдельный пункт. Без этого соседние строки
     * склеились бы в один абзац: в таблицах их разделяют не пустые строки, а
     * сама разметка.
     */
    fun isTableRow(raw: String): Boolean = TABLE_ROW.matches(raw.trim())

    /** Разделитель шапки таблицы: `| --- | --- |`. */
    fun isTableSeparator(raw: String): Boolean = TABLE_SEPARATOR.matches(raw.trim())

    /** Ограда блока кода: ``` или ~~~ (в том числе с языком). */
    fun isFence(raw: String): Boolean = FENCE.matches(raw.trim())

    /**
     * Нормализует одну строку описания для списка изменений.
     *
     * Снимает заголовки (`#`, `##`, `###`), маркеры списка (`-`, `*`, `•`) и
     * нумерацию (`1.`, `1)`), затем — инлайн-разметку.
     *
     * Нумерация снимается намеренно: диалог рисует каждый пункт отдельной
     * строкой с собственной точкой-маркером, поэтому «1.» в начале давал бы
     * «• 1. Добавлен…». Само число не теряется — оно и так задаётся порядком.
     *
     * @return очищенный текст; пустая строка, если после очистки ничего не
     *   осталось (например, строка была только разделителем `---`).
     */
    fun stripLine(raw: String): String {
        var text = raw.trim()

        // Горизонтальные разделители: ---, ***, ___ — в списке изменений
        // выглядят как пустой пункт с точкой.
        if (HORIZONTAL_RULE.matches(text)) return ""

        // Ограда блока кода: ``` — это разметка, а не содержимое.
        if (FENCE.matches(text)) return ""

        // Разделитель шапки таблицы: | --- | --- |. Данных в нём нет, и в
        // списке он выглядел бы пунктом из одних черт.
        if (TABLE_SEPARATOR.matches(text)) return ""

        // Строка таблицы: | Сборка | Результат | -> «Сборка — Результат».
        // Черты убираются, ячейки разделяются тире: в списке изменений это
        // читается как обычная фраза, а не как обломок таблицы.
        if (TABLE_ROW.matches(text)) {
            return text.trim('|')
                .split('|')
                .map { stripInline(it) }
                .filter { it.isNotEmpty() }
                .joinToString(" — ")
        }

        // Заголовки: ##, ### и так далее.
        text = HEADING.replaceFirst(text, "").trim()

        // Цитата: > текст.
        text = QUOTE.replaceFirst(text, "").trim()

        // Маркеры списка. Дефис снимается только вместе с пробелом, иначе
        // «-5 градусов» превратилось бы в «5 градусов».
        text = BULLET.replaceFirst(text, "").trim()

        // Нумерация: 1. или 1) в начале строки.
        text = ORDERED.replaceFirst(text, "").trim()

        // Жирный пункт целиком — частая запись «**Что нового**». После
        // очистки он станет обычной строкой, и это нормально: диалог покажет
        // её тем же стилем, что и остальные.
        return stripInline(text)
    }

    // Ссылка: [текст](url). Текст может содержать вложенные скобки — не
    // поддерживаем, в описаниях релизов такого не встречается.
    private val LINK = Regex("""\[([^\]]*)\]\([^)]*\)""")

    // Изображение: ![alt](url).
    private val IMAGE = Regex("""!\[[^\]]*\]\([^)]*\)""")

    private val INLINE_CODE = Regex("""`+([^`]*)`+""")
    private val BOLD_STAR = Regex("""\*\*(.+?)\*\*""")
    private val BOLD_UNDERSCORE = Regex("""__(.+?)__""")
    private val ITALIC_STAR = Regex("""\*(.+?)\*""")
    private val ITALIC_UNDERSCORE = Regex("""_(.+?)_""")
    private val STRIKE = Regex("""~~(.+?)~~""")
    private val ESCAPED = Regex("""\\([\\`*_{}\[\]()#+\-.!~>])""")

    private val HEADING = Regex("""^#{1,6}\s*""")
    private val QUOTE = Regex("""^>\s*""")
    private val BULLET = Regex("""^[-*•]\s+""")
    private val ORDERED = Regex("""^\d+[.)]\s+""")
    private val HORIZONTAL_RULE = Regex("""^([-*_])\1{2,}$""")

    // Ограда блока кода: ```, ```kotlin, ~~~. Хвост после ограды — язык.
    private val FENCE = Regex("""^(```|~~~).*$""")

    // Строка таблицы: начинается и кончается чертой.
    private val TABLE_ROW = Regex("""^\|.*\|$""")

    // Разделитель шапки: | --- | :---: | — ячейки только из черт и двоеточий.
    private val TABLE_SEPARATOR = Regex("""^\|[\s:|-]+\|$""")

    private val MULTIPLE_SPACES = Regex("""\s{2,}""")
}
