package ru.uust.vr11.schedule

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.data.update.GitHubReleaseParser
import ru.uust.vr11.schedule.model.ApkSelection

/**
 * Поиск APK среди вложений релиза и проверка формата `digest`.
 *
 * Выбирать файл «наугад» нельзя: в релизе могут лежать два APK (например,
 * debug и release), и установка не того приведёт к отказу установщика.
 */
class ApkAssetTest {

    private fun asset(
        name: String,
        digest: String? = "sha256:" + "a".repeat(64),
        url: String = "https://example.com/$name",
        size: Long = 1024L,
    ): JSONObject = JSONObject().apply {
        put("name", name)
        put("size", size)
        put("browser_download_url", url)
        if (digest != null) put("digest", digest)
    }

    private fun assets(vararg items: JSONObject): JSONArray = JSONArray().apply {
        items.forEach { put(it) }
    }

    @Test
    fun `single apk is selected regardless of file name`() {
        val selection = GitHubReleaseParser.selectApk(
            assets(
                asset("readme.txt"),
                asset("sources.zip"),
                // Имя не шаблонное — ориентируемся только на расширение.
                asset("schedule-1.2.0-release.apk"),
            ),
        )

        val found = selection as ApkSelection.Found
        assertEquals("schedule-1.2.0-release.apk", found.asset.name)
        assertEquals(1024L, found.asset.size)
    }

    @Test
    fun `no apk is reported as missing`() {
        val selection = GitHubReleaseParser.selectApk(
            assets(asset("notes.md"), asset("archive.zip")),
        )

        assertEquals(ApkSelection.Missing, selection)
    }

    @Test
    fun `null and empty assets are missing`() {
        assertEquals(ApkSelection.Missing, GitHubReleaseParser.selectApk(null))
        assertEquals(ApkSelection.Missing, GitHubReleaseParser.selectApk(JSONArray()))
    }

    @Test
    fun `two apks are reported as ambiguous`() {
        val selection = GitHubReleaseParser.selectApk(
            assets(asset("app-debug.apk"), asset("app-release.apk")),
        )

        val ambiguous = selection as ApkSelection.Ambiguous
        assertEquals(listOf("app-debug.apk", "app-release.apk"), ambiguous.names)
    }

    @Test
    fun `apk extension is matched case insensitively`() {
        val selection = GitHubReleaseParser.selectApk(assets(asset("App.APK")))

        val found = selection as ApkSelection.Found
        assertEquals("App.APK", found.asset.name)
    }

    @Test
    fun `asset without download url is ignored`() {
        // Битое вложение не должно приводить к неоднозначности.
        val selection = GitHubReleaseParser.selectApk(
            assets(asset("good.apk"), asset("broken.apk", url = "")),
        )

        val found = selection as ApkSelection.Found
        assertEquals("good.apk", found.asset.name)
    }

    @Test
    fun `digest prefix is stripped and lowercased`() {
        val upper = "SHA256:" + "ABCDEF".repeat(10) + "ABCD"
        assertEquals("abcdef".repeat(10) + "abcd", GitHubReleaseParser.parseDigest(upper))
    }

    @Test
    fun `digest without prefix is accepted`() {
        val hex = "b".repeat(64)

        assertEquals(hex, GitHubReleaseParser.parseDigest(hex))
    }

    @Test
    fun `missing digest becomes null`() {
        assertNull(GitHubReleaseParser.parseDigest(null))
        assertNull(GitHubReleaseParser.parseDigest(""))
        assertNull(GitHubReleaseParser.parseDigest("   "))
    }

    @Test
    fun `malformed digest becomes null`() {
        // Слишком короткий, слишком длинный, не hex и чужой алгоритм.
        assertNull(GitHubReleaseParser.parseDigest("sha256:abc"))
        assertNull(GitHubReleaseParser.parseDigest("sha256:" + "a".repeat(65)))
        assertNull(GitHubReleaseParser.parseDigest("sha256:" + "z".repeat(64)))
        assertNull(GitHubReleaseParser.parseDigest("sha1:" + "a".repeat(40)))
    }

    @Test
    fun `apk without digest is still selectable but marked unchecked`() {
        // Файл находится, но sha256 == null — установку запретит верификатор.
        val selection = GitHubReleaseParser.selectApk(assets(asset("app.apk", digest = null)))

        val found = selection as ApkSelection.Found
        assertNull(found.asset.sha256)
    }

    @Test
    fun `assets field absent from payload means missing apk`() {
        val payload = JSONObject().apply {
            put("tag_name", "v1.0.0")
            put("name", "v1")
            put("body", "")
        }.toString()

        val release = GitHubReleaseParser.parse(payload)

        assertEquals(ApkSelection.Missing, release.apk)
    }

    @Test
    fun `single apk selection carries download url`() {
        val selection = GitHubReleaseParser.selectApk(
            assets(asset("app.apk", url = "https://github.com/o/r/releases/download/v1/app.apk")),
        )

        val found = selection as ApkSelection.Found
        assertTrue(found.asset.downloadUrl.endsWith("app.apk"))
    }
}
