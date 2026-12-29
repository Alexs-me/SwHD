package com.example.processing.queue

import com.example.data.repository.LocalHistoryRepository
import com.example.data.repository.SettingsRepository
import com.example.domain.model.ProcessedVideo
import com.example.domain.model.ProcessingException
import com.example.domain.model.ProcessingStatus
import com.example.domain.model.ProcessingTask
import com.example.domain.model.QualityProfile
import com.example.domain.model.VideoMetadata
import com.example.processing.ffmpeg.LocalVideoProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates multi-item sequential media processing with live progress updates,
 * cancellation, retry feedback, and automatic Room history persistence.
 */
class ProcessingQueue(
    private val processor: LocalVideoProcessor,
    private val historyRepository: LocalHistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val onActiveStateChanged: (isActive: Boolean, message: String, progress: Int) -> Unit = { _, _, _ -> }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeJob: Job? = null

    private val _tasks = MutableStateFlow<List<ProcessingTask>>(emptyList())
    val tasks: StateFlow<List<ProcessingTask>> = _tasks.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _lastCommandPreview = MutableStateFlow("")
    val lastCommandPreview: StateFlow<String> = _lastCommandPreview.asStateFlow()

    fun enqueue(items: List<VideoMetadata>, profile: QualityProfile) {
        val newTasks = items.map { meta ->
            val effectiveProfile = if (meta.isPhoto) QualityProfile.Photo5 else profile
            ProcessingTask(
                metadata = meta,
                profile = effectiveProfile,
                status = ProcessingStatus.WAITING,
                statusMessage = "Menunggu antrean…"
            )
        }
        _tasks.update { it + newTasks }
    }

    fun startQueue(onFinished: (List<ProcessedVideo>) -> Unit = {}) {
        if (_isRunning.value) return
        val hasPending = _tasks.value.any { it.status == ProcessingStatus.WAITING }
        if (!hasPending) return

        _isRunning.value = true
        activeJob = scope.launch {
            val allOutputs = mutableListOf<ProcessedVideo>()
            val settings = settingsRepository.getCurrentSettings()

            try {
                while (true) {
                    val nextTask = _tasks.value.firstOrNull { it.status == ProcessingStatus.WAITING }
                        ?: break

                    updateTask(nextTask.id) {
                        it.copy(
                            status = ProcessingStatus.PREPARING,
                            progress = 0.02f,
                            statusMessage = "Menyiapkan ${it.metadata.displayName}…"
                        )
                    }
                    onActiveStateChanged(true, "Memproses ${nextTask.metadata.displayName}", 2)

                    val startTime = System.currentTimeMillis()
                    val result = processor.start(
                        sources = listOf(nextTask.metadata),
                        profile = nextTask.profile,
                        cleanTempAfter = settings.autoCleanTempFiles,
                        onProgress = { update ->
                            _lastCommandPreview.value = update.commandPreview
                            updateTask(nextTask.id) { current ->
                                current.copy(
                                    status = if (update.isRetrying) {
                                        ProcessingStatus.RETRYING
                                    } else {
                                        ProcessingStatus.PROCESSING
                                    },
                                    progress = update.progress,
                                    currentClip = update.currentClip,
                                    totalClips = update.totalClips,
                                    attempt = update.attempt,
                                    statusMessage = update.message
                                )
                            }
                            onActiveStateChanged(
                                true,
                                "${nextTask.metadata.displayName} (${(update.progress * 100).toInt()}%)",
                                (update.progress * 100).toInt()
                            )
                        }
                    )

                    val elapsed = System.currentTimeMillis() - startTime
                    result.fold(
                        onSuccess = { outputs ->
                            allOutputs.addAll(outputs)
                            updateTask(nextTask.id) { current ->
                                current.copy(
                                    status = ProcessingStatus.COMPLETED,
                                    progress = 1f,
                                    elapsedMs = elapsed,
                                    completedAtMillis = System.currentTimeMillis(),
                                    outputs = outputs,
                                    statusMessage = "Selesai • ${outputs.size} klip siap dipratinjau"
                                )
                            }
                            historyRepository.recordProcessedOutputs(
                                sourceUri = nextTask.metadata.uriString,
                                outputs = outputs,
                                isPhoto = nextTask.metadata.isPhoto
                            )
                        },
                        onFailure = { error ->
                            val isCancel = error is ProcessingException.Cancelled
                            val finalStatus = if (isCancel) {
                                ProcessingStatus.CANCELLED
                            } else {
                                ProcessingStatus.FAILED
                            }
                            updateTask(nextTask.id) { current ->
                                current.copy(
                                    status = finalStatus,
                                    elapsedMs = elapsed,
                                    completedAtMillis = System.currentTimeMillis(),
                                    errorMessage = error.message,
                                    statusMessage = if (isCancel) "Dibatalkan" else "Gagal diproses"
                                )
                            }
                            historyRepository.recordStatus(
                                id = nextTask.id,
                                sourceUri = nextTask.metadata.uriString,
                                sourceName = nextTask.metadata.displayName,
                                thumbnailPath = nextTask.metadata.thumbnailPath,
                                profile = nextTask.profile,
                                status = finalStatus,
                                processingTimeMs = elapsed,
                                errorMessage = error.message,
                                isPhoto = nextTask.metadata.isPhoto
                            )
                            if (isCancel) {
                                markRemainingWaitingAsCancelled()
                                return@launch
                            }
                        }
                    )
                }
            } finally {
                _isRunning.value = false
                onActiveStateChanged(false, "", 0)
                if (allOutputs.isNotEmpty()) {
                    onFinished(allOutputs)
                }
            }
        }
    }

    fun cancelAll() {
        processor.cancel()
        activeJob?.cancel()
        activeJob = null
        markRemainingWaitingAsCancelled()
        _isRunning.value = false
        onActiveStateChanged(false, "", 0)
    }

    fun removeTask(taskId: String) {
        _tasks.update { list -> list.filterNot { it.id == taskId && it.status != ProcessingStatus.PROCESSING } }
    }

    fun clearFinished() {
        _tasks.update { list ->
            list.filter {
                it.status == ProcessingStatus.WAITING ||
                    it.status == ProcessingStatus.PREPARING ||
                    it.status == ProcessingStatus.PROCESSING ||
                    it.status == ProcessingStatus.RETRYING
            }
        }
    }

    fun retryTask(taskId: String) {
        _tasks.update { list ->
            list.map { task ->
                if (task.id == taskId && (task.status == ProcessingStatus.FAILED || task.status == ProcessingStatus.CANCELLED)) {
                    task.copy(
                        status = ProcessingStatus.WAITING,
                        progress = 0f,
                        attempt = 0,
                        errorMessage = null,
                        statusMessage = "Menunggu antrean…"
                    )
                } else task
            }
        }
        startQueue()
    }

    private fun markRemainingWaitingAsCancelled() {
        _tasks.update { list ->
            list.map { task ->
                if (task.status == ProcessingStatus.WAITING ||
                    task.status == ProcessingStatus.PREPARING ||
                    task.status == ProcessingStatus.PROCESSING ||
                    task.status == ProcessingStatus.RETRYING
                ) {
                    task.copy(
                        status = ProcessingStatus.CANCELLED,
                        statusMessage = "Dibatalkan oleh pengguna"
                    )
                } else task
            }
        }
    }

    private fun updateTask(id: String, transform: (ProcessingTask) -> ProcessingTask) {
        _tasks.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }
}
