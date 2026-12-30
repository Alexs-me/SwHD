package com.example.presentation.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.model.QualityProfile
import com.example.domain.model.VideoMetadata
import com.example.presentation.components.PixelBadge
import com.example.presentation.components.PixelButton
import com.example.presentation.components.PixelButtonStyle
import com.example.presentation.components.PixelCard
import com.example.presentation.components.PixelPanel
import com.example.ui.theme.BorderDark
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SlotBackground
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.Formatters
import kotlin.math.ceil

@Composable
fun QualitySelectionScreen(
    selectedMedia: List<VideoMetadata>,
    selectedProfile: QualityProfile,
    showFfmpegDetails: Boolean,
    onSelectProfile: (QualityProfile) -> Unit,
    onStartProcessing: () -> Unit,
    onBackToPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allPhotos = selectedMedia.isNotEmpty() && selectedMedia.all { it.isPhoto }
    val estimatedClips = selectedMedia.sumOf { meta ->
        if (meta.isPhoto) {
            1
        } else {
            val effective = if (selectedProfile.isPhoto) QualityProfile.HD29 else selectedProfile
            val sec = (meta.durationMs / 1000.0).coerceAtLeast(0.5)
            ceil(sec / effective.clipSeconds.toDouble()).toInt().coerceAtLeast(1)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "PILIH PROFIL KUALITAS",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldAccent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (allPhotos) {
                        "Semua media adalah foto, profil Photo5 aktif otomatis untuk hasil HD 5 detik."
                    } else {
                        "Konfigurasi dipertahankan sesuai spesifikasi asli WAstatus (H.264/AAC lokal)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            if (selectedMedia.isEmpty()) {
                item {
                    PixelPanel(contentPadding = PaddingValues(20.dp)) {
                        Text(
                            text = "MEDIA BELUM DIPILIH",
                            style = MaterialTheme.typography.titleMedium,
                            color = GoldAccent
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Pilih atau unggah media terlebih dahulu. Pilihan kualitas HD akan muncul setelah media tersedia.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(QualityProfile.entries) { profile ->
                val isSelected = selectedProfile == profile
                PixelCard(
                    selected = isSelected,
                    onClick = { onSelectProfile(profile) },
                    testTag = "quality_card_${profile.id}"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = if (isSelected) GoldAccent else TextPrimary
                            )
                            PixelBadge(
                                text = profile.id,
                                backgroundColor = if (isSelected) DarkGreen else SlotBackground,
                                borderColor = if (isSelected) GoldAccent else GrassGreen
                            )
                        }
                        if (isSelected) {
                            PixelBadge(
                                text = "AKTIF",
                                backgroundColor = DarkGreen,
                                borderColor = GoldAccent
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = profile.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PixelBadge(
                            text = "${profile.width}×${profile.height}",
                            backgroundColor = SlotBackground,
                            borderColor = GrassGreen
                        )
                        PixelBadge(
                            text = "CRF ${profile.crf}",
                            backgroundColor = SlotBackground,
                            borderColor = GoldAccent
                        )
                        PixelBadge(
                            text = "${profile.clipSeconds}d",
                            backgroundColor = SlotBackground,
                            borderColor = GrassGreen
                        )
                        PixelBadge(
                            text = "L${profile.level}",
                            backgroundColor = SlotBackground,
                            borderColor = GoldAccent
                        )
                    }

                    if (showFfmpegDetails) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "maxrate=${profile.maxRateKbps}k  bufsize=${profile.bufferKbps}k  maxBytes=${Formatters.formatBytes(profile.maxClipBytes)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            }

            // Configuration summary panel
            if (selectedMedia.isNotEmpty()) item {
                PixelPanel(accentBorder = GoldAccent) {
                    Text(
                        text = "RINGKASAN KONFIGURASI",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldAccent
                    )
                    Spacer(Modifier.height(8.dp))
                    SummaryRow("Media terpilih", "${selectedMedia.size} item")
                    SummaryRow("Estimasi output", "$estimatedClips klip MP4")
                    SummaryRow("Profil aktif", "${selectedProfile.id} (${selectedProfile.width}×${selectedProfile.height})")
                    SummaryRow("Batas durasi klip", "${selectedProfile.clipSeconds} detik")
                    SummaryRow("Batas ukuran klip", Formatters.formatBytes(selectedProfile.maxClipBytes))
                    SummaryRow("Bitrate / Buffer", "${selectedProfile.maxRateKbps}k / ${selectedProfile.bufferKbps}k")
                    SummaryRow("H.264 Level / CRF", "High L${selectedProfile.level} • CRF ${selectedProfile.crf}")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Retry otomatis WAstatus: 3 percobaan (1.0x/+0, 0.90x/+1, 0.72x/+3 CRF).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(BorderDark.copy(alpha = 0.92f))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelButton(
                    text = "UBAH MEDIA",
                    onClick = onBackToPicker,
                    style = PixelButtonStyle.SECONDARY,
                    modifier = Modifier.weight(0.4f),
                    testTag = "quality_back_button"
                )
                PixelButton(
                    text = "PROSES",
                    onClick = onStartProcessing,
                    enabled = selectedMedia.isNotEmpty(),
                    style = PixelButtonStyle.PRIMARY,
                    modifier = Modifier.weight(0.6f),
                    testTag = "quality_process_button"
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary
        )
    }
}
