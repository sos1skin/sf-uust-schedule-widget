package ru.uust.vr11.schedule.data.teacher

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WeekOffset
import ru.uust.vr11.schedule.model.teacher.TeacherRef
import java.time.LocalDate

data class TeacherWeekResult(val week: TeacherWeek?, val refreshFailed: Boolean)
data class TeacherScheduleSnapshot(val data: ScheduleData?, val isStale: Boolean, val partial: Boolean)

class TeacherScheduleRepository internal constructor(
    private val cache: TeacherScheduleCache,
    private val source: TeacherSource,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    constructor(context: Context) : this(TeacherScheduleCache(context), TeacherScheduleApi())

    val cacheRevision: StateFlow<Long> = revision.asStateFlow()

    suspend fun loadTeachers(force: Boolean = false): List<TeacherRef> = withContext(Dispatchers.IO) {
        catalogMutex.withLock {
            val cached = cache.catalog()
            if (cached != null && now() - cached.updatedAt < (if (force) COOLDOWN else CATALOG_TTL)) {
                return@withLock cached.entries
            }
            try {
                val letters = TeacherScheduleParser.letters(source.letters())
                check(letters.isNotEmpty()) { "Не найден список букв преподавателей" }
                val teachers = letters.chunked(3).flatMap { batch ->
                    coroutineScope {
                        batch.map { letter -> async {
                            TeacherScheduleParser.teachers(source.teachers(letter))
                                .also { check(it.isNotEmpty()) { "Некорректный список преподавателей" } }
                        } }.awaitAll().flatten()
                    }
                }.distinctBy { it.key }.sortedWith(compareBy({ it.name.lowercase() }, { it.key }))
                cache.saveCatalog(TeacherCatalog(now(), teachers))
                teachers
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                cached?.entries ?: throw error
            }
        }
    }

    suspend fun loadCachedWeek(teacher: TeacherRef, monday: LocalDate): TeacherWeek? =
        withContext(Dispatchers.IO) { cache.week(teacher, monday) }

    suspend fun loadWeek(teacher: TeacherRef, monday: LocalDate, force: Boolean = false): TeacherWeekResult =
        withContext(Dispatchers.IO) {
            weekMutex.withLock {
                val cached = cache.week(teacher, monday)
                if (cached != null && now() - cached.updatedAt < (if (force || cached.partial) COOLDOWN else WEEK_TTL)) {
                    return@withLock TeacherWeekResult(cached, cached.partial)
                }
                val key = teacher.key to monday
                if (failedAt[key]?.let { now() - it < COOLDOWN } == true) {
                    return@withLock TeacherWeekResult(cached, true)
                }
                try {
                    require(teacher.key.toIntOrNull()?.let { it > 0 } == true)
                    require(WeekOffset.current(monday) == monday)
                    val offset = WeekOffset.of(monday, WeekOffset.current(today()))
                    val html = source.week(teacher.key, offset)
                    val parsed = checkNotNull(TeacherScheduleParser.parse(html, monday, teacher))
                    if (parsed.partial && cached?.partial == false) {
                        failedAt[key] = now()
                        if (failedAt.size > 32) failedAt.remove(failedAt.keys.first())
                        return@withLock TeacherWeekResult(cached, true)
                    }
                    val week = TeacherWeek(monday, now(), parsed.partial, teacher.key, parsed.lessons)
                    cache.saveWeek(teacher, week, html)
                    failedAt.remove(key)
                    revision.value += 1
                    TeacherWeekResult(week, parsed.partial)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failedAt[key] = now()
                    if (failedAt.size > 32) failedAt.remove(failedAt.keys.first())
                    TeacherWeekResult(cached, true)
                }
            }
        }

    suspend fun loadCachedSchedule(teacher: TeacherRef): TeacherScheduleSnapshot =
        withContext(Dispatchers.IO) {
            val monday = WeekOffset.current(today())
            val current = cache.week(teacher, monday)
            val next = cache.week(teacher, monday.plusWeeks(1))
            val weeks = buildMap {
                current?.let { put(0, it.daysFor(teacher)) }
                next?.let { put(1, it.daysFor(teacher)) }
            }
            TeacherScheduleSnapshot(
                data = if (weeks.isEmpty()) null else ScheduleData(
                    updatedAt = current?.updatedAt ?: next?.updatedAt ?: 0L,
                    weeks = weeks, groupName = teacher.name,
                ),
                isStale = current == null || now() - current.updatedAt >= (if (current.partial) COOLDOWN else WEEK_TTL),
                partial = current == null && next != null || current?.partial == true || next?.partial == true,
            )
        }

    private companion object {
        const val COOLDOWN = 60_000L
        const val WEEK_TTL = 3 * 60 * 60_000L
        const val CATALOG_TTL = 24 * 60 * 60_000L
        val weekMutex = Mutex()
        val catalogMutex = Mutex()
        val failedAt = linkedMapOf<Pair<String, LocalDate>, Long>()
        val revision = MutableStateFlow(0L)
    }
}
