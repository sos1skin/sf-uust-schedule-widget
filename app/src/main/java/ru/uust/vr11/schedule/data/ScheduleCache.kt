package ru.uust.vr11.schedule.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import ru.uust.vr11.schedule.model.Campus
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Lesson
import ru.uust.vr11.schedule.model.ScheduleData
import ru.uust.vr11.schedule.model.WeekOffset
import java.time.LocalDate
import java.time.LocalTime

/**
 * Простое JSON-хранилище в SharedPreferences: виджет рисуется мгновенно,
 * даже если сети нет. Кэш привязан к группе — при её смене он сбрасывается.
 */
class ScheduleCache(
    context: Context,
    private val campus: Campus = Campus.STERLITAMAK,
) {

    private val prefs = context.applicationContext
        .getSharedPreferences(if (campus == Campus.STERLITAMAK) PREFERENCES else "${PREFERENCES}_${campus.key}", Context.MODE_PRIVATE)

    fun load(): ScheduleData? {
        val raw = prefs.getString(KEY_PAYLOAD, null) ?: return null
        return runCatching { fromJson(JSONObject(raw)) }
            .getOrNull()?.takeIf { it.campus == campus }?.relativeTo(WeekOffset.current())
    }

    /** Кэш для конкретной группы: чужие данные не подставляем. */
    fun loadFor(group: SelectedGroup): ScheduleData? =
        if (group.campus == campus) load()?.takeIf { it.matches(group) } else null

    fun save(data: ScheduleData) {
        require(data.campus == campus)
        prefs.edit().putString(KEY_PAYLOAD, toJson(data).toString()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_PAYLOAD).apply()
    }

    private fun toJson(data: ScheduleData): JSONObject = JSONObject().apply {
        put("updatedAt", data.updatedAt)
        put("groupId", data.groupId)
        put("groupName", data.groupName)
        put("campus", data.campus.key)
        put("groupKey", data.groupKey)
        data.referenceMonday?.let { put("referenceMonday", it.toString()) }
        // Недели пишутся с ключом-смещением: иначе после перезапуска нельзя
        // было бы отличить «эта неделя скачана и пустая» от «ещё не скачана», и
        // листание снова начинало бы качать уже имеющееся.
        put("weeks", JSONObject().apply {
            data.weeks.forEach { (offset, days) ->
                put(offset.toString(), JSONArray().apply {
                    days.forEach { day -> put(dayToJson(day)) }
                })
            }
        })
    }

    private fun dayToJson(day: DaySchedule): JSONObject = JSONObject().apply {
        put("date", day.date.toString())
        put("weekdayTitle", day.weekdayTitle)
        put("lessons", JSONArray().apply {
            day.lessons.forEach { lesson ->
                put(JSONObject().apply {
                    put("number", lesson.number)
                    put("type", lesson.type)
                    put("cabinet", lesson.cabinet)
                    put("time", lesson.time)
                    put("subject", lesson.subject)
                    put("teacher", lesson.teacher)
                    put("start", lesson.start.toString())
                    put("end", lesson.end.toString())
                    if (lesson.groups.isNotEmpty()) put("groups", JSONArray(lesson.groups))
                })
            }
        })
    }

    private fun fromJson(json: JSONObject): ScheduleData {
        // Новый формат. Старый кэш ("days" без "weeks") читается ниже и
        // раскладывается по неделям: иначе после обновления приложения
        // расписание пропало бы до первого запроса в сеть.
        val weeksJson = json.optJSONObject("weeks")
        val weeks: Map<Int, List<DaySchedule>> = if (weeksJson != null) {
            buildMap {
                weeksJson.keys().forEach { key ->
                    val offset = key.toIntOrNull() ?: return@forEach
                    put(offset, daysFrom(weeksJson.optJSONArray(key)))
                }
            }
        } else {
            val legacy = daysFrom(json.optJSONArray("days"))
            if (legacy.isEmpty()) {
                emptyMap()
            } else {
                val reference = WeekOffset.current()
                legacy.groupBy { WeekOffset.of(it.date, reference) }
            }
        }

        return ScheduleData(
            updatedAt = json.optLong("updatedAt"),
            weeks = weeks,
            groupId = json.optInt("groupId"),
            groupName = json.optString("groupName"),
            campus = if (json.has("campus")) {
                Campus.entries.first { it.key == json.getString("campus") && it.supportsNativeSchedule }
            } else Campus.STERLITAMAK,
            groupKey = json.optString("groupKey", json.optInt("groupId").toString()),
            referenceMonday = json.optString("referenceMonday").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
        )
    }

    private fun daysFrom(array: JSONArray?): List<DaySchedule> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val dayJson = array.getJSONObject(i)
                val lessonsJson = dayJson.optJSONArray("lessons") ?: JSONArray()
                val lessons = buildList {
                    for (j in 0 until lessonsJson.length()) {
                        val lessonJson = lessonsJson.getJSONObject(j)
                        val start = runCatching { LocalTime.parse(lessonJson.getString("start")) }
                            .getOrNull() ?: continue
                        val end = runCatching { LocalTime.parse(lessonJson.getString("end")) }
                            .getOrNull() ?: continue
                        add(
                            Lesson(
                                number = lessonJson.optString("number"),
                                type = lessonJson.optString("type"),
                                cabinet = lessonJson.optString("cabinet"),
                                time = lessonJson.optString("time"),
                                subject = lessonJson.optString("subject"),
                                teacher = lessonJson.optString("teacher"),
                                start = start,
                                end = end,
                                groups = lessonJson.optJSONArray("groups")?.let { groups ->
                                    (0 until groups.length()).map(groups::getString)
                                }.orEmpty(),
                            ),
                        )
                    }
                }
                add(
                    DaySchedule(
                        date = LocalDate.parse(dayJson.getString("date")),
                        weekdayTitle = dayJson.optString("weekdayTitle"),
                        lessons = lessons,
                    ),
                )
            }
        }
    }

    private companion object {
        const val PREFERENCES = "schedule_cache"
        const val KEY_PAYLOAD = "payload"
    }
}


internal fun ScheduleData.matches(group: SelectedGroup): Boolean =
    campus == group.campus && groupKey == group.sourceKey

internal fun SelectedGroup.sameSource(other: SelectedGroup?): Boolean =
    other != null && campus == other.campus && sourceKey == other.sourceKey
