package ru.uust.vr11.schedule.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.uust.vr11.schedule.model.UpdateException
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Сетевой слой GitHub Releases.
 *
 * Авторизация не нужна, но публичный API требует заголовок `User-Agent`: без него
 * GitHub отвечает `403`. `Accept: application/vnd.github+json` фиксирует версию
 * контракта, чтобы разбор не сломался при смене дефолта.
 *
 * Лимит для анонимных запросов — 60 в час на IP. Проверка идёт один раз за запуск,
 * так что для реального использования этого с запасом; при исчерпании GitHub
 * вернёт 403 и пользователь просто не увидит диалога.
 */
class GitHubReleaseApi {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /** Сырой JSON последнего стабильного релиза. */
    suspend fun fetchLatestRelease(): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", ACCEPT)
            .get()
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (error: IOException) {
            // Отсутствие сети — самая частая причина, её показываем отдельным текстом.
            throw UpdateException("Нет подключения к интернету", error)
        }

        response.use {
            if (!response.isSuccessful) {
                throw UpdateException(
                    when (response.code) {
                        403, 429 -> "GitHub временно ограничил запросы, попробуйте позже"
                        404 -> "Релизы не найдены"
                        else -> "GitHub ответил кодом ${response.code}"
                    },
                )
            }
            response.body?.string() ?: throw UpdateException("Пустой ответ GitHub")
        }
    }

    companion object {
        const val OWNER = "sos1skin"
        const val REPO = "sf-uust-schedule-widget"
        const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/$OWNER/$REPO/releases/latest"

        /**
         * GitHub блокирует запросы без User-Agent. Строка должна содержать имя
         * приложения и, по возможности, способ связи — этого достаточно.
         */
        private const val USER_AGENT = "SF-UUST-Schedule/$OWNER"
        private const val ACCEPT = "application/vnd.github+json"
    }
}
