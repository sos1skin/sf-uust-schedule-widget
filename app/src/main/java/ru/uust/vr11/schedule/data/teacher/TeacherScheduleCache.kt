package ru.uust.vr11.schedule.data.teacher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import ru.uust.vr11.schedule.model.teacher.TeacherRef
import java.time.LocalDate

internal data class TeacherCatalog(val updatedAt: Long, val entries: List<TeacherRef>)

internal class TeacherScheduleCache(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("teacher_schedule_cache", Context.MODE_PRIVATE)

    fun week(teacher: TeacherRef, monday: LocalDate): TeacherWeek? = runCatching {
        val json = JSONObject(prefs.getString(weekKey(teacher, monday), null) ?: return null)
        TeacherScheduleParser.parse(json.getString("html"), monday, teacher)
            ?.let { TeacherWeek(monday, json.getLong("updatedAt"), json.optBoolean("partial"), teacher.key, it.lessons) }
    }.getOrNull()

    /** Храним оригинальный ответ и дату, не меняя формат кэша групп. */
    fun saveWeek(teacher: TeacherRef, week: TeacherWeek, html: String) {
        val key = weekKey(teacher, week.monday)
        val order = listOf(key) + prefs.getString(WEEK_ORDER, "").orEmpty().split(',')
            .filter { it.startsWith("week:") && it != key }
        prefs.edit().apply {
            putString(key, JSONObject().put("updatedAt", week.updatedAt)
                .put("partial", week.partial).put("html", html).toString())
            putString(WEEK_ORDER, order.take(12).joinToString(","))
            order.drop(12).forEach { remove(it) }
        }.apply()
    }

    fun catalog(): TeacherCatalog? = runCatching {
        val json = JSONObject(prefs.getString("catalog", null) ?: return null)
        val entries = json.getJSONArray("teachers")
        TeacherCatalog(json.getLong("updatedAt"), List(entries.length()) { index ->
            entries.getJSONObject(index).let { TeacherRef(it.getString("id"), it.getString("name")) }
        })
    }.getOrNull()

    fun saveCatalog(catalog: TeacherCatalog) {
        val entries = JSONArray()
        catalog.entries.forEach { entries.put(JSONObject().put("id", it.key).put("name", it.name)) }
        prefs.edit().putString("catalog", JSONObject().put("updatedAt", catalog.updatedAt)
            .put("teachers", entries).toString()).apply()
    }

    private fun weekKey(teacher: TeacherRef, monday: LocalDate) = "week:" + teacher.key + ":" + monday
    private companion object { const val WEEK_ORDER = "week_order" }
}
