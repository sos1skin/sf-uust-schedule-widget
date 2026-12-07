package ru.uust.vr11.schedule.model

import java.time.Instant

/**
 * Версия приложения в виде major.minor.patch.
 *
 * Сравнивать строки лексикографически нельзя: `"1.9.0"` оказалось бы больше
 * `"1.10.0"`. Поэтому компоненты разбираются в числа и сравниваются поочерёдно.
 */
data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        val byMajor = major.compareTo(other.major)
        if (byMajor != 0) return byMajor
        val byMinor = minor.compareTo(other.minor)
        if (byMinor != 0) return byMinor
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        /**
         * Разбирает тег или `versionName`.
         *
         * Понимает `v1.2.0`, `V1.2.0`, `1.2`, `1`, `release-1.2.0` и суффиксы
         * вида `1.2.0-beta`: берётся первая цифра, дальше — только ведущие цифры
         * каждой части. `null` — версию распознать не удалось.
         */
        fun parse(raw: String?): AppVersion? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null

            val start = trimmed.indexOfFirst { it.isDigit() }
            if (start < 0) return null

            val numbers = mutableListOf<Int>()
            for (part in trimmed.substring(start).split('.')) {
                if (part.isEmpty()) continue
                val digits = part.takeWhile { it.isDigit() }
                if (digits.isEmpty()) break
                numbers += digits.toIntOrNull() ?: break
            }
            if (numbers.isEmpty()) return null

            return AppVersion(
                major = numbers.getOrElse(0) { 0 },
                minor = numbers.getOrElse(1) { 0 },
                patch = numbers.getOrElse(2) { 0 },
            )
        }
    }
}

/**
 * APK, прикреплённый к релизу.
 *
 * @param sha256 контрольная сумма в нижнем регистре без префикса `sha256:`;
 *   `null` — GitHub не отдал корректный digest, установка запрещена.
 */
data class ApkAsset(
    val name: String,
    val size: Long,
    val downloadUrl: String,
    val sha256: String?,
)

/** Результат поиска APK среди вложений релиза. */
sealed interface ApkSelection {

    data class Found(val asset: ApkAsset) : ApkSelection

    /** В релизе нет ни одного `.apk`. */
    data object Missing : ApkSelection

    /** Несколько APK: выбирать случайный нельзя, нужно сообщить о неоднозначности. */
    data class Ambiguous(val names: List<String>) : ApkSelection
}

/** Разобранный релиз GitHub. */
data class ReleaseInfo(
    val tag: String,
    val version: AppVersion,
    val title: String,
    /** Первая непустая строка описания была `!mandatory`. */
    val mandatory: Boolean,
    /** Пункты списка изменений — уже без метки и без маркеров списка. */
    val notes: List<String>,
    val publishedAt: Instant?,
    val htmlUrl: String,
    val apk: ApkSelection,
)

/** Прогресс скачивания APK. `total == null` — сервер не сообщил размер. */
data class DownloadProgress(
    val downloaded: Long,
    val total: Long?,
) {
    val percent: Int?
        get() = total?.takeIf { it > 0 }
            ?.let { ((downloaded * 100) / it).toInt().coerceIn(0, 100) }
}

/** Ошибка любого этапа обновления; текст пригоден для показа пользователю. */
class UpdateException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
