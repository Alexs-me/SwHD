package com.example.selfhost

/**
 * Local TCP bridge credentials written atomically by bot.mjs to bridge.json.
 */
data class BridgeInfo(
    val host: String = SelfHostConfig.BRIDGE_HOST,
    val port: Int,
    val token: String,
    val pid: Int = 0
)

data class LinkingState(
    val method: String, // "code" | "qr"
    val code: String? = null,
    val expiresAt: String? = null
)

data class ArmedDeliveryState(
    val code: String,
    val total: Int,
    val expiresAt: String,
    val inProgress: Boolean
)

data class LastDeliveryState(
    val code: String,
    val outcome: String, // "delivered" | "expired"
    val total: Int,
    val at: String
)

data class SelfHostStatus(
    val linked: Boolean = false,
    val me: String? = null,
    val connection: String = "closed", // "closed" | "connecting" | "open"
    val linking: LinkingState? = null,
    val armed: ArmedDeliveryState? = null,
    val sending: Boolean = false,
    val lastDelivery: LastDeliveryState? = null,
    val pairingRetryAt: String? = null
)

data class SelfHostClipPayload(
    val path: String,
    val width: Int,
    val height: Int,
    val seconds: Int,
    val thumb: String? = null
)

enum class BridgeConnectionPhase(val labelId: String) {
    RUNTIME_MISSING("Runtime Node Belum Ada"),
    DISCONNECTED("Bridge Terputus"),
    CONNECTING("Menghubungkan…"),
    CONNECTED("Bridge Aktif")
}

sealed interface SelfHostEvent {
    data class StateChanged(val status: SelfHostStatus) : SelfHostEvent
    data class QrReceived(val data: String) : SelfHostEvent
    data class PairingCodeReceived(val code: String, val expiresAt: String) : SelfHostEvent
    data class Linked(val me: String?) : SelfHostEvent
    data class LinkEnded(val reason: String) : SelfHostEvent
    data class LoggedOut(val reason: String) : SelfHostEvent
    data class SendProgress(val sent: Int, val total: Int) : SelfHostEvent
    data class DeliveryStarted(val total: Int) : SelfHostEvent
    data class Delivered(val total: Int, val code: String?) : SelfHostEvent
    data class DeliveryFailed(val error: String) : SelfHostEvent
    data class DeliveryExpired(val code: String) : SelfHostEvent
    data class Shutdown(val reason: String) : SelfHostEvent
    data class ConnectionLost(val message: String) : SelfHostEvent
}

class SelfHostException(
    val code: String,
    override val message: String
) : Exception(message)

data class SelfHostUiState(
    val hasNativeRuntime: Boolean = false,
    val scriptsDeployed: Boolean = false,
    val bridgePhase: BridgeConnectionPhase = BridgeConnectionPhase.RUNTIME_MISSING,
    val bridgeHost: String = SelfHostConfig.BRIDGE_HOST,
    val bridgePort: Int = 0,
    val status: SelfHostStatus = SelfHostStatus(),
    val qrData: String? = null,
    val activeActivationCode: String? = null,
    val sendSent: Int = 0,
    val sendTotal: Int = 0,
    val isBusy: Boolean = false,
    val statusNote: String? = null,
    val errorNote: String? = null,
    val recentLogs: List<String> = emptyList()
)
