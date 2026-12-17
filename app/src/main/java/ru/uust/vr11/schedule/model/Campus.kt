package ru.uust.vr11.schedule.model

/**
 * Поддерживаемые источники. Внешнюю страницу можно открыть из меню, но она
 * не становится источником данных виджета, пока её формат не поддержан.
 */
enum class Campus(
    val key: String,
    val title: String,
    val scheduleUrl: String,
    val supportsNativeSchedule: Boolean = false,
    val supportsTeachers: Boolean = false,
) {
    STERLITAMAK(
        "sterlitamak", "Стерлитамак", "https://edu.str.uust.ru/",
        supportsNativeSchedule = true, supportsTeachers = true,
    ),
    NEFTEKAMSK(
        "neftekamsk", "Нефтекамск", "https://nf.uust.ru/timetable/fulltime/",
        supportsNativeSchedule = true,
    ),
    UFA("ufa", "Уфа", "https://schedule.uust.ru/"),
    KUMERTAU("kumertau", "Кумертау", "https://uust.ru/kumertau/raspisanie/"),
    BIRSK("birsk", "Бирск", "https://cabinet.birsk.ru/public-schedule/"),
    ISHIMBAY("ishimbay", "Ишимбай", "https://uust.ru/if/rasp/"),
    SIBAY("sibay", "Сибай", "https://sibay.uust.ru/timetable/");

    internal val preferencesPrefix: String get() = if (this == STERLITAMAK) "" else "${key}_"

    companion object {
        /** Сохраняем совместимость с уже установленной версией СФ. */
        internal fun fromPreference(value: String?): Campus =
            entries.firstOrNull { it.key == value && it.supportsNativeSchedule } ?: STERLITAMAK
    }
}
