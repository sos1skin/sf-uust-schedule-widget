package ru.uust.vr11.schedule.data.update

import org.json.JSONException
import org.json.JSONObject
import ru.uust.vr11.schedule.model.ApkAsset
import ru.uust.vr11.schedule.model.ApkSelection
import ru.uust.vr11.schedule.model.AppVersion
import ru.uust.vr11.schedule.model.ReleaseInfo
import ru.uust.vr11.schedule.model.UpdateException
import java.time.Instant
import java.time.format.DateTimeParseException

/**
 * Разбор ответа `GET /repos/{owner}/{repo}/releases/latest`.
 *
 * Работает на `org.json`, который уже есть в проекте (`ScheduleCache` использует
 * его же), поэтому новых зависимостей не появляется.
 */
object GitHubReleaseParser {

    /** Метка в первой непустой строке описания — обновление обязательно. */
    const val MANDATORY_FLAG = "!mandatory"

    /**
     * @throws UpdateException если JSON битый или в нём нет версии.
     */
    fun parse(json: String): ReleaseInfo {
        val root = try {
            JSONObject(json)
        } catch (error: JSONException) {
            throw UpdateException("Некорректный ответ GitHub", error)
        }

        // Признак «это не релиз, а сообщение об ошибке API».
        if (root.has("message") && !root.has("tag_name")) {
            throw UpdateException(
                "GitHub вернул ошибку: ${root.optString("message")}",
            )
        }

        val tag = root.optString("tag_name").trim()
        val version = AppVersion.parse(tag)
            ?: throw UpdateException("Не удалось разобрать версию из тега «$tag»")

        val body = root.optString("body").orEmpty()
        val notes = parseNotes(body)

        return ReleaseInfo(
            tag = tag,
            version = version,
            title = root.optString("name").trim().ifEmpty { tag },
            mandatory = notes.mandatory,
            notes = notes.items,
            publishedAt = parseInstant(root.optString("published_at")),
            htmlUrl = root.optString("html_url").trim(),
            apk = selectApk(root.optJSONArray("assets")),
        )
    }

    /**
     * Делит описание на метку и пункты списка.
     *
     * Метка ищется в первой непустой строке и удаляется из текста для
     * пользователя. Дальше каждая строка очищается [MarkdownStripper]: диалог
     * показывает пункты обычным текстом, поэтому `**жирный**`, ссылки, инлайн-код
     * и нумерация `1.` должны быть сняты заранее — иначе они видны как есть.
     *
     * Строки одного абзаца склеиваются. В описаниях релизов абзац часто
     * переносят руками, и если считать каждую строку отдельным пунктом, текст
     * рвётся посередине фразы: «…и установленное приложение, и» — один пункт,
     * «опубликованный APK подписаны…» — другой. Границей пункта считается
     * пустая строка, заголовок, разделитель и маркер списка.
     *
     * Пустые после очистки строки пропускаются: заголовки `###`, разделители
     * `---` и цитаты не должны превращаться в пустые пункты с точкой.
     */
    fun parseNotes(body: String): ParsedNotes {
        val lines = body.lines()
        val firstContentIndex = lines.indexOfFirst { it.isNotBlank() }

        val mandatory = firstContentIndex >= 0 &&
            lines[firstContentIndex].trim().equals(MANDATORY_FLAG, ignoreCase = true)

        val contentStart = if (mandatory) firstContentIndex + 1 else 0

        val items = mutableListOf<String>()
        val paragraph = StringBuilder()

        fun flush() {
            val text = paragraph.toString().trim()
            if (text.isNotEmpty()) items += text
            paragraph.setLength(0)
        }

        val content = lines.drop(contentStart)
        var inFence = false

        for ((index, raw) in content.withIndex()) {
            val trimmed = raw.trim()

            // Ограда блока кода. Внутри ограды строки берутся как есть: это
            // код или контрольная сумма, и очищать в них нечего — иначе из
            // `sha256:…` пропали бы подчёркивания, а из кода — звёздочки.
            if (MarkdownStripper.isFence(trimmed)) {
                flush()
                inFence = !inFence
                continue
            }
            if (inFence) {
                flush()
                if (trimmed.isNotEmpty()) items += trimmed
                continue
            }

            // Пустая строка и разделитель закрывают текущий абзац.
            if (trimmed.isEmpty() || MarkdownStripper.isSeparator(trimmed)) {
                flush()
                continue
            }

            // Шапка таблицы: строка, за которой идёт разделитель `| --- |`.
            // Сама шапка не нужна — в списке изменений она повторяла бы
            // названия колонок без данных.
            if (MarkdownStripper.isTableRow(trimmed) &&
                index + 1 < content.size &&
                MarkdownStripper.isTableSeparator(content[index + 1].trim())
            ) {
                flush()
                continue
            }

            // Разделитель шапки без шапки — тоже мусор.
            if (MarkdownStripper.isTableSeparator(trimmed)) {
                flush()
                continue
            }

            // Строка таблицы — отдельный пункт: соседние строки разделяет
            // разметка, а не пустая строка, и склеивать их в абзац нельзя.
            if (MarkdownStripper.isTableRow(trimmed)) {
                flush()
                val row = MarkdownStripper.stripLine(trimmed)
                if (row.isNotEmpty()) items += row
                continue
            }

            // Заголовок, элемент списка и цитата начинают новый пункт.
            val standalone = MarkdownStripper.isHeading(trimmed) ||
                MarkdownStripper.startsListItem(trimmed) ||
                MarkdownStripper.isQuote(trimmed)
            if (standalone) flush()

            val cleaned = MarkdownStripper.stripLine(trimmed)
            if (cleaned.isEmpty()) {
                flush()
                continue
            }

            if (paragraph.isNotEmpty()) paragraph.append(' ')
            paragraph.append(cleaned)

            if (standalone) flush()
        }
        flush()

        return ParsedNotes(mandatory = mandatory, items = items)
    }

    /** Метка и список изменений, уже очищенные для показа. */
    data class ParsedNotes(
        val mandatory: Boolean,
        val items: List<String>,
    )

    /**
     * Ищет APK среди всех вложений независимо от названия файла.
     *
     * Решение «сколько APK» принимается здесь, а не в UI: если файлов два,
     * выбирать наугад нельзя, и вызывающая сторона должна получить явный признак
     * неоднозначности.
     */
    fun selectApk(assets: org.json.JSONArray?): ApkSelection {
        if (assets == null || assets.length() == 0) return ApkSelection.Missing

        val apks = buildList {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                if (!name.endsWith(".apk", ignoreCase = true)) continue

                val url = asset.optString("browser_download_url").trim()
                if (url.isEmpty()) continue

                add(
                    ApkAsset(
                        name = name,
                        size = asset.optLong("size", 0L),
                        downloadUrl = url,
                        sha256 = parseDigest(asset.optString("digest")),
                    ),
                )
            }
        }

        return when (apks.size) {
            0 -> ApkSelection.Missing
            1 -> ApkSelection.Found(apks.first())
            else -> ApkSelection.Ambiguous(apks.map { it.name })
        }
    }

    /**
     * Приводит `digest` к чистому hex в нижнем регистре.
     *
     * GitHub отдаёт `sha256:0123ab...`. Префикс срезается, регистр выравнивается,
     * а всё, что не похоже на SHA-256, превращается в `null` — установка такого
     * файла будет запрещена.
     */
    fun parseDigest(digest: String?): String? {
        val raw = digest?.trim().orEmpty()
        if (raw.isEmpty()) return null

        val hex = raw.substringAfter(':', missingDelimiterValue = raw)
            .trim()
            .lowercase()

        val valid = hex.length == SHA256_HEX_LENGTH && hex.all { it in HEX_DIGITS }
        return hex.takeIf { valid }
    }

    private fun parseInstant(value: String?): Instant? {
        val raw = value?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return try {
            Instant.parse(raw)
        } catch (error: DateTimeParseException) {
            null
        }
    }

    private const val SHA256_HEX_LENGTH = 64
    private const val HEX_DIGITS = "0123456789abcdef"
}
