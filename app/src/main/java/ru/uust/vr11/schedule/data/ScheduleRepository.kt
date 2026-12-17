package ru.uust.vr11.schedule.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ru.uust.vr11.schedule.data.neftekamsk.NeftekamskScheduleApi
import ru.uust.vr11.schedule.model.Campus
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Faculty
import ru.uust.vr11.schedule.model.Group
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WeekOffset
import java.time.LocalDate
import java.time.LocalDateTime

data class RefreshResult(
    val data: ScheduleData?,
    val fromNetwork: Boolean,
    val unpublished: Boolean = false,
)

/** Один репозиторий обслуживает только свой кампус, в том числе в фоне. */
class ScheduleRepository internal constructor(
    context: Context,
    private val campus: Campus,
    private val neftekamsk: () -> NeftekamskScheduleApi,
) {
    constructor(context: Context, campus: Campus = Campus.STERLITAMAK) : this(context, campus, { nf })

    init { require(campus.supportsNativeSchedule) }

    private val cache = ScheduleCache(context, campus)
    private val settings = SettingsStore(context)
    private val cacheWrite = writes.getValue(campus)

    fun loadCached(group: SelectedGroup): ScheduleData? = cache.loadFor(group)

    suspend fun selectedGroup(): SelectedGroup? = settings.groupForCampus(campus).first()

    fun isStale(data: ScheduleData, nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis - data.updatedAt > STALE_AFTER_MS

    /** Снимок группы фиксируется вызывающим кодом до сетевых запросов. */
    suspend fun refresh(group: SelectedGroup): RefreshResult = withContext(Dispatchers.IO) {
        require(group.campus == campus)
        val now = LocalDateTime.now()
        val reference = WeekOffset.current(now.toLocalDate())
        val current = fetchWeek(group, 0, reference)
        if (current == WeekResult.Unavailable) {
            return@withContext RefreshResult(loadCached(group), fromNetwork = false)
        }
        val currentDays = (current as? WeekResult.Published)?.days
        val nearby = loadCached(group)?.weeks?.keys.orEmpty().filter { it in -2..2 && it != 0 }.toMutableSet()
        // Для НФ ищем ближайшую опубликованную неделю даже между неделями и в выходные.
        if (campus == Campus.NEFTEKAMSK &&
            currentDays.orEmpty().none { day -> day.lessons.any { day.date.atTime(it.end).isAfter(now) } }
        ) nearby.add(1)
        val responses = buildMap {
            put(0, current)
            nearby.sorted().forEach { offset -> put(offset, fetchWeek(group, offset, reference)) }
        }
        val refreshed = responses.mapNotNull { (offset, response) ->
            (response as? WeekResult.Published)?.let { offset to it.days }
        }.toMap()
        val unpublished = responses.filterValues { it == WeekResult.NotPublished }.keys

        cacheWrite.withLock {
            if (!group.sameSource(selectedGroup())) return@withLock RefreshResult(null, false)
            val cached = loadCached(group)?.relativeTo(reference)
            // Если свежая публикация больше не содержит эту неделю, не ставим
            // звонок по старым часам. Сетевой сбой, напротив, кэш не трогает.
            val retained = cached?.weeks.orEmpty() - unpublished
            if (refreshed.isEmpty()) {
                val fallback = cached?.copy(weeks = retained)
                if (fallback != null && fallback != cached) cache.save(fallback)
                return@withLock RefreshResult(fallback, false, unpublished = true)
            }
            val data = ScheduleData(
                updatedAt = System.currentTimeMillis(),
                groupId = group.id,
                groupName = group.name,
                weeks = retained + refreshed,
                campus = campus,
                groupKey = group.sourceKey,
                referenceMonday = reference,
            ).trimmed(max = MAX_CACHED_WEEKS, focus = 0)
            cache.save(data)
            RefreshResult(data, fromNetwork = true, unpublished = current == WeekResult.NotPublished)
        }
    }

    /** Догружает только нужную неделю и объединяет её с актуальным кэшем. */
    suspend fun loadWeek(group: SelectedGroup, offset: Int): ScheduleData? = withContext(Dispatchers.IO) {
        require(group.campus == campus)
        val cached = loadCached(group) ?: return@withContext null
        if (cached.hasWeek(offset)) return@withContext null
        val reference = WeekOffset.current()
        val fetched = fetchWeek(group, offset, reference) as? WeekResult.Published ?: return@withContext null
        cacheWrite.withLock {
            if (!group.sameSource(selectedGroup())) return@withLock null
            val latest = loadCached(group)?.relativeTo(reference) ?: return@withLock null
            if (latest.hasWeek(offset)) return@withLock latest
            val data = latest.copy(
                weeks = latest.weeks + (offset to fetched.days),
                referenceMonday = reference,
            ).trimmed(max = MAX_CACHED_WEEKS, focus = offset)
            cache.save(data)
            data
        }
    }

    suspend fun loadFaculties(): List<Faculty> = withContext(Dispatchers.IO) {
        when (campus) {
            Campus.STERLITAMAK -> FacultiesParser.parse(sf.fetchMainPage())
            Campus.NEFTEKAMSK -> neftekamsk().faculties()
            else -> error("У этого кампуса нет встроенного расписания")
        }
    }

    suspend fun loadGroups(facultyId: Int): List<Group> = withContext(Dispatchers.IO) {
        when (campus) {
            Campus.STERLITAMAK -> GroupsParser.parse(sf.fetchGroups(facultyId))
            Campus.NEFTEKAMSK -> neftekamsk().groups(facultyId)
            else -> error("У этого кампуса нет встроенного расписания")
        }
    }

    suspend fun saveGroup(group: SelectedGroup) {
        require(group.campus == campus)
        cacheWrite.withLock {
            settings.saveGroup(group, onlyIfActive = true)
            // Данные другой группы уже отфильтрованы по sourceKey при чтении.
        }
    }

    private suspend fun fetchWeek(group: SelectedGroup, offset: Int, reference: LocalDate): WeekResult = try {
        when (campus) {
            Campus.STERLITAMAK -> ScheduleParser.parse(sf.fetchWeek(group.id, offset))
                .takeIf { it.isNotEmpty() }?.let { WeekResult.Published(it) } ?: WeekResult.Unavailable
            Campus.NEFTEKAMSK -> neftekamsk().week(group.sourceKey, WeekOffset.mondayOf(offset, reference))
                ?.let { WeekResult.Published(it) } ?: WeekResult.NotPublished
            else -> error("У этого кампуса нет встроенного расписания")
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        WeekResult.Unavailable
    }

    private sealed interface WeekResult {
        data class Published(val days: List<DaySchedule>) : WeekResult
        data object NotPublished : WeekResult
        data object Unavailable : WeekResult
    }

    companion object {
        const val STALE_AFTER_MS = 3L * 60L * 60L * 1000L
        const val MAX_CACHED_WEEKS = 5
        private val writes = Campus.entries.filter { it.supportsNativeSchedule }.associateWith { Mutex() }
        private val sf by lazy { ScheduleApi() }
        private val nf by lazy { NeftekamskScheduleApi() }
    }
}
