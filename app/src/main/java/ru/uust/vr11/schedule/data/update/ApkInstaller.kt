package ru.uust.vr11.schedule.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File

/**
 * Передача проверенного APK системному установщику.
 *
 * Приложение не устанавливает APK само: единственный легальный путь — `ACTION_VIEW`
 * с `application/vnd.android.package-archive`. Файл лежит в приватном `cacheDir`,
 * поэтому отдаётся через `FileProvider` как `content://` URI с разовым разрешением
 * на чтение.
 */
class ApkInstaller(context: Context) {

    private val appContext = context.applicationContext

    /**
     * Можно ли запускать установщик.
     *
     * С Android 8 установка из неизвестного источника — отдельное разрешение на
     * каждое приложение. Проверять нужно перед каждым запуском: пользователь
     * может отозвать его в любой момент.
     */
    fun canInstallPackages(): Boolean =
        appContext.packageManager.canRequestPackageInstalls()

    /**
     * Открывает экран выдачи разрешения «Установка неизвестных приложений»
     * сразу для этого приложения.
     */
    fun openUnknownSourcesSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.fromParts("package", appContext.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        runCatching { appContext.startActivity(intent) }
            .onFailure {
                // На части прошивок нужного экрана нет — открываем карточку приложения.
                Log.w(TAG, "Не удалось открыть настройки неизвестных источников", it)
                val fallback = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", appContext.packageName, null),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { appContext.startActivity(fallback) }
            }
    }

    /**
     * Запускает установщик.
     *
     * @return `false`, если системный установщик не найден; вызывающая сторона
     *   должна показать сообщение, а не считать установку начатой.
     */
    fun install(file: File): Boolean {
        val uri = try {
            FileProvider.getUriForFile(appContext, authority, file)
        } catch (error: Exception) {
            Log.e(TAG, "Не удалось получить content:// URI для APK", error)
            return false
        }

        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, APK_MIME_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return runCatching { appContext.startActivity(intent) }
            .onFailure { Log.e(TAG, "Системный установщик недоступен", it) }
            .isSuccess
    }

    private val authority: String
        get() = "${appContext.packageName}.updates"

    private companion object {
        const val TAG = "ApkInstaller"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
