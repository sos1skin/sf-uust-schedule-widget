package ru.uust.vr11.schedule.data.neftekamsk

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.uust.vr11.schedule.model.DaySchedule
import ru.uust.vr11.schedule.model.Faculty
import ru.uust.vr11.schedule.model.Group
import ru.uust.vr11.schedule.model.WeekOffset
import java.io.IOException
import java.nio.charset.Charset
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

class NeftekamskScheduleApi internal constructor(
    private val read: suspend (String) -> String,
    private val today: () -> LocalDate,
) {
    constructor() : this(::readPublicHtml, { LocalDate.now() })

    private val indexLock = Mutex()
    private var cachedIndex: Pair<Long, Map<LocalDate, List<String>>>? = null

    suspend fun faculties(): List<Faculty> = listOf(Faculty(PUBLICATIONS, "Опубликованные группы"))

    suspend fun groups(facultyId: Int): List<Group> {
        if (facultyId != PUBLICATIONS) return emptyList()
        val index = index()
        val current = WeekOffset.current(today())
        val closest = index.keys.sortedWith(compareBy<LocalDate>(
            { kotlin.math.abs(ChronoUnit.DAYS.between(current, it)) },
            { if (it >= current) 0 else 1 },
        )).firstOrNull() ?: return emptyList()
        val documents = tables(index.getValue(closest))
        val unconfirmed = documents.flatMap { NeftekamskScheduleParser.groupsWithoutExactTimes(it) }.toSet()
        return documents.flatMap(::publishedGroups)
            .filterNot { it.sourceKey in unconfirmed }
            .distinctBy { it.sourceKey }.sortedBy { it.name }
    }

    suspend fun week(groupKey: String, monday: LocalDate): List<DaySchedule>? {
        require(WeekOffset.current(monday) == monday)
        val links = index()[monday] ?: return null
        val matches = tables(links).mapNotNull {
            publishedGroups(it) // Changed or invalid layout is not a missing publication.
            NeftekamskScheduleParser.week(it, groupKey, monday)
        }
        if (matches.isEmpty()) return null
        return matches.flatten().groupBy { it.date }.toSortedMap().map { (date, days) ->
            DaySchedule(date, days.first().weekdayTitle, days.flatMap { it.lessons }.distinct().sortedBy { it.start })
        }
    }

    private suspend fun tables(urls: List<String>): List<String> = urls.chunked(3).flatMap { batch ->
        coroutineScope { batch.map { url -> async { read(url) } }.awaitAll() }
    }

    private fun publishedGroups(html: String): List<Group> = NeftekamskScheduleParser.groups(html)
        .also { check(it.isNotEmpty()) { "Не найдены заголовки групп Нефтекамского филиала" } }

    private suspend fun index(): Map<LocalDate, List<String>> = indexLock.withLock {
        val stamp = System.nanoTime()
        cachedIndex?.let { (loaded, weeks) ->
            if (stamp - loaded < TimeUnit.MINUTES.toNanos(1)) return@withLock weeks
        }
        NeftekamskScheduleParser.publications(read(NeftekamskScheduleParser.INDEX))
            .also { check(it.isNotEmpty()) { "Не найден список опубликованных недель" } }
            .also { cachedIndex = System.nanoTime() to it }
    }

    private companion object {
        const val PUBLICATIONS = 1
        val cp1251: Charset = Charset.forName("windows-1251")
        val client = OkHttpClient.Builder().followRedirects(false)
            .connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS).build()

        suspend fun readPublicHtml(url: String): String = withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP " + response.code)
                val body = response.body ?: throw IOException("Пустой ответ")
                val bytes = body.bytes()
                val utf8 = String(bytes, Charsets.UTF_8)
                val declared = body.contentType()?.charset()
                when {
                    declared != null && declared != Charsets.UTF_8 -> String(bytes, declared)
                    '\uFFFD' in utf8 -> String(bytes, cp1251)
                    else -> utf8
                }
            }
        }
    }
}
