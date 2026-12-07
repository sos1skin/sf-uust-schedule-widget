package ru.uust.vr11.schedule.data.update

import ru.uust.vr11.schedule.model.ReleaseInfo
import ru.uust.vr11.schedule.model.UpdateException

/**
 * Единственная точка получения информации о последнем релизе:
 * сеть + разбор, без побочных эффектов.
 */
class GitHubReleaseRepository(
    private val api: GitHubReleaseApi = GitHubReleaseApi(),
) {

    /** @throws UpdateException при сетевой ошибке или битом ответе. */
    suspend fun latestRelease(): ReleaseInfo =
        GitHubReleaseParser.parse(api.fetchLatestRelease())
}
