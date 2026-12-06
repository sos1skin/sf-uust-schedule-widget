package ru.uust.vr11.schedule.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ru.uust.vr11.schedule.domain.ScheduleLogic
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Faculty
import ru.uust.vr11.schedule.model.Group
import ru.uust.vr11.schedule.model.ScheduleData
import java.time.LocalDateTime

/**
 * Результат обновления.
 *
 * @param data актуальные данные (из сети или из кэша)
 * @param fromNetwork true, если сеть ответила и кэш обновлён
 */
data class RefreshResult(
    val data: ScheduleData?,
    val fromNetwork: Boolean,
)

/**
 * Единая точка входа: кэш + сеть для выбранной группы.
 *
 * Сначала запрашивается текущая неделя (week=0). Если подходящего дня в ней
 * не осталось (воскресенье, все пары кончились, выходные), догружается
 * следующая неделя (week=1).
 */
class ScheduleRepository(context: Context) {

    private val cache = ScheduleCache(context)
    private val api = ScheduleApi()
    private val settings = SettingsStore(context)

    fun loadCached(): ScheduleData? = cache.load()

    suspend fun selectedGroup(): SelectedGroup? = settings.selectedGroup.first()

    fun isStale(data: ScheduleData, nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis - data.updatedAt > STALE_AFTER_MS

    /**
     * Обновляет кэш из сети для выбранной группы.
     * Если группа не выбрана — возвращает пустой результат.
     * Если сеть недоступна — отдаёт то, что уже есть в кэше.
     */
    suspend fun refresh(now: LocalDateTime = LocalDateTime.now()): RefreshResult =
        withContext(Dispatchers.IO) {
            val group = settings.selectedGroup.first()
                ?: return@withContext RefreshResult(null, fromNetwork = false)

            val cached = cache.load()
            val currentWeek = fetchWeek(group.id, 0)
                ?: return@withContext RefreshResult(cached, fromNetwork = false)

            val lastDateOfCurrentWeek = currentWeek.maxOfOrNull { it.date }
            val nextWeek = if (needsNextWeek(currentWeek, now)) fetchWeek(group.id, 1) else null

            // Если следующую неделю загрузить не удалось, оставляем ранее закэшированные дни.
            val fallbackNextWeek = cached?.days.orEmpty().filter { day ->
                lastDateOfCurrentWeek != null && day.date > lastDateOfCurrentWeek
            }

            val days = (currentWeek + (nextWeek ?: fallbackNextWeek))
                .distinctBy { it.date }
                .sortedBy { it.date }

            val data = ScheduleData(
                updatedAt = System.currentTimeMillis(),
                groupId = group.id,
                groupName = group.name,
                days = days,
            )
            cache.save(data)
            RefreshResult(data, fromNetwork = true)
        }

    /** Загружает расписание конкретной группы сразу после её выбора. */
    suspend fun loadForGroup(group: SelectedGroup): RefreshResult =
        withContext(Dispatchers.IO) {
            val currentWeek = fetchWeek(group.id, 0)
                ?: return@withContext RefreshResult(cache.load(), fromNetwork = false)

            val days = currentWeek.sortedBy { it.date }
            val data = ScheduleData(
                updatedAt = System.currentTimeMillis(),
                groupId = group.id,
                groupName = group.name,
                days = days,
            )
            cache.save(data)
            RefreshResult(data, fromNetwork = true)
        }

    suspend fun loadFaculties(): List<Faculty> = withContext(Dispatchers.IO) {
        FacultiesParser.parse(api.fetchMainPage())
    }

    suspend fun loadGroups(facultyId: Int): List<Group> = withContext(Dispatchers.IO) {
        GroupsParser.parse(api.fetchGroups(facultyId))
    }

    suspend fun saveGroup(group: SelectedGroup) {
        settings.saveGroup(group)
        cache.clear()
    }

    /**
     * Нужна ли следующая неделя: сегодняшний день не подходит для показа
     * и в текущей неделе больше нет учебных дней.
     */
    private fun needsNextWeek(currentWeek: List<DaySchedule>, now: LocalDateTime): Boolean {
        val probe = ScheduleData(updatedAt = 0L, days = currentWeek)
        if (ScheduleLogic.isTodayUsable(probe, now)) return false
        return ScheduleLogic.nextStudyDay(probe, now) == null
    }

    private suspend fun fetchWeek(groupId: Int, week: Int): List<DaySchedule>? = runCatching {
        ScheduleParser.parse(api.fetchWeek(groupId, week))
    }.getOrNull()?.takeIf { it.isNotEmpty() }

    companion object {
        /** Кэш устаревает через 3 часа — синхронно с WorkManager. */
        const val STALE_AFTER_MS = 3L * 60L * 60L * 1000L
    }
}
