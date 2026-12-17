package ru.uust.vr11.schedule.data.teacher

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.uust.vr11.schedule.data.ScheduleApi
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

internal interface TeacherSource {
    suspend fun letters(): String
    suspend fun teachers(letter: String): String
    suspend fun week(id: String, offset: Int): String
}

/** Повторяет публичные запросы getPrepList/showPreps/getShedule сайта. */
internal class TeacherScheduleApi : TeacherSource {
    override suspend fun letters(): String = list("prepList", "1")
    override suspend fun teachers(letter: String): String = list("letter", letter)

    private suspend fun list(key: String, value: String): String = fetch(
        Request.Builder().url(ScheduleApi.BASE_URL.toHttpUrl().newBuilder()
            .addPathSegments("php/getList.php").addQueryParameter(key, value).build()).build(),
    )

    override suspend fun week(id: String, offset: Int): String = fetch(
        Request.Builder().url(ScheduleApi.SCHEDULE_URL).post(FormBody.Builder()
            .add("type", "1").add("id", id).add("week", offset.toString()).build()).build(),
    )

    private suspend fun fetch(request: Request): String = withContext(Dispatchers.IO) {
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "HTTP " + response.code }
            val body = checkNotNull(response.body)
            val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
            val bytes = body.bytes()
            val text = String(bytes, charset)
            if ('\uFFFD' in text) String(bytes, Charset.forName("windows-1251")) else text
        }
    }

    private companion object {
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS).build()
    }
}
