package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BleConnectionState
import com.example.model.ClusterImageTarget
import com.example.model.ClusterResolutionPreset
import com.example.model.ImageTransferProgress
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EvEmerald
import com.example.ui.theme.MonoTelemetryFontFamily
import com.example.ui.theme.ObsidianVoid
import java.io.File

@Composable
fun ClusterStudioScreen(
    connectionState: BleConnectionState,
    negotiatedMtu: Int,
    welcomeName: String,
    savedWallpaperPath: String,
    savedWelcomePhotoPath: String,
    wallpaperByteSize: Int?,
    welcomePhotoByteSize: Int?,
    resolutionPreset: ClusterResolutionPreset,
    transferProgress: ImageTransferProgress,
    onSelectResolutionPreset: (ClusterResolutionPreset) -> Unit,
    onPickImage: (ClusterImageTarget, android.net.Uri, Int) -> Unit,
    onSendImageToScooter: (ClusterImageTarget, Int) -> Unit,
    onCancelTransfer: () -> Unit,
    onSaveWelcomeName: (String) -> Unit
) {
    var previewTarget by remember { mutableStateOf(ClusterImageTarget.WALLPAPER) }
    var compressionQuality by remember { mutableFloatStateOf(78f) }
    var draftWelcomeName by remember { mutableStateOf(welcomeName) }

    LaunchedEffect(welcomeName) {
        if (draftWelcomeName.isBlank()) draftWelcomeName = welcomeName
    }

    // Zero-permission Android Photo Picker (Google Play compliant)
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            previewTarget = ClusterImageTarget.WALLPAPER
            onPickImage(ClusterImageTarget.WALLPAPER, uri, compressionQuality.toInt())
        }
    }

    val welcomePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            previewTarget = ClusterImageTarget.WELCOME_PHOTO
            onPickImage(ClusterImageTarget.WELCOME_PHOTO, uri, compressionQuality.toInt())
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live iQube TFT Cluster Preview Bezel
            item {
                ClusterTftPreviewCard(
                    previewTarget = previewTarget,
                    onChangePreviewTarget = { previewTarget = it },
                    welcomeName = draftWelcomeName.ifBlank { "Rider" },
                    wallpaperPath = savedWallpaperPath,
                    welcomePhotoPath = savedWelcomePhotoPath,
                    resolutionPreset = resolutionPreset
                )
            }

            // 2. Live 0% - 100% BLE Image Transfer Progress Banner
            item {
                AnimatedVisibility(
                    visible = transferProgress.isTransferring || transferProgress.progressPercent > 0 ||
                        transferProgress.statusMessage != "Ready"
                ) {
                    TransferProgressCard(
                        progress = transferProgress,
                        onCancel = onCancelTransfer
                    )
                }
            }

            // 3. Resolution & Compression Settings
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Cluster TFT Resolution & Compression",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClusterResolutionPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = resolutionPreset == preset,
                                    onClick = { onSelectResolutionPreset(preset) },
                                    label = { Text(preset.key, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "JPEG Compression Quality",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${compressionQuality.toInt()}% • MTU $negotiatedMtu",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = MonoTelemetryFontFamily,
                                color = ElectricCyan
                            )
                        }
                        Slider(
                            value = compressionQuality,
                            onValueChange = { compressionQuality = it },
                            valueRange = 40f..95f,
                            modifier = Modifier.testTag("image_quality_slider")
                        )
                    }
                }
            }

            // 4. Custom Wallpaper Upload Card (Feature #3)
            item {
                ImageUploadSectionCard(
                    icon = Icons.Rounded.Wallpaper,
                    title = stringResource(R.string.studio_wallpaper_title),
                    subtitle = "Select from gallery, compress to ${resolutionPreset.key}, and stream to cluster with live 0–100% progress.",
                    savedPath = savedWallpaperPath,
                    compressedBytes = wallpaperByteSize,
                    isTransferring = transferProgress.isTransferring,
                    isConnected = connectionState == BleConnectionState.CONNECTED,
                    pickButtonTag = "pick_wallpaper_button",
                    sendButtonTag = "send_wallpaper_button",
                    onPickClick = {
                        wallpaperPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSendClick = {
                        onSendImageToScooter(ClusterImageTarget.WALLPAPER, compressionQuality.toInt())
                    }
                )
            }

            // 5. Welcome Name Change Card (Feature #4)
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("welcome_name_card")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Badge,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.studio_welcome_name_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Shown on the iQube TFT boot screen when ignition turns ON (max 20 characters).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = draftWelcomeName,
                            onValueChange = { draftWelcomeName = it.take(20) },
                            label = { Text("Rider Welcome Name") },
                            supportingText = { Text("${draftWelcomeName.length}/20 chars") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("welcome_name_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onSaveWelcomeName(draftWelcomeName.trim()) },
                            enabled = draftWelcomeName.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_welcome_name_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.studio_save_name))
                        }
                    }
                }
            }

            // 6. Welcome Boot Photo Change Card (Feature #5)
            item {
                ImageUploadSectionCard(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = stringResource(R.string.studio_welcome_photo_title),
                    subtitle = "Customize the startup splash image shown behind your Welcome Name when the scooter powers on.",
                    savedPath = savedWelcomePhotoPath,
                    compressedBytes = welcomePhotoByteSize,
                    isTransferring = transferProgress.isTransferring,
                    isConnected = connectionState == BleConnectionState.CONNECTED,
                    pickButtonTag = "pick_welcome_photo_button",
                    sendButtonTag = "send_welcome_photo_button",
                    onPickClick = {
                        welcomePhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSendClick = {
                        onSendImageToScooter(ClusterImageTarget.WELCOME_PHOTO, compressionQuality.toInt())
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ClusterTftPreviewCard(
    previewTarget: ClusterImageTarget,
    onChangePreviewTarget: (ClusterImageTarget) -> Unit,
    welcomeName: String,
    wallpaperPath: String,
    welcomePhotoPath: String,
    resolutionPreset: ClusterResolutionPreset
) {
    val activePath = if (previewTarget == ClusterImageTarget.WALLPAPER) {
        wallpaperPath
    } else {
        welcomePhotoPath
    }
    val hasFile = activePath.isNotBlank() && File(activePath).exists()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TFT Cluster Preview",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = resolutionPreset.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoTelemetryFontFamily,
                    color = ElectricCyan
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = previewTarget == ClusterImageTarget.WALLPAPER,
                    onClick = { onChangePreviewTarget(ClusterImageTarget.WALLPAPER) },
                    label = { Text("Wallpaper") }
                )
                FilterChip(
                    selected = previewTarget == ClusterImageTarget.WELCOME_PHOTO,
                    onClick = { onChangePreviewTarget(ClusterImageTarget.WELCOME_PHOTO) },
                    label = { Text("Boot Welcome") }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Simulated beveled TFT cluster display
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianVoid)
            ) {
                if (hasFile) {
                    AsyncImage(
                        model = File(activePath),
                        contentDescription = "Selected cluster image preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0A1424), Color(0xFF0E2438), Color(0xFF08141E))
                                )
                            )
                    )
                }

                // Subtle TFT overlay scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianVoid.copy(alpha = if (hasFile) 0.42f else 0.15f))
                )

                if (previewTarget == ClusterImageTarget.WELCOME_PHOTO) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "WELCOME",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = welcomeName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "00",
                                style = MaterialTheme.typography.displayMedium,
                                fontFamily = MonoTelemetryFontFamily,
                                color = Color.White
                            )
                            Text(
                                text = "km/h • ECO",
                                style = MaterialTheme.typography.labelSmall,
                                color = EvEmerald
                            )
                        }
                        Text(
                            text = "iQubeXConnect TFT",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferProgressCard(
    progress: ImageTransferProgress,
    onCancel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("image_transfer_progress_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${progress.target.label} Transfer",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = progress.statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${progress.progressPercent}%",
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = MonoTelemetryFontFamily,
                    color = if (progress.progressPercent == 100) EvEmerald else ElectricCyan
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { (progress.progressPercent / 100f).coerceIn(0f, 1f) },
                color = if (progress.progressPercent == 100) EvEmerald else ElectricCyan,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (progress.totalBytes > 0) {
                        "${progress.bytesSent / 1024}/${progress.totalBytes / 1024} KB • " +
                            "Chunk ${progress.chunksSent}/${progress.totalChunks} • " +
                            "%.1f KB/s".format(progress.speedKbps)
                    } else {
                        "Awaiting BLE link"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoTelemetryFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (progress.isTransferring) {
                    OutlinedButton(
                        onClick = onCancel,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageUploadSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    savedPath: String,
    compressedBytes: Int?,
    isTransferring: Boolean,
    isConnected: Boolean,
    pickButtonTag: String,
    sendButtonTag: String,
    onPickClick: () -> Unit,
    onSendClick: () -> Unit
) {
    val hasImage = savedPath.isNotBlank() && File(savedPath).exists()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (hasImage && compressedBytes != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Compressed ready: ${"%.1f".format(compressedBytes / 1024f)} KB",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoTelemetryFontFamily,
                    color = EvEmerald
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onPickClick,
                    enabled = !isTransferring,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(pickButtonTag)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.studio_select_photo), maxLines = 1)
                }

                Button(
                    onClick = onSendClick,
                    enabled = hasImage && !isTransferring,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(sendButtonTag)
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isConnected) stringResource(R.string.studio_send_to_scooter) else "Send (BLE)",
                        maxLines = 1
                    )
                }
            }
        }
    }
}
