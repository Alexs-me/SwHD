package com.example.presentation.viewmodel

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.HistoryEntity
import com.example.di.AppContainer
import com.example.domain.model.AppSettings
import com.example.domain.model.ProcessedVideo
import com.example.domain.model.ProcessingTask
import com.example.domain.model.QualityProfile
import com.example.domain.model.VideoMetadata
import com.example.processing.ffmpeg.LocalVideoProcessor
import com.example.processing.metadata.VideoValidator
import com.example.selfhost.SelfHostUiState
import com.example.ui.theme.PixelThemeVariant
import com.example.utils.Formatters
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class CacheStats(
    val tempBytes: Long = 0L,
    val processedBytes: Long = 0L,
    val totalBytes: Long = 0L
)

sealed interface UiEvent {
    data class ShowMessage(val text: String) : UiEvent
    data class Navigate(val route: String) : UiEvent
    data class LaunchShare(val intent: Intent) : UiEvent
}

class MainViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val history: StateFlow<List<HistoryEntity>> = container.historyRepository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val queueTasks: StateFlow<List<ProcessingTask>> = container.processingQueue.tasks
    val isProcessing: StateFlow<Boolean> = container.processingQueue.isRunning
    val lastCommandPreview: StateFlow<String> = container.processingQueue.lastCommandPreview
    val selfHostUiState: StateFlow<SelfHostUiState> = container.selfHostManager.uiState

    private val _waClipsTray = MutableStateFlow<List<ProcessedVideo>>(emptyList())
    val waClipsTray: StateFlow<List<ProcessedVideo>> = _waClipsTray.asStateFlow()

    private val _selectedMedia = MutableStateFlow<List<VideoMetadata>>(emptyList())
    val selectedMedia: StateFlow<List<VideoMetadata>> = _selectedMedia.asStateFlow()

    private val _selectedProfile = MutableStateFlow(QualityProfile.HD29)
    val selectedProfile: StateFlow<QualityProfile> = _selectedProfile.asStateFlow()

    private val _isReadingMetadata = MutableStateFlow(false)
    val isReadingMetadata: StateFlow<Boolean> = _isReadingMetadata.asStateFlow()

    private val _previewClips = MutableStateFlow<List<ProcessedVideo>>(emptyList())
    val previewClips: StateFlow<List<ProcessedVideo>> = _previewClips.asStateFlow()

    private val _activePreviewIndex = MutableStateFlow(0)
    val activePreviewIndex: StateFlow<Int> = _activePreviewIndex.asStateFlow()

    private val _cacheStats = MutableStateFlow(CacheStats())
    val cacheStats: StateFlow<CacheStats> = _cacheStats.asStateFlow()

    private val _ffmpegVersion = MutableStateFlow(LocalVideoProcessor.getFfmpegVersionInfo())
    val ffmpegVersion: StateFlow<String> = _ffmpegVersion.asStateFlow()

    private val _hasAvcDecoder = MutableStateFlow(VideoValidator.hasDeviceAvcDecoder())
    val hasAvcDecoder: StateFlow<Boolean> = _hasAvcDecoder.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        refreshCacheStats()
        viewModelScope.launch {
            val saved = container.settingsRepository.getCurrentSettings()
            _selectedProfile.value = saved.defaultVideoProfile
        }
    }

    fun onMediaUrisPicked(uris: List<Uri>, navigateToPicker: Boolean = true) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isReadingMetadata.value = true
            val loaded = mutableListOf<VideoMetadata>()
            var errorCount = 0
            for (uri in uris) {
                container.metadataReader.readMetadata(uri).fold(
                    onSuccess = { meta ->
                        if (_selectedMedia.value.none { it.uriString == meta.uriString } &&
                            loaded.none { it.uriString == meta.uriString }
                        ) {
                            loaded.add(meta)
                        }
                    },
                    onFailure = { errorCount++ }
                )
            }
            _isReadingMetadata.value = false

            if (loaded.isNotEmpty()) {
                _selectedMedia.update { it + loaded }
                val allPhotos = _selectedMedia.value.all { it.isPhoto }
                if (allPhotos) {
                    _selectedProfile.value = QualityProfile.Photo5
                } else if (_selectedProfile.value.isPhoto) {
                    _selectedProfile.value = settings.value.defaultVideoProfile
                }
                if (navigateToPicker) {
                    _events.tryEmit(UiEvent.Navigate(com.example.presentation.navigation.Routes.PICKER))
                }
                _events.tryEmit(UiEvent.ShowMessage("${loaded.size} media berhasil dimuat."))
            } else if (errorCount > 0) {
                _events.tryEmit(UiEvent.ShowMessage("Gagal membaca metadata media yang dipilih."))
            }
        }
    }

    fun removeSelectedMedia(uriString: String) {
        _selectedMedia.update { list -> list.filterNot { it.uriString == uriString } }
    }

    fun clearSelectedMedia() {
        _selectedMedia.value = emptyList()
    }

    fun selectProfile(profile: QualityProfile) {
        _selectedProfile.value = profile
    }

    fun startProcessing() {
        val items = _selectedMedia.value
        if (items.isEmpty()) {
            _events.tryEmit(UiEvent.ShowMessage("Pilih video atau foto terlebih dahulu."))
            return
        }
        val profile = _selectedProfile.value
        container.processingQueue.enqueue(items, profile)
        _selectedMedia.value = emptyList()
        _events.tryEmit(UiEvent.Navigate(com.example.presentation.navigation.Routes.PROCESSING))
        container.processingQueue.startQueue { outputs ->
            viewModelScope.launch {
                refreshCacheStats()
                if (outputs.isNotEmpty()) {
                    _previewClips.value = outputs
                    _activePreviewIndex.value = 0
                }
            }
        }
    }

    fun cancelProcessing() {
        container.processingQueue.cancelAll()
        refreshCacheStats()
        _events.tryEmit(UiEvent.ShowMessage("Pemrosesan dibatalkan."))
    }

    fun retryQueueTask(taskId: String) {
        container.processingQueue.retryTask(taskId)
    }

    fun removeQueueTask(taskId: String) {
        container.processingQueue.removeTask(taskId)
    }

    fun clearFinishedTasks() {
        container.processingQueue.clearFinished()
    }

    fun openPreviewForClips(clips: List<ProcessedVideo>, initialIndex: Int = 0) {
        if (clips.isEmpty()) return
        _previewClips.value = clips
        _activePreviewIndex.value = initialIndex.coerceIn(0, clips.lastIndex)
        _events.tryEmit(UiEvent.Navigate(com.example.presentation.navigation.Routes.PREVIEW))
    }

    fun openPreviewForHistory(entity: HistoryEntity) {
        val path = entity.outputFilePath
        if (path.isNullOrBlank() || !File(path).exists()) {
            _events.tryEmit(UiEvent.ShowMessage("File cache video sudah dibersihkan."))
            return
        }
        val clip = ProcessedVideo(
            id = entity.id,
            sourceName = entity.sourceName,
            clipIndex = entity.clipIndex,
            totalClips = entity.totalClips,
            filePath = path,
            profile = QualityProfile.fromId(entity.profileId),
            width = entity.width,
            height = entity.height,
            durationMs = entity.durationMs,
            sizeBytes = entity.sizeBytes,
            sha256 = entity.sha256,
            attemptsUsed = entity.attemptsUsed,
            isConforming = entity.isConforming,
            processingTimeMs = entity.processingTimeMs,
            completedAtMillis = entity.completedAtMillis,
            savedToGalleryUri = entity.savedGalleryUri,
            thumbnailPath = entity.thumbnailPath
        )
        openPreviewForClips(listOf(clip), 0)
    }

    fun selectPreviewIndex(index: Int) {
        if (index in _previewClips.value.indices) {
            _activePreviewIndex.value = index
        }
    }

    fun openAmbilInWa(clips: List<ProcessedVideo>) {
        if (clips.isEmpty()) {
            _events.tryEmit(UiEvent.ShowMessage("Belum ada klip untuk dikirim ke WhatsApp."))
            return
        }
        _waClipsTray.value = clips
        _events.tryEmit(UiEvent.Navigate(com.example.presentation.navigation.Routes.SELF_HOST))
    }

    fun openAmbilInWaFromHistory(entity: HistoryEntity) {
        val path = entity.outputFilePath
        if (path.isNullOrBlank() || !File(path).exists()) {
            _events.tryEmit(UiEvent.ShowMessage("File cache video sudah dibersihkan."))
            return
        }
        val clip = ProcessedVideo(
            id = entity.id,
            sourceName = entity.sourceName,
            clipIndex = entity.clipIndex,
            totalClips = entity.totalClips,
            filePath = path,
            profile = QualityProfile.fromId(entity.profileId),
            width = entity.width,
            height = entity.height,
            durationMs = entity.durationMs,
            sizeBytes = entity.sizeBytes,
            sha256 = entity.sha256,
            attemptsUsed = entity.attemptsUsed,
            isConforming = entity.isConforming,
            processingTimeMs = entity.processingTimeMs,
            completedAtMillis = entity.completedAtMillis,
            savedToGalleryUri = entity.savedGalleryUri,
            thumbnailPath = entity.thumbnailPath
        )
        openAmbilInWa(listOf(clip))
    }

    fun connectSelfHostFromBridgeFile() {
        viewModelScope.launch {
            container.selfHostManager.connectFromBridgeFile().onFailure { err ->
                _events.tryEmit(UiEvent.ShowMessage(err.message ?: "bridge.json belum ditemukan."))
            }
        }
    }

    fun connectSelfHostManual(host: String, port: Int, token: String) {
        viewModelScope.launch {
            container.selfHostManager.connectManual(host, port, token)
        }
    }

    fun startSelfHostService() {
        viewModelScope.launch {
            container.selfHostManager.startSelfHostServiceAndConnect()
        }
    }

    fun verifySelfHost() {
        viewModelScope.launch { container.selfHostManager.verifyConnection() }
    }

    fun requestSelfHostPairingCode(number: String) {
        viewModelScope.launch { container.selfHostManager.requestPairingCode(number) }
    }

    fun requestSelfHostQr() {
        viewModelScope.launch { container.selfHostManager.requestQrPairing() }
    }

    fun cancelSelfHostLink() {
        viewModelScope.launch { container.selfHostManager.cancelLink() }
    }

    fun sendSelfHostTest() {
        viewModelScope.launch { container.selfHostManager.sendTestMessage() }
    }

    fun logoutSelfHost() {
        viewModelScope.launch { container.selfHostManager.logoutWhatsApp() }
    }

    fun shutdownSelfHost() {
        viewModelScope.launch { container.selfHostManager.shutdownBot() }
    }

    fun sendClipsToSelf(clips: List<ProcessedVideo>) {
        viewModelScope.launch { container.selfHostManager.sendClipsToSelf(clips) }
    }

    fun armSelfHostCodeDelivery(clips: List<ProcessedVideo>) {
        viewModelScope.launch { container.selfHostManager.armCodeDelivery(clips) }
    }

    fun cancelSelfHostArmedDelivery() {
        viewModelScope.launch { container.selfHostManager.cancelArmedDelivery() }
    }

    fun sendClipsDirectWhatsApp(clips: List<ProcessedVideo>) {
        val intent = container.selfHostManager.buildDirectWhatsAppIntent(clips)
        if (intent != null) {
            _events.tryEmit(UiEvent.LaunchShare(intent))
        } else {
            _events.tryEmit(UiEvent.ShowMessage("File klip tidak ditemukan."))
        }
    }

    fun refreshSelfHostLogs() {
        container.selfHostManager.refreshLogs()
    }

    fun showMessage(text: String) {
        _events.tryEmit(UiEvent.ShowMessage(text))
    }

    fun saveClipToGallery(clip: ProcessedVideo) {
        openAmbilInWa(listOf(clip))
    }

    fun saveHistoryEntryToGallery(entity: HistoryEntity) {
        openAmbilInWaFromHistory(entity)
    }

    fun shareClip(clip: ProcessedVideo) {
        runCatching {
            val file = File(clip.filePath)
            val intent = if (file.exists()) {
                container.mediaStoreRepository.buildShareIntent(file)
            } else if (!clip.savedToGalleryUri.isNullOrBlank()) {
                container.mediaStoreRepository.buildShareIntentFromUri(Uri.parse(clip.savedToGalleryUri))
            } else {
                throw IllegalStateException("File tidak tersedia untuk dibagikan.")
            }
            _events.tryEmit(UiEvent.LaunchShare(intent))
        }.onFailure {
            _events.tryEmit(UiEvent.ShowMessage(it.message ?: "Gagal membuka menu bagikan."))
        }
    }

    fun deletePreviewClip(clip: ProcessedVideo) {
        viewModelScope.launch {
            container.tempFileManager.deleteFileQuietly(clip.filePath)
            container.historyRepository.getById(clip.id)?.let { entity ->
                container.historyRepository.deleteEntry(entity, deleteOutputFile = true)
            }
            val remaining = _previewClips.value.filterNot { it.id == clip.id }
            _previewClips.value = remaining
            _activePreviewIndex.value = 0
            refreshCacheStats()
            _events.tryEmit(UiEvent.ShowMessage("Hasil pemrosesan dihapus."))
            if (remaining.isEmpty()) {
                _events.tryEmit(UiEvent.Navigate(com.example.presentation.navigation.Routes.HISTORY))
            }
        }
    }

    fun reprocessClip(clip: ProcessedVideo) {
        viewModelScope.launch {
            val historyItem = container.historyRepository.getById(clip.id)
            val sourceUri = historyItem?.sourceUri
            if (sourceUri != null) {
                onMediaUrisPicked(listOf(Uri.parse(sourceUri)), navigateToPicker = false)
                _selectedProfile.value = clip.profile
                _events.tryEmit(UiEvent.Navigate(com.example.presentation.navigation.Routes.QUALITY))
            } else {
                _events.tryEmit(UiEvent.ShowMessage("Pilih ulang media sumber untuk memproses ulang."))
                _events.tryEmit(UiEvent.Navigate(com.example.presentation.navigation.Routes.PICKER))
            }
        }
    }

    fun deleteHistoryEntry(entity: HistoryEntity, deleteFile: Boolean = true) {
        viewModelScope.launch {
            container.historyRepository.deleteEntry(entity, deleteFile)
            refreshCacheStats()
            _events.tryEmit(UiEvent.ShowMessage("Entri riwayat dihapus."))
        }
    }

    fun clearAllHistory(deleteFiles: Boolean = true) {
        viewModelScope.launch {
            container.historyRepository.deleteAll(deleteFiles)
            refreshCacheStats()
            _events.tryEmit(UiEvent.ShowMessage("Seluruh riwayat dibersihkan."))
        }
    }

    fun isHistoryOutputAvailable(entity: HistoryEntity): Boolean {
        return container.historyRepository.isOutputAvailable(entity)
    }

    fun updateTheme(variant: PixelThemeVariant) {
        updateSettings { it.copy(themeVariant = variant) }
    }

    fun updateDefaultVideoProfile(profile: QualityProfile) {
        updateSettings { it.copy(defaultVideoProfile = profile) }
        if (!_selectedMedia.value.all { it.isPhoto }) {
            _selectedProfile.value = profile
        }
    }

    fun updateAutoCleanTemp(enabled: Boolean) {
        updateSettings { it.copy(autoCleanTempFiles = enabled) }
    }

    fun updateKeepOnError(enabled: Boolean) {
        updateSettings { it.copy(keepSourceInQueueOnError = enabled) }
    }

    fun updateShowFfmpegDetails(enabled: Boolean) {
        updateSettings { it.copy(showFfmpegDetails = enabled) }
    }

    fun clearTempFiles() {
        viewModelScope.launch {
            val count = container.tempFileManager.clearTempFiles()
            refreshCacheStats()
            _events.tryEmit(UiEvent.ShowMessage("$count file sementara dibersihkan."))
        }
    }

    fun clearProcessedOutputs() {
        viewModelScope.launch {
            val count = container.videoProcessor.clearProcessedOutputs()
            refreshCacheStats()
            _events.tryEmit(UiEvent.ShowMessage("$count file cache hasil dibersihkan."))
        }
    }

    fun refreshCacheStats() {
        viewModelScope.launch {
            val temp = container.tempFileManager.getTempUsageBytes()
            val processed = container.tempFileManager.getProcessedUsageBytes()
            val total = container.tempFileManager.getCacheUsageBytes()
            _cacheStats.value = CacheStats(tempBytes = temp, processedBytes = processed, totalBytes = total)
        }
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            val updated = transform(container.settingsRepository.getCurrentSettings())
            container.settingsRepository.saveSettings(updated)
        }
    }

    private fun buildGalleryName(clip: ProcessedVideo): String {
        val base = Formatters.sanitizeFileName(clip.sourceName)
        val part = if (clip.totalClips > 1) "_Part${clip.clipIndex + 1}" else ""
        return "SwCiputih_${base}_${clip.profile.id}${part}.mp4"
    }

    override fun onCleared() {
        super.onCleared()
        if (!isProcessing.value) {
            container.videoProcessor.shutdown()
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
