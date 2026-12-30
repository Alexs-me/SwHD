package com.example.selfhost

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Token-authenticated newline-delimited JSON TCP client speaking the exact
 * local bridge protocol implemented by bot.mjs on 127.0.0.1:<port>.
 */
class SelfHostSocketClient {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val nextId = AtomicLong(1L)
    private val pending = ConcurrentHashMap<Long, CompletableDeferred<JSONObject>>()

    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    private var readerJob: Job? = null

    private val _events = MutableSharedFlow<SelfHostEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<SelfHostEvent> = _events.asSharedFlow()

    val isConnected: Boolean
        get() = socket?.let { it.isConnected && !it.isClosed } == true

    suspend fun connect(bridge: BridgeInfo): Result<SelfHostStatus> = withContext(Dispatchers.IO) {
        disconnect()
        runCatching {
            val s = Socket()
            s.connect(InetSocketAddress(bridge.host, bridge.port), SelfHostConfig.CONNECT_TIMEOUT_MS)
            s.tcpNoDelay = true
            socket = s
            writer = BufferedWriter(OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8))
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))

            readerJob = scope.launch {
                listenLoop(reader)
            }

            val helloParams = JSONObject().put("token", bridge.token)
            val result = sendCommandRaw("hello", helloParams, timeoutMs = 8_000L)
            parseStatus(result)
        }.onFailure {
            disconnect()
        }
    }

    fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        runCatching { writer?.close() }
        runCatching { socket?.close() }
        writer = null
        socket = null
        val err = SelfHostException("DISCONNECTED", "Koneksi bridge lokal terputus.")
        pending.values.forEach { it.completeExceptionally(err) }
        pending.clear()
    }

    suspend fun getStatus(): Result<SelfHostStatus> = runCommand("status") { parseStatus(it) }

    suspend fun verify(): Result<SelfHostStatus> = runCommand("verify") { parseStatus(it) }

    suspend fun linkCode(number: String): Result<SelfHostStatus> =
        runCommand("linkCode", JSONObject().put("number", number)) { parseStatus(it) }

    suspend fun linkQr(): Result<SelfHostStatus> = runCommand("linkQr") { parseStatus(it) }

    suspend fun cancelLink(): Result<SelfHostStatus> = runCommand("cancelLink") { parseStatus(it) }

    suspend fun logout(): Result<Boolean> = runCommand("logout") { json ->
        json.optBoolean("removedFromPhone", false)
    }

    suspend fun sendTest(): Result<Boolean> = runCommand("sendTest") { json ->
        json.optBoolean("sent", false)
    }

    suspend fun sendToSelf(clips: List<SelfHostClipPayload>): Result<Pair<Int, String>> =
        runCommand(
            cmd = "sendToSelf",
            payload = JSONObject().put("clips", clipsToJsonArray(clips)),
            timeoutMs = SelfHostConfig.SEND_TIMEOUT_MS
        ) { json ->
            json.optInt("sent", clips.size) to json.optString("to", "")
        }

    suspend fun armDelivery(
        code: String,
        clips: List<SelfHostClipPayload>,
        expiresAtIso: String
    ): Result<Pair<String?, String>> = runCommand(
        cmd = "armDelivery",
        payload = JSONObject()
            .put("code", code)
            .put("clips", clipsToJsonArray(clips))
            .put("expiresAt", expiresAtIso),
        timeoutMs = SelfHostConfig.COMMAND_TIMEOUT_MS
    ) { json ->
        json.optString("botNumber").takeIf { it.isNotBlank() } to json.optString("expiresAt", expiresAtIso)
    }

    suspend fun cancelDelivery(): Result<Boolean> = runCommand("cancelDelivery") { json ->
        json.optBoolean("cancelled", false)
    }

    suspend fun shutdown(): Result<Boolean> = runCommand("shutdown") { json ->
        json.optBoolean("stopping", true)
    }

    private suspend fun <T> runCommand(
        cmd: String,
        payload: JSONObject = JSONObject(),
        timeoutMs: Long = SelfHostConfig.COMMAND_TIMEOUT_MS,
        mapper: (JSONObject) -> T
    ): Result<T> = runCatching {
        val raw = sendCommandRaw(cmd, payload, timeoutMs)
        mapper(raw)
    }

    private suspend fun sendCommandRaw(
        cmd: String,
        payload: JSONObject,
        timeoutMs: Long
    ): JSONObject {
        val out = writer ?: throw SelfHostException("DISCONNECTED", "Bridge self-host belum terhubung.")
        val id = nextId.getAndIncrement()
        val deferred = CompletableDeferred<JSONObject>()
        pending[id] = deferred

        val line = JSONObject(payload.toString())
            .put("id", id)
            .put("cmd", cmd)
            .toString()

        try {
            writeMutex.withLock {
                withContext(Dispatchers.IO) {
                    out.write(line)
                    out.write("\n")
                    out.flush()
                }
            }
            return withTimeout(timeoutMs) { deferred.await() }
        } catch (t: Throwable) {
            pending.remove(id)
            throw if (t is SelfHostException) t else SelfHostException(
                "TIMEOUT",
                t.localizedMessage ?: "Perintah '$cmd' melewati batas waktu."
            )
        }
    }

    private fun listenLoop(reader: BufferedReader) {
        try {
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) continue
                if (line.length > SelfHostConfig.MAX_LINE_BYTES) break
                val obj = runCatching { JSONObject(line) }.getOrNull() ?: continue

                if (obj.has("event")) {
                    parseEvent(obj)?.let { _events.tryEmit(it) }
                    continue
                }
                if (obj.has("id")) {
                    val id = obj.optLong("id")
                    val waiter = pending.remove(id) ?: continue
                    if (obj.optBoolean("ok", false)) {
                        val resultObj = obj.optJSONObject("result") ?: JSONObject()
                        waiter.complete(resultObj)
                    } else {
                        val code = obj.optString("code", "FAILED")
                        val msg = obj.optString("error", "Perintah gagal dijalankan oleh bot.")
                        waiter.completeExceptionally(SelfHostException(code, msg))
                    }
                }
            }
        } catch (t: Throwable) {
            _events.tryEmit(SelfHostEvent.ConnectionLost(t.localizedMessage ?: "Koneksi bridge tertutup."))
        } finally {
            disconnect()
        }
    }

    private fun parseEvent(json: JSONObject): SelfHostEvent? {
        return when (json.optString("event")) {
            "state" -> json.optJSONObject("status")?.let { SelfHostEvent.StateChanged(parseStatus(it)) }
            "qr" -> SelfHostEvent.QrReceived(json.optString("data"))
            "pairingCode" -> SelfHostEvent.PairingCodeReceived(
                code = json.optString("code"),
                expiresAt = json.optString("expiresAt")
            )
            "linked" -> SelfHostEvent.Linked(json.optString("me").takeIf { it.isNotBlank() && it != "null" })
            "linkEnded" -> SelfHostEvent.LinkEnded(json.optString("reason", "closed"))
            "loggedOut" -> SelfHostEvent.LoggedOut(json.optString("reason", "whatsapp"))
            "sendProgress" -> SelfHostEvent.SendProgress(
                sent = json.optInt("sent", 0),
                total = json.optInt("total", 0)
            )
            "deliveryStarted" -> SelfHostEvent.DeliveryStarted(json.optInt("total", 0))
            "delivered" -> SelfHostEvent.Delivered(
                total = json.optInt("total", 0),
                code = json.optString("code").takeIf { it.isNotBlank() }
            )
            "deliveryFailed" -> SelfHostEvent.DeliveryFailed(json.optString("error", "Pengiriman gagal."))
            "deliveryExpired" -> SelfHostEvent.DeliveryExpired(json.optString("code"))
            "shutdown" -> SelfHostEvent.Shutdown(json.optString("reason", "requested"))
            else -> null
        }
    }

    private fun parseStatus(json: JSONObject): SelfHostStatus {
        val linking = json.optJSONObject("linking")?.let {
            LinkingState(
                method = it.optString("method"),
                code = it.optString("code").takeIf { c -> c.isNotBlank() && c != "null" },
                expiresAt = it.optString("expiresAt").takeIf { e -> e.isNotBlank() && e != "null" }
            )
        }
        val armed = json.optJSONObject("armed")?.let {
            ArmedDeliveryState(
                code = it.optString("code"),
                total = it.optInt("total", 0),
                expiresAt = it.optString("expiresAt"),
                inProgress = it.optBoolean("inProgress", false)
            )
        }
        val last = json.optJSONObject("lastDelivery")?.let {
            LastDeliveryState(
                code = it.optString("code"),
                outcome = it.optString("outcome"),
                total = it.optInt("total", 0),
                at = it.optString("at")
            )
        }
        return SelfHostStatus(
            linked = json.optBoolean("linked", false),
            me = json.optString("me").takeIf { it.isNotBlank() && it != "null" },
            connection = json.optString("connection", "closed"),
            linking = linking,
            armed = armed,
            sending = json.optBoolean("sending", false),
            lastDelivery = last,
            pairingRetryAt = json.optString("pairingRetryAt").takeIf { it.isNotBlank() && it != "null" }
        )
    }

    private fun clipsToJsonArray(clips: List<SelfHostClipPayload>): JSONArray {
        return JSONArray().apply {
            clips.forEach { clip ->
                put(
                    JSONObject()
                        .put("path", clip.path)
                        .put("width", clip.width)
                        .put("height", clip.height)
                        .put("seconds", clip.seconds)
                        .apply {
                            if (!clip.thumb.isNullOrBlank()) put("thumb", clip.thumb)
                        }
                )
            }
        }
    }
}
