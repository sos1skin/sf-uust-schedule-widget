package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.uust.vr11.schedule.data.update.SignatureVerdict
import ru.uust.vr11.schedule.data.update.compareSignatures

/**
 * Сверка подписи обновления.
 *
 * Тест появился после реальной ошибки, которую пользователь увидел на телефоне:
 * «Обновление подписано другим ключом — установите его после удаления
 * приложения» — на APK, подписанном тем же самым ключом.
 *
 * Причина была не в сравнении, а в чтении архива: `getPackageArchiveInfo`
 * вызывался с `flags = 0`, а `signingInfo` заполняется только по запросу
 * `GET_SIGNING_CERTIFICATES`. Поле оставалось `null`, список сертификатов
 * выходил пустым, и пустой список трактовался как «подписи не совпали».
 *
 * Поэтому здесь проверяется главное свойство: пустой список — это
 * [SignatureVerdict.UNREADABLE], «не смогли прочитать», а не «чужой ключ».
 * Разница принципиальная: в первом случае достаточно скачать файл заново, во
 * втором приложение пришлось бы удалять.
 */
class ApkSignatureVerdictTest {

    /** Сертификат установленного приложения. */
    private val own = byteArrayOf(0x01, 0x02, 0x03, 0x04)

    /** Тот же сертификат, прочитанный из скачанного APK. */
    private val same = byteArrayOf(0x01, 0x02, 0x03, 0x04)

    /** Подпись другого разработчика. */
    private val foreign = byteArrayOf(0x09, 0x08, 0x07, 0x06)

    @Test
    fun `identical certificate installs over the current app`() {
        assertEquals(SignatureVerdict.MATCH, compareSignatures(listOf(own), listOf(same)))
    }

    @Test
    fun `different certificate requires reinstalling`() {
        assertEquals(SignatureVerdict.DIFFERENT, compareSignatures(listOf(own), listOf(foreign)))
    }

    @Test
    fun `unreadable archive certificate is not reported as a foreign key`() {
        // Ровно тот случай, что давал ложное «подписано другим ключом»:
        // signingInfo не заполнился, список пуст.
        assertEquals(SignatureVerdict.UNREADABLE, compareSignatures(listOf(own), emptyList()))
    }

    @Test
    fun `unreadable installed certificate is not reported as a foreign key`() {
        assertEquals(SignatureVerdict.UNREADABLE, compareSignatures(emptyList(), listOf(same)))
    }

    @Test
    fun `both unreadable is unreadable`() {
        assertEquals(SignatureVerdict.UNREADABLE, compareSignatures(emptyList(), emptyList()))
    }

    @Test
    fun `one shared certificate out of several is enough`() {
        // Ротация ключей: APK содержит и старый сертификат, и новый.
        val rotated = listOf(foreign, same)
        assertEquals(SignatureVerdict.MATCH, compareSignatures(listOf(own), rotated))
        assertEquals(SignatureVerdict.MATCH, compareSignatures(rotated, listOf(own)))
    }

    @Test
    fun `certificates of different length do not match`() {
        // contentEquals, а не startsWith: короткий сертификат не должен
        // «совпасть» с началом длинного.
        assertEquals(
            SignatureVerdict.DIFFERENT,
            compareSignatures(listOf(byteArrayOf(0x01, 0x02)), listOf(own)),
        )
    }

    @Test
    fun `byte content decides, not identity`() {
        // Два разных массива с одинаковым содержимым — это одна подпись.
        val a = byteArrayOf(0x0A, 0x0B)
        val b = byteArrayOf(0x0A, 0x0B)
        assertEquals(false, a === b)
        assertEquals(SignatureVerdict.MATCH, compareSignatures(listOf(a), listOf(b)))
    }
}
