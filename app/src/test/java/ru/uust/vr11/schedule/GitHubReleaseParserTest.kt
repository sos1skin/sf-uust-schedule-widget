package ru.uust.vr11.schedule

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.data.update.GitHubReleaseParser
import ru.uust.vr11.schedule.model.ApkSelection
import ru.uust.vr11.schedule.model.AppVersion
import ru.uust.vr11.schedule.model.UpdateException

/**
 * Разбор ответа GitHub Releases и поиск APK среди вложений.
 *
 * Тест повторяет структуру настоящего ответа API (см. релиз v1.2.0 репозитория):
 * `tag_name`, `name`, `body`, `published_at`, `html_url`, `assets[].digest`.
 */
class GitHubReleaseParserTest {

    private val realDigest =
        "sha256:713621552b3953dfdf5df9af3dcaa2c179767825fb35e15ed1a86c9fd7416788"

    private fun asset(
        name: String,
        size: Long = 12_484_088L,
        url: String = "https://github.com/o/r/releases/download/v1.2.0/$name",
        digest: String? = null,
    ): JSONObject = JSONObject().apply {
        put("name", name)
        put("size", size)
        put("browser_download_url", url)
        if (digest != null) put("digest", digest)
    }

    private fun release(
        tag: String = "v1.2.0",
        name: String = "v1.2.0 — Мгновенное переключение пар по звонкам",
        body: String = "- Исправлена загрузка расписания\n- Улучшена производительность",
        assets: JSONArray? = JSONArray().put(asset("app-debug.apk", digest = realDigest)),
    ): String = JSONObject().apply {
        put("tag_name", tag)
        put("name", name)
        put("body", body)
        put("published_at", "2026-12-07T10:54:47Z")
        put("html_url", "https://github.com/o/r/releases/tag/$tag")
        if (assets != null) put("assets", assets)
    }.toString()

    @Test
    fun `parses real github release payload`() {
        val release = GitHubReleaseParser.parse(release())

        assertEquals("v1.2.0", release.tag)
        assertEquals(AppVersion(1, 2, 0), release.version)
        assertEquals("v1.2.0 — Мгновенное переключение пар по звонкам", release.title)
        assertEquals(
            listOf("Исправлена загрузка расписания", "Улучшена производительность"),
            release.notes,
        )
        assertFalse(release.mandatory)
        assertEquals(2026, release.publishedAt!!.atZone(java.time.ZoneOffset.UTC).year)
        assertEquals("https://github.com/o/r/releases/tag/v1.2.0", release.htmlUrl)

        val apk = release.apk as ApkSelection.Found
        assertEquals("app-debug.apk", apk.asset.name)
        assertEquals(12_484_088L, apk.asset.size)
        assertEquals(
            "713621552b3953dfdf5df9af3dcaa2c179767825fb35e15ed1a86c9fd7416788",
            apk.asset.sha256,
        )
    }

    @Test
    fun `empty body gives empty notes without failing`() {
        // Реальный релиз v1.2.0 опубликован именно с пустым body.
        val release = GitHubReleaseParser.parse(release(body = ""))

        assertTrue(release.notes.isEmpty())
        assertFalse(release.mandatory)
    }

    @Test
    fun `title falls back to tag when name is blank`() {
        val release = GitHubReleaseParser.parse(release(name = ""))

        assertEquals("v1.2.0", release.title)
    }

    @Test
    fun `broken json throws update exception`() {
        val error = runCatching { GitHubReleaseParser.parse("{ not json") }.exceptionOrNull()

        assertTrue(error is UpdateException)
    }

    @Test
    fun `api error payload throws update exception`() {
        val payload = JSONObject().put("message", "Not Found").toString()

        val error = runCatching { GitHubReleaseParser.parse(payload) }.exceptionOrNull()

        assertTrue(error is UpdateException)
    }

    @Test
    fun `missing tag throws update exception`() {
        val payload = JSONObject().put("name", "Без тега").toString()

        val error = runCatching { GitHubReleaseParser.parse(payload) }.exceptionOrNull()

        assertTrue(error is UpdateException)
    }

    @Test
    fun `unparseable tag throws update exception`() {
        val error = runCatching {
            GitHubReleaseParser.parse(release(tag = "latest"))
        }.exceptionOrNull()

        assertTrue(error is UpdateException)
    }

    @Test
    fun `missing published_at is tolerated`() {
        val payload = JSONObject()
            .put("tag_name", "v2.0.0")
            .put("name", "v2")
            .put("body", "")
            .put("html_url", "https://example.com")
            .toString()

        val release = GitHubReleaseParser.parse(payload)

        assertNull(release.publishedAt)
    }
}
