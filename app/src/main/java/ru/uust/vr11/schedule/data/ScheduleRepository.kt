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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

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
 * Сервер отдаёт расписание **неделями по смещению**: `week=0` — текущая,
 * `week=1` — следующая, `week=-1` — прошедшая. Проверено запросами: `-3…+3`
 * отвечают разными датами, то есть глубина ограничена только сервером, а не
 * клиентом.
 *
 * Раньше здесь грузились ровно две недели — текущая и следующая, — и листать
 * дальше было некуда: после суббота→понедельник жест упирался в конец кэша.
 * Теперь неделя догружается по требованию и запоминается в наборе `weeks`:
 * один раз скачанная неделя больше не запрашивается, а листать можно в обе
 * стороны сколько угодно.
 *
 * @param weeks смещение недели от текущей → её дни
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
     *
     * Перекачивается текущая неделя и ближайшие открытые: они могли измениться
     * (перенос пары, замена преподавателя). Дальние недели не трогаются —
     * пользователь мог пролистать на месяц вперёд, и обновление превратилось бы
     * в десяток запросов ради расписания, которое ещё не наступило.
     */
    suspend fun refresh(): RefreshResult =
        withContext(Dispatchers.IO) {
            val group = settings.selectedGroup.first()
                ?: return@withContext RefreshResult(null, fromNetwork = false)

            val cached = cache.load()
            val currentWeek = fetchWeek(group.id, 0)
                ?: return@withContext RefreshResult(cached, fromNetwork = false)

            // Отсутствие какой-то из соседних недель не считается ошибкой:
            // главное — текущая.
            val nearby = cached?.weeks?.keys.orEmpty().filter { it in -2..2 && it != 0 }
            val refreshed = nearby.sorted().mapNotNull { offset ->
                fetchWeek(group.id, offset)?.let { offset to it }
            }.toMap()

            val weeks = buildMap {
                putAll(cached?.weeks.orEmpty())
                putAll(refreshed)
                put(0, currentWeek)
            }

            val data = ScheduleData(
                updatedAt = System.currentTimeMillis(),
                groupId = group.id,
                groupName = group.name,
                weeks = weeks,
            )
            cache.save(data)
            RefreshResult(data, fromNetwork = true)
        }

    /** Загружает расписание конкретной группы сразу после её выбора. */
    suspend fun loadForGroup(group: SelectedGroup): RefreshResult =
        withContext(Dispatchers.IO) {
            val currentWeek = fetchWeek(group.id, 0)
                ?: return@withContext RefreshResult(cache.load(), fromNetwork = false)

            val data = ScheduleData(
                updatedAt = System.currentTimeMillis(),
                groupId = group.id,
                groupName = group.name,
                weeks = mapOf(0 to currentWeek),
            )
            cache.save(data)
            RefreshResult(data, fromNetwork = true)
        }

    /**
     * Догружает неделю [offset] и добавляет её к кэшу.
     *
     * Вызывается, когда жест уходит за пределы уже загруженного. Тихо: если
     * неделя уже есть или сеть не ответила, возвращается `null`, и вызывающая
     * сторона просто остаётся на месте — без сообщения об ошибке, потому что
     * листание не должно превращаться в отчёт о связи.
     *
     * @param offset смещение недели от текущей: `1` — следующая, `-1` — прошлая
     * @return обновлённые данные или `null`, если загружать было нечего
     */
    suspend fun loadWeek(offset: Int): ScheduleData? = withContext(Dispatchers.IO) {
        val group = settings.selectedGroup.first() ?: return@withContext null
        val cached = cache.load() ?: return@withContext null
        if (cached.groupId != group.id) return@withContext null
        if (cached.weeks.containsKey(offset)) return@withContext null

        val days = fetchWeek(group.id, offset) ?: return@withContext null

        val data = cached.copy(
            weeks = cached.weeks + (offset to days),
        ).trimmed(max = MAX_CACHED_WEEKS, focus = offset)
        cache.save(data)
        data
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

    private suspend fun fetchWeek(groupId: Int, week: Int): List<DaySchedule>? = runCatching {
        ScheduleParser.parse(api.fetchWeek(groupId, week))
    }.getOrNull()?.takeIf { it.isNotEmpty() }

    companion object {
        /** Кэш устаревает через 3 часа — синхронно с WorkManager. */
        const val STALE_AFTER_MS = 3L * 60L * 60L * 1000L

        /**
         * Сколько недель держать в кэше.
         *
         * Листать можно сколько угодно, но хранить всё незачем: кэш целиком
         * лежит в памяти и переписывается на диск при каждом свайпе. Пяти
         * недель хватает, чтобы вернуться назад после долгого листания вперёд.
         */
        const val MAX_CACHED_WEEKS = 5
    }
}
