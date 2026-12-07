package ru.uust.vr11.schedule.data.update

import ru.uust.vr11.schedule.model.UpdateException
import java.io.File
import java.security.MessageDigest

/**
 * Проверка целостности скачанного APK по SHA-256.
 *
 * Сравнение регистронезависимое: GitHub отдаёт hex в нижнем регистре, но
 * полагаться на это не стоит. Файл читается потоком, без загрузки в память.
 */
object ApkChecksumVerifier {

    /**
     * @param expected hex без префикса `sha256:`; `null` — GitHub не дал
     *   контрольную сумму, установка запрещена.
     * @return `true`, если суммы совпадают.
     * @throws UpdateException если [expected] отсутствует или файла нет.
     */
    fun verify(file: File, expected: String?): Boolean {
        if (expected.isNullOrBlank()) {
            throw UpdateException("GitHub не предоставил контрольную сумму")
        }
        if (!file.exists()) {
            throw UpdateException("Файл обновления не найден")
        }

        val actual = sha256(file)
        return actual.equals(expected.trim(), ignoreCase = true)
    }

    /** SHA-256 файла в виде hex в нижнем регистре. */
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte ->
            "%02x".format(byte)
        }
    }

    private const val BUFFER_SIZE = 8 * 1024
}
