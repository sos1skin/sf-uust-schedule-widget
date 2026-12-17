package ru.uust.vr11.schedule.model.teacher

import java.util.Locale

data class TeacherRef(val key: String, val name: String) {
    fun matches(query: String): Boolean {
        val nameWords = words(name.replace('ё', 'е').replace('Ё', 'Е'))
        return words(query.replace('ё', 'е').replace('Ё', 'Е')).all { term ->
            nameWords.any { it.startsWith(term) }
        }
    }

    companion object {
        private val pattern = Regex("[\\p{L}\\p{N}]+")
        private fun words(value: String) = pattern.findAll(value.lowercase(Locale.ROOT))
            .map { it.value }.toList()

    }
}
