package com.example.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.model.AppSettings
import com.example.domain.model.QualityProfile
import com.example.presentation.components.PixelBadge
import com.example.presentation.components.PixelButton
import com.example.presentation.components.PixelButtonStyle
import com.example.presentation.components.PixelCard
import com.example.presentation.components.PixelIcon
import com.example.presentation.components.PixelPanel
import com.example.presentation.components.PixelToggle
import com.example.presentation.viewmodel.CacheStats
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PixelThemeVariant
import com.example.ui.theme.SlotBackground
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.Formatters

@Composable
fun SettingsScreen(
    settings: AppSettings,
    cacheStats: CacheStats,
    ffmpegVersion: String,
    hasAvcDecoder: Boolean,
    onSelectTheme: (PixelThemeVariant) -> Unit,
    onSelectDefaultProfile: (QualityProfile) -> Unit,
    onToggleAutoCleanTemp: (Boolean) -> Unit,
    onToggleKeepOnError: (Boolean) -> Unit,
    onToggleShowFfmpegDetails: (Boolean) -> Unit,
    onClearTempFiles: () -> Unit,
    onClearProcessedCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "PENGATURAN",
                style = MaterialTheme.typography.headlineMedium,
                color = GoldAccent
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Semua preferensi disimpan lokal di perangkat tanpa akun maupun cloud.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        // Theme selection
        item {
            PixelPanel {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelIcon(Icons.Filled.Palette, "Tema aplikasi", tint = GoldAccent)
                    Text(
                        text = "TEMA PIXEL",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelThemeVariant.entries.forEach { variant ->
                        val selected = settings.themeVariant == variant
                        PixelCard(
                            selected = selected,
                            onClick = { onSelectTheme(variant) },
                            testTag = "settings_theme_${variant.name}"
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = variant.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) GoldAccent else TextPrimary
                                )
                                if (selected) {
                                    PixelBadge(
                                        text = "AKTIF",
                                        backgroundColor = DarkGreen,
                                        borderColor = GrassGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Default video quality
        item {
            PixelPanel {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelIcon(Icons.Filled.Tune, "Kualitas default", tint = GrassGreen)
                    Text(
                        text = "KUALITAS DEFAULT",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QualityProfile.videoProfiles().forEach { profile ->
                        val selected = settings.defaultVideoProfile == profile
                        PixelCard(
                            selected = selected,
                            onClick = { onSelectDefaultProfile(profile) },
                            modifier = Modifier.weight(1f),
                            testTag = "settings_profile_${profile.id}"
                        ) {
                            Text(
                                text = profile.id,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) GoldAccent else TextPrimary
                            )
                            Text(
                                text = "${profile.clipSeconds}d",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Save location
        item {
            PixelPanel {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelIcon(Icons.Filled.Folder, "Lokasi penyimpanan", tint = GoldAccent)
                    Column {
                        Text(
                            text = "MODE PENGIRIMAN",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Ambil In Wa • Self-Host (main.js + bot.mjs)",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Queue & technical toggles
        item {
            PixelPanel {
                Text(
                    text = "ANTREAN & PROSES",
                    style = MaterialTheme.typography.titleLarge,
                    color = GoldAccent
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Bersihkan file sementara otomatis",
                    subtitle = "Hapus salinan sumber di cache setelah encoding selesai.",
                    checked = settings.autoCleanTempFiles,
                    onCheckedChange = onToggleAutoCleanTemp,
                    testTag = "settings_toggle_autoclean"
                )
                ToggleRow(
                    title = "Simpan item gagal di antrean",
                    subtitle = "Memudahkan percobaan ulang manual jika encoding terputus.",
                    checked = settings.keepSourceInQueueOnError,
                    onCheckedChange = onToggleKeepOnError,
                    testTag = "settings_toggle_keep_error"
                )
                ToggleRow(
                    title = "Tampilkan detail FFmpeg",
                    subtitle = "Munculkan parameter bitrate, buffer, dan perintah FFmpeg.",
                    checked = settings.showFfmpegDetails,
                    onCheckedChange = onToggleShowFfmpegDetails,
                    testTag = "settings_toggle_ffmpeg_details"
                )
            }
        }

        // Cache cleanup
        item {
            PixelPanel {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelIcon(Icons.Filled.CleaningServices, "Kelola cache", tint = GoldAccent)
                    Text(
                        text = "FILE SEMENTARA & CACHE",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Sementara: ${Formatters.formatBytes(cacheStats.tempBytes)}  •  Hasil cache: ${Formatters.formatBytes(cacheStats.processedBytes)}  •  Total: ${Formatters.formatBytes(cacheStats.totalBytes)}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelButton(
                        text = "HAPUS TEMP",
                        onClick = onClearTempFiles,
                        style = PixelButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_clear_temp_button"
                    )
                    PixelButton(
                        text = "HAPUS CACHE",
                        onClick = onClearProcessedCache,
                        style = PixelButtonStyle.DANGER,
                        modifier = Modifier.weight(1f),
                        testTag = "settings_clear_cache_button"
                    )
                }
            }
        }

        // FFmpeg & Device info
        item {
            PixelPanel {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelIcon(Icons.Filled.Memory, "Informasi FFmpeg", tint = GrassGreen)
                    Text(
                        text = "MESIN & PERANGKAT",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                Spacer(Modifier.height(8.dp))
                InfoRow("Versi SwCiputih", "${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                InfoRow("Engine Video", ffmpegVersion)
                InfoRow("Decoder H.264/AVC", if (hasAvcDecoder) "Tersedia ✓" else "Tidak terdeteksi")
                InfoRow("Mode Jaringan", "Lokal + Self-Host WA Langsung")
                InfoRow("Basis Logika", "Shamanthnp1/WAstatus")
            }
        }

        // About SwCiputih
        item {
            PixelPanel(accentBorder = GrassGreen) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelIcon(Icons.Filled.Info, "Tentang SwCiputih", tint = GoldAccent)
                    Text(
                        text = "TENTANG SWCIPUTIH",
                        style = MaterialTheme.typography.titleLarge,
                        color = GoldAccent
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "SwCiputih mengolah video dan foto Status HD langsung di perangkat menggunakan FFmpeg/libx264, lalu mengirim hasilnya melalui fitur Ambil In Wa self-host berbasis bot.mjs / Baileys tanpa server pihak ketiga.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        PixelToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            contentDescription = title,
            testTag = testTag
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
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
