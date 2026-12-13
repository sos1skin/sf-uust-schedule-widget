package ru.uust.vr11.schedule.data.update

/**
 * Итог сверки подписи скачанного APK с установленным приложением.
 *
 * Три состояния, а не два, намеренно: «сертификат не прочитался» и «сертификат
 * другой» требуют разных слов в диалоге. Пока оба сводились к `false`,
 * пользователь видел «подписано другим ключом» в случае, когда подпись просто не
 * удалось прочитать, — и удалял приложение без всякой необходимости.
 */
enum class SignatureVerdict {

    /** Есть общий сертификат: обновление установится поверх. */
    MATCH,

    /** Сертификаты прочитаны, но общего нет: нужна переустановка. */
    DIFFERENT,

    /** Прочитать сертификаты не удалось: это не приговор, а сбой чтения. */
    UNREADABLE,
}

/**
 * Сравнение сертификатов подписи без обращения к `PackageManager`.
 *
 * Вынесено из [ApkInspector] отдельной чистой функцией, потому что именно здесь
 * был баг: пустой список сертификатов архива превращался в «подпись не
 * совпала», хотя на самом деле означал «не прочитали». Проверить такое через
 * `PackageManager` в unit-тесте нельзя, а через эту функцию — можно.
 *
 * Достаточно одного общего сертификата: при ротации ключей APK содержит и
 * старый, и новый.
 */
fun compareSignatures(
    installed: List<ByteArray>,
    candidate: List<ByteArray>,
): SignatureVerdict {
    if (installed.isEmpty() || candidate.isEmpty()) return SignatureVerdict.UNREADABLE

    val match = installed.any { mine ->
        candidate.any { other -> mine.contentEquals(other) }
    }
    return if (match) SignatureVerdict.MATCH else SignatureVerdict.DIFFERENT
}
