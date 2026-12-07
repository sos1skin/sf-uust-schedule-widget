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
 * Сверка подписи особенно важна при обновлении debug-сборки: GitHub-релиз и
 * локальная сборка из Android Studio подписаны разными ключами, и установка
 * невозможна без переустановки приложения.
 */
class ApkInspector(context: Context) {

    private val packageManager: PackageManager = context.applicationContext.packageManager
    private val packageName: String = context.applicationContext.packageName

    /**
     * @param installedVersionCode `versionCode` установленного приложения.
     * @throws UpdateException если APK повреждён, чужой, старее или подписан
     *   другим ключом.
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

        if (!sameSignature(archive)) {
            throw UpdateException(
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

    private fun readArchive(file: File): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(file.absolutePath, 0)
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
     * Совпадает ли подпись архива с подписью установленного приложения.
     *
     * Достаточно одного общего сертификата: при ротации ключей APK содержит и
     * старый, и новый.
     */
    private fun sameSignature(archive: PackageInfo): Boolean {
        val installed = runCatching {
            packageInfo(packageName, flags = SIGNATURE_FLAGS)
        }.onFailure { Log.w(TAG, "Не удалось прочитать подпись приложения", it) }
            .getOrNull() ?: return false

        val own = installed.signerCertificates()
        val candidate = archive.signerCertificates()

        if (own.isEmpty() || candidate.isEmpty()) return false
        return own.any { mine -> candidate.any { other -> mine.contentEquals(other) } }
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
