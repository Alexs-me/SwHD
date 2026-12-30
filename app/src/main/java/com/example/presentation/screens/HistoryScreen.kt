package com.example.presentation.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.HistoryEntity
import com.example.domain.model.ProcessingStatus
import com.example.presentation.components.PixelBadge
import com.example.presentation.components.PixelButton
import com.example.presentation.components.PixelButtonStyle
import com.example.presentation.components.PixelCard
import com.example.presentation.components.PixelDialog
import com.example.presentation.components.PixelPanel
import com.example.presentation.components.pixelBevelBorder
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RedstoneError
import com.example.ui.theme.SlotBackground
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.Formatters
import java.io.File

private enum class HistoryFilter(val label: String) {
    ALL("Semua"),
    COMPLETED("Selesai"),
    FAILED("Gagal"),
    CANCELLED("Batal")
}

@Composable
fun HistoryScreen(
    history: List<HistoryEntity>,
    isOutputAvailable: (HistoryEntity) -> Boolean,
    onPlay: (HistoryEntity) -> Unit,
    onResave: (HistoryEntity) -> Unit,
    onDeleteItem: (HistoryEntity) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filtered = remember(history, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> history
            HistoryFilter.COMPLETED -> history.filter { it.status == ProcessingStatus.COMPLETED.name }
            HistoryFilter.FAILED -> history.filter { it.status == ProcessingStatus.FAILED.name }
            HistoryFilter.CANCELLED -> history.filter { it.status == ProcessingStatus.CANCELLED.name }
        }
    }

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
                Text(
                    text = "RIWAYAT LOKAL",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldAccent
                )
                if (history.isNotEmpty()) {
                    PixelButton(
                        text = "HAPUS",
                        onClick = { showClearDialog = true },
                        style = PixelButtonStyle.DANGER,
                        icon = Icons.Filled.DeleteSweep,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        testTag = "history_clear_all_button"
                    )
                }
            }
        }

        // Filter tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HistoryFilter.entries) { filter ->
                    val selected = filter == selectedFilter
                    Box(
                        modifier = Modifier
                            .background(if (selected) DarkGreen else SlotBackground)
                            .pixelBevelBorder(
                                topLeftColor = if (selected) GoldAccent else SlotBackground,
                                outerColor = if (selected) GoldAccent else SlotBackground,
                                thickness = 1.5.dp
                            )
                            .clickable { selectedFilter = filter }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("history_filter_${filter.name}")
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) GoldAccent else TextSecondary
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                PixelPanel(contentPadding = PaddingValues(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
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
                            modifier = Modifier.size(100.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Peti Riwayat Kosong",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Semua catatan pemrosesan lokal Room akan tersimpan di sini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val available = isOutputAvailable(item)
                val status = runCatching { ProcessingStatus.valueOf(item.status) }
                    .getOrDefault(ProcessingStatus.COMPLETED)

                PixelCard(
                    onClick = if (available) {
                        { onPlay(item) }
                    } else null,
                    testTag = "history_item_${item.id}"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(SlotBackground)
                                .pixelBevelBorder(thickness = 1.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val thumb = item.thumbnailPath?.let { File(it) }
                            if (thumb != null && thumb.exists()) {
                                AsyncImage(
                                    model = thumb,
                                    contentDescription = stringResource(R.string.cd_thumbnail),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = when (status) {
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
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.sourceName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.formatTimestamp(item.completedAtMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PixelBadge(
                                    text = item.profileId,
                                    backgroundColor = DarkGreen,
                                    borderColor = GrassGreen
                                )
                                PixelBadge(
                                    text = status.labelId,
                                    backgroundColor = SlotBackground,
                                    borderColor = if (status == ProcessingStatus.FAILED) RedstoneError else GoldAccent
                                )
                                if (item.sizeBytes > 0L) {
                                    Text(
                                        text = Formatters.formatBytes(item.sizeBytes),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { onDeleteItem(item) },
                            modifier = Modifier.testTag("history_delete_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Hapus entri riwayat",
                                tint = RedstoneError,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (status == ProcessingStatus.COMPLETED && available) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PixelButton(
                                text = "PUTAR",
                                onClick = { onPlay(item) },
                                style = PixelButtonStyle.PRIMARY,
                                icon = Icons.Filled.PlayArrow,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            )
                            PixelButton(
                                text = "AMBIL WA",
                                onClick = { onResave(item) },
                                style = PixelButtonStyle.ACCENT,
                                icon = Icons.AutoMirrored.Filled.Send,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                testTag = "history_ambil_wa_${item.id}"
                            )
                        }
                    } else if (!item.errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = item.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = RedstoneError
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        PixelDialog(
            title = "Bersihkan Riwayat?",
            message = "Semua catatan riwayat dan file hasil di cache sementara akan dihapus dari perangkat.",
            confirmText = "HAPUS SEMUA",
            confirmStyle = PixelButtonStyle.DANGER,
            onConfirm = {
                showClearDialog = false
                onClearAll()
            },
            onDismiss = { showClearDialog = false }
        )
    }
}
