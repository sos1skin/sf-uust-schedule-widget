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
)
