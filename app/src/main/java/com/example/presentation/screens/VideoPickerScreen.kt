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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.domain.model.VideoMetadata
import com.example.presentation.components.PixelBadge
import com.example.presentation.components.PixelButton
import com.example.presentation.components.PixelButtonStyle
import com.example.presentation.components.PixelCard
import com.example.presentation.components.PixelCraftingSpinner
import com.example.presentation.components.PixelPanel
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
import java.io.File

@Composable
fun VideoPickerScreen(
    selectedMedia: List<VideoMetadata>,
    isReadingMetadata: Boolean,
    onPickVideo: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickMultiple: () -> Unit,
    onRemoveMedia: (String) -> Unit,
    onClearAll: () -> Unit,
    onContinueToQuality: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                    text = "PILIH MEDIA LOKAL",
                    style = MaterialTheme.typography.headlineMedium,
                    color = GoldAccent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Mendukung MP4, MOV, MKV, WebM, JPG, PNG, dan format yang didukung decoder perangkat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            item {
                PixelPanel {
                    PixelButton(
                        text = stringResource(R.string.action_pick_video),
                        onClick = onPickVideo,
                        icon = Icons.Filled.Videocam,
                        style = PixelButtonStyle.PRIMARY,
                        testTag = "picker_video_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelButton(
                            text = "FOTO",
                            onClick = onPickPhoto,
                            icon = Icons.Filled.Image,
                            style = PixelButtonStyle.ACCENT,
                            testTag = "picker_photo_button",
                            modifier = Modifier.weight(1f)
                        )
                        PixelButton(
                            text = "MULTI",
                            onClick = onPickMultiple,
                            icon = Icons.Filled.Layers,
                            style = PixelButtonStyle.DIRT,
                            testTag = "picker_multi_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (isReadingMetadata) {
                item {
                    PixelPanel(accentBorder = GoldAccent) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PixelCraftingSpinner(size = 36.dp)
                            Column {
                                Text(
                                    text = "Membaca metadata media…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GoldAccent
                                )
                                Text(
                                    text = "Memeriksa resolusi, durasi, rotasi, dan trek audio.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (selectedMedia.isEmpty() && !isReadingMetadata) {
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
                                modifier = Modifier.size(110.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Slot Media Masih Kosong",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tambahkan satu atau beberapa video/foto untuk masuk ke antrean pengolahan lokal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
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
                            text = "TERPILIH (${selectedMedia.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        PixelBadge(
                            text = "HAPUS SEMUA",
                            backgroundColor = SlotBackground,
                            borderColor = RedstoneError,
                            contentColor = RedstoneError,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onClearAll)
                                .testTag("picker_clear_all")
                        )
                    }
                }

                items(selectedMedia, key = { it.uriString }) { media ->
                    PixelCard(testTag = "picker_item_${media.displayName}") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .background(SlotBackground)
                                    .pixelBevelBorder(thickness = 1.5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val thumbFile = media.thumbnailPath?.let { File(it) }
                                if (thumbFile != null && thumbFile.exists()) {
                                    AsyncImage(
                                        model = thumbFile,
                                        contentDescription = stringResource(R.string.cd_thumbnail),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (media.isPhoto) Icons.Filled.Image else Icons.Filled.Videocam,
                                        contentDescription = null,
                                        tint = GoldAccent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PixelBadge(
                                        text = if (media.isPhoto) "FOTO" else "VIDEO",
                                        backgroundColor = if (media.isPhoto) DirtBrown else DarkGreen,
                                        borderColor = if (media.isPhoto) GoldAccent else GrassGreen
                                    )
                                    if (media.hasAudio && !media.isPhoto) {
                                        Icon(
                                            imageVector = Icons.Filled.AudioFile,
                                            contentDescription = "Memiliki audio",
                                            tint = GoldAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = media.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Formatters.formatResolution(media.effectiveWidth, media.effectiveHeight)} • ${Formatters.formatDurationMs(media.durationMs)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "${Formatters.formatBytes(media.sizeBytes)} • Rotasi ${media.rotationDegrees}°",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }

                            IconButton(
                                onClick = { onRemoveMedia(media.uriString) },
                                modifier = Modifier.testTag("picker_remove_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Hapus media dari pilihan",
                                    tint = RedstoneError,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedMedia.isNotEmpty()) {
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
                        text = "KOSONGKAN",
                        onClick = onClearAll,
                        style = PixelButtonStyle.SECONDARY,
                        modifier = Modifier.weight(0.42f),
                        testTag = "picker_footer_clear"
                    )
                    PixelButton(
                        text = "PILIH PROFIL",
                        onClick = onContinueToQuality,
                        style = PixelButtonStyle.PRIMARY,
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        modifier = Modifier.weight(0.58f),
                        testTag = "picker_continue_button"
                    )
                }
            }
        }
    }
}
