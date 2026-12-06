package ru.uust.vr11.schedule.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

/**
 * Сетевой слой сайта edu.str.uust.ru:
 * главная страница, список групп факультета и расписание группы.
 */
class ScheduleApi {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /** Главная страница — источник списка факультетов. */
    suspend fun fetchMainPage(): String = get(BASE_URL)

    /** Список групп факультета. */
    suspend fun fetchGroups(facultyId: Int): String = get(
        BASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("php/getList.php")
            .addQueryParameter("faculty", facultyId.toString())
            .build()
            .toString(),
    )

    /**
     * Расписание группы.
     *
     * @param week 0 — текущая неделя, 1 — следующая.
     */
    suspend fun fetchWeek(groupId: Int, week: Int): String = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("type", "2")
            .add("id", groupId.toString())
            .add("week", week.toString())
            .build()

        val request = Request.Builder()
            .url(SCHEDULE_URL)
            .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            .post(formBody)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body ?: error("Пустой ответ сервера")
            decode(body.bytes(), body.contentType())
        }
    }

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body ?: error("Пустой ответ сервера")
            decode(body.bytes(), body.contentType())
        }
    }

    /**
     * Сервер исторически может отдавать windows-1251, поэтому пробуем UTF-8,
     * а при наличии «битых» символов перечитываем как cp1251.
     */
    private fun decode(bytes: ByteArray, contentType: MediaType?): String {
        val declared = contentType?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        val text = String(bytes, declared)
        if (!text.contains('\uFFFD')) return text
        return runCatching { String(bytes, Charset.forName("windows-1251")) }.getOrDefault(text)
    }

    companion object {
        const val BASE_URL = "https://edu.str.uust.ru/"
        const val SCHEDULE_URL = "https://edu.str.uust.ru/php/getShedule.php"
    }
}
