package com.example.presentation.screens

import android.net.Uri
import android.widget.VideoView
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.domain.model.ProcessedVideo
import com.example.presentation.components.PixelBadge
import com.example.presentation.components.PixelButton
import com.example.presentation.components.PixelButtonStyle
import com.example.presentation.components.PixelCard
import com.example.presentation.components.PixelDialog
import com.example.presentation.components.PixelPanel
import com.example.presentation.components.PixelSlider
import com.example.presentation.components.pixelBevelBorder
import com.example.ui.theme.BorderDark
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SlotBackground
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.utils.Formatters
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun PreviewScreen(
    clips: List<ProcessedVideo>,
    activeIndex: Int,
    onSelectClip: (Int) -> Unit,
    onTakeInWa: (List<ProcessedVideo>) -> Unit,
    onShare: (ProcessedVideo) -> Unit,
    onReprocess: (ProcessedVideo) -> Unit,
    onDelete: (ProcessedVideo) -> Unit,
    onGoPick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (clips.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            PixelPanel(accentBorder = GoldAccent) {
                Text(
                    text = "Belum Ada Video",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldAccent
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Olah video atau foto terlebih dahulu untuk melihat pratinjau di sini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                PixelButton(
                    text = "PILIH MEDIA",
                    onClick = onGoPick,
                    testTag = "preview_empty_pick_button"
                )
            }
        }
        return
    }

    val safeIndex = activeIndex.coerceIn(0, clips.lastIndex)
    val clip = clips[safeIndex]
    val videoFile = remember(clip.filePath) { File(clip.filePath) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember(clip.id) { mutableStateOf(false) }
    var positionMs by remember(clip.id) { mutableIntStateOf(0) }
    var totalMs by remember(clip.id) { mutableIntStateOf(clip.durationMs.toInt().coerceAtLeast(1000)) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isPlaying, clip.id) {
        while (isPlaying) {
            val vv = videoViewRef
            if (vv != null && vv.isPlaying) {
                positionMs = vv.currentPosition
                if (vv.duration > 0) totalMs = vv.duration
            }
            delay(250L)
        }
    }

    DisposableEffect(clip.id) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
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
                    text = "PRATINJAU HASIL",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldAccent
                )
                PixelBadge(
                    text = clip.profile.id,
                    backgroundColor = DarkGreen,
                    borderColor = GrassGreen
                )
            }
        }

        // Split clip selector when video was split into multiple parts
        if (clips.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(clips) { idx, item ->
                        PixelCard(
                            selected = idx == safeIndex,
                            onClick = { onSelectClip(idx) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            testTag = "preview_part_${idx + 1}"
                        ) {
                            Text(
                                text = "KLIP ${item.clipIndex + 1}/${item.totalClips}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (idx == safeIndex) GoldAccent else TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Embedded local VideoView player
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(9f / 12f)
                    .background(BorderDark)
                    .pixelBevelBorder(
                        topLeftColor = GoldAccent,
                        bottomRightColor = BorderDark,
                        outerColor = BorderDark,
                        thickness = 3.dp
                    )
                    .testTag("preview_video_player"),
                contentAlignment = Alignment.Center
            ) {
                if (videoFile.exists()) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setOnPreparedListener { mp ->
                                    totalMs = mp.duration.coerceAtLeast(1000)
                                    mp.isLooping = true
                                    start()
                                    isPlaying = true
                                }
                                setOnCompletionListener {
                                    isPlaying = false
                                    positionMs = totalMs
                                }
                                setVideoURI(Uri.fromFile(videoFile))
                                videoViewRef = this
                            }
                        },
                        update = { view ->
                            val expectedUri = Uri.fromFile(videoFile)
                            if (view.tag != clip.filePath) {
                                view.tag = clip.filePath
                                view.setVideoURI(expectedUri)
                                view.start()
                                isPlaying = true
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = "File cache video tidak ditemukan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        // Play / Pause + Seek controls
        item {
            PixelPanel(contentPadding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelButton(
                        text = if (isPlaying) "JEDA" else "PUTAR",
                        onClick = {
                            val vv = videoViewRef
                            if (vv != null) {
                                if (vv.isPlaying) {
                                    vv.pause()
                                    isPlaying = false
                                } else {
                                    vv.start()
                                    isPlaying = true
                                }
                            }
                        },
                        style = PixelButtonStyle.ACCENT,
                        icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        testTag = "preview_play_pause_button",
                        modifier = Modifier.weight(0.4f)
                    )
                    Column(modifier = Modifier.weight(0.6f)) {
                        PixelSlider(
                            value = positionMs.toFloat().coerceIn(0f, totalMs.toFloat()),
                            onValueChange = { target ->
                                positionMs = target.toInt()
                                videoViewRef?.seekTo(positionMs)
                            },
                            valueRange = 0f..totalMs.toFloat().coerceAtLeast(1f),
                            testTag = "preview_seek_slider"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = Formatters.formatDurationMs(positionMs.toLong()),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = Formatters.formatDurationMs(totalMs.toLong()),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Primary export actions
        item {
            PixelPanel {
                PixelButton(
                    text = if (clips.size > 1) {
                        "AMBIL IN WA (${clips.size} KLIP)"
                    } else {
                        stringResource(R.string.action_take_in_wa)
                    },
                    onClick = { onTakeInWa(clips) },
                    style = PixelButtonStyle.PRIMARY,
                    icon = Icons.AutoMirrored.Filled.Send,
                    testTag = "preview_take_in_wa_button"
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelButton(
                        text = stringResource(R.string.action_share),
                        onClick = { onShare(clip) },
                        style = PixelButtonStyle.ACCENT,
                        icon = Icons.Filled.Share,
                        modifier = Modifier.weight(1f),
                        testTag = "preview_share_button"
                    )
                    PixelButton(
                        text = "ULANG",
                        onClick = { onReprocess(clip) },
                        style = PixelButtonStyle.DIRT,
                        icon = Icons.Filled.Refresh,
                        modifier = Modifier.weight(1f),
                        testTag = "preview_reprocess_button"
                    )
                }
                Spacer(Modifier.height(8.dp))
                PixelButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { showDeleteDialog = true },
                    style = PixelButtonStyle.DANGER,
                    icon = Icons.Filled.Delete,
                    testTag = "preview_delete_button"
                )
            }
        }

        // Detailed output info
        item {
            PixelPanel {
                Text(
                    text = "DETAIL ENCODING",
                    style = MaterialTheme.typography.titleLarge,
                    color = GoldAccent
                )
                Spacer(Modifier.height(8.dp))
                InfoLine("File sumber", clip.sourceName)
                InfoLine("Resolusi output", Formatters.formatResolution(clip.width, clip.height))
                InfoLine("Durasi output", Formatters.formatDurationMs(clip.durationMs))
                InfoLine("Ukuran file", Formatters.formatBytes(clip.sizeBytes))
                InfoLine("Profil digunakan", "${clip.profile.id} (Level ${clip.profile.level}, CRF ${clip.profile.crf})")
                InfoLine("Percobaan encoding", "${clip.attemptsUsed} / 3")
                InfoLine("Waktu proses", Formatters.formatElapsed(clip.processingTimeMs))
                InfoLine("Status WAstatus", if (clip.isConforming) "Memenuhi Standar ✓" else "Perlu Tinjauan")
                if (clip.sha256.isNotBlank()) {
                    InfoLine("SHA-256", clip.sha256.take(16) + "…")
                }
            }
        }
    }

    if (showDeleteDialog) {
        PixelDialog(
            title = "Hapus Hasil Ini?",
            message = "Video hasil di cache aplikasi akan dihapus. Salinan yang sudah disimpan ke galeri tetap aman.",
            confirmText = "HAPUS",
            confirmStyle = PixelButtonStyle.DANGER,
            onConfirm = {
                showDeleteDialog = false
                onDelete(clip)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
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
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
