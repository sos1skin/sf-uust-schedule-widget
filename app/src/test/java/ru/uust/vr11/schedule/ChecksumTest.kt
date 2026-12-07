package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ru.uust.vr11.schedule.data.update.ApkChecksumVerifier
import ru.uust.vr11.schedule.model.AppVersion
import ru.uust.vr11.schedule.model.UpdateException
import ru.uust.vr11.schedule.domain.UpdateChecker
import java.io.File

/**
 * Проверка SHA-256 скачанного APK и решение «предлагать ли обновление».
 *
 * Контрольная сумма — единственная защита от подмены файла, поэтому здесь
 * проверяется и совпадение, и все способы от неё отказаться.
 */
class ChecksumTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun fileWith(content: ByteArray): File =
        folder.newFile().also { it.writeBytes(content) }

    @Test
    fun `sha256 of empty file matches known constant`() {
        val file = fileWith(ByteArray(0))

        // Общеизвестный SHA-256 пустого файла.
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            ApkChecksumVerifier.sha256(file),
        )
    }

    @Test
    fun `sha256 of known content matches`() {
        val file = fileWith("abc".toByteArray())

        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            ApkChecksumVerifier.sha256(file),
        )
    }

    @Test
    fun `matching checksum verifies`() {
        val file = fileWith("schedule".toByteArray())
        val expected = ApkChecksumVerifier.sha256(file)

        assertTrue(ApkChecksumVerifier.verify(file, expected))
    }

    @Test
    fun `checksum comparison ignores case`() {
        val file = fileWith("schedule".toByteArray())
        val expected = ApkChecksumVerifier.sha256(file).uppercase()

        assertTrue(ApkChecksumVerifier.verify(file, expected))
    }

    @Test
    fun `mismatched checksum is rejected`() {
        val file = fileWith("schedule".toByteArray())

        assertFalse(ApkChecksumVerifier.verify(file, "a".repeat(64)))
    }

    @Test
    fun `missing checksum throws instead of allowing install`() {
        // GitHub не отдал digest — установка должна быть запрещена.
        val file = fileWith("schedule".toByteArray())

        val error = runCatching { ApkChecksumVerifier.verify(file, null) }.exceptionOrNull()
        assertTrue(error is UpdateException)

        val blank = runCatching { ApkChecksumVerifier.verify(file, "  ") }.exceptionOrNull()
        assertTrue(blank is UpdateException)
    }

    @Test
    fun `missing file throws`() {
        val missing = File(folder.root, "absent.apk")

        val error = runCatching {
            ApkChecksumVerifier.verify(missing, "a".repeat(64))
        }.exceptionOrNull()

        assertTrue(error is UpdateException)
    }

    @Test
    fun `newer remote version is offered`() {
        assertTrue(UpdateChecker.isNewer(AppVersion(1, 2, 0), AppVersion(1, 0, 0)))
    }

    @Test
    fun `same version is not offered`() {
        assertFalse(UpdateChecker.isNewer(AppVersion(1, 2, 0), AppVersion(1, 2, 0)))
    }

    @Test
    fun `older remote version is not offered`() {
        // Например, установлена локальная сборка новее опубликованного релиза.
        assertFalse(UpdateChecker.isNewer(AppVersion(1, 1, 0), AppVersion(1, 2, 0)))
    }

    @Test
    fun `progress percent is computed from totals`() {
        val half = ru.uust.vr11.schedule.model.DownloadProgress(500L, 1000L)

        assertEquals(50, half.percent)
        assertNotNull(half.percent)
    }

    @Test
    fun `progress without total has no percent`() {
        val unknown = ru.uust.vr11.schedule.model.DownloadProgress(500L, null)

        assertEquals(null, unknown.percent)
    }

    @Test
    fun `progress percent is clamped to hundred`() {
        // Сервер может отдать Content-Length меньше фактического размера.
        val over = ru.uust.vr11.schedule.model.DownloadProgress(2000L, 1000L)

        assertEquals(100, over.percent)
    }
}
