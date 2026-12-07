package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.domain.UpdateChecker
import ru.uust.vr11.schedule.model.AppVersion

/**
 * Сравнение версий.
 *
 * Лексикографическое сравнение строк здесь недопустимо: `"1.9.0"` оказалось бы
 * больше `"1.10.0"`, и обновление не предложилось бы. Поэтому проверяем именно
 * числовое сравнение по компонентам.
 */
class VersionComparatorTest {

    @Test
    fun `strips leading v from tag`() {
        assertEquals(AppVersion(1, 2, 0), AppVersion.parse("v1.2.0"))
        assertEquals(AppVersion(1, 2, 0), AppVersion.parse("V1.2.0"))
        assertEquals(AppVersion(1, 2, 0), AppVersion.parse("1.2.0"))
    }

    @Test
    fun `minor comparison is numeric not lexicographic`() {
        val installed = AppVersion.parse("1.9.0")!!
        val remote = AppVersion.parse("1.10.0")!!

        // Строковое сравнение дало бы обратный результат.
        assertTrue(remote > installed)
    }

    @Test
    fun `patch comparison is numeric`() {
        assertTrue(AppVersion.parse("1.2.10")!! > AppVersion.parse("1.2.9")!!)
    }

    @Test
    fun `major beats minor and patch`() {
        assertTrue(AppVersion.parse("2.0.0")!! > AppVersion.parse("1.99.99")!!)
    }

    @Test
    fun `equal versions compare as equal`() {
        assertEquals(0, AppVersion.parse("v1.2.0")!!.compareTo(AppVersion.parse("1.2.0")!!))
        assertEquals(AppVersion.parse("1.2")!!, AppVersion.parse("1.2.0")!!)
    }

    @Test
    fun `missing patch defaults to zero`() {
        assertEquals(AppVersion(1, 2, 0), AppVersion.parse("1.2"))
        assertEquals(AppVersion(1, 0, 0), AppVersion.parse("1"))
    }

    @Test
    fun `installed version newer than remote is not an update`() {
        // Локальная сборка впереди релиза — предлагать ничего не нужно.
        val installed = AppVersion.parse("1.3.0")!!
        val remote = AppVersion.parse("v1.2.0")!!

        assertTrue(installed > remote)
    }

    @Test
    fun `current app version is not offered over the published v1_2_0 release`() {
        // Реальное состояние проекта: в Gradle 1.3.0, последний релиз — v1.2.0.
        // Диалог показываться не должен.
        val installed = AppVersion.parse("1.3.0")!!
        val published = AppVersion.parse("v1.2.0")!!

        assertFalse(UpdateChecker.isNewer(published, installed))
    }

    @Test
    fun `suffixes after digits are ignored`() {
        assertEquals(AppVersion(1, 2, 0), AppVersion.parse("1.2.0-beta"))
        assertEquals(AppVersion(1, 2, 0), AppVersion.parse("v1.2.0+build.5"))
    }

    @Test
    fun `unparseable tags return null`() {
        assertNull(AppVersion.parse(null))
        assertNull(AppVersion.parse(""))
        assertNull(AppVersion.parse("   "))
        assertNull(AppVersion.parse("release"))
        assertNull(AppVersion.parse("v"))
    }

    @Test
    fun `version renders without v prefix`() {
        assertEquals("1.2.0", AppVersion.parse("v1.2.0").toString())
    }
}
