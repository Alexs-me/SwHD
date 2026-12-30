package com.example.presentation.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ProcessedVideo
import com.example.presentation.components.PixelBadge
import com.example.presentation.components.PixelButton
import com.example.presentation.components.PixelButtonStyle
import com.example.presentation.components.PixelCard
import com.example.presentation.components.PixelCraftingSpinner
import com.example.presentation.components.PixelIcon
import com.example.presentation.components.PixelPanel
import com.example.presentation.components.PixelProgressBar
import com.example.presentation.components.pixelBevelBorder
import com.example.selfhost.BridgeConnectionPhase
import com.example.selfhost.SelfHostConfig
import com.example.selfhost.SelfHostSecurity
import com.example.selfhost.SelfHostUiState
import com.example.ui.theme.BorderDark
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.DirtBrown
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RedstoneError
import com.example.ui.theme.SlotBackground
import com.example.ui.theme.StoneGray
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.Formatters

@Composable
fun SelfHostScreen(
    uiState: SelfHostUiState,
    clipsToSend: List<ProcessedVideo>,
    onConnectBridgeFile: () -> Unit,
    onConnectManualBridge: (host: String, port: Int, token: String) -> Unit,
    onStartSelfHostService: () -> Unit,
    onVerify: () -> Unit,
    onRequestPairingCode: (String) -> Unit,
    onRequestQrPairing: () -> Unit,
    onCancelLink: () -> Unit,
    onSendTest: () -> Unit,
    onLogout: () -> Unit,
    onShutdown: () -> Unit,
    onSendToSelf: (List<ProcessedVideo>) -> Unit,
    onArmCodeDelivery: (List<ProcessedVideo>) -> Unit,
    onCancelArmedDelivery: () -> Unit,
    onSendDirectWhatsApp: (List<ProcessedVideo>) -> Unit,
    onRefreshLogs: () -> Unit,
    onShowMessage: (String) -> Unit,
    onPickMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var linkTab by remember { mutableIntStateOf(0) } // 0 = Kode Pairing, 1 = QR Code
    var phoneInput by remember { mutableStateOf("") }
    var bridgeHostInput by remember { mutableStateOf(uiState.bridgeHost) }
    var bridgePortInput by remember { mutableStateOf(if (uiState.bridgePort > 0) uiState.bridgePort.toString() else "") }
    var bridgeTokenInput by remember { mutableStateOf("") }
    var showManualBridgeForm by remember { mutableStateOf(false) }

    val qrBitmap = remember(uiState.qrData) {
        uiState.qrData?.let { SelfHostSecurity.renderQrBitmap(it, 512) }
    }

    val bridgeConnected = uiState.bridgePhase == BridgeConnectionPhase.CONNECTED
    val isLinked = uiState.status.linked

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "AMBIL IN WA",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GoldAccent
                    )
                    Text(
                        text = "Bot Self-Host Lokal (Baileys + :selfhost)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                PixelBadge(
                    text = when {
                        bridgeConnected && isLinked -> "WA TERHUBUNG"
                        bridgeConnected -> "BRIDGE AKTIF"
                        else -> "SELF-HOST"
                    },
                    backgroundColor = if (bridgeConnected && isLinked) DarkGreen else DirtBrown,
                    borderColor = if (bridgeConnected && isLinked) GrassGreen else GoldAccent
                )
            }
        }

        // Status note / error banner
        if (!uiState.statusNote.isNullOrBlank()) {
            item {
                PixelPanel(accentBorder = GrassGreen, contentPadding = PaddingValues(12.dp)) {
                    Text(
                        text = uiState.statusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }
        }
        if (!uiState.errorNote.isNullOrBlank()) {
            item {
                PixelPanel(accentBorder = RedstoneError, contentPadding = PaddingValues(12.dp)) {
                    Text(
                        text = uiState.errorNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = RedstoneError
                    )
                }
            }
        }

        // Bridge Status Card
        item {
            PixelPanel(accentBorder = if (bridgeConnected) GrassGreen else GoldAccent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelIcon(
                            icon = Icons.Filled.Terminal,
                            contentDescription = "Status Bridge",
                            tint = if (bridgeConnected) GrassGreen else GoldAccent
                        )
                        Column {
                            Text(
                                text = uiState.bridgePhase.labelId.uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = if (bridgeConnected && isLinked) {
                                    "Nomor: ${SelfHostSecurity.maskPhoneDigits(uiState.status.me.orEmpty())}"
                                } else {
                                    "main.js & bot.mjs: ${if (uiState.scriptsDeployed) "Terpasang" else "Belum disalin"}"
                                },
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    if (uiState.isBusy) {
                        PixelCraftingSpinner(size = 32.dp)
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (!bridgeConnected) {
                    if (!uiState.hasNativeRuntime) {
                        Text(
                            text = "Runtime Node.js belum tersedia di APK ini. Build APK ARM64 melalui workflow GitHub Actions yang mengunduh libnode.so terlebih dahulu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelButton(
                            text = "NYALAKAN BOT",
                            onClick = onStartSelfHostService,
                            style = PixelButtonStyle.PRIMARY,
                            icon = Icons.Filled.Refresh,
                            modifier = Modifier.weight(1f),
                            testTag = "selfhost_connect_bridge_button"
                        )
                        PixelButton(
                            text = if (showManualBridgeForm) "TUTUP" else "MANUAL TCP",
                            onClick = { showManualBridgeForm = !showManualBridgeForm },
                            style = PixelButtonStyle.SECONDARY,
                            icon = Icons.Filled.Link,
                            modifier = Modifier.weight(1f),
                            testTag = "selfhost_toggle_manual_bridge"
                        )
                    }

                    if (showManualBridgeForm) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = bridgeHostInput,
                            onValueChange = { bridgeHostInput = it },
                            label = { Text("Host lokal") },
                            singleLine = true,
                            colors = pixelTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("selfhost_host_input")
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = bridgePortInput,
                            onValueChange = { bridgePortInput = it.filter(Char::isDigit) },
                            label = { Text("Port (dari bridge.json)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = pixelTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("selfhost_port_input")
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = bridgeTokenInput,
                            onValueChange = { bridgeTokenInput = it },
                            label = { Text("Token 64-hex (dari bridge.json)") },
                            singleLine = true,
                            colors = pixelTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("selfhost_token_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        PixelButton(
                            text = "SAMBUNGKAN SOCKET",
                            onClick = {
                                val port = bridgePortInput.toIntOrNull() ?: 0
                                onConnectManualBridge(bridgeHostInput, port, bridgeTokenInput)
                            },
                            style = PixelButtonStyle.ACCENT,
                            icon = Icons.Filled.Link,
                            testTag = "selfhost_manual_connect_button"
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelButton(
                            text = "VERIFIKASI",
                            onClick = onVerify,
                            style = PixelButtonStyle.SECONDARY,
                            icon = Icons.Filled.CheckCircle,
                            modifier = Modifier.weight(1f),
                            testTag = "selfhost_verify_button"
                        )
                        PixelButton(
                            text = "STOP BOT",
                            onClick = onShutdown,
                            style = PixelButtonStyle.DANGER,
                            icon = Icons.Filled.PowerSettingsNew,
                            modifier = Modifier.weight(1f),
                            testTag = "selfhost_shutdown_button"
                        )
                    }
                    if (isLinked) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelButton(
                                text = "UJI KIRIM",
                                onClick = onSendTest,
                                style = PixelButtonStyle.ACCENT,
                                icon = Icons.AutoMirrored.Filled.Send,
                                modifier = Modifier.weight(1f),
                                testTag = "selfhost_send_test_button"
                            )
                            PixelButton(
                                text = "PUTUS WA",
                                onClick = onLogout,
                                style = PixelButtonStyle.DANGER,
                                icon = Icons.Filled.LinkOff,
                                modifier = Modifier.weight(1f),
                                testTag = "selfhost_logout_button"
                            )
                        }
                    }
                }
            }
        }

        // Keep the phone-number input visible before the bridge is ready, like
        // the reference app. Pairing actions remain disabled until the local bot connects.
        if (!isLinked) {
            item {
                PixelPanel {
                    Text(
                        text = "TAUTKAN WHATSAPP",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldAccent
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Hubungkan 1 nomor WhatsApp sebagai perangkat pendamping (seperti StatusDrop MAX).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    if (!bridgeConnected) {
                        Text(
                            text = "Isi nomor terlebih dahulu. Nyalakan bot melalui tombol NYALAKAN BOT; tombol penautan akan aktif setelah bot siap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TabChip(
                            label = "KODE PAIRING",
                            selected = linkTab == 0,
                            onClick = { linkTab = 0 },
                            modifier = Modifier.weight(1f),
                            testTag = "selfhost_tab_code"
                        )
                        TabChip(
                            label = "QR CODE",
                            selected = linkTab == 1,
                            onClick = { linkTab = 1 },
                            modifier = Modifier.weight(1f),
                            testTag = "selfhost_tab_qr"
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    if (linkTab == 0) {
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' } },
                            label = { Text("Nomor WhatsApp dengan kode negara") },
                            placeholder = { Text("6281234567890") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            colors = pixelTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("selfhost_phone_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        val pairingCode = uiState.status.linking?.code
                        if (!pairingCode.isNullOrBlank()) {
                            PixelPanel(
                                containerColor = SlotBackground,
                                accentBorder = GoldAccent,
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "KODE PAIRING",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                        Text(
                                            text = pairingCode,
                                            style = MaterialTheme.typography.displayLarge,
                                            color = GoldAccent
                                        )
                                    }
                                    PixelButton(
                                        text = "SALIN",
                                        onClick = {
                                            clipboard.setText(AnnotatedString(pairingCode.replace("-", "")))
                                            onShowMessage("Kode pairing disalin.")
                                        },
                                        style = PixelButtonStyle.ACCENT,
                                        icon = Icons.Filled.ContentCopy,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        testTag = "selfhost_copy_pairing_code"
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelButton(
                                text = "MINTA KODE",
                                onClick = { onRequestPairingCode(phoneInput) },
                                style = PixelButtonStyle.PRIMARY,
                                icon = Icons.Filled.Smartphone,
                                enabled = bridgeConnected && !uiState.isBusy,
                                modifier = Modifier.weight(1f),
                                testTag = "selfhost_request_code_button"
                            )
                            if (uiState.status.linking != null) {
                                PixelButton(
                                    text = "BATAL",
                                    onClick = onCancelLink,
                                    style = PixelButtonStyle.DANGER,
                                    icon = Icons.Filled.Cancel,
                                    modifier = Modifier.weight(0.6f)
                                )
                            }
                        }
                    } else {
                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(220.dp)
                                        .background(Color.White)
                                        .pixelBevelBorder(
                                            topLeftColor = GoldAccent,
                                            bottomRightColor = BorderDark,
                                            outerColor = BorderDark,
                                            thickness = 3.dp
                                        )
                                        .padding(10.dp)
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = stringResource(R.string.cd_qr_pairing),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Ketuk tombol di bawah untuk membuat QR dari bot Baileys.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelButton(
                                text = "BUAT QR",
                                onClick = onRequestQrPairing,
                                style = PixelButtonStyle.PRIMARY,
                                icon = Icons.Filled.QrCode2,
                                enabled = bridgeConnected && !uiState.isBusy,
                                modifier = Modifier.weight(1f),
                                testTag = "selfhost_request_qr_button"
                            )
                            if (uiState.status.linking != null) {
                                PixelButton(
                                    text = "BATAL",
                                    onClick = onCancelLink,
                                    style = PixelButtonStyle.DANGER,
                                    icon = Icons.Filled.Cancel,
                                    modifier = Modifier.weight(0.6f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Delivery Tray (Ambil In Wa)
        item {
            PixelPanel(accentBorder = if (clipsToSend.isNotEmpty()) GrassGreen else null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "KLIP SIAP DIAMBIL (${clipsToSend.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldAccent
                    )
                    if (clipsToSend.isNotEmpty()) {
                        val totalBytes = clipsToSend.sumOf { it.sizeBytes }
                        PixelBadge(
                            text = Formatters.formatBytes(totalBytes),
                            backgroundColor = SlotBackground,
                            borderColor = GrassGreen
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                if (clipsToSend.isEmpty()) {
                    Text(
                        text = "Belum ada klip di baki pengiriman. Olah video/foto terlebih dahulu, lalu tekan AMBIL IN WA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    PixelButton(
                        text = "PILIH MEDIA",
                        onClick = onPickMedia,
                        style = PixelButtonStyle.PRIMARY,
                        testTag = "selfhost_empty_pick_button"
                    )
                } else {
                    clipsToSend.forEach { clip ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (clip.totalClips > 1) {
                                    "${clip.sourceName} (Part ${clip.clipIndex + 1}/${clip.totalClips})"
                                } else {
                                    clip.sourceName
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${clip.profile.id} • ${Formatters.formatDurationMs(clip.durationMs)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    if (uiState.sendTotal > 0 && uiState.sendSent < uiState.sendTotal) {
                        Spacer(Modifier.height(8.dp))
                        PixelProgressBar(
                            progress = uiState.sendSent.toFloat() / uiState.sendTotal.toFloat(),
                            barColor = GrassGreen
                        )
                    }

                    val armedCode = uiState.activeActivationCode ?: uiState.status.armed?.code
                    if (!armedCode.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        PixelPanel(
                            containerColor = SlotBackground,
                            accentBorder = GoldAccent,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Text(
                                text = "KODE AKTIVASI (KIRIM KE BOT WA)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = armedCode,
                                    style = MaterialTheme.typography.displayLarge,
                                    color = GoldAccent
                                )
                                PixelButton(
                                    text = "SALIN",
                                    onClick = {
                                        clipboard.setText(AnnotatedString(armedCode))
                                        onShowMessage("Kode aktivasi $armedCode disalin.")
                                    },
                                    style = PixelButtonStyle.ACCENT,
                                    icon = Icons.Filled.ContentCopy,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    testTag = "selfhost_copy_activation_code"
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            PixelButton(
                                text = "BATALKAN KODE",
                                onClick = onCancelArmedDelivery,
                                style = PixelButtonStyle.DANGER,
                                icon = Icons.Filled.Cancel,
                                testTag = "selfhost_cancel_armed_button"
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    if (bridgeConnected && isLinked) {
                        PixelButton(
                            text = "KIRIM KE DIRI SENDIRI",
                            onClick = { onSendToSelf(clipsToSend) },
                            style = PixelButtonStyle.PRIMARY,
                            icon = Icons.AutoMirrored.Filled.Send,
                            enabled = !uiState.isBusy,
                            testTag = "selfhost_send_to_self_button"
                        )
                        Spacer(Modifier.height(8.dp))
                        PixelButton(
                            text = "BUAT KODE AMBIL (9 KARAKTER)",
                            onClick = { onArmCodeDelivery(clipsToSend) },
                            style = PixelButtonStyle.ACCENT,
                            icon = Icons.Filled.Key,
                            enabled = !uiState.isBusy,
                            testTag = "selfhost_arm_code_button"
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    PixelButton(
                        text = "KIRIM LANGSUNG KE WHATSAPP",
                        onClick = { onSendDirectWhatsApp(clipsToSend) },
                        style = if (bridgeConnected && isLinked) PixelButtonStyle.DIRT else PixelButtonStyle.PRIMARY,
                        icon = Icons.AutoMirrored.Filled.Send,
                        testTag = "selfhost_direct_whatsapp_button"
                    )
                }
            }
        }

        // HD_STEPS Guide (matches bot.mjs verbatim translated to Indonesian)
        item {
            PixelPanel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PANDUAN FULL HD",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldAccent
                    )
                    PixelButton(
                        text = "SALIN",
                        onClick = {
                            clipboard.setText(AnnotatedString(SelfHostConfig.HD_STEPS_ID))
                            onShowMessage("Panduan Full HD disalin.")
                        },
                        style = PixelButtonStyle.SECONDARY,
                        icon = Icons.Filled.ContentCopy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = SelfHostConfig.HD_STEPS_ID,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Masked bot logs
        item {
            PixelPanel {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LOG BOT (DISENSOR)",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    PixelButton(
                        text = "MUAT",
                        onClick = onRefreshLogs,
                        style = PixelButtonStyle.SECONDARY,
                        icon = Icons.Filled.Refresh,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                PixelCard(contentPadding = PaddingValues(10.dp)) {
                    if (uiState.recentLogs.isEmpty()) {
                        Text(
                            text = "Belum ada log dari bot.mjs.",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    } else {
                        Text(
                            text = uiState.recentLogs.joinToString("\n"),
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Box(
        modifier = modifier
            .background(if (selected) DarkGreen else SlotBackground)
            .pixelBevelBorder(
                topLeftColor = if (selected) GoldAccent else StoneGray,
                bottomRightColor = BorderDark,
                outerColor = if (selected) GoldAccent else BorderDark,
                thickness = 2.dp
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) GoldAccent else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun pixelTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = GoldAccent,
    unfocusedBorderColor = StoneGray,
    focusedLabelColor = GoldAccent,
    unfocusedLabelColor = TextSecondary,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = GoldAccent,
    focusedContainerColor = SlotBackground,
    unfocusedContainerColor = SlotBackground
)
