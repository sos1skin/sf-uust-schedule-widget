package ru.uust.vr11.schedule.model

/** Факультет / подразделение СФ УУНиТ из меню главной страницы. */
data class Faculty(
    val id: Int,
    val name: String,
)

/** Учебная группа факультета. */
data class Group(
    val id: Int,
    val name: String,
    /** Серверный идентификатор, если источник использует строковые ID. */
    val sourceKey: String = id.toString(),
)
