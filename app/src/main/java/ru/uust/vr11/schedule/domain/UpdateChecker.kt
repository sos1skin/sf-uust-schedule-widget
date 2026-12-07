package ru.uust.vr11.schedule.domain

import android.util.Log
import ru.uust.vr11.schedule.data.update.GitHubReleaseRepository
import ru.uust.vr11.schedule.model.AppVersion
import ru.uust.vr11.schedule.model.ReleaseInfo
import ru.uust.vr11.schedule.model.UpdateException

/** Чем закончилась проверка обновлений. */
sealed interface UpdateCheckResult {

    /** Показывать нечего: версия та же или установленная новее. */
    data object UpToDate : UpdateCheckResult

    data class Available(val release: ReleaseInfo) : UpdateCheckResult

    /** Проверка не удалась — пользователю показывается [message]. */
    data class Failed(val message: String) : UpdateCheckResult
}

/**
 * Решает, есть ли смысл предлагать обновление.
 *
 * Сравнение идёт по версии из тега, а не по строкам: `1.10.0` должно быть новее
 * `1.9.0`. Если установленная версия новее опубликованной (например, локальная
 * сборка впереди релиза), диалог тоже не показывается.
 */
class UpdateChecker(
    private val repository: GitHubReleaseRepository = GitHubReleaseRepository(),
) {

    suspend fun check(currentVersion: String): UpdateCheckResult {
        val installed = AppVersion.parse(currentVersion)
        if (installed == null) {
            // Версию из Gradle разобрать не удалось — это ошибка сборки, не пользователя.
            Log.w(TAG, "Не удалось разобрать установленную версию: $currentVersion")
            return UpdateCheckResult.UpToDate
        }

        return try {
            val release = repository.latestRelease()
            if (isNewer(release.version, installed)) {
                UpdateCheckResult.Available(release)
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (error: UpdateException) {
            Log.w(TAG, "Проверка обновлений не удалась: ${error.message}", error)
            UpdateCheckResult.Failed(error.message ?: "Не удалось проверить обновления")
        } catch (error: Exception) {
            // Сеть может бросить что угодно; приложение падать не должно.
            Log.w(TAG, "Неожиданная ошибка проверки обновлений", error)
            UpdateCheckResult.Failed("Не удалось проверить обновления")
        }
    }

    companion object {
        private const val TAG = "UpdateChecker"

        /** Есть ли смысл предлагать [remote] при установленной [installed]. */
        fun isNewer(remote: AppVersion, installed: AppVersion): Boolean = remote > installed
    }
}
