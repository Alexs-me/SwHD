package com.example.selfhost

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.domain.model.ProcessedVideo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Coordinates the local self-host bridge lifecycle, pairing flows, activation-code
 * delivery, masked log inspection, and WhatsApp direct handoff fallback.
 */
class SelfHostManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val socketClient = SelfHostSocketClient()
    val paths: SelfHostConfig.Paths = SelfHostConfig.resolvePaths(appContext)

    private val _uiState = MutableStateFlow(SelfHostUiState())
    val uiState: StateFlow<SelfHostUiState> = _uiState.asStateFlow()

    init {
        val hasNode = SelfHostConfig.hasNativeNodeRuntime(appContext)
        val deployed = SelfHostService.deployBundledScripts(appContext)
        _uiState.update {
            it.copy(
                hasNativeRuntime = hasNode,
                scriptsDeployed = deployed,
                bridgePhase = if (hasNode) {
                    BridgeConnectionPhase.DISCONNECTED
                } else {
                    BridgeConnectionPhase.RUNTIME_MISSING
                },
                recentLogs = readMaskedLogs()
            )
        }
        scope.launch {
            socketClient.events.collect { event -> handleBotEvent(event) }
        }
        // Automatically attach if a bridge.json file is already active on disk
        if (paths.bridgeFile.exists()) {
            scope.launch { connectFromBridgeFile() }
        }
    }

    suspend fun connectFromBridgeFile(): Result<SelfHostStatus> {
        val bridge = readBridgeJson(paths.bridgeFile)
            ?: return Result.failure(
                SelfHostException("NO_BRIDGE", "bridge.json belum ditemukan. Pastikan bot.mjs sedang berjalan.")
            )
        return connectManual(bridge.host, bridge.port, bridge.token)
    }

    suspend fun connectManual(host: String, port: Int, token: String): Result<SelfHostStatus> {
        if (port !in 1..65535 || token.isBlank()) {
            return Result.failure(
                SelfHostException("INVALID_BRIDGE", "Port atau token bridge tidak valid.")
            )
        }
        _uiState.update {
            it.copy(
                bridgePhase = BridgeConnectionPhase.CONNECTING,
                bridgeHost = host,
                bridgePort = port,
                errorNote = null,
                statusNote = "Menghubungkan ke bridge lokal $host:$port…"
            )
        }
        val bridge = BridgeInfo(host = host.ifBlank { SelfHostConfig.BRIDGE_HOST }, port = port, token = token.trim())
        val result = socketClient.connect(bridge)
        result.fold(
            onSuccess = { status ->
                _uiState.update {
                    it.copy(
                        bridgePhase = BridgeConnectionPhase.CONNECTED,
                        isBusy = false,
                        status = status,
                        statusNote = if (status.linked) {
                            "Terhubung ke WhatsApp ${SelfHostSecurity.maskPhoneDigits(status.me.orEmpty())}"
                        } else {
                            "Bridge aktif • Siap menautkan perangkat WhatsApp"
                        },
                        errorNote = null,
                        recentLogs = readMaskedLogs()
                    )
                }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        bridgePhase = if (it.hasNativeRuntime) {
                            BridgeConnectionPhase.DISCONNECTED
                        } else {
                            BridgeConnectionPhase.RUNTIME_MISSING
                        },
                        isBusy = false,
                        errorNote = err.message ?: "Gagal tersambung ke bridge self-host.",
                        statusNote = null
                    )
                }
            }
        )
        return result
    }

    suspend fun startSelfHostServiceAndConnect(): Result<SelfHostStatus> {
        if (!SelfHostConfig.hasNativeNodeRuntime(appContext)) {
            val message = "Runtime Node.js belum tersedia di APK ini (libnode.so tidak ditemukan untuk ARM64)."
            _uiState.update {
                it.copy(
                    bridgePhase = BridgeConnectionPhase.RUNTIME_MISSING,
                    errorNote = message,
                    statusNote = null
                )
            }
            return Result.failure(SelfHostException("RUNTIME_MISSING", message))
        }

        if (!SelfHostService.deployBundledScripts(appContext)) {
            val message = "Bundle bot self-host belum berhasil disiapkan dari APK."
            _uiState.update { it.copy(errorNote = message, statusNote = null) }
            return Result.failure(SelfHostException("DEPLOY_FAILED", message))
        }

        // Reuse an already-running bot before clearing any stale bridge metadata.
        readBridgeJson(paths.bridgeFile)?.let { existing ->
            val attached = connectManual(existing.host, existing.port, existing.token)
            if (attached.isSuccess) return attached
        }
        // A stale bridge file must not make the polling loop repeatedly connect
        // to an old port/token while the new Node process is starting.
        runCatching { paths.bridgeFile.delete() }

        _uiState.update {
            it.copy(
                bridgePhase = BridgeConnectionPhase.CONNECTING,
                isBusy = true,
                errorNote = null,
                statusNote = "Menyalakan bot WhatsApp di perangkat…"
            )
        }
        SelfHostService.start(appContext, "Menyalakan bot WhatsApp lokal…")

        // The bridge file is written only after Node has loaded bot.mjs and the
        // TCP server has successfully bound to 127.0.0.1. Do not read it just
        // once immediately after startForegroundService(), which is asynchronous.
        var connectionFailure: Result<SelfHostStatus>? = null
        for (attempt in 0 until 120) {
            val bridge = readBridgeJson(paths.bridgeFile)
            if (bridge != null) {
                val result = connectManual(bridge.host, bridge.port, bridge.token)
                if (result.isSuccess) return result
                connectionFailure = result
                break
            }
            delay(250)
        }
        connectionFailure?.let { return it }

        refreshLogs()
        val message = "Bot belum siap setelah 30 detik. Periksa log self-host: kemungkinan Node.js gagal dimulai atau bot.mjs gagal dimuat."
        _uiState.update {
            it.copy(
                bridgePhase = BridgeConnectionPhase.DISCONNECTED,
                isBusy = false,
                errorNote = message,
                statusNote = null
            )
        }
        return Result.failure(SelfHostException("BRIDGE_START_TIMEOUT", message))
    }

    suspend fun requestPairingCode(rawNumber: String): Result<SelfHostStatus> {
        val digits = SelfHostSecurity.sanitizePhoneNumber(rawNumber)
        if (!SelfHostSecurity.isValidPhoneNumber(digits)) {
            val err = SelfHostException(
                "INVALID_NUMBER",
                "Masukkan nomor lengkap dengan kode negara, contoh: 6281234567890."
            )
            _uiState.update { it.copy(errorNote = err.message) }
            return Result.failure(err)
        }
        _uiState.update { it.copy(isBusy = true, errorNote = null, statusNote = "Meminta kode pairing…") }
        return socketClient.linkCode(digits).onSuccess { status ->
            _uiState.update { it.copy(status = status, qrData = null, isBusy = false) }
        }.onFailure { err ->
            _uiState.update { it.copy(errorNote = err.message, isBusy = false) }
        }
    }

    suspend fun requestQrPairing(): Result<SelfHostStatus> {
        _uiState.update { it.copy(isBusy = true, errorNote = null, qrData = null, statusNote = "Membuat QR WhatsApp…") }
        return socketClient.linkQr().onSuccess { status ->
            _uiState.update { it.copy(status = status, isBusy = false) }
        }.onFailure { err ->
            _uiState.update { it.copy(errorNote = err.message, isBusy = false) }
        }
    }

    suspend fun cancelLink(): Result<SelfHostStatus> {
        return socketClient.cancelLink().onSuccess { status ->
            _uiState.update {
                it.copy(status = status, qrData = null, statusNote = "Penautan dibatalkan.")
            }
        }
    }

    suspend fun verifyConnection(): Result<SelfHostStatus> {
        _uiState.update { it.copy(isBusy = true, errorNote = null) }
        return socketClient.verify().onSuccess { status ->
            _uiState.update { it.copy(status = status, isBusy = false, statusNote = "Status berhasil diverifikasi.") }
        }.onFailure { err ->
            _uiState.update { it.copy(errorNote = err.message, isBusy = false) }
        }
    }

    suspend fun sendTestMessage(): Result<Boolean> {
        _uiState.update { it.copy(isBusy = true, errorNote = null) }
        return socketClient.sendTest().onSuccess {
            _uiState.update { it.copy(isBusy = false, statusNote = "Pesan uji berhasil dikirim ke chat sendiri!") }
        }.onFailure { err ->
            _uiState.update { it.copy(isBusy = false, errorNote = err.message) }
        }
    }

    suspend fun logoutWhatsApp(): Result<Boolean> {
        _uiState.update { it.copy(isBusy = true, errorNote = null) }
        return socketClient.logout().onSuccess {
            _uiState.update {
                it.copy(
                    isBusy = false,
                    qrData = null,
                    activeActivationCode = null,
                    status = it.status.copy(linked = false, me = null, armed = null),
                    statusNote = "Sesi WhatsApp diputuskan."
                )
            }
        }.onFailure { err ->
            _uiState.update { it.copy(isBusy = false, errorNote = err.message) }
        }
    }

    suspend fun sendClipsToSelf(clips: List<ProcessedVideo>): Result<Pair<Int, String>> {
        val payloads = buildPayloads(clips)
        val validated = SelfHostSecurity.validateClips(payloads, paths.clipsDir)
            .getOrElse { err ->
                _uiState.update { it.copy(errorNote = err.message) }
                return Result.failure(err)
            }
        _uiState.update {
            it.copy(
                isBusy = true,
                errorNote = null,
                sendSent = 0,
                sendTotal = validated.size,
                statusNote = "Mengirim ${validated.size} klip ke Pesan Diri Sendiri…"
            )
        }
        return socketClient.sendToSelf(validated).onSuccess { (sent, _) ->
            _uiState.update {
                it.copy(
                    isBusy = false,
                    sendSent = sent,
                    sendTotal = sent,
                    statusNote = "Terkirim $sent klip ke WhatsApp Anda! Cek chat lalu ikuti langkah Full HD."
                )
            }
        }.onFailure { err ->
            _uiState.update { it.copy(isBusy = false, errorNote = err.message) }
        }
    }

    suspend fun armCodeDelivery(clips: List<ProcessedVideo>): Result<String> {
        val payloads = buildPayloads(clips)
        val validated = SelfHostSecurity.validateClips(payloads, paths.clipsDir)
            .getOrElse { err ->
                _uiState.update { it.copy(errorNote = err.message) }
                return Result.failure(err)
            }
        val code = SelfHostSecurity.generateActivationCode()
        val expiresAtIso = isoUtcAfter(SelfHostConfig.DEFAULT_ARM_MS)
        _uiState.update {
            it.copy(
                isBusy = true,
                errorNote = null,
                statusNote = "Mengaktifkan kode ambil $code…"
            )
        }
        return socketClient.armDelivery(code, validated, expiresAtIso).fold(
            onSuccess = { (_, expiresIso) ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        activeActivationCode = code,
                        status = it.status.copy(
                            armed = ArmedDeliveryState(
                                code = code,
                                total = validated.size,
                                expiresAt = expiresIso,
                                inProgress = false
                            )
                        ),
                        statusNote = "Kirim kode $code dari WhatsApp utama Anda ke nomor bot."
                    )
                }
                Result.success(code)
            },
            onFailure = { err ->
                _uiState.update { it.copy(isBusy = false, errorNote = err.message) }
                Result.failure(err)
            }
        )
    }

    suspend fun cancelArmedDelivery(): Result<Boolean> {
        return socketClient.cancelDelivery().onSuccess {
            _uiState.update {
                it.copy(
                    activeActivationCode = null,
                    status = it.status.copy(armed = null),
                    statusNote = "Kode ambil dibatalkan."
                )
            }
        }
    }

    suspend fun shutdownBot() {
        runCatching { socketClient.shutdown() }
        socketClient.disconnect()
        SelfHostService.stop(appContext)
        _uiState.update {
            it.copy(
                bridgePhase = if (it.hasNativeRuntime) {
                    BridgeConnectionPhase.DISCONNECTED
                } else {
                    BridgeConnectionPhase.RUNTIME_MISSING
                },
                status = SelfHostStatus(),
                qrData = null,
                activeActivationCode = null,
                statusNote = "Bot self-host dihentikan."
            )
        }
    }

    fun refreshLogs() {
        _uiState.update { it.copy(recentLogs = readMaskedLogs()) }
    }

    /**
     * Direct WhatsApp / WhatsApp Business handoff using FileProvider when the embedded
     * nodejs-mobile runtime isn't active. Preserves zero-server local delivery.
     */
    fun buildDirectWhatsAppIntent(clips: List<ProcessedVideo>): Intent? {
        val validFiles = clips.map { File(it.filePath) }.filter { it.exists() && it.length() > 0L }
        if (validFiles.isEmpty()) return null
        val authority = "${appContext.packageName}.fileprovider"
        val uris = ArrayList(validFiles.map { FileProvider.getUriForFile(appContext, authority, it) })

        val base = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uris[0])
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/mp4"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
        }
        base.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        val pm = appContext.packageManager
        val waPkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
        if (waPkg != null) {
            base.setPackage(waPkg)
            return base
        }
        return Intent.createChooser(base, "Kirim klip ke WhatsApp")
    }

    private suspend fun buildPayloads(clips: List<ProcessedVideo>): List<SelfHostClipPayload> =
        withContext(Dispatchers.IO) {
            clips.map { clip ->
                val thumbB64 = clip.thumbnailPath?.let { encodeThumbnailBase64(it) }
                SelfHostClipPayload(
                    path = clip.filePath,
                    width = clip.width.coerceIn(1, SelfHostConfig.MAX_DIMENSION),
                    height = clip.height.coerceIn(1, SelfHostConfig.MAX_DIMENSION),
                    seconds = (clip.durationMs / 1000.0).toInt().coerceIn(0, SelfHostConfig.MAX_DURATION_SECONDS),
                    thumb = thumbB64
                )
            }
        }

    private fun encodeThumbnailBase64(path: String): String? {
        return runCatching {
            val file = File(path)
            if (!file.exists()) return null
            val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            val scale = (240f / maxOf(raw.width, raw.height).coerceAtLeast(1)).coerceAtMost(1f)
            val scaled = Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true
            )
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
            if (scaled !== raw) scaled.recycle()
            raw.recycle()
            val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            encoded.takeIf { it.length <= SelfHostConfig.MAX_THUMB_CHARS }
        }.getOrNull()
    }

    private fun handleBotEvent(event: SelfHostEvent) {
        when (event) {
            is SelfHostEvent.StateChanged -> {
                _uiState.update { it.copy(status = event.status) }
            }
            is SelfHostEvent.QrReceived -> {
                _uiState.update { it.copy(qrData = event.data, statusNote = "Pindai kode QR dari WhatsApp → Perangkat tertaut.") }
            }
            is SelfHostEvent.PairingCodeReceived -> {
                _uiState.update {
                    it.copy(
                        qrData = null,
                        status = it.status.copy(
                            linking = LinkingState(method = "code", code = event.code, expiresAt = event.expiresAt)
                        ),
                        statusNote = "Masukkan kode ${event.code} di WhatsApp Anda."
                    )
                }
            }
            is SelfHostEvent.Linked -> {
                _uiState.update {
                    it.copy(
                        qrData = null,
                        status = it.status.copy(linked = true, me = event.me, linking = null),
                        statusNote = "Berhasil tertaut dengan ${SelfHostSecurity.maskPhoneDigits(event.me.orEmpty())}!"
                    )
                }
            }
            is SelfHostEvent.LinkEnded -> {
                val msg = when (event.reason) {
                    "rateLimited" -> "Dibatasi WhatsApp (429). Tunggu 1 jam sebelum meminta kode baru."
                    "expired" -> "Kode/QR kedaluwarsa. Silakan ulangi."
                    "refused" -> "Permintaan pairing ditolak oleh WhatsApp."
                    else -> "Penautan berakhir (${event.reason})."
                }
                _uiState.update {
                    it.copy(qrData = null, status = it.status.copy(linking = null), errorNote = msg)
                }
            }
            is SelfHostEvent.LoggedOut -> {
                _uiState.update {
                    it.copy(
                        qrData = null,
                        activeActivationCode = null,
                        status = it.status.copy(linked = false, me = null, armed = null),
                        statusNote = "Sesi WhatsApp telah keluar (${event.reason})."
                    )
                }
            }
            is SelfHostEvent.SendProgress -> {
                _uiState.update {
                    it.copy(
                        sendSent = event.sent,
                        sendTotal = event.total,
                        statusNote = "Mengirim klip ${event.sent}/${event.total}…"
                    )
                }
            }
            is SelfHostEvent.DeliveryStarted -> {
                _uiState.update {
                    it.copy(
                        sendSent = 0,
                        sendTotal = event.total,
                        statusNote = "Kode terverifikasi! Mengirim ${event.total} video…"
                    )
                }
            }
            is SelfHostEvent.Delivered -> {
                _uiState.update {
                    it.copy(
                        activeActivationCode = null,
                        sendSent = event.total,
                        sendTotal = event.total,
                        statusNote = "Selesai! ${event.total} klip sudah terkirim ke WhatsApp."
                    )
                }
            }
            is SelfHostEvent.DeliveryFailed -> {
                _uiState.update { it.copy(errorNote = event.error) }
            }
            is SelfHostEvent.DeliveryExpired -> {
                _uiState.update {
                    it.copy(
                        activeActivationCode = null,
                        statusNote = "Kode ambil ${event.code} sudah kedaluwarsa."
                    )
                }
            }
            is SelfHostEvent.Shutdown -> {
                _uiState.update {
                    it.copy(
                        bridgePhase = if (it.hasNativeRuntime) {
                            BridgeConnectionPhase.DISCONNECTED
                        } else {
                            BridgeConnectionPhase.RUNTIME_MISSING
                        },
                        statusNote = "Bot berhenti (${event.reason})."
                    )
                }
            }
            is SelfHostEvent.ConnectionLost -> {
                _uiState.update {
                    it.copy(
                        bridgePhase = if (it.hasNativeRuntime) {
                            BridgeConnectionPhase.DISCONNECTED
                        } else {
                            BridgeConnectionPhase.RUNTIME_MISSING
                        },
                        errorNote = event.message
                    )
                }
            }
        }
        refreshLogs()
    }

    private fun readBridgeJson(file: File): BridgeInfo? {
        return runCatching {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            val port = json.optInt("port", 0)
            val token = json.optString("token", "")
            val pid = json.optInt("pid", 0)
            if (port !in 1..65535 || token.isBlank() || !isSelfHostProcessAlive(pid)) {
                file.delete()
                null
            } else {
                BridgeInfo(port = port, token = token, pid = pid)
            }
        }.getOrNull()
    }

    private fun isSelfHostProcessAlive(pid: Int): Boolean {
        if (pid <= 0) return false
        val manager = appContext.getSystemService(ActivityManager::class.java) ?: return false
        return manager.runningAppProcesses.orEmpty().any { process ->
            process.pid == pid && process.processName.endsWith(":selfhost")
        }
    }

    private fun readMaskedLogs(): List<String> {
        return runCatching {
            val file = paths.logFile
            if (!file.exists()) return emptyList()
            file.readLines(Charsets.UTF_8)
                .takeLast(30)
                .map { SelfHostSecurity.maskPhoneDigits(it) }
        }.getOrDefault(emptyList())
    }

    private fun isoUtcAfter(offsetMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(System.currentTimeMillis() + offsetMs))
    }

    fun release() {
        socketClient.disconnect()
    }
}
