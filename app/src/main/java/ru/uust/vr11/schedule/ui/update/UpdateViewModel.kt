package ru.uust.vr11.schedule.ui.update

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.uust.vr11.schedule.data.update.ApkChecksumVerifier
import ru.uust.vr11.schedule.data.update.ApkDownloader
import ru.uust.vr11.schedule.data.update.ApkInstaller
import ru.uust.vr11.schedule.data.update.ApkInspector
import ru.uust.vr11.schedule.data.update.GitHubReleaseRepository
import ru.uust.vr11.schedule.domain.UpdateCheckResult
import ru.uust.vr11.schedule.domain.UpdateChecker
import ru.uust.vr11.schedule.model.ApkAsset
import ru.uust.vr11.schedule.model.ApkSelection
import ru.uust.vr11.schedule.model.DownloadProgress
import ru.uust.vr11.schedule.model.ReleaseInfo
import ru.uust.vr11.schedule.model.UpdateException
import java.io.File

/** Что показывать пользователю прямо сейчас. */
sealed interface UpdateUiState {

    /** Ничего: проверка идёт или обновления нет. */
    data object Idle : UpdateUiState

    /** Найдено обновление, ждём решения. */
    data class Prompt(val release: ReleaseInfo, val asset: ApkAsset) : UpdateUiState

    /** Идёт загрузка APK. */
    data class Downloading(
        val release: ReleaseInfo,
        val progress: DownloadProgress,
    ) : UpdateUiState

    /** Скачано, проверяется сумма. */
    data class Verifying(val release: ReleaseInfo) : UpdateUiState

    /** Файл проверен, нужен экран разрешения на установку. */
    data class NeedsPermission(val release: ReleaseInfo) : UpdateUiState

    /** Ошибка на любом этапе; кнопка предлагает повторить. */
    data class Error(
        val release: ReleaseInfo?,
        val message: String,
    ) : UpdateUiState
}

/**
 * Состояние диалога обновления.
 *
 * Проверка запускается один раз в [init]: ViewModel переживает поворот экрана,
 * поэтому повторная композиция не приведёт к повторному показу. Дополнительный
 * [checkJob] закрывает случай, когда `check()` вызовут извне ещё раз.
 *
 * «Позже» ничего не запоминает на диск — при следующем запуске обновление
 * предложится снова, как и требуется.
 */
class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val checker = UpdateChecker(GitHubReleaseRepository())
    private val downloader = ApkDownloader(application)
    private val installer = ApkInstaller(application)
    private val inspector = ApkInspector(application)

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    /** Разовые сообщения для Toast — чтобы не повторялись при перерисовке. */
    private val _messages = MutableStateFlow<String?>(null)
    val messages: StateFlow<String?> = _messages.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    /** Скачанный и уже проверенный файл: после выдачи разрешения качать заново не нужно. */
    private var verifiedFile: File? = null
    private var verifiedAsset: ApkAsset? = null
    private var verifiedRelease: ReleaseInfo? = null

    init {
        check()
    }

    fun check() {
        // Второй параллельный запрос не нужен: он только съест лимит GitHub.
        if (checkJob?.isActive == true) return

        checkJob = viewModelScope.launch {
            when (val result = checker.check(currentVersionName())) {
                is UpdateCheckResult.Available -> {
                    when (val apk = result.release.apk) {
                        is ApkSelection.Found -> {
                            _state.value = UpdateUiState.Prompt(result.release, apk.asset)
                        }
                        // Без APK скачивать нечего — молча выходим, подробности в лог.
                        ApkSelection.Missing -> {
                            Log.w(TAG, "В релизе ${result.release.tag} нет APK")
                            _state.value = UpdateUiState.Idle
                        }
                        is ApkSelection.Ambiguous -> {
                            Log.w(TAG, "Несколько APK в релизе: ${apk.names}")
                            _state.value = UpdateUiState.Error(
                                release = result.release,
                                message = "В релизе несколько APK, обновление невозможно",
                            )
                        }
                    }
                }
                UpdateCheckResult.UpToDate -> _state.value = UpdateUiState.Idle
                is UpdateCheckResult.Failed -> {
                    _state.value = UpdateUiState.Idle
                    _messages.value = result.message
                }
            }
        }
    }

    /** «Скачать» в обычном обновлении и «Обновить» в обязательном. */
    fun download() {
        val prompt = _state.value as? UpdateUiState.Prompt ?: return
        startDownload(prompt.release, prompt.asset)
    }

    /** Повторная попытка после ошибки. */
    fun retry() {
        val error = _state.value as? UpdateUiState.Error ?: return
        val release = error.release ?: return
        val asset = (release.apk as? ApkSelection.Found)?.asset ?: return
        startDownload(release, asset)
    }

    private fun startDownload(release: ReleaseInfo, asset: ApkAsset) {
        if (downloadJob?.isActive == true) return

        verifiedFile = null
        verifiedAsset = null
        verifiedRelease = null

        _state.value = UpdateUiState.Downloading(release, DownloadProgress(0L, asset.size))

        downloadJob = viewModelScope.launch {
            try {
                downloader.download(asset).collect { progress ->
                    _state.update { current ->
                        if (current is UpdateUiState.Downloading) {
                            current.copy(progress = progress)
                        } else {
                            current
                        }
                    }
                }

                _state.value = UpdateUiState.Verifying(release)

                val file = downloader.fileFor(asset)

                // 1. Контрольная сумма: без неё установка запрещена.
                val matches = ApkChecksumVerifier.verify(file, asset.sha256)
                if (!matches) {
                    file.delete()
                    _state.value = UpdateUiState.Error(
                        release = release,
                        message = "Проверка целостности не пройдена",
                    )
                    return@launch
                }

                // 2. Сам APK: пакет, versionCode и подпись.
                inspector.validate(file, inspector.installedVersionCode())

                verifiedFile = file
                verifiedAsset = asset
                verifiedRelease = release

                // 3. Разрешение на установку из неизвестного источника.
                if (!installer.canInstallPackages()) {
                    _state.value = UpdateUiState.NeedsPermission(release)
                    return@launch
                }

                launchInstaller(file)
            } catch (error: UpdateException) {
                Log.w(TAG, "Не удалось подготовить обновление", error)
                _state.value = UpdateUiState.Error(
                    release = release,
                    message = error.message ?: "Не удалось скачать обновление",
                )
            } catch (error: Exception) {
                Log.w(TAG, "Неожиданная ошибка загрузки", error)
                _state.value = UpdateUiState.Error(
                    release = release,
                    message = "Не удалось скачать обновление",
                )
            }
        }
    }

    /**
     * Пользователь вернулся из системных настроек: если разрешение выдано,
     * продолжаем с уже проверенным файлом, не скачивая его заново.
     */
    fun onReturnedFromSettings() {
        if (_state.value !is UpdateUiState.NeedsPermission) return
        if (!installer.canInstallPackages()) return

        val file = verifiedFile ?: return
        launchInstaller(file)
    }

    private fun launchInstaller(file: File) {
        if (!installer.install(file)) {
            _state.value = UpdateUiState.Error(
                release = verifiedRelease,
                message = "Не удалось запустить установщик",
            )
            return
        }
        // Установщик перехватил управление — диалог больше не нужен.
        _state.value = UpdateUiState.Idle
    }

    /** Открывает экран разрешения на установку неизвестных приложений. */
    fun openInstallPermissionSettings() {
        installer.openUnknownSourcesSettings()
    }

    /** «Позже»: скрываем диалог до следующего запуска, ничего не запоминая. */
    fun postpone() {
        downloadJob?.cancel()
        _state.value = UpdateUiState.Idle
    }

    fun consumeMessage() {
        _messages.value = null
    }

    private fun currentVersionName(): String = try {
        val info = getApplication<Application>().packageManager
            .getPackageInfo(getApplication<Application>().packageName, 0)
        info.versionName.orEmpty()
    } catch (error: Exception) {
        Log.w(TAG, "Не удалось прочитать versionName", error)
        ""
    }

    override fun onCleared() {
        super.onCleared()
        // Недокачанный файл не должен оставаться в кэше.
        if (_state.value is UpdateUiState.Downloading) {
            verifiedAsset?.let { downloader.fileFor(it).delete() }
        }
    }

    private companion object {
        const val TAG = "UpdateViewModel"
    }
}
