package com.example.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.ProcessedVideo
import com.example.domain.model.ProcessingStatus
import com.example.domain.model.ProcessingTask
import com.example.presentation.components.PixelBadge
import com.example.presentation.components.PixelButton
import com.example.presentation.components.PixelButtonStyle
import com.example.presentation.components.PixelCard
import com.example.presentation.components.PixelCraftingSpinner
import com.example.presentation.components.PixelDialog
import com.example.presentation.components.PixelIcon
import com.example.presentation.components.PixelPanel
import com.example.presentation.components.PixelProgressBar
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
fun ProcessingScreen(
    tasks: List<ProcessingTask>,
    isRunning: Boolean,
    showFfmpegDetails: Boolean,
    lastCommandPreview: String,
    onCancelAll: () -> Unit,
    onRetryTask: (String) -> Unit,
    onClearFinished: () -> Unit,
    onOpenPreview: (List<ProcessedVideo>) -> Unit,
    onPickMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCancelDialog by remember { mutableStateOf(false) }

    val activeTask = tasks.firstOrNull {
        it.status == ProcessingStatus.PROCESSING ||
            it.status == ProcessingStatus.RETRYING ||
            it.status == ProcessingStatus.PREPARING
    }
    val completedOutputs = remember(tasks) {
        tasks.filter { it.status == ProcessingStatus.COMPLETED }.flatMap { it.outputs }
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
                    text = "ANTREAN PROSES",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldAccent
                )
                PixelBadge(
                    text = if (isRunning) "AKTIF" else "${tasks.size} ITEM",
                    backgroundColor = if (isRunning) DarkGreen else SlotBackground,
                    borderColor = if (isRunning) GrassGreen else GoldAccent
                )
            }
        }

        // Active workbench panel
        if (activeTask != null) {
            item {
                PixelPanel(accentBorder = GoldAccent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PixelCraftingSpinner(size = 46.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PixelBadge(
                                    text = activeTask.status.labelId.uppercase(),
                                    backgroundColor = if (activeTask.status == ProcessingStatus.RETRYING) DirtBrown else DarkGreen,
                                    borderColor = if (activeTask.status == ProcessingStatus.RETRYING) GoldAccent else GrassGreen
                                )
                                PixelBadge(
                                    text = activeTask.profile.id,
                                    backgroundColor = SlotBackground,
                                    borderColor = GoldAccent
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = activeTask.metadata.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeTask.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "PROGRES ENCODING",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "${(activeTask.progress * 100).toInt()}%",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = GoldAccent
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    PixelProgressBar(
                        progress = activeTask.progress,
                        indeterminate = activeTask.status == ProcessingStatus.PREPARING,
                        barColor = if (activeTask.status == ProcessingStatus.RETRYING) GoldAccent else GrassGreen
                    )

                    if (showFfmpegDetails && lastCommandPreview.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        PixelPanel(
                            containerColor = SlotBackground,
                            contentPadding = PaddingValues(8.dp)
                        ) {
                            Text(
                                text = lastCommandPreview,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    PixelButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = { showCancelDialog = true },
                        style = PixelButtonStyle.DANGER,
                        icon = Icons.Filled.Cancel,
                        testTag = "processing_cancel_button"
                    )
                }
            }
        } else if (completedOutputs.isNotEmpty()) {
            item {
                PixelPanel(accentBorder = GrassGreen) {
                    Text(
                        text = "SEMUA PROSES SELESAI!",
                        style = MaterialTheme.typography.titleLarge,
                        color = GrassGreen
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${completedOutputs.size} klip MP4 HD siap dipratinjau dan dikirim via Ambil In Wa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    PixelButton(
                        text = "PRATINJAU HASIL",
                        onClick = { onOpenPreview(completedOutputs) },
                        style = PixelButtonStyle.PRIMARY,
                        icon = Icons.Filled.PlayArrow,
                        testTag = "processing_open_preview_button"
                    )
                }
            }
        }

        if (tasks.isEmpty()) {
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
                            text = "Antrean Sedang Kosong",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pilih video atau foto untuk mulai mengolah dengan FFmpeg lokal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(14.dp))
                        PixelButton(
                            text = "PILIH MEDIA",
                            onClick = onPickMore,
                            icon = Icons.Filled.Videocam,
                            testTag = "processing_empty_pick_button"
                        )
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DAFTAR ITEM (${tasks.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    if (!isRunning && tasks.any {
                            it.status == ProcessingStatus.COMPLETED ||
                                it.status == ProcessingStatus.FAILED ||
                                it.status == ProcessingStatus.CANCELLED
                        }
                    ) {
                        PixelButton(
                            text = "BERSIHKAN",
                            onClick = onClearFinished,
                            style = PixelButtonStyle.SECONDARY,
                            icon = Icons.Filled.DeleteSweep,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            testTag = "processing_clear_finished_button"
                        )
                    }
                }
            }

            items(tasks, key = { it.id }) { task ->
                val badgeColor = when (task.status) {
                    ProcessingStatus.COMPLETED -> DarkGreen
                    ProcessingStatus.FAILED -> RedstoneError.copy(alpha = 0.25f)
                    ProcessingStatus.CANCELLED -> SlotBackground
                    ProcessingStatus.RETRYING -> DirtBrown
                    else -> SlotBackground
                }
                val borderColor = when (task.status) {
                    ProcessingStatus.COMPLETED -> GrassGreen
                    ProcessingStatus.FAILED -> RedstoneError
                    ProcessingStatus.RETRYING -> GoldAccent
                    ProcessingStatus.PROCESSING -> GoldAccent
                    else -> TextSecondary
                }

                PixelCard(
                    onClick = if (task.outputs.isNotEmpty()) {
                        { onOpenPreview(task.outputs) }
                    } else null,
                    testTag = "queue_item_${task.id}"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PixelIcon(
                            icon = when (task.status) {
                                ProcessingStatus.COMPLETED -> Icons.Filled.CheckCircle
                                ProcessingStatus.FAILED -> Icons.Filled.Error
                                ProcessingStatus.CANCELLED -> Icons.Filled.Cancel
                                else -> Icons.Filled.HourglassEmpty
                            },
                            contentDescription = task.status.labelId,
                            tint = borderColor
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.metadata.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = task.errorMessage ?: task.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (task.status == ProcessingStatus.FAILED) RedstoneError else TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PixelBadge(
                                    text = task.status.labelId,
                                    backgroundColor = badgeColor,
                                    borderColor = borderColor
                                )
                                PixelBadge(
                                    text = task.profile.id,
                                    backgroundColor = SlotBackground,
                                    borderColor = GoldAccent
                                )
                                if (task.outputs.isNotEmpty()) {
                                    val totalSize = task.outputs.sumOf { it.sizeBytes }
                                    Text(
                                        text = Formatters.formatBytes(totalSize),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (task.status == ProcessingStatus.PROCESSING || task.status == ProcessingStatus.RETRYING) {
                        Spacer(Modifier.height(8.dp))
                        PixelProgressBar(progress = task.progress, height = 14.dp)
                    }

                    if (task.status == ProcessingStatus.FAILED || task.status == ProcessingStatus.CANCELLED) {
                        Spacer(Modifier.height(8.dp))
                        PixelButton(
                            text = "ULANGI",
                            onClick = { onRetryTask(task.id) },
                            style = PixelButtonStyle.ACCENT,
                            icon = Icons.Filled.Refresh,
                            testTag = "queue_retry_${task.id}"
                        )
                    }
                }
            }
        }
    }

    if (showCancelDialog) {
        PixelDialog(
            title = "Batalkan Proses?",
            message = "Sesi FFmpeg yang sedang berjalan akan dihentikan dan file sementara akan dibersihkan.",
            confirmText = "YA, BATAL",
            confirmStyle = PixelButtonStyle.DANGER,
            onConfirm = {
                showCancelDialog = false
                onCancelAll()
            },
            onDismiss = { showCancelDialog = false }
        )
    }
}
