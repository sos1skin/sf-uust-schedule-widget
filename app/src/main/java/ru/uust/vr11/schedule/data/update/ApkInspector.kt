package ru.uust.vr11.schedule.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import ru.uust.vr11.schedule.model.UpdateException
import java.io.File

/**
 * Проверка скачанного APK перед установкой.
 *
 * Контрольной суммы мало: файл может быть целым, но относиться к другому
 * приложению, иметь `versionCode` не больше установленного или быть подписан
 * другим ключом. Во всех этих случаях системный установщик откажет, причём с
 * невнятным сообщением — лучше проверить заранее и объяснить причину.
 *
 * Проверка совещательная, а не решающая: настоящую сверку подписи делает
 * системный установщик. Поэтому отказ здесь уместен только тогда, когда мы
 * точно знаем причину. Если подпись прочитать не удалось, установка
 * передаётся системе — иначе собственный сбой чтения превращается в ложное
 * «подписано другим ключом» и совет удалить приложение.
 */
class ApkInspector(context: Context) {

    private val packageManager: PackageManager = context.applicationContext.packageManager
    private val packageName: String = context.applicationContext.packageName

    /**
     * @param installedVersionCode `versionCode` установленного приложения.
     * @throws UpdateException если APK повреждён, чужой или старее. Не бросает,
     *   если подпись прочитать не удалось: в этом случае решение остаётся за
     *   системным установщиком.
     */
    fun validate(file: File, installedVersionCode: Long) {
        val archive = readArchive(file)
            ?: throw UpdateException("Файл не похож на APK")

        if (archive.packageName != packageName) {
            throw UpdateException("Обновление относится к другому приложению")
        }

        if (versionCodeOf(archive) <= installedVersionCode) {
            throw UpdateException("В обновлении более старая версия приложения")
        }

        when (signatureVerdict(archive)) {
            SignatureVerdict.MATCH -> Unit

            // Подпись прочитать не удалось — это наша проблема, а не пользователя.
            // Настоящую сверку всё равно делает системный установщик, он и
            // откажет, если ключ действительно чужой. Блокировать установку из-за
            // собственного сбоя чтения нельзя: именно так и появилось ложное
            // «подписано другим ключом» на APK с правильной подписью.
            SignatureVerdict.UNREADABLE -> Log.w(
                TAG,
                "Подпись архива не прочитана — установку отдаём системе",
            )

            // А вот прочитанная чужая подпись — факт: установщик откажет, и лучше
            // сказать об этом заранее и понятными словами.
            SignatureVerdict.DIFFERENT -> throw UpdateException(
                "Обновление подписано другим ключом — установите его после удаления приложения",
            )
        }
    }

    /** `versionCode` установленного приложения; 0, если прочитать не удалось. */
    fun installedVersionCode(): Long {
        val info = runCatching { packageInfo(packageName, flags = 0) }
            .onFailure { Log.w(TAG, "Не удалось прочитать сведения о себе", it) }
            .getOrNull()
        return info?.let { versionCodeOf(it) } ?: 0L
    }

    /**
     * Сведения об APK из файла.
     *
     * Флаги подписи здесь обязательны. `getPackageArchiveInfo` заполняет
     * `signingInfo` только по запросу `GET_SIGNING_CERTIFICATES`; с `flags = 0`
     * поле остаётся `null`. Раньше здесь стоял ноль, и дальше срабатывала
     * цепочка: `signingInfo == null` → список сертификатов пуст →
     * [signatureVerdict] возвращал «не совпало» → пользователь видел «подписано
     * другим ключом» на APK, подписанном тем же ключом. Ошибка воспроизводилась
     * всегда: собрать APK с v1-подписью, на которой это незаметно, современный
     * Gradle уже не может, а v2 без флага не читается.
     */
    private fun readArchive(file: File): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(SIGNATURE_FLAGS.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(file.absolutePath, SIGNATURE_FLAGS)
        }
    }.onFailure { Log.w(TAG, "Не удалось разобрать APK", it) }
        .getOrNull()

    private fun versionCodeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

    /**
     * Сверяет подпись архива с подписью установленного приложения.
     *
     * Решение принимает [compareSignatures]: там же объяснено, почему пустой
     * список сертификатов — это «не прочитали», а не «другой ключ».
     */
    private fun signatureVerdict(archive: PackageInfo): SignatureVerdict {
        val candidate = archive.signerCertificates()
        if (candidate.isEmpty()) return SignatureVerdict.UNREADABLE

        val installed = runCatching {
            packageInfo(packageName, flags = SIGNATURE_FLAGS)
        }.onFailure { Log.w(TAG, "Не удалось прочитать подпись приложения", it) }
            .getOrNull() ?: return SignatureVerdict.UNREADABLE

        return compareSignatures(installed.signerCertificates(), candidate)
    }

    /**
     * Сертификаты подписи.
     *
     * До API 28 доступны только `signatures`, с 28 — `signingInfo`, где для
     * APK с несколькими подписями есть полный набор.
     */
    private fun PackageInfo.signerCertificates(): List<ByteArray> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = signingInfo ?: return emptyList()
            return info.apkContentsSigners?.map { it.toByteArray() }.orEmpty()
        }
        @Suppress("DEPRECATION")
        return signatures?.map { it.toByteArray() }.orEmpty()
    }

    private fun packageInfo(name: String, flags: Int): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(name, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(name, flags)
        }

    private companion object {
        const val TAG = "ApkInspector"

        /** `GET_SIGNING_CERTIFICATES` появился в API 28, ниже нужен `GET_SIGNATURES`. */
        val SIGNATURE_FLAGS: Int =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
    }
}
