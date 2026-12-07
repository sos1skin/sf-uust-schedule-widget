package ru.uust.vr11.schedule.data.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.uust.vr11.schedule.model.ApkAsset
import ru.uust.vr11.schedule.model.DownloadProgress
import ru.uust.vr11.schedule.model.UpdateException
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Потоковая загрузка APK в приватный `cacheDir`.
 *
 * Ответ пишется на диск кусками по 8 КБ: APK весит десятки мегабайт, и держать
 * его в памяти нельзя. Прогресс отдаётся через [Flow] по фактически записанным
 * байтам, а не по прочитанным — так полоса не врёт при медленной записи.
 *
 * Неполный файл удаляется при любой ошибке и при отмене корутины, иначе в кэше
 * остался бы обрезок, который потом можно случайно установить.
 */
class ApkDownloader(context: Context) {

    /**
     * Отдельная папка в кэше: ровно она описана в `res/xml/file_paths.xml`,
     * поэтому наружу через FileProvider уходит только APK обновления.
     */
    private val targetDir: File = File(context.applicationContext.cacheDir, DIRECTORY)

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        // Загрузка большого файла не должна обрываться общим таймаутом вызова.
        .callTimeout(10, TimeUnit.MINUTES)
        .retryOnConnectionFailure(true)
        // Редирект на objects.githubusercontent.com обрабатывается автоматически.
        .followRedirects(true)
        .build()

    /**
     * Скачивает [asset] и отдаёт прогресс.
     *
     * Последнее значение в потоке — [DownloadProgress] со `downloaded == total`.
     * Файл появляется на диске только после успешного завершения потока.
     */
    fun download(asset: ApkAsset): Flow<DownloadProgress> = flow {
        targetDir.mkdirs()
        val target = fileFor(asset)
        // Предыдущая неудачная попытка не должна занимать место.
        target.delete()

        var completed = false
        try {
            val request = Request.Builder()
                .url(asset.downloadUrl)
                .header("User-Agent", "SF-UUST-Schedule-Update")
                .get()
                .build()

            val response = try {
                client.newCall(request).execute()
            } catch (error: IOException) {
                throw UpdateException("Не удалось скачать обновление", error)
            }

            response.use {
                if (!response.isSuccessful) {
                    throw UpdateException("Сервер вернул код ${response.code}")
                }
                val body = response.body ?: throw UpdateException("Пустой ответ сервера")

                // Content-Length может отсутствовать: тогда прогресс неопределённый.
                val total = body.contentLength().takeIf { it > 0 }
                    ?: asset.size.takeIf { it > 0 }

                body.byteStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var downloaded = 0L
                        emit(DownloadProgress(0L, total))

                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            emit(DownloadProgress(downloaded, total))
                        }
                        output.flush()
                    }
                }
            }

            if (!target.exists() || target.length() == 0L) {
                throw UpdateException("Не удалось скачать обновление")
            }
            completed = true
        } finally {
            // Сюда попадаем и при ошибке, и при отмене корутины («Отмена» в диалоге):
            // обрезок файла не должен оставаться в кэше.
            if (!completed) target.delete()
        }
    }.flowOn(Dispatchers.IO)

    /** Путь, куда сохраняется APK с таким именем. */
    fun fileFor(asset: ApkAsset): File = File(targetDir, asset.name)

    companion object {
        /** Имя папки должно совпадать с `path` в `res/xml/file_paths.xml`. */
        const val DIRECTORY = "updates"

        private const val BUFFER_SIZE = 8 * 1024
    }
}
