package com.example.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.HistoryEntity
import com.example.domain.model.ProcessingStatus
import com.example.domain.model.ProcessingTask
import com.example.domain.model.QualityProfile
import com.example.presentation.components.PixelBadge
import com.example.presentation.components.PixelButton
import com.example.presentation.components.PixelButtonStyle
import com.example.presentation.components.PixelCard
import com.example.presentation.components.PixelIcon
import com.example.presentation.components.PixelPanel
import com.example.presentation.components.PixelProgressBar
import com.example.presentation.components.pixelBevelBorder
import com.example.ui.theme.BorderDark
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.DirtBrown
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RedstoneError
import com.example.ui.theme.SlotBackground
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.Formatters

@Composable
fun HomeScreen(
    recentHistory: List<HistoryEntity>,
    activeTasks: List<ProcessingTask>,
    isProcessing: Boolean,
    defaultProfile: QualityProfile,
    onPickVideo: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickMultiple: () -> Unit,
    onSelectQuickProfile: (QualityProfile) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenHistoryItem: (HistoryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTask = activeTasks.firstOrNull {
        it.status == ProcessingStatus.PROCESSING ||
            it.status == ProcessingStatus.RETRYING ||
            it.status == ProcessingStatus.PREPARING
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero banner with Minecraft dusk voxel art
        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_hero_banner_1798290009061)
            } else null

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .pixelBevelBorder(
                        topLeftColor = GrassGreen,
                        bottomRightColor = BorderDark,
                        outerColor = BorderDark,
                        thickness = 3.dp
                    )
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_banner_1798290009061,
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xE6171717),
                                    Color(0xA6171717),
                                    Color(0x26171717)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelBadge(
                            text = "FFMPEG LOKAL",
                            backgroundColor = DarkGreen,
                            borderColor = GrassGreen
                        )
                        PixelBadge(
                            text = "AMBIL IN WA",
                            backgroundColor = DirtBrown,
                            borderColor = GoldAccent
                        )
                    }

                    Column {
                        Text(
                            text = "SwCiputih",
                            style = MaterialTheme.typography.displayLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Olah Status HD langsung di perangkat lalu ambil lewat bot WhatsApp self-host.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // Active queue banner when encoding
        if (isProcessing && activeTask != null) {
            item {
                PixelPanel(
                    accentBorder = GoldAccent,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ANTREAN AKTIF",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldAccent
                        )
                        PixelBadge(
                            text = "${(activeTask.progress * 100).toInt()}%",
                            backgroundColor = DarkGreen,
                            borderColor = GrassGreen
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = activeTask.metadata.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeTask.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    PixelProgressBar(
                        progress = activeTask.progress,
                        barColor = if (activeTask.status == ProcessingStatus.RETRYING) GoldAccent else GrassGreen
                    )
                    Spacer(Modifier.height(10.dp))
                    PixelButton(
                        text = "LIHAT PROSES",
                        onClick = onOpenQueue,
                        style = PixelButtonStyle.ACCENT,
                        icon = Icons.Filled.Bolt,
                        testTag = "home_view_queue_button"
                    )
                }
            }
        }

        // Primary Crafting Actions
        item {
            PixelPanel {
                Text(
                    text = "MULAI OLAH MEDIA",
                    style = MaterialTheme.typography.titleLarge,
                    color = GoldAccent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Pilih media dari galeri dengan Android Photo Picker tanpa izin penyimpanan luas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                PixelButton(
                    text = stringResource(R.string.action_pick_video),
                    onClick = onPickVideo,
                    style = PixelButtonStyle.PRIMARY,
                    icon = Icons.Filled.Videocam,
                    testTag = "home_pick_video_button",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelButton(
                        text = stringResource(R.string.action_pick_photo),
                        onClick = onPickPhoto,
                        style = PixelButtonStyle.ACCENT,
                        icon = Icons.Filled.Image,
                        testTag = "home_pick_photo_button",
                        modifier = Modifier.weight(1f)
                    )
                    PixelButton(
                        text = "BANYAK",
                        onClick = onPickMultiple,
                        style = PixelButtonStyle.DIRT,
                        icon = Icons.Filled.Layers,
                        testTag = "home_pick_multi_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // WAstatus Quality Profiles Shortcut Grid
        item {
            Text(
                text = "PROFIL KUALITAS WASTATUS",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val rows = QualityProfile.entries.chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { profile ->
                            val isDefault = profile == defaultProfile
                            PixelCard(
                                selected = isDefault,
                                onClick = { onSelectQuickProfile(profile) },
                                testTag = "home_profile_${profile.id}",
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = profile.id,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (isDefault) GoldAccent else GrassGreen
                                    )
                                    PixelBadge(
                                        text = "L${profile.level}",
                                        backgroundColor = SlotBackground,
                                        borderColor = GoldAccent
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${profile.width}×${profile.height} • ${profile.clipSeconds}d",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "CRF ${profile.crf} • ${profile.maxRateKbps}k",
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

        // Recent History Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RIWAYAT TERBARU",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                if (recentHistory.isNotEmpty()) {
                    PixelBadge(
                        text = "${recentHistory.size} ITEM",
                        backgroundColor = SlotBackground,
                        borderColor = GrassGreen
                    )
                }
            }
        }

        if (recentHistory.isEmpty()) {
            item {
                PixelPanel(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val chestPainter = if (LocalInspectionMode.current) {
                            painterResource(R.drawable.img_empty_chest_1798290009510)
                        } else null
                        AsyncImage(
                            model = R.drawable.img_empty_chest_1798290009510,
                            contentDescription = stringResource(R.string.cd_empty_chest),
                            placeholder = chestPainter,
                            error = chestPainter,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(64.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Belum Ada Hasil",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Video atau foto yang selesai diolah akan muncul di peti riwayat ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        } else {
            items(recentHistory.take(4), key = { it.id }) { item ->
                val status = runCatching { ProcessingStatus.valueOf(item.status) }
                    .getOrDefault(ProcessingStatus.COMPLETED)
                PixelCard(
                    onClick = {
                        if (status == ProcessingStatus.COMPLETED) {
                            onOpenHistoryItem(item)
                        } else {
                            onOpenHistory()
                        }
                    },
                    testTag = "home_recent_${item.id}"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PixelIcon(
                            icon = when (status) {
                                ProcessingStatus.COMPLETED -> Icons.Filled.CheckCircle
                                ProcessingStatus.FAILED -> Icons.Filled.Error
                                else -> Icons.Filled.VideoFile
                            },
                            contentDescription = status.labelId,
                            tint = when (status) {
                                ProcessingStatus.COMPLETED -> GrassGreen
                                ProcessingStatus.FAILED -> RedstoneError
                                else -> GoldAccent
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.sourceName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.profileId} • ${Formatters.formatBytes(item.sizeBytes)} • ${Formatters.formatDurationMs(item.durationMs)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        if (status == ProcessingStatus.COMPLETED) {
                            PixelIcon(
                                icon = Icons.Filled.PlayArrow,
                                contentDescription = "Putar hasil",
                                boxSize = 36.dp,
                                iconSize = 18.dp,
                                tint = GoldAccent
                            )
                        }
                    }
                }
            }
        }
    }
}
